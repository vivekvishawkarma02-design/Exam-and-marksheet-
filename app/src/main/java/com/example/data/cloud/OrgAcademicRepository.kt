package com.example.data.cloud

import com.example.data.CoScholasticEntity
import com.example.data.FullBackupData
import com.example.data.MarkEntity
import com.example.data.SchoolSettingsEntity
import com.example.data.SchoolTemplateSource
import com.example.data.StudentEntity
import com.example.data.TermInfoEntity
import com.example.domain.AppModule
import com.example.domain.DefaultSubjects
import com.example.domain.MarkComponent
import com.example.domain.MemberAccessProfile
import com.example.domain.ClassSectionAssignment
import com.example.domain.CurrentSessionPropagationPlan
import com.example.domain.CurrentSessionPropagationPlanner
import com.example.domain.ExamScheduleRecord
import com.example.domain.FeeStructureConfig
import com.example.domain.NameAliasSet
import com.example.domain.OfflineSyncEngine
import com.example.domain.OrgAccessEvaluator
import com.example.domain.Phase7AccessEvaluator
import com.example.domain.RenameAliasRecord
import com.example.domain.RenameTargetType
import com.example.domain.SchoolAcademicBundleForPending
import com.example.domain.StudentAttendanceSheet
import com.example.domain.SubjectRule
import com.example.domain.SubstitutionRecord
import com.example.domain.TeacherAccessScope
import com.example.domain.TimetableCell
import com.example.domain.TimetableEngine
import com.example.util.OperationType
import com.example.util.formatTaggedSyncError
import com.example.util.friendlyFirestoreErrorMessage
import com.example.util.handleFirestoreError
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.WriteBatch
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class CloudSchoolsSnapshot(
    val schools: List<CloudSchoolRecord> = emptyList(),
    val hasPendingWrites: Boolean = false,
    val pendingWriteCount: Int = 0,
    val isFromCache: Boolean = false
)

data class CloudSchoolAcademicSnapshot(
    val students: List<CloudStudentRecord> = emptyList(),
    val marks: List<CloudMarkRecord> = emptyList(),
    val coScholastic: List<CloudCoScholasticRecord> = emptyList(),
    val termInfos: List<CloudTermInfoRecord> = emptyList(),
    val markEditLogs: List<CloudMarkEditLog> = emptyList(),
    val hasPendingWrites: Boolean = false,
    val pendingWriteCount: Int = 0,
    val isFromCache: Boolean = false
)

/**
 * Phase 3 Offline-First Academic Repository:
 * - Single source of truth: Cloud Firestore with 150 MB local persistent cache.
 * - All day-to-day academic writes (marks, mark edit logs, students, attendance,
 *   co-scholastic, schools, settings, JSON backup restore) enqueue immediately
 *   against Firestore's local cache without blocking on server `.await()`.
 * - Local snapshot listeners (`MetadataChanges.INCLUDE`) reflect changes instantly
 *   and track exact pending-write counts for the Status Chip.
 * - Real server rejections (e.g. PERMISSION_DENIED) surface via `syncError` with
 *   a tap-to-retry action.
 */
class OrgAcademicRepository(
    private val orgRepo: OrgCloudRepository,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val db: FirebaseFirestore get() = orgRepo.db

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private val _lastSyncedAtMs = MutableStateFlow(0L)
    val lastSyncedAtMs: StateFlow<Long> = _lastSyncedAtMs.asStateFlow()

    @Volatile
    private var lastRetryAction: (() -> Unit)? = null

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    private fun attachSyncListeners(
        task: Task<Void>,
        opType: OperationType,
        path: String,
        retryAction: (() -> Unit)? = null
    ) {
        task.addOnSuccessListener {
            _lastSyncedAtMs.value = System.currentTimeMillis()
            if (_syncError.value != null) {
                _syncError.value = null
                lastRetryAction = null
            }
        }.addOnFailureListener { e ->
            handleFirestoreError(e, opType, path)
            _syncError.value = formatTaggedSyncError(e, "Failed to sync changes to cloud.", opType, path)
            if (retryAction != null) {
                lastRetryAction = retryAction
            }
        }
    }

    fun clearSyncError() {
        _syncError.value = null
        lastRetryAction = null
    }

    fun retrySync(onFeedback: (String) -> Unit = {}) {
        val retry = lastRetryAction
        _syncError.value = null
        lastRetryAction = null
        if (retry != null) {
            try {
                retry()
                onFeedback("Retrying pending sync…")
            } catch (e: Exception) {
                _syncError.value = friendlyFirestoreErrorMessage(e, "Retry failed.")
            }
        } else {
            db.waitForPendingWrites()
                .addOnSuccessListener {
                    _lastSyncedAtMs.value = System.currentTimeMillis()
                    onFeedback("All changes are synced.")
                }
                .addOnFailureListener { e ->
                    _syncError.value = friendlyFirestoreErrorMessage(e, "Sync retry failed.")
                }
        }
    }

    // =========================================================================
    // 1. REAL-TIME OBSERVERS (Scoped strictly to member's allowed schools & modules)
    // =========================================================================
    fun observeAllowedSchools(orgId: String, member: MemberAccessProfile): Flow<CloudSchoolsSnapshot> {
        if (!OrgAccessEvaluator.isActive(member)) return flowOf(CloudSchoolsSnapshot())
        val orgSchoolsRef = db.collection("organisations").document(orgId).collection("schools")
        return if (OrgAccessEvaluator.isOwner(member) || member.allSchools) {
            orgSchoolsRef
                .snapshots(MetadataChanges.INCLUDE)
                .map { snap ->
                    val pendingDocs = snap.documents.count { it.metadata.hasPendingWrites() }
                    val hasPending = snap.metadata.hasPendingWrites() || pendingDocs > 0
                    val count = if (hasPending) pendingDocs.coerceAtLeast(1) else 0
                    if (!hasPending && !snap.metadata.isFromCache()) {
                        _lastSyncedAtMs.value = System.currentTimeMillis()
                    }
                    CloudSchoolsSnapshot(
                        schools = snap.documents.mapNotNull { parseSchool(it) }.sortedBy { it.name.lowercase() },
                        hasPendingWrites = hasPending,
                        pendingWriteCount = count,
                        isFromCache = snap.metadata.isFromCache()
                    )
                }
        } else {
            val allowedIds = member.allowedSchoolIds.distinct().filter { it.isNotBlank() }
            if (allowedIds.isEmpty()) {
                flowOf(CloudSchoolsSnapshot())
            } else {
                val docFlows = allowedIds.map { schoolId ->
                    orgSchoolsRef.document(schoolId)
                        .snapshots(MetadataChanges.INCLUDE)
                        .map { doc ->
                            Triple(
                                if (doc.exists()) parseSchool(doc) else null,
                                doc.metadata.hasPendingWrites(),
                                doc.metadata.isFromCache()
                            )
                        }
                }
                combine(docFlows) { triples ->
                    val pendingCount = triples.count { it.second }
                    CloudSchoolsSnapshot(
                        schools = triples.mapNotNull { it.first }.sortedBy { it.name.lowercase() },
                        hasPendingWrites = pendingCount > 0,
                        pendingWriteCount = pendingCount,
                        isFromCache = triples.all { it.third }
                    )
                }
            }
        }
    }

    fun observeSchoolAcademicData(
        orgId: String,
        schoolDocId: String,
        member: MemberAccessProfile,
        isClassTeacher: Boolean = false
    ): Flow<CloudSchoolAcademicSnapshot> {
        if (!OrgAccessEvaluator.canAccessSchool(member, schoolDocId)) {
            return flowOf(CloudSchoolAcademicSnapshot())
        }
        val schoolRef = db.collection("organisations").document(orgId)
            .collection("schools").document(schoolDocId)
        val stableSchoolId = StableDocId.toLong(schoolDocId)

        val canReadStudents = OrgAccessEvaluator.canViewModule(member, AppModule.STUDENTS) ||
            OrgAccessEvaluator.canViewModule(member, AppModule.STUDENT_REGISTER) ||
            OrgAccessEvaluator.canViewModule(member, AppModule.FEES) ||
            OrgAccessEvaluator.canViewModule(member, AppModule.CERTIFICATES) ||
            OrgAccessEvaluator.canViewModule(member, AppModule.ENQUIRY) ||
            OrgAccessEvaluator.canViewModule(member, AppModule.EXAMS) ||
            OrgAccessEvaluator.canViewModule(member, AppModule.TRANSPORT) ||
            OrgAccessEvaluator.canViewModule(member, AppModule.MARKS) ||
            OrgAccessEvaluator.canViewModule(member, AppModule.CO_SCHOLASTIC) ||
            OrgAccessEvaluator.canViewModule(member, AppModule.REPORTS) ||
            OrgAccessEvaluator.canViewModule(member, AppModule.ATTENDANCE) ||
            OrgAccessEvaluator.canViewModule(member, AppModule.SESSION_PROMOTION) ||
            OrgAccessEvaluator.canViewModule(member, AppModule.RESULT_ANALYSIS) ||
            OrgAccessEvaluator.canViewModule(member, AppModule.CLASS_DIARY) ||
            OrgAccessEvaluator.canViewModule(member, AppModule.STUDENT_REMARKS) ||
            OrgAccessEvaluator.canViewModule(member, AppModule.GATE) ||
            isClassTeacher

        val canReadMarks = OrgAccessEvaluator.canViewModule(member, AppModule.MARKS) ||
            OrgAccessEvaluator.canViewModule(member, AppModule.REPORTS) ||
            OrgAccessEvaluator.canViewModule(member, AppModule.SESSION_PROMOTION) ||
            OrgAccessEvaluator.canViewModule(member, AppModule.RESULT_ANALYSIS)

        val canReadMarkLogs = OrgAccessEvaluator.isOwner(member) ||
            OrgAccessEvaluator.canViewModule(member, AppModule.MARKS)

        val canReadCo = OrgAccessEvaluator.canViewModule(member, AppModule.CO_SCHOLASTIC) ||
            OrgAccessEvaluator.canViewModule(member, AppModule.REPORTS)

        val studentsFlow: Flow<CollectionSlice<CloudStudentRecord>> = if (canReadStudents) {
            schoolRef.collection("students").snapshots(MetadataChanges.INCLUDE).map { snap ->
                val pCount = snap.documents.count { it.metadata.hasPendingWrites() }
                val hasPending = snap.metadata.hasPendingWrites() || pCount > 0
                CollectionSlice(
                    items = snap.documents.map { parseStudent(it, schoolDocId, stableSchoolId) },
                    pendingCount = if (hasPending) pCount.coerceAtLeast(1) else 0,
                    isFromCache = snap.metadata.isFromCache()
                )
            }
        } else {
            flowOf(CollectionSlice(emptyList(), 0, false))
        }

        val marksFlow: Flow<CollectionSlice<CloudMarkRecord>> = if (canReadMarks) {
            schoolRef.collection("marks").snapshots(MetadataChanges.INCLUDE).map { snap ->
                val pCount = snap.documents.count { it.metadata.hasPendingWrites() }
                val hasPending = snap.metadata.hasPendingWrites() || pCount > 0
                CollectionSlice(
                    items = snap.documents.map { parseMark(it, schoolDocId) },
                    pendingCount = if (hasPending) pCount.coerceAtLeast(1) else 0,
                    isFromCache = snap.metadata.isFromCache()
                )
            }
        } else {
            flowOf(CollectionSlice(emptyList(), 0, false))
        }

        val coFlow: Flow<CollectionSlice<CloudCoScholasticRecord>> = if (canReadCo) {
            schoolRef.collection("coScholastic").snapshots(MetadataChanges.INCLUDE).map { snap ->
                val pCount = snap.documents.count { it.metadata.hasPendingWrites() }
                val hasPending = snap.metadata.hasPendingWrites() || pCount > 0
                CollectionSlice(
                    items = snap.documents.map { parseCoScholastic(it, schoolDocId) },
                    pendingCount = if (hasPending) pCount.coerceAtLeast(1) else 0,
                    isFromCache = snap.metadata.isFromCache()
                )
            }
        } else {
            flowOf(CollectionSlice(emptyList(), 0, false))
        }

        val canReadTermInfo = canReadCo ||
            OrgAccessEvaluator.canViewModule(member, AppModule.ATTENDANCE) ||
            isClassTeacher

        val termFlow: Flow<CollectionSlice<CloudTermInfoRecord>> = if (canReadTermInfo) {
            schoolRef.collection("termInfo").snapshots(MetadataChanges.INCLUDE).map { snap ->
                val pCount = snap.documents.count { it.metadata.hasPendingWrites() }
                val hasPending = snap.metadata.hasPendingWrites() || pCount > 0
                CollectionSlice(
                    items = snap.documents.map { parseTermInfo(it, schoolDocId) },
                    pendingCount = if (hasPending) pCount.coerceAtLeast(1) else 0,
                    isFromCache = snap.metadata.isFromCache()
                )
            }
        } else {
            flowOf(CollectionSlice(emptyList(), 0, false))
        }

        val markLogsFlow: Flow<CollectionSlice<CloudMarkEditLog>> = if (canReadMarkLogs) {
            schoolRef.collection("markEditLogs").snapshots(MetadataChanges.INCLUDE).map { snap ->
                val pCount = snap.documents.count { it.metadata.hasPendingWrites() }
                val hasPending = snap.metadata.hasPendingWrites() || pCount > 0
                val logs = snap.documents
                    .map { parseMarkEditLog(it, schoolDocId) }
                    .sortedByDescending { it.clientEditedAtMs.takeIf { ms -> ms > 0L } ?: (it.createdAt?.toDate()?.time ?: 0L) }
                CollectionSlice(
                    items = logs,
                    pendingCount = if (hasPending) pCount.coerceAtLeast(1) else 0,
                    isFromCache = snap.metadata.isFromCache()
                )
            }
        } else {
            flowOf(CollectionSlice(emptyList(), 0, false))
        }

        return combine(studentsFlow, marksFlow, coFlow, termFlow, markLogsFlow) { st, mk, co, ti, logs ->
            val totalPending = st.pendingCount + mk.pendingCount + co.pendingCount + ti.pendingCount + logs.pendingCount
            val fromCache = st.isFromCache && mk.isFromCache
            if (totalPending == 0 && !fromCache) {
                _lastSyncedAtMs.value = System.currentTimeMillis()
            }
            CloudSchoolAcademicSnapshot(
                students = st.items,
                marks = mk.items,
                coScholastic = co.items,
                termInfos = ti.items,
                markEditLogs = logs.items,
                hasPendingWrites = totalPending > 0,
                pendingWriteCount = totalPending,
                isFromCache = fromCache
            )
        }
    }

    /**
     * Phase 7: Observes students + marks across all allowed schools for the Pending Marks List
     * and Admin Home pending summary tile (offline-first from Firestore local cache).
     */
    fun observeMultiSchoolPendingBundles(
        orgId: String,
        schools: List<CloudSchoolRecord>,
        member: MemberAccessProfile
    ): Flow<List<SchoolAcademicBundleForPending>> {
        val canReadMarks = OrgAccessEvaluator.canViewModule(member, AppModule.MARKS) ||
            OrgAccessEvaluator.canViewModule(member, AppModule.REPORTS)
        if (!OrgAccessEvaluator.isActive(member) || !canReadMarks || schools.isEmpty()) {
            return flowOf(emptyList())
        }
        val allowedSchools = schools.filter { OrgAccessEvaluator.canAccessSchool(member, it.docId) }
        if (allowedSchools.isEmpty()) return flowOf(emptyList())

        val schoolFlows = allowedSchools.map { school ->
            val schoolRef = db.collection("organisations").document(orgId)
                .collection("schools").document(school.docId)
            val stableSchoolId = StableDocId.toLong(school.docId)
            val subjectsByClass = buildSubjectsByClassMap(school)

            val stFlow = schoolRef.collection("students").snapshots(MetadataChanges.INCLUDE).map { snap ->
                snap.documents.map { parseStudent(it, school.docId, stableSchoolId).entity }
            }
            val mkFlow = schoolRef.collection("marks").snapshots(MetadataChanges.INCLUDE).map { snap ->
                snap.documents.map { parseMark(it, school.docId).entity }
            }
            combine(stFlow, mkFlow) { students, marks ->
                SchoolAcademicBundleForPending(
                    schoolDocId = school.docId,
                    schoolName = school.name,
                    students = students,
                    marks = marks,
                    subjectsByClass = subjectsByClass
                )
            }
        }
        return combine(schoolFlows) { arr -> arr.toList() }
    }

    private fun buildSubjectsByClassMap(school: CloudSchoolRecord): Map<String, List<String>> {
        val groupSubjects = school.classGroups.associate { it.id to it.subjects }
        val result = linkedMapOf<String, List<String>>()
        for (cls in school.classes) {
            result[cls.name] = groupSubjects[cls.classGroupId].orEmpty()
        }
        return result
    }

    // =========================================================================
    // 2. SCHOOLS, CLASS GROUPS, CLASSES & SUBJECTS CRUD (Offline-First Enqueue)
    // =========================================================================
    fun createSchool(
        orgId: String,
        name: String,
        address: String,
        mobile: String,
        email: String,
        logoBase64: String,
        active: Boolean,
        templateSource: SchoolTemplateSource,
        existingSchools: List<CloudSchoolRecord>
    ): Result<String> {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("School name is required."))
        val schoolDocId = "sch_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val path = "organisations/$orgId/schools/$schoolDocId"
        return try {
            requireUid()
            val (groups, classes) = when (templateSource) {
                is SchoolTemplateSource.CopyFromSchool -> {
                    val source = existingSchools.firstOrNull { it.stableId == templateSource.sourceSchoolId }
                    if (source != null) {
                        source.classGroups to source.classes
                    } else {
                        OrgCloudRepository.buildDefaultTemplateStructures()
                    }
                }
                SchoolTemplateSource.DefaultTemplate -> OrgCloudRepository.buildDefaultTemplateStructures()
            }
            val payload = mapOf(
                "schoolKey" to schoolDocId,
                "name" to cleanName.take(120),
                "address" to address.trim().take(300),
                "mobile" to mobile.trim().take(40),
                "email" to email.trim().take(160),
                "logoBase64" to logoBase64.take(215_000),
                "active" to active,
                "classGroups" to groups.map { it.toMap() },
                "classes" to classes.map { it.toMap() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val ref = db.collection("organisations").document(orgId)
                .collection("schools").document(schoolDocId)
            val task = ref.set(payload)
            attachSyncListeners(task, OperationType.CREATE, path) { ref.set(payload) }
            orgRepo.logAuditNonBlocking(
                orgId = orgId,
                action = "SCHOOL_CREATED",
                targetType = "school",
                targetId = schoolDocId,
                summary = "Created school '$cleanName'",
                schoolId = schoolDocId
            )
            Result.success(schoolDocId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun updateSchoolRecord(orgId: String, record: CloudSchoolRecord): Result<Unit> {
        val path = "organisations/$orgId/schools/${record.docId}"
        return try {
            requireUid()
            val payload = mapOf(
                "name" to record.name.trim().take(120),
                "address" to record.address.trim().take(300),
                "mobile" to record.mobile.trim().take(40),
                "email" to record.email.trim().take(160),
                "logoBase64" to record.logoBase64.take(215_000),
                "active" to record.active,
                "classGroups" to record.classGroups.map { it.toMap() },
                "classes" to record.classes.map { it.toMap() },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val ref = db.collection("organisations").document(orgId)
                .collection("schools").document(record.docId)
            val task = ref.update(payload)
            attachSyncListeners(task, OperationType.UPDATE, path) { ref.update(payload) }
            orgRepo.logAuditNonBlocking(
                orgId = orgId,
                action = "SCHOOL_UPDATED",
                targetType = "school",
                targetId = record.docId,
                summary = "Updated school '${record.name.trim()}'",
                schoolId = record.docId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Task N5: Owner/Admin-only safe rename write that updates classes/classGroups alongside
     * the append-only `renameAliases` history on the school document.
     */
    fun saveSchoolRenameWithAlias(
        orgId: String,
        schoolDocId: String,
        schoolName: String,
        updatedGroups: List<CloudClassGroupItem>,
        updatedClasses: List<CloudSchoolClassItem>,
        updatedAliases: List<RenameAliasRecord>,
        auditAction: String,
        auditSummary: String
    ): Result<Unit> {
        val path = "organisations/$orgId/schools/$schoolDocId"
        return try {
            requireUid()
            val payload = mapOf(
                "classGroups" to updatedGroups.map { it.toMap() },
                "classes" to updatedClasses.map { it.toMap() },
                "renameAliases" to updatedAliases.takeLast(200).map { it.toMap() },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val ref = db.collection("organisations").document(orgId)
                .collection("schools").document(schoolDocId)
            val task = ref.update(payload)
            attachSyncListeners(task, OperationType.UPDATE, path) { ref.update(payload) }
            orgRepo.logAuditNonBlocking(
                orgId = orgId,
                action = auditAction,
                targetType = "school",
                targetId = schoolDocId,
                summary = "$auditSummary ($schoolName)".take(300),
                schoolId = schoolDocId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Phase 7: Per-school optional report-card switches (OFF by default) & open exams for teacher marks entry.
     */
    fun updateSchoolReportCardLinks(
        orgId: String,
        schoolDocId: String,
        schoolName: String,
        printClassTeacherNameOnReports: Boolean,
        checkReportCardsReadyBeforeBatch: Boolean,
        openExamsForTeachers: List<String>
    ): Result<Unit> {
        val path = "organisations/$orgId/schools/$schoolDocId"
        return try {
            requireUid()
            val cleanOpen = openExamsForTeachers
                .map { it.trim().uppercase() }
                .filter { it in Phase7AccessEvaluator.ALL_EXAM_KEYS }
                .distinct()
            val payload = mapOf(
                "printClassTeacherNameOnReports" to printClassTeacherNameOnReports,
                "checkReportCardsReadyBeforeBatch" to checkReportCardsReadyBeforeBatch,
                "openExamsForTeachers" to cleanOpen,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val ref = db.collection("organisations").document(orgId)
                .collection("schools").document(schoolDocId)
            val task = ref.update(payload)
            attachSyncListeners(task, OperationType.UPDATE, path) { ref.update(payload) }
            orgRepo.logAuditNonBlocking(
                orgId = orgId,
                action = "SCHOOL_REPORT_LINKS_UPDATED",
                targetType = "school",
                targetId = schoolDocId,
                summary = "Updated report links for '$schoolName' (Class teacher sign=${printClassTeacherNameOnReports}, Ready check=${checkReportCardsReadyBeforeBatch}, Open exams=${cleanOpen.joinToString(",")})",
                schoolId = schoolDocId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Phase 7: Keeps `classTeacherNamesBySection` on the school document synced whenever Phase 4
     * class assignments change, so Reports can optionally print Class Teacher's name even if the
     * user generating report cards does not have `teachers: view`.
     */
    fun updateSchoolClassTeacherNames(
        orgId: String,
        schoolDocId: String,
        namesBySection: Map<String, String>
    ): Result<Unit> {
        val path = "organisations/$orgId/schools/$schoolDocId"
        return try {
            requireUid()
            val cleanMap = namesBySection.entries
                .take(120)
                .associate { (k, v) -> k.take(60) to v.trim().take(120) }
            val payload = mapOf(
                "classTeacherNamesBySection" to cleanMap,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val ref = db.collection("organisations").document(orgId)
                .collection("schools").document(schoolDocId)
            val task = ref.update(payload)
            attachSyncListeners(task, OperationType.UPDATE, path) { ref.update(payload) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Phase 8: Updates per-school Student Attendance settings:
     * - `autoFillReportAttendance`: OFF by default; when ON, report cards auto-fill attendance from daily sheets.
     * - `classTeacherAttendanceEditDaysBack`: default 7 (0..365); Admins are always unlimited.
     */
    fun updateSchoolAttendanceSettings(
        orgId: String,
        schoolDocId: String,
        schoolName: String,
        autoFillReportAttendance: Boolean,
        classTeacherAttendanceEditDaysBack: Int
    ): Result<Unit> {
        val path = "organisations/$orgId/schools/$schoolDocId"
        return try {
            requireUid()
            val clampedDays = classTeacherAttendanceEditDaysBack.coerceIn(0, 365)
            val payload = mapOf(
                "autoFillReportAttendance" to autoFillReportAttendance,
                "classTeacherAttendanceEditDaysBack" to clampedDays.toLong(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val ref = db.collection("organisations").document(orgId)
                .collection("schools").document(schoolDocId)
            val task = ref.update(payload)
            attachSyncListeners(task, OperationType.UPDATE, path) { ref.update(payload) }
            orgRepo.logAuditNonBlocking(
                orgId = orgId,
                action = "SCHOOL_ATTENDANCE_SETTINGS_UPDATED",
                targetType = "school",
                targetId = schoolDocId,
                summary = "Updated student attendance settings for '$schoolName' (autoFillReportAttendance=$autoFillReportAttendance, classTeacherDaysBack=$clampedDays)",
                schoolId = schoolDocId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun deleteSchool(orgId: String, record: CloudSchoolRecord, studentCount: Int): Result<Unit> {
        if (studentCount > 0) {
            return Result.failure(IllegalStateException("Cannot delete '${record.name}' while it still has $studentCount student(s)."))
        }
        val path = "organisations/$orgId/schools/${record.docId}"
        return try {
            requireUid()
            val ref = db.collection("organisations").document(orgId)
                .collection("schools").document(record.docId)
            val task = ref.delete()
            attachSyncListeners(task, OperationType.DELETE, path) { ref.delete() }
            orgRepo.logAuditNonBlocking(
                orgId = orgId,
                action = "SCHOOL_DELETED",
                targetType = "school",
                targetId = record.docId,
                summary = "Deleted empty school '${record.name}'"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun updateOrgSettings(orgId: String, settings: SchoolSettingsEntity): Result<Unit> {
        val path = "organisations/$orgId"
        return try {
            requireUid()
            val payload = mapOf(
                "settings" to CloudOrgSettings.fromEntity(settings).toMap(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val ref = db.collection("organisations").document(orgId)
            val task = ref.update(payload)
            attachSyncListeners(task, OperationType.UPDATE, path) { ref.update(payload) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // =========================================================================
    // 3. STUDENTS, MARKS (+ EDIT LOG), CO-SCHOLASTIC & TERM INFO (Offline-First!)
    // =========================================================================
    fun saveStudent(
        orgId: String,
        schoolDocId: String,
        existingDocId: String?,
        student: StudentEntity,
        classDocId: String
    ): Result<String> {
        val cleanName = student.name.trim()
        val cleanAdmNo = student.admNo.trim()
        if (cleanName.isEmpty() || cleanAdmNo.isEmpty()) {
            return Result.failure(IllegalArgumentException("Student name and Admission No. are required."))
        }
        val docId = existingDocId?.takeIf { it.isNotBlank() }
            ?: "stu_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val path = "organisations/$orgId/schools/$schoolDocId/students/$docId"
        return try {
            requireUid()
            val ref = db.collection("organisations").document(orgId)
                .collection("schools").document(schoolDocId)
                .collection("students").document(docId)
            val normalizedStatus = when {
                student.status.equals("LEFT", ignoreCase = true) -> "LEFT"
                student.status.equals("ARCHIVED", ignoreCase = true) -> "ARCHIVED"
                else -> "ACTIVE"
            }
            val preserveLeftFields = normalizedStatus == "LEFT" || normalizedStatus == "ARCHIVED"
            val extendedFields = mapOf(
                "secondMobile" to student.secondMobile.trim().take(40),
                "admissionDate" to student.admissionDate.trim().take(40),
                "previousSchool" to student.previousSchool.trim().take(160),
                "siblingGroupId" to student.siblingGroupId.trim().take(80),
                "usesTransport" to student.usesTransport,
                "transportRouteId" to (if (student.usesTransport) student.transportRouteId.trim().take(128) else ""),
                "transportRouteName" to (if (student.usesTransport) student.transportRouteName.trim().take(120) else ""),
                "transportStopId" to (if (student.usesTransport) student.transportStopId.trim().take(60) else ""),
                "transportStopName" to (if (student.usesTransport) student.transportStopName.trim().take(80) else ""),
                "transportTripType" to (if (student.usesTransport) student.transportTripType.trim().uppercase().ifBlank { "BOTH_WAYS" }.take(20) else "BOTH_WAYS"),
                "transportMonthlyAmount" to (if (student.usesTransport) student.transportMonthlyAmount.coerceIn(0, 500_000).toLong() else 0L),
                "transportStartMonth" to (if (student.usesTransport) student.transportStartMonth.trim().uppercase().take(10) else ""),
                "transportEndMonth" to (if (student.usesTransport) student.transportEndMonth.trim().uppercase().take(10) else ""),
                "transportFeeOverridden" to (student.usesTransport && student.transportFeeOverridden),
                "transportOverrideRemark" to (if (student.usesTransport && student.transportFeeOverridden) student.transportOverrideRemark.trim().take(240) else ""),
                "transportPriorMonthlyAmount" to (if (student.usesTransport) student.transportPriorMonthlyAmount.coerceIn(0, 500_000).toLong() else 0L),
                "transportFeeEffectiveFromMonth" to (if (student.usesTransport) student.transportFeeEffectiveFromMonth.trim().uppercase().take(10) else ""),
                "status" to normalizedStatus,
                "leftDate" to (if (preserveLeftFields) student.leftDate.trim().take(40) else ""),
                "leftReason" to (if (preserveLeftFields) student.leftReason.trim().take(300) else "")
            )
            if (existingDocId.isNullOrBlank()) {
                val payload = mapOf(
                    "schoolId" to schoolDocId,
                    "classId" to classDocId.take(128),
                    "session" to student.session.trim().take(30),
                    "admNo" to cleanAdmNo.take(60),
                    "name" to cleanName.take(120),
                    "fatherName" to student.fatherName.trim().take(120),
                    "motherName" to student.motherName.trim().take(120),
                    "dob" to student.dob.trim().take(40),
                    "mobile" to student.mobile.trim().take(40),
                    "address" to student.address.trim().take(300),
                    "photoBase64" to student.photoBase64.take(215_000),
                    "className" to student.className.trim().take(40),
                    "section" to student.section.trim().uppercase().ifBlank { "A" }.take(10),
                    "rollNo" to student.rollNo.coerceIn(1, 9999).toLong(),
                    "sample" to student.isSample,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ) + extendedFields
                val task = ref.set(payload)
                attachSyncListeners(task, OperationType.CREATE, path) { ref.set(payload) }
            } else {
                val payload = mapOf(
                    "classId" to classDocId.take(128),
                    "session" to student.session.trim().take(30),
                    "admNo" to cleanAdmNo.take(60),
                    "name" to cleanName.take(120),
                    "fatherName" to student.fatherName.trim().take(120),
                    "motherName" to student.motherName.trim().take(120),
                    "dob" to student.dob.trim().take(40),
                    "mobile" to student.mobile.trim().take(40),
                    "address" to student.address.trim().take(300),
                    "photoBase64" to student.photoBase64.take(215_000),
                    "className" to student.className.trim().take(40),
                    "section" to student.section.trim().uppercase().ifBlank { "A" }.take(10),
                    "rollNo" to student.rollNo.coerceIn(1, 9999).toLong(),
                    "sample" to student.isSample,
                    "updatedAt" to FieldValue.serverTimestamp()
                ) + extendedFields
                val task = ref.update(payload)
                attachSyncListeners(task, OperationType.UPDATE, path) { ref.update(payload) }
            }
            orgRepo.logAuditNonBlocking(
                orgId = orgId,
                action = if (existingDocId.isNullOrBlank()) "STUDENT_ADDED" else "STUDENT_UPDATED",
                targetType = "student",
                targetId = docId,
                summary = "${if (existingDocId.isNullOrBlank()) "Added" else "Updated"} student '$cleanName' (${student.className}-${student.section}, Roll ${student.rollNo})",
                schoolId = schoolDocId
            )
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Phase 10: Least-privilege student update when issuing a Transfer Certificate (TC).
     * Updates ONLY `status`, `leftDate`, `leftReason`, and `updatedAt`, matching the
     * Firestore rule that permits `certificates: edit` members to mark a student left.
     */
    fun markStudentLeftFromCertificate(
        orgId: String,
        schoolDocId: String,
        studentDocId: String,
        studentName: String,
        leftDateIso: String,
        leftReason: String
    ): Result<Unit> {
        val path = "organisations/$orgId/schools/$schoolDocId/students/$studentDocId"
        return try {
            requireUid()
            val ref = db.collection("organisations").document(orgId)
                .collection("schools").document(schoolDocId)
                .collection("students").document(studentDocId)
            val updates = mapOf<String, Any>(
                "status" to "LEFT",
                "leftDate" to leftDateIso.trim().take(40),
                "leftReason" to leftReason.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val task = ref.update(updates)
            attachSyncListeners(task, OperationType.UPDATE, path) { ref.update(updates) }
            orgRepo.logAuditNonBlocking(
                orgId = orgId,
                action = "STUDENT_MARKED_LEFT_TC",
                targetType = "student",
                targetId = studentDocId,
                summary = "Marked student '$studentName' as Left on $leftDateIso via Transfer Certificate",
                schoolId = schoolDocId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Phase 11 / Transport Rebuild: Least-privilege student transport patch matching Firestore
     * rules permitting `transport: edit` or `students: edit` to update transport fields only.
     */
    data class StudentTransportPatch(
        val studentDocId: String,
        val studentName: String,
        val usesTransport: Boolean,
        val transportRouteId: String,
        val transportRouteName: String,
        val transportStopId: String = "",
        val transportStopName: String = "",
        val transportTripType: String = "BOTH_WAYS",
        val transportMonthlyAmount: Int = 0,
        val transportStartMonth: String = "",
        val transportEndMonth: String = "",
        val transportFeeOverridden: Boolean = false,
        val transportOverrideRemark: String = "",
        val transportPriorMonthlyAmount: Int = 0,
        val transportFeeEffectiveFromMonth: String = ""
    )

    private fun buildStudentTransportUpdateMap(patch: StudentTransportPatch): Map<String, Any> {
        val active = patch.usesTransport
        val overridden = active && patch.transportFeeOverridden
        val cleanTrip = when (patch.transportTripType.trim().uppercase()) {
            "PICKUP_ONLY", "DROP_ONLY", "BOTH_WAYS" -> patch.transportTripType.trim().uppercase()
            else -> "BOTH_WAYS"
        }
        return mapOf(
            "usesTransport" to active,
            "transportRouteId" to (if (active) patch.transportRouteId.trim().take(128) else ""),
            "transportRouteName" to (if (active) patch.transportRouteName.trim().take(120) else ""),
            "transportStopId" to (if (active) patch.transportStopId.trim().take(60) else ""),
            "transportStopName" to (if (active) patch.transportStopName.trim().take(80) else ""),
            "transportTripType" to (if (active) cleanTrip else "BOTH_WAYS"),
            "transportMonthlyAmount" to (if (active) patch.transportMonthlyAmount.coerceIn(0, 500_000).toLong() else 0L),
            "transportStartMonth" to (if (active) patch.transportStartMonth.trim().uppercase().take(10) else ""),
            "transportEndMonth" to (if (active) patch.transportEndMonth.trim().uppercase().take(10) else ""),
            "transportFeeOverridden" to overridden,
            "transportOverrideRemark" to (if (overridden) patch.transportOverrideRemark.trim().take(240) else ""),
            "transportPriorMonthlyAmount" to (if (active) patch.transportPriorMonthlyAmount.coerceIn(0, 500_000).toLong() else 0L),
            "transportFeeEffectiveFromMonth" to (if (active) patch.transportFeeEffectiveFromMonth.trim().uppercase().take(10) else ""),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun updateStudentTransportAssignment(
        orgId: String,
        schoolDocId: String,
        studentDocId: String,
        studentName: String,
        usesTransport: Boolean,
        transportRouteId: String,
        transportRouteName: String,
        transportStopName: String,
        transportMonthlyAmount: Int,
        transportStopId: String = "",
        transportTripType: String = "BOTH_WAYS",
        transportStartMonth: String = "",
        transportEndMonth: String = "",
        transportFeeOverridden: Boolean = false,
        transportOverrideRemark: String = "",
        transportPriorMonthlyAmount: Int = 0,
        transportFeeEffectiveFromMonth: String = "",
        customAuditAction: String? = null,
        customAuditSummary: String? = null
    ): Result<Unit> {
        val path = "organisations/$orgId/schools/$schoolDocId/students/$studentDocId"
        return try {
            requireUid()
            val ref = db.collection("organisations").document(orgId)
                .collection("schools").document(schoolDocId)
                .collection("students").document(studentDocId)
            val updates = buildStudentTransportUpdateMap(
                StudentTransportPatch(
                    studentDocId = studentDocId,
                    studentName = studentName,
                    usesTransport = usesTransport,
                    transportRouteId = transportRouteId,
                    transportRouteName = transportRouteName,
                    transportStopId = transportStopId,
                    transportStopName = transportStopName,
                    transportTripType = transportTripType,
                    transportMonthlyAmount = transportMonthlyAmount,
                    transportStartMonth = transportStartMonth,
                    transportEndMonth = transportEndMonth,
                    transportFeeOverridden = transportFeeOverridden,
                    transportOverrideRemark = transportOverrideRemark,
                    transportPriorMonthlyAmount = transportPriorMonthlyAmount,
                    transportFeeEffectiveFromMonth = transportFeeEffectiveFromMonth
                )
            )
            val task = ref.update(updates)
            attachSyncListeners(task, OperationType.UPDATE, path) { ref.update(updates) }
            orgRepo.logAuditNonBlocking(
                orgId = orgId,
                action = customAuditAction ?: if (usesTransport) "STUDENT_TRANSPORT_ASSIGNED" else "STUDENT_TRANSPORT_REMOVED",
                targetType = "student",
                targetId = studentDocId,
                summary = customAuditSummary ?: if (usesTransport) {
                    "Assigned '$studentName' to transport '$transportRouteName' (₹$transportMonthlyAmount/mo, $transportTripType)"
                } else {
                    "Removed '$studentName' from school transport"
                },
                schoolId = schoolDocId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun batchUpdateStudentTransportFields(
        orgId: String,
        schoolDocId: String,
        patches: List<StudentTransportPatch>,
        auditAction: String,
        auditSummary: String
    ): Result<Int> {
        if (patches.isEmpty()) return Result.success(0)
        val path = "organisations/$orgId/schools/$schoolDocId/students"
        return try {
            requireUid()
            val studentsCol = db.collection("organisations").document(orgId)
                .collection("schools").document(schoolDocId)
                .collection("students")
            val chunks = patches.chunked(400)
            for (chunk in chunks) {
                val batch = db.batch()
                for (patch in chunk) {
                    batch.update(studentsCol.document(patch.studentDocId), buildStudentTransportUpdateMap(patch))
                }
                val task = batch.commit()
                attachSyncListeners(task, OperationType.UPDATE, path)
            }
            orgRepo.logAuditNonBlocking(
                orgId = orgId,
                action = auditAction,
                targetType = "transportBatch",
                targetId = schoolDocId,
                summary = auditSummary,
                schoolId = schoolDocId
            )
            Result.success(patches.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun deleteStudent(orgId: String, schoolDocId: String, studentDocId: String, studentName: String): Result<Unit> {
        val path = "organisations/$orgId/schools/$schoolDocId/students/$studentDocId"
        return try {
            requireUid()
            val ref = db.collection("organisations").document(orgId)
                .collection("schools").document(schoolDocId)
                .collection("students").document(studentDocId)
            val task = ref.delete()
            attachSyncListeners(task, OperationType.DELETE, path) { ref.delete() }
            orgRepo.logAuditNonBlocking(
                orgId = orgId,
                action = "STUDENT_DELETED",
                targetType = "student",
                targetId = studentDocId,
                summary = "Deleted student '$studentName'",
                schoolId = schoolDocId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Task N5: Soft-archives or restores a student without modifying receipts, marks, or attendance.
     */
    fun archiveOrRestoreStudent(
        orgId: String,
        schoolDocId: String,
        studentDocId: String,
        studentName: String,
        archive: Boolean,
        reason: String = "",
        archivedDateIso: String = ""
    ): Result<Unit> {
        val path = "organisations/$orgId/schools/$schoolDocId/students/$studentDocId"
        return try {
            requireUid()
            val ref = db.collection("organisations").document(orgId)
                .collection("schools").document(schoolDocId)
                .collection("students").document(studentDocId)
            val updates = if (archive) {
                mapOf<String, Any>(
                    "status" to "ARCHIVED",
                    "leftDate" to archivedDateIso.trim().take(40),
                    "leftReason" to reason.trim().ifBlank { "Archived safely" }.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf<String, Any>(
                    "status" to "ACTIVE",
                    "leftDate" to "",
                    "leftReason" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            val task = ref.update(updates)
            attachSyncListeners(task, OperationType.UPDATE, path) { ref.update(updates) }
            orgRepo.logAuditNonBlocking(
                orgId = orgId,
                action = if (archive) "STUDENT_ARCHIVED" else "STUDENT_RESTORED",
                targetType = "student",
                targetId = studentDocId,
                summary = if (archive) {
                    "Archived student '$studentName' (history & receipts preserved)"
                } else {
                    "Restored archived student '$studentName' to Active"
                },
                schoolId = schoolDocId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Task N5: Executes optional current-session propagation sequentially in batches of <= 400 ops.
     * - Strictly idempotent and resumable: running twice skips already-canonical docs (0 ops).
     * - Stops immediately on first failure with a clear error message.
     * - Never touches past sessions or immutable/legal collections.
     */
    suspend fun executeCurrentSessionPropagationChunked(
        orgId: String,
        plan: CurrentSessionPropagationPlan,
        aliasSet: NameAliasSet,
        schoolRecord: CloudSchoolRecord?,
        marksByDocId: Map<String, CloudMarkRecord>,
        feeStructuresById: Map<String, FeeStructureConfig>,
        classAssignmentsById: Map<String, ClassSectionAssignment>,
        subjectRulesById: Map<String, SubjectRule>,
        timetableCellsById: Map<String, TimetableCell>,
        substitutionsById: Map<String, SubstitutionRecord>,
        attendanceSheetsById: Map<String, StudentAttendanceSheet>,
        examSchedulesById: Map<String, ExamScheduleRecord>,
        teacherScopesByUid: Map<String, TeacherAccessScope>,
        onProgress: (doneOps: Int, totalOps: Int, stepLabel: String) -> Unit
    ): Result<Int> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("User must be signed in."))
        val editorName = orgRepo.currentEditorName().take(120).ifBlank { "Owner" }
        val nowMs = System.currentTimeMillis()
        val orgRef = db.collection("organisations").document(orgId)
        val schoolRef = orgRef.collection("schools").document(plan.schoolId)
        val targetNew = plan.newName.trim()
        if (targetNew.isEmpty()) return Result.failure(IllegalArgumentException("Target name is blank."))

        val opsWithCost = mutableListOf<Pair<Pair<String, (WriteBatch) -> Unit>, Int>>()
        fun addStep(label: String, cost: Int = 1, op: (WriteBatch) -> Unit) {
            opsWithCost.add((label to op) to cost)
        }

        // 1. Students (current session only)
        for (stuDocId in plan.studentIdsToUpdate) {
            val ref = schoolRef.collection("students").document(stuDocId)
            val fields = when (plan.targetType) {
                RenameTargetType.CLASS -> mapOf(
                    "className" to targetNew.take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                RenameTargetType.SECTION -> mapOf(
                    "section" to targetNew.uppercase().take(10),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                RenameTargetType.SUBJECT -> continue
            }
            addStep("Updating students", 1) { batch -> batch.update(ref, fields) }
        }

        // 2. Marks (current session only)
        val claimedMarkIds = marksByDocId.keys.toMutableSet()
        for (markDocId in plan.markDocIdsToRewrite) {
            val rec = marksByDocId[markDocId] ?: continue
            val oldRef = schoolRef.collection("marks").document(markDocId)
            if (plan.targetType == RenameTargetType.CLASS) {
                val updates = mapOf<String, Any>(
                    "className" to targetNew.take(40),
                    "updatedByUid" to uid,
                    "updatedByName" to editorName,
                    "clientEditedAtMs" to nowMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                addStep("Updating marks class label", 1) { batch -> batch.update(oldRef, updates) }
            } else if (plan.targetType == RenameTargetType.SUBJECT) {
                val newMarkDocId = makeMarkDocId(rec.studentDocId, targetNew, rec.entity.componentKey)
                if (newMarkDocId == markDocId) continue
                val targetExists = !claimedMarkIds.add(newMarkDocId)
                if (targetExists) {
                    addStep("Cleaning legacy subject marks", 1) { batch -> batch.delete(oldRef) }
                } else {
                    val newRef = schoolRef.collection("marks").document(newMarkDocId)
                    val payload = mapOf<String, Any>(
                        "studentId" to rec.studentDocId,
                        "schoolId" to plan.schoolId,
                        "className" to rec.className.take(40),
                        "subjectName" to targetNew.take(80),
                        "componentKey" to rec.entity.componentKey,
                        "rawValue" to rec.entity.rawValue.take(16),
                        "updatedByUid" to uid,
                        "updatedByName" to editorName,
                        "clientEditedAtMs" to nowMs,
                        "createdAt" to (rec.createdAt ?: FieldValue.serverTimestamp()),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    addStep("Migrating marks to new subject", 2) { batch ->
                        batch.set(newRef, payload)
                        batch.delete(oldRef)
                    }
                }
            }
        }

        // 3. Fee Structures (current session only, class rename only)
        if (plan.targetType == RenameTargetType.CLASS) {
            val matchesOldClass: (String) -> Boolean = { cls ->
                aliasSet.classesMatch(cls, targetNew) && cls.trim() != targetNew
            }
            for (fsId in plan.feeStructureIdsToUpdate) {
                val fs = feeStructuresById[fsId] ?: continue
                val updatedTuition = linkedMapOf<String, Map<String, Int>>()
                fs.tuitionByClassAndMonth.forEach { (clsKey, months) ->
                    if (!matchesOldClass(clsKey)) updatedTuition[clsKey] = months
                }
                fs.tuitionByClassAndMonth.forEach { (clsKey, months) ->
                    if (matchesOldClass(clsKey) && !updatedTuition.containsKey(targetNew)) {
                        updatedTuition[targetNew] = months
                    }
                }
                val updatedExamFees = fs.examFees.map { cfg ->
                    val updatedAmounts = linkedMapOf<String, Int>()
                    cfg.amountByClass.forEach { (clsKey, amt) ->
                        if (!matchesOldClass(clsKey)) updatedAmounts[clsKey] = amt
                    }
                    cfg.amountByClass.forEach { (clsKey, amt) ->
                        if (matchesOldClass(clsKey) && !updatedAmounts.containsKey(targetNew)) {
                            updatedAmounts[targetNew] = amt
                        }
                    }
                    cfg.copy(amountByClass = updatedAmounts)
                }
                val updatedFrozen = linkedMapOf<String, Int>()
                fs.frozenPastCellAmountsByClass.forEach { (compositeKey, amt) ->
                    val cls = compositeKey.substringBefore("|", "")
                    if (cls.isEmpty() || !matchesOldClass(cls)) updatedFrozen[compositeKey] = amt
                }
                fs.frozenPastCellAmountsByClass.forEach { (compositeKey, amt) ->
                    val cls = compositeKey.substringBefore("|", "")
                    val rest = compositeKey.substringAfter("|", "")
                    if (cls.isNotEmpty() && matchesOldClass(cls) && rest.isNotEmpty()) {
                        val nextKey = "$targetNew|$rest"
                        if (!updatedFrozen.containsKey(nextKey)) updatedFrozen[nextKey] = amt
                    }
                }
                val updatedCfg = fs.copy(
                    tuitionByClassAndMonth = updatedTuition,
                    examFees = updatedExamFees,
                    frozenPastCellAmountsByClass = updatedFrozen
                )
                val ref = orgRef.collection("feeStructures").document(fsId)
                val payload = updatedCfg.toFirestoreMap(uid, editorName, nowMs) + ("updatedAt" to FieldValue.serverTimestamp())
                addStep("Updating fee structure", 1) { batch -> batch.update(ref, payload) }
            }
        }

        // 4. Class & Subject Assignments
        val claimedAssignIds = classAssignmentsById.keys.toMutableSet()
        for (assignId in plan.classAssignmentIdsToRewrite) {
            val ca = classAssignmentsById[assignId] ?: continue
            val newCls = if (plan.targetType == RenameTargetType.CLASS) targetNew else ca.className
            val newSec = if (plan.targetType == RenameTargetType.SECTION) targetNew.uppercase() else ca.section
            val newSubs = if (plan.targetType == RenameTargetType.SUBJECT) {
                val merged = linkedMapOf<String, com.example.domain.SubjectTeacherAssignment>()
                ca.subjectAssignments.forEach { sa ->
                    val mappedName = if (aliasSet.subjectsMatch(sa.subjectName, targetNew)) targetNew else sa.subjectName
                    val key = mappedName.trim().lowercase()
                    val prev = merged[key]
                    if (prev == null || (prev.teacherId.isBlank() && sa.teacherId.isNotBlank())) {
                        merged[key] = sa.copy(subjectName = mappedName)
                    }
                }
                merged.values.toList()
            } else ca.subjectAssignments
            val newDocId = Phase4Repository.makeAssignmentDocId(ca.schoolId, newCls, newSec)
            val subjectsPayload = newSubs.take(40).map { sa ->
                mapOf(
                    "subjectName" to sa.subjectName.trim().take(80),
                    "teacherId" to sa.teacherId.trim().take(128),
                    "periodsPerWeek" to sa.periodsPerWeek.coerceIn(0, 60).toLong()
                )
            }
            val baseFields = mapOf<String, Any>(
                "schoolId" to ca.schoolId,
                "className" to newCls.trim().take(40),
                "section" to newSec.trim().uppercase().take(10),
                "classTeacherId" to ca.classTeacherId.trim().take(128),
                "subjectAssignments" to subjectsPayload,
                "updatedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val oldRef = orgRef.collection("classAssignments").document(assignId)
            if (newDocId == assignId) {
                addStep("Updating class assignments", 1) { batch -> batch.update(oldRef, baseFields) }
            } else {
                val targetExists = !claimedAssignIds.add(newDocId)
                if (targetExists) {
                    addStep("Cleaning duplicate class assignment", 1) { batch -> batch.delete(oldRef) }
                } else {
                    val newRef = orgRef.collection("classAssignments").document(newDocId)
                    val createPayload = baseFields + ("createdAt" to FieldValue.serverTimestamp())
                    addStep("Migrating class assignments", 2) { batch ->
                        batch.set(newRef, createPayload)
                        batch.delete(oldRef)
                    }
                }
            }
        }

        // 5. Subject Rules (subject rename only; subjectName is locked on update)
        if (plan.targetType == RenameTargetType.SUBJECT) {
            val claimedRuleIds = subjectRulesById.keys.toMutableSet()
            for (ruleId in plan.subjectRuleIdsToRewrite) {
                val rule = subjectRulesById[ruleId] ?: continue
                val newDocId = Phase4Repository.makeSubjectRuleDocId(rule.schoolId, targetNew)
                if (newDocId == ruleId) continue
                val oldRef = orgRef.collection("subjectRules").document(ruleId)
                val targetExists = !claimedRuleIds.add(newDocId)
                if (targetExists) {
                    addStep("Cleaning duplicate subject rule", 1) { batch -> batch.delete(oldRef) }
                } else {
                    val newRef = orgRef.collection("subjectRules").document(newDocId)
                    val fullPayload = mapOf<String, Any>(
                        "schoolId" to rule.schoolId,
                        "subjectName" to targetNew.take(80),
                        "preferredTimeOfDay" to rule.preferredTimeOfDay.wireValue,
                        "allowDoublePeriod" to rule.allowDoublePeriod,
                        "maxOncePerDay" to rule.maxOncePerDay,
                        "updatedByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    addStep("Migrating subject rules", 2) { batch ->
                        batch.set(newRef, fullPayload)
                        batch.delete(oldRef)
                    }
                }
            }
        }

        // 6. Timetable Cells (current session only)
        val claimedTtIds = timetableCellsById.keys.toMutableSet()
        for (cellId in plan.timetableCellIdsToRewrite) {
            val tc = timetableCellsById[cellId] ?: continue
            val oldRef = orgRef.collection("timetableCells").document(cellId)
            if (plan.targetType == RenameTargetType.SUBJECT) {
                val updates = mapOf<String, Any>(
                    "subjectName" to targetNew.take(80),
                    "updatedByUid" to uid,
                    "updatedByName" to editorName,
                    "clientEditedAtMs" to nowMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                addStep("Updating timetable subject", 1) { batch -> batch.update(oldRef, updates) }
            } else {
                val newCls = if (plan.targetType == RenameTargetType.CLASS) targetNew else tc.className
                val newSec = if (plan.targetType == RenameTargetType.SECTION) targetNew.uppercase() else tc.section
                val newDocId = TimetableEngine.makeCellDocId(
                    schoolId = tc.schoolId,
                    session = tc.session,
                    className = newCls,
                    section = newSec,
                    day = tc.day,
                    slotId = tc.slotId
                )
                if (newDocId == cellId) continue
                val targetExists = !claimedTtIds.add(newDocId)
                if (targetExists) {
                    addStep("Cleaning duplicate timetable cell", 1) { batch -> batch.delete(oldRef) }
                } else {
                    val newRef = orgRef.collection("timetableCells").document(newDocId)
                    val fullPayload = mapOf<String, Any>(
                        "schoolId" to tc.schoolId,
                        "session" to tc.session.trim().take(30),
                        "className" to newCls.trim().take(40),
                        "section" to newSec.trim().take(10),
                        "day" to tc.day.wireValue,
                        "slotId" to tc.slotId.trim().take(64),
                        "subjectName" to tc.subjectName.trim().take(80),
                        "teacherId" to tc.teacherId.trim().take(128),
                        "teacherName" to tc.teacherName.trim().take(120),
                        "locked" to tc.locked,
                        "updatedByUid" to uid,
                        "updatedByName" to editorName,
                        "clientEditedAtMs" to nowMs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    addStep("Migrating timetable cells", 2) { batch ->
                        batch.set(newRef, fullPayload)
                        batch.delete(oldRef)
                    }
                }
            }
        }

        // 7. Substitutions (current session only)
        val claimedSubIds = substitutionsById.keys.toMutableSet()
        for (subId in plan.substitutionIdsToRewrite) {
            val sub = substitutionsById[subId] ?: continue
            val oldRef = orgRef.collection("substitutions").document(subId)
            if (plan.targetType == RenameTargetType.SUBJECT) {
                val updates = mapOf<String, Any>(
                    "subjectName" to targetNew.take(80),
                    "updatedByUid" to uid,
                    "updatedByName" to editorName,
                    "clientEditedAtMs" to nowMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                addStep("Updating substitutions", 1) { batch -> batch.update(oldRef, updates) }
            } else {
                val newCls = if (plan.targetType == RenameTargetType.CLASS) targetNew else sub.className
                val newSec = if (plan.targetType == RenameTargetType.SECTION) targetNew.uppercase() else sub.section
                val newDocId = SubstitutionRecord.makeSubstitutionDocId(sub.date, sub.schoolId, newCls, newSec, sub.slotId)
                if (newDocId == subId) continue
                val targetExists = !claimedSubIds.add(newDocId)
                if (targetExists) {
                    addStep("Cleaning duplicate substitution", 1) { batch -> batch.delete(oldRef) }
                } else {
                    val newRef = orgRef.collection("substitutions").document(newDocId)
                    val updatedSub = sub.copy(className = newCls, section = newSec)
                    val fullPayload = updatedSub.toFirestoreMap(
                        actorUid = uid,
                        actorName = editorName,
                        editedAtMs = nowMs,
                        createdAtValue = FieldValue.serverTimestamp(),
                        updatedAtValue = FieldValue.serverTimestamp()
                    )
                    addStep("Migrating substitutions", 2) { batch ->
                        batch.set(newRef, fullPayload)
                        batch.delete(oldRef)
                    }
                }
            }
        }

        // 8. Attendance Sheets (current session only; className/section locked on update -> set + delete)
        val claimedAttIds = attendanceSheetsById.keys.toMutableSet()
        for (attId in plan.attendanceSheetIdsToRewrite) {
            val sheet = attendanceSheetsById[attId] ?: continue
            val newCls = if (plan.targetType == RenameTargetType.CLASS) targetNew else sheet.className
            val newSec = if (plan.targetType == RenameTargetType.SECTION) targetNew.uppercase() else sheet.section
            val newDocId = StudentAttendanceSheet.makeDocId(sheet.schoolId, sheet.session, newCls, newSec, sheet.date)
            if (newDocId == attId) continue
            val oldRef = orgRef.collection("studentAttendance").document(attId)
            val targetExists = !claimedAttIds.add(newDocId)
            if (targetExists) {
                addStep("Cleaning duplicate attendance sheet", 1) { batch -> batch.delete(oldRef) }
            } else {
                val newRef = orgRef.collection("studentAttendance").document(newDocId)
                val updatedSheet = sheet.copy(className = newCls, section = newSec)
                val fullPayload = updatedSheet.toFirestoreMap(
                    actorUid = uid,
                    actorName = editorName,
                    editedAtMs = nowMs,
                    createdAtValue = FieldValue.serverTimestamp(),
                    updatedAtValue = FieldValue.serverTimestamp()
                )
                addStep("Migrating attendance sheets", 2) { batch ->
                    batch.set(newRef, fullPayload)
                    batch.delete(oldRef)
                }
            }
        }

        // 9. Exam Schedules (current session only)
        for (examId in plan.examScheduleIdsToUpdate) {
            val ex = examSchedulesById[examId] ?: continue
            val updatedEntries = ex.entries.map { entry ->
                when (plan.targetType) {
                    RenameTargetType.CLASS ->
                        if (aliasSet.classesMatch(entry.className, targetNew)) entry.copy(className = targetNew) else entry
                    RenameTargetType.SUBJECT ->
                        if (aliasSet.subjectsMatch(entry.subjectName, targetNew)) entry.copy(subjectName = targetNew) else entry
                    RenameTargetType.SECTION -> entry
                }
            }
            val updatedExam = ex.copy(entries = updatedEntries)
            val ref = orgRef.collection("examSchedules").document(examId)
            val payload = updatedExam.toFirestoreMap(uid, editorName, nowMs) + ("updatedAt" to FieldValue.serverTimestamp())
            addStep("Updating exam schedules", 1) { batch -> batch.update(ref, payload) }
        }

        // 10. Teacher Permission Scopes
        for (memberUid in plan.teacherScopeMemberUidsToUpdate) {
            val scope = teacherScopesByUid[memberUid] ?: continue
            val updatedSubjectKeys = scope.assignedClassSectionSubjects.map { token ->
                val p = token.split("|")
                if (p.size != 4 || p[0] != plan.schoolId) {
                    token
                } else {
                    val cls = p[1]
                    val sec = p[2]
                    val subj = p[3]
                    when (plan.targetType) {
                        RenameTargetType.CLASS -> if (aliasSet.classesMatch(cls, targetNew)) {
                            TeacherAccessScope.makeSubjectScopeKey(p[0], targetNew, sec, subj)
                        } else token
                        RenameTargetType.SECTION -> {
                            val inScope = plan.classNameScope.isBlank() || aliasSet.classesMatch(cls, plan.classNameScope)
                            if (inScope && aliasSet.sectionsMatch(sec, targetNew, cls)) {
                                TeacherAccessScope.makeSubjectScopeKey(p[0], cls, targetNew, subj)
                            } else token
                        }
                        RenameTargetType.SUBJECT -> if (aliasSet.subjectsMatch(subj, targetNew)) {
                            TeacherAccessScope.makeSubjectScopeKey(p[0], cls, sec, targetNew)
                        } else token
                    }
                }
            }.distinct()
            val updatedCtKeys = scope.classTeacherSections.map { token ->
                val p = token.split("|")
                if (p.size != 3 || p[0] != plan.schoolId) {
                    token
                } else {
                    val cls = p[1]
                    val sec = p[2]
                    when (plan.targetType) {
                        RenameTargetType.CLASS -> if (aliasSet.classesMatch(cls, targetNew)) {
                            TeacherAccessScope.makeClassTeacherSectionKey(p[0], targetNew, sec)
                        } else token
                        RenameTargetType.SECTION -> {
                            val inScope = plan.classNameScope.isBlank() || aliasSet.classesMatch(cls, plan.classNameScope)
                            if (inScope && aliasSet.sectionsMatch(sec, targetNew, cls)) {
                                TeacherAccessScope.makeClassTeacherSectionKey(p[0], cls, targetNew)
                            } else token
                        }
                        RenameTargetType.SUBJECT -> token
                    }
                }
            }.distinct()
            val updatedScope = scope.copy(
                assignedClassSectionSubjects = updatedSubjectKeys,
                classTeacherSections = updatedCtKeys,
                updatedByUid = uid
            )
            val scopeRef = orgRef.collection("teacherScopes").document(memberUid)
            val payload = updatedScope.toFirestoreMap(uid, FieldValue.serverTimestamp())
            addStep("Updating teacher permission scopes", 1) { batch -> batch.set(scopeRef, payload) }
        }

        // 11. School classTeacherNamesBySection keys (when Class or Section renamed)
        if (schoolRecord != null && plan.targetType != RenameTargetType.SUBJECT && schoolRecord.classTeacherNamesBySection.isNotEmpty()) {
            val nextCtMap = linkedMapOf<String, String>()
            var ctChanged = false
            schoolRecord.classTeacherNamesBySection.forEach { (k, v) ->
                val cls = k.substringBefore("|", "")
                val sec = k.substringAfter("|", "")
                val nextKey = when (plan.targetType) {
                    RenameTargetType.CLASS ->
                        if (cls.isNotEmpty() && aliasSet.classesMatch(cls, targetNew) && cls != targetNew) "$targetNew|$sec" else k
                    RenameTargetType.SECTION -> {
                        val inScope = plan.classNameScope.isBlank() || aliasSet.classesMatch(cls, plan.classNameScope)
                        if (inScope && sec.isNotEmpty() && aliasSet.sectionsMatch(sec, targetNew, cls) && !sec.equals(targetNew, false)) {
                            "$cls|${targetNew.uppercase()}"
                        } else k
                    }
                    RenameTargetType.SUBJECT -> k
                }
                if (nextKey != k) ctChanged = true
                if (!nextCtMap.containsKey(nextKey)) nextCtMap[nextKey] = v
            }
            if (ctChanged) {
                val cleanCtMap = nextCtMap.entries.take(120).associate { (k, v) -> k.take(60) to v.trim().take(120) }
                addStep("Updating class teacher index", 1) { batch ->
                    batch.update(
                        schoolRef,
                        mapOf(
                            "classTeacherNamesBySection" to cleanCtMap,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
        }

        val totalOps = opsWithCost.sumOf { it.second }
        if (totalOps == 0) {
            onProgress(0, 0, "All current-session records already match '$targetNew'.")
            return Result.success(0)
        }

        val chunks = CurrentSessionPropagationPlanner.chunkOperations(
            itemsWithCost = opsWithCost,
            maxOpsPerBatch = CurrentSessionPropagationPlan.SAFE_BATCH_OP_LIMIT
        )
        val costByStep = opsWithCost.toMap()

        var doneOps = 0
        return try {
            for ((batchIdx, chunk) in chunks.withIndex()) {
                val stepLabel = "${chunk.first().first} (batch ${batchIdx + 1} of ${chunks.size})"
                onProgress(doneOps, totalOps, stepLabel)
                val batch = db.batch()
                var chunkOps = 0
                for (op in chunk) {
                    op.second(batch)
                    chunkOps += costByStep[op] ?: 1
                }
                batch.commit().await()
                doneOps += chunkOps
                onProgress(doneOps, totalOps, stepLabel)
            }
            _lastSyncedAtMs.value = System.currentTimeMillis()
            orgRepo.logAuditNonBlocking(
                orgId = orgId,
                action = "RENAME_PROPAGATED",
                targetType = plan.targetType.wireValue.lowercase(),
                targetId = plan.schoolId,
                summary = "Propagated ${plan.targetType.label} '${plan.oldName}' -> '$targetNew' in session ${plan.session}: ${plan.totalDocsToUpdate} doc(s), $doneOps write op(s)",
                schoolId = plan.schoolId
            )
            onProgress(totalOps, totalOps, "Updated ${plan.totalDocsToUpdate} record(s) to '$targetNew'.")
            Result.success(doneOps)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "organisations/$orgId/schools/${plan.schoolId}")
            val msg = friendlyFirestoreErrorMessage(
                e,
                "Propagation stopped at $doneOps / $totalOps ops: ${e.message ?: "Write error"}. Re-run to resume safely."
            )
            Result.failure(IllegalStateException(msg, e))
        }
    }

    /**
     * Offline-first mark write:
     * Enqueues the mark update + append-only `markEditLogs` entry atomically in a single
     * Firestore WriteBatch against the local cache (zero waiting for server response).
     */
    fun saveMark(
        orgId: String,
        schoolDocId: String,
        studentDocId: String,
        studentName: String,
        className: String,
        subjectName: String,
        componentKey: String,
        oldValue: String,
        normalizedValue: String,
        existingMarkExists: Boolean,
        clientEditedAtMs: Long = System.currentTimeMillis()
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val editorName = orgRepo.currentEditorName().take(120)
        val markDocId = makeMarkDocId(studentDocId, subjectName, componentKey)
        val path = "organisations/$orgId/schools/$schoolDocId/marks/$markDocId"
        return try {
            val schoolRef = db.collection("organisations").document(orgId)
                .collection("schools").document(schoolDocId)
            val markRef = schoolRef.collection("marks").document(markDocId)
            val logId = "mlog_${clientEditedAtMs}_${UUID.randomUUID().toString().take(6)}"
            val logRef = schoolRef.collection("markEditLogs").document(logId)

            val runWrite = {
                val batch = db.batch()
                var changed = false
                if (normalizedValue.isBlank()) {
                    if (existingMarkExists) {
                        batch.delete(markRef)
                        changed = true
                    }
                } else if (existingMarkExists) {
                    batch.update(
                        markRef,
                        mapOf(
                            "className" to className.take(40),
                            "rawValue" to normalizedValue.take(16),
                            "updatedByUid" to uid,
                            "updatedByName" to editorName,
                            "clientEditedAtMs" to clientEditedAtMs,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    changed = true
                } else {
                    batch.set(
                        markRef,
                        mapOf(
                            "studentId" to studentDocId,
                            "schoolId" to schoolDocId,
                            "className" to className.take(40),
                            "subjectName" to subjectName.take(80),
                            "componentKey" to componentKey,
                            "rawValue" to normalizedValue.take(16),
                            "updatedByUid" to uid,
                            "updatedByName" to editorName,
                            "clientEditedAtMs" to clientEditedAtMs,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    changed = true
                }

                if (changed && oldValue.trim() != normalizedValue.trim()) {
                    batch.set(
                        logRef,
                        mapOf(
                            "markDocId" to markDocId,
                            "studentId" to studentDocId,
                            "studentName" to studentName.take(120),
                            "schoolId" to schoolDocId,
                            "className" to className.take(40),
                            "subjectName" to subjectName.take(80),
                            "componentKey" to componentKey,
                            "oldValue" to oldValue.trim().take(16),
                            "newValue" to normalizedValue.trim().take(16),
                            "editorUid" to uid,
                            "editorName" to editorName,
                            "clientEditedAtMs" to clientEditedAtMs,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                if (changed) {
                    batch.commit()
                } else null
            }

            runWrite()?.let { task ->
                attachSyncListeners(task, OperationType.WRITE, path) { runWrite() }
            }
            if (oldValue.trim() != normalizedValue.trim()) {
                orgRepo.logAuditNonBlocking(
                    orgId = orgId,
                    action = "MARK_UPDATED",
                    targetType = "mark",
                    targetId = markDocId,
                    summary = "$studentName ($className) $subjectName [$componentKey]: '${oldValue.ifBlank { "blank" }}' -> '${normalizedValue.ifBlank { "cleared" }}'",
                    schoolId = schoolDocId
                )
            }
            Result.success(markDocId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun saveMarksBatch(
        orgId: String,
        schoolDocId: String,
        entries: List<MarkEntity>,
        studentInfoByLongId: Map<Long, Triple<String, String, String>>, // studentLongId -> (docId, className, studentName)
        existingMarksByDocId: Map<String, String>,
        onBatchItemEnqueued: (markDocId: String, studentDocId: String, studentName: String, className: String, subjectName: String, componentKey: String, newValue: String, editedAtMs: Long) -> Unit = { _, _, _, _, _, _, _, _ -> }
    ): Result<Int> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val editorName = orgRepo.currentEditorName().take(120)
        val path = "organisations/$orgId/schools/$schoolDocId/marks"
        val nowMs = System.currentTimeMillis()
        return try {
            val schoolRef = db.collection("organisations").document(orgId)
                .collection("schools").document(schoolDocId)
            val marksCol = schoolRef.collection("marks")
            val logsCol = schoolRef.collection("markEditLogs")
            var written = 0
            // 150 entries max per batch (each writes 1 mark + 1 edit log = 300 ops < 500 Firestore batch limit)
            entries.chunked(150).forEach { chunk ->
                val batch = db.batch()
                var chunkOps = 0
                chunk.forEachIndexed { idx, m ->
                    val (stuDocId, clsName, stuName) = studentInfoByLongId[m.studentId] ?: return@forEachIndexed
                    val markDocId = makeMarkDocId(stuDocId, m.subjectName, m.componentKey)
                    val ref = marksCol.document(markDocId)
                    val exists = markDocId in existingMarksByDocId
                    val oldVal = existingMarksByDocId[markDocId].orEmpty()
                    val itemTs = nowMs + idx
                    var didWrite = false

                    if (m.rawValue.isBlank()) {
                        if (exists) {
                            batch.delete(ref)
                            didWrite = true
                        }
                    } else if (exists) {
                        batch.update(
                            ref,
                            mapOf(
                                "className" to clsName.take(40),
                                "rawValue" to m.rawValue.take(16),
                                "updatedByUid" to uid,
                                "updatedByName" to editorName,
                                "clientEditedAtMs" to itemTs,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        didWrite = true
                        written++
                    } else {
                        batch.set(
                            ref,
                            mapOf(
                                "studentId" to stuDocId,
                                "schoolId" to schoolDocId,
                                "className" to clsName.take(40),
                                "subjectName" to m.subjectName.take(80),
                                "componentKey" to m.componentKey,
                                "rawValue" to m.rawValue.take(16),
                                "updatedByUid" to uid,
                                "updatedByName" to editorName,
                                "clientEditedAtMs" to itemTs,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        didWrite = true
                        written++
                    }

                    if (didWrite) {
                        chunkOps++
                        onBatchItemEnqueued(markDocId, stuDocId, stuName, clsName, m.subjectName, m.componentKey, m.rawValue, itemTs)
                        if (oldVal.trim() != m.rawValue.trim()) {
                            val logId = "mlog_${itemTs}_${UUID.randomUUID().toString().take(6)}"
                            batch.set(
                                logsCol.document(logId),
                                mapOf(
                                    "markDocId" to markDocId,
                                    "studentId" to stuDocId,
                                    "studentName" to stuName.take(120),
                                    "schoolId" to schoolDocId,
                                    "className" to clsName.take(40),
                                    "subjectName" to m.subjectName.take(80),
                                    "componentKey" to m.componentKey,
                                    "oldValue" to oldVal.trim().take(16),
                                    "newValue" to m.rawValue.trim().take(16),
                                    "editorUid" to uid,
                                    "editorName" to editorName,
                                    "clientEditedAtMs" to itemTs,
                                    "createdAt" to FieldValue.serverTimestamp()
                                )
                            )
                            chunkOps++
                        }
                    }
                }
                if (chunkOps > 0) {
                    val task = batch.commit()
                    attachSyncListeners(task, OperationType.WRITE, path)
                }
            }
            orgRepo.logAuditNonBlocking(
                orgId = orgId,
                action = "MARKS_BATCH_IMPORTED",
                targetType = "mark",
                targetId = schoolDocId,
                summary = "Saved $written mark(s) in batch CSV import",
                schoolId = schoolDocId
            )
            Result.success(written)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun saveCoScholastic(
        orgId: String,
        schoolDocId: String,
        studentDocId: String,
        termNo: Int,
        areaCode: String,
        grade: String,
        exists: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val coDocId = makeCoDocId(studentDocId, termNo, areaCode)
        val path = "organisations/$orgId/schools/$schoolDocId/coScholastic/$coDocId"
        return try {
            val ref = db.collection("organisations").document(orgId)
                .collection("schools").document(schoolDocId)
                .collection("coScholastic").document(coDocId)
            if (exists) {
                val payload = mapOf(
                    "grade" to grade.take(10),
                    "updatedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val task = ref.update(payload)
                attachSyncListeners(task, OperationType.UPDATE, path) { ref.update(payload) }
            } else {
                val payload = mapOf(
                    "studentId" to studentDocId,
                    "schoolId" to schoolDocId,
                    "termNo" to termNo.coerceIn(1, 2).toLong(),
                    "areaCode" to areaCode.take(40),
                    "grade" to grade.take(10),
                    "updatedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val task = ref.set(payload)
                attachSyncListeners(task, OperationType.CREATE, path) { ref.set(payload) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun saveTermInfo(
        orgId: String,
        schoolDocId: String,
        studentDocId: String,
        info: TermInfoEntity,
        exists: Boolean,
        attendanceManualOverride: Boolean? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val tiDocId = makeTermInfoDocId(studentDocId, info.termNo)
        val path = "organisations/$orgId/schools/$schoolDocId/termInfo/$tiDocId"
        return try {
            val ref = db.collection("organisations").document(orgId)
                .collection("schools").document(schoolDocId)
                .collection("termInfo").document(tiDocId)
            if (exists) {
                val payload = buildMap<String, Any> {
                    put("daysPresent", info.daysPresent.coerceIn(0, 366).toLong())
                    put("workingDays", info.workingDays.coerceIn(0, 366).toLong())
                    put("remarks", info.remarks.take(400))
                    put("promotedTo", info.promotedTo.take(60))
                    put("reportDate", info.reportDate.take(40))
                    if (attendanceManualOverride != null) {
                        put("attendanceManualOverride", attendanceManualOverride)
                    }
                    put("updatedByUid", uid)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                val task = ref.update(payload)
                attachSyncListeners(task, OperationType.UPDATE, path) { ref.update(payload) }
            } else {
                val payload = buildMap<String, Any> {
                    put("studentId", studentDocId)
                    put("schoolId", schoolDocId)
                    put("termNo", info.termNo.coerceIn(1, 2).toLong())
                    put("daysPresent", info.daysPresent.coerceIn(0, 366).toLong())
                    put("workingDays", info.workingDays.coerceIn(0, 366).toLong())
                    put("remarks", info.remarks.take(400))
                    put("promotedTo", info.promotedTo.take(60))
                    put("reportDate", info.reportDate.take(40))
                    if (attendanceManualOverride != null) {
                        put("attendanceManualOverride", attendanceManualOverride)
                    }
                    put("updatedByUid", uid)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                val task = ref.set(payload)
                attachSyncListeners(task, OperationType.CREATE, path) { ref.set(payload) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Phase 8: Batch-recalculates Term-I/Term-II attendance (`daysPresent`, `workingDays`) from
     * daily student attendance sheets and sets `attendanceManualOverride = false`, preserving
     * existing remarks, promotedTo, and reportDate without touching them.
     */
    fun recalculateTermAttendanceBatch(
        orgId: String,
        schoolDocId: String,
        updates: List<TermAttendanceRecalcItem>
    ): Result<Int> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (updates.isEmpty()) return Result.success(0)
        val path = "organisations/$orgId/schools/$schoolDocId/termInfo"
        return try {
            val col = db.collection("organisations").document(orgId)
                .collection("schools").document(schoolDocId)
                .collection("termInfo")
            var written = 0
            updates.chunked(200).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { item ->
                    val tiDocId = makeTermInfoDocId(item.studentDocId, item.termNo)
                    val ref = col.document(tiDocId)
                    if (item.existsInCloud) {
                        batch.update(
                            ref,
                            mapOf(
                                "daysPresent" to item.daysPresent.coerceIn(0, 366).toLong(),
                                "workingDays" to item.workingDays.coerceIn(0, 366).toLong(),
                                "attendanceManualOverride" to false,
                                "updatedByUid" to uid,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        batch.set(
                            ref,
                            mapOf(
                                "studentId" to item.studentDocId,
                                "schoolId" to schoolDocId,
                                "termNo" to item.termNo.coerceIn(1, 2).toLong(),
                                "daysPresent" to item.daysPresent.coerceIn(0, 366).toLong(),
                                "workingDays" to item.workingDays.coerceIn(0, 366).toLong(),
                                "remarks" to item.existingRemarks.take(400),
                                "promotedTo" to item.existingPromotedTo.take(60),
                                "reportDate" to item.existingReportDate.take(40),
                                "attendanceManualOverride" to false,
                                "updatedByUid" to uid,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    written++
                }
                val task = batch.commit()
                attachSyncListeners(task, OperationType.WRITE, path)
            }
            Result.success(written)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // =========================================================================
    // 4. OFFLINE-SAFE, IDEMPOTENT BACKUP RESTORE & LOCAL MIGRATION
    // =========================================================================
    /**
     * Enqueues all backup records directly against Firestore's local cache with
     * deterministic document IDs so:
     * - Restoring a JSON backup works 100% offline AND online without hanging.
     * - Re-running or syncing after an offline restore produces ZERO duplicate schools,
     *   students, marks, co-scholastic, or term info records.
     */
    fun uploadLocalBackupToOrganisation(
        orgId: String,
        snapshot: FullBackupData,
        existingSchoolDocIds: Set<String> = emptySet(),
        existingStudentDocIds: Set<String> = emptySet(),
        existingMarkDocIds: Set<String> = emptySet(),
        existingCoDocIds: Set<String> = emptySet(),
        existingTermInfoDocIds: Set<String> = emptySet(),
        onProgress: (completed: Int, total: Int, statusText: String) -> Unit
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val editorName = orgRepo.currentEditorName().take(120)
        val orgRef = db.collection("organisations").document(orgId)
        val validMarks = snapshot.marks.filter { it.componentKey in MarkComponent.validKeys && it.rawValue.isNotBlank() }
        val totalOps = (1 + snapshot.schools.size + snapshot.students.size +
            validMarks.size + snapshot.coScholastic.size + snapshot.termInfos.size).coerceAtLeast(1)
        var done = 0
        val nowMs = System.currentTimeMillis()

        return try {
            onProgress(0, totalOps, "Queuing global settings…")
            attachSyncListeners(
                orgRef.update(
                    mapOf(
                        "settings" to CloudOrgSettings.fromEntity(snapshot.settings).toMap(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ),
                OperationType.UPDATE,
                "organisations/$orgId"
            )
            done++
            onProgress(done, totalOps, "Restoring ${snapshot.schools.size} school(s)…")

            // Deterministic doc IDs guarantee zero duplicates both offline and upon cloud sync
            val schoolDocIdByLocalId = mutableMapOf<Long, String>()
            val studentDocIdByLocalId = mutableMapOf<Long, Triple<String, String, StudentEntity>>()

            for (school in snapshot.schools) {
                val schDocId = OfflineSyncEngine.deterministicBackupSchoolDocId(school.name, school.id)
                schoolDocIdByLocalId[school.id] = schDocId
                val groups = snapshot.classGroups
                    .filter { it.schoolId == school.id }
                    .sortedBy { it.sortOrder }
                    .map { grp ->
                        val subs = snapshot.subjects
                            .filter { it.classGroupId == grp.id }
                            .sortedBy { it.sortOrder }
                            .map { it.name }
                            .ifEmpty { DefaultSubjects.forTemplateKey(grp.templateKey) }
                        CloudClassGroupItem(
                            id = "grp_${grp.id}",
                            name = grp.name,
                            shortLabel = grp.shortLabel,
                            sortOrder = grp.sortOrder,
                            templateKey = grp.templateKey,
                            subjects = subs
                        )
                    }
                val classes = snapshot.schoolClasses
                    .filter { it.schoolId == school.id }
                    .sortedBy { it.sortOrder }
                    .map { cls ->
                        CloudSchoolClassItem(
                            id = "cls_${cls.id}",
                            classGroupId = "grp_${cls.classGroupId}",
                            name = cls.name,
                            sortOrder = cls.sortOrder
                        )
                    }
                val schoolRef = orgRef.collection("schools").document(schDocId)
                val schTask = if (schDocId in existingSchoolDocIds) {
                    schoolRef.update(
                        mapOf(
                            "name" to school.name.take(120),
                            "address" to school.address.take(300),
                            "mobile" to school.mobile.take(40),
                            "email" to school.email.take(160),
                            "logoBase64" to school.logoBase64.take(215_000),
                            "active" to school.active,
                            "classGroups" to groups.map { it.toMap() },
                            "classes" to classes.map { it.toMap() },
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    schoolRef.set(
                        mapOf(
                            "schoolKey" to schDocId,
                            "name" to school.name.take(120),
                            "address" to school.address.take(300),
                            "mobile" to school.mobile.take(40),
                            "email" to school.email.take(160),
                            "logoBase64" to school.logoBase64.take(215_000),
                            "active" to school.active,
                            "classGroups" to groups.map { it.toMap() },
                            "classes" to classes.map { it.toMap() },
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                attachSyncListeners(schTask, OperationType.WRITE, "organisations/$orgId/schools/$schDocId")
                done++
                onProgress(done, totalOps, "Restored school '${school.name}'")
            }

            // Students in batches of 200
            val studentsBySchool = snapshot.students.groupBy { it.schoolId }
            for ((localSchId, schStudents) in studentsBySchool) {
                val schDocId = schoolDocIdByLocalId[localSchId] ?: continue
                val col = orgRef.collection("schools").document(schDocId).collection("students")

                schStudents.chunked(200).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { st ->
                        val stuDocId = OfflineSyncEngine.deterministicBackupStudentDocId(
                            session = st.session,
                            admNo = st.admNo,
                            fallbackLocalId = st.id
                        )
                        studentDocIdByLocalId[st.id] = Triple(schDocId, stuDocId, st)
                        val ref = col.document(stuDocId)
                        if (stuDocId in existingStudentDocIds) {
                            batch.update(
                                ref,
                                mapOf(
                                    "classId" to "cls_${st.classId}",
                                    "session" to st.session.take(30),
                                    "admNo" to st.admNo.take(60),
                                    "name" to st.name.take(120),
                                    "fatherName" to st.fatherName.take(120),
                                    "motherName" to st.motherName.take(120),
                                    "dob" to st.dob.take(40),
                                    "mobile" to st.mobile.take(40),
                                    "address" to st.address.take(300),
                                    "photoBase64" to st.photoBase64.take(215_000),
                                    "className" to st.className.take(40),
                                    "section" to st.section.uppercase().ifBlank { "A" }.take(10),
                                    "rollNo" to st.rollNo.coerceIn(1, 9999).toLong(),
                                    "sample" to st.isSample,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        } else {
                            batch.set(
                                ref,
                                mapOf(
                                    "schoolId" to schDocId,
                                    "classId" to "cls_${st.classId}",
                                    "session" to st.session.take(30),
                                    "admNo" to st.admNo.take(60),
                                    "name" to st.name.take(120),
                                    "fatherName" to st.fatherName.take(120),
                                    "motherName" to st.motherName.take(120),
                                    "dob" to st.dob.take(40),
                                    "mobile" to st.mobile.take(40),
                                    "address" to st.address.take(300),
                                    "photoBase64" to st.photoBase64.take(215_000),
                                    "className" to st.className.take(40),
                                    "section" to st.section.uppercase().ifBlank { "A" }.take(10),
                                    "rollNo" to st.rollNo.coerceIn(1, 9999).toLong(),
                                    "sample" to st.isSample,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                    attachSyncListeners(batch.commit(), OperationType.WRITE, "organisations/$orgId/schools/$schDocId/students")
                    done += chunk.size
                    onProgress(done, totalOps, "Restored $done / $totalOps records…")
                }
            }

            // Marks in batches of 200
            val marksBySchool = validMarks.groupBy { studentDocIdByLocalId[it.studentId]?.first }
            for ((schDocId, schMarks) in marksBySchool) {
                if (schDocId == null) continue
                val col = orgRef.collection("schools").document(schDocId).collection("marks")
                schMarks.chunked(200).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { m ->
                        val (_, stuDocId, st) = studentDocIdByLocalId[m.studentId] ?: return@forEach
                        val markDocId = makeMarkDocId(stuDocId, m.subjectName, m.componentKey)
                        val ref = col.document(markDocId)
                        if (markDocId in existingMarkDocIds) {
                            batch.update(
                                ref,
                                mapOf(
                                    "className" to st.className.take(40),
                                    "rawValue" to m.rawValue.take(16),
                                    "updatedByUid" to uid,
                                    "updatedByName" to editorName,
                                    "clientEditedAtMs" to nowMs,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        } else {
                            batch.set(
                                ref,
                                mapOf(
                                    "studentId" to stuDocId,
                                    "schoolId" to schDocId,
                                    "className" to st.className.take(40),
                                    "subjectName" to m.subjectName.take(80),
                                    "componentKey" to m.componentKey,
                                    "rawValue" to m.rawValue.take(16),
                                    "updatedByUid" to uid,
                                    "updatedByName" to editorName,
                                    "clientEditedAtMs" to nowMs,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                    attachSyncListeners(batch.commit(), OperationType.WRITE, "organisations/$orgId/schools/$schDocId/marks")
                    done += chunk.size
                    onProgress(done, totalOps, "Restored $done / $totalOps records…")
                }
            }

            // Co-Scholastic in batches of 200
            val coBySchool = snapshot.coScholastic.groupBy { studentDocIdByLocalId[it.studentId]?.first }
            for ((schDocId, schCo) in coBySchool) {
                if (schDocId == null) continue
                val col = orgRef.collection("schools").document(schDocId).collection("coScholastic")
                schCo.chunked(200).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { c ->
                        val (_, stuDocId, _) = studentDocIdByLocalId[c.studentId] ?: return@forEach
                        val docId = makeCoDocId(stuDocId, c.termNo, c.areaCode)
                        val ref = col.document(docId)
                        if (docId in existingCoDocIds) {
                            batch.update(
                                ref,
                                mapOf(
                                    "grade" to c.grade.take(10),
                                    "updatedByUid" to uid,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        } else {
                            batch.set(
                                ref,
                                mapOf(
                                    "studentId" to stuDocId,
                                    "schoolId" to schDocId,
                                    "termNo" to c.termNo.coerceIn(1, 2).toLong(),
                                    "areaCode" to c.areaCode.take(40),
                                    "grade" to c.grade.take(10),
                                    "updatedByUid" to uid,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                    attachSyncListeners(batch.commit(), OperationType.WRITE, "organisations/$orgId/schools/$schDocId/coScholastic")
                    done += chunk.size
                    onProgress(done, totalOps, "Restored $done / $totalOps records…")
                }
            }

            // Term Info in batches of 200
            val tiBySchool = snapshot.termInfos.groupBy { studentDocIdByLocalId[it.studentId]?.first }
            for ((schDocId, schTi) in tiBySchool) {
                if (schDocId == null) continue
                val col = orgRef.collection("schools").document(schDocId).collection("termInfo")
                schTi.chunked(200).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { t ->
                        val (_, stuDocId, _) = studentDocIdByLocalId[t.studentId] ?: return@forEach
                        val docId = makeTermInfoDocId(stuDocId, t.termNo)
                        val ref = col.document(docId)
                        if (docId in existingTermInfoDocIds) {
                            batch.update(
                                ref,
                                mapOf(
                                    "daysPresent" to t.daysPresent.coerceIn(0, 366).toLong(),
                                    "workingDays" to t.workingDays.coerceIn(0, 366).toLong(),
                                    "remarks" to t.remarks.take(400),
                                    "promotedTo" to t.promotedTo.take(60),
                                    "reportDate" to t.reportDate.take(40),
                                    "updatedByUid" to uid,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        } else {
                            batch.set(
                                ref,
                                mapOf(
                                    "studentId" to stuDocId,
                                    "schoolId" to schDocId,
                                    "termNo" to t.termNo.coerceIn(1, 2).toLong(),
                                    "daysPresent" to t.daysPresent.coerceIn(0, 366).toLong(),
                                    "workingDays" to t.workingDays.coerceIn(0, 366).toLong(),
                                    "remarks" to t.remarks.take(400),
                                    "promotedTo" to t.promotedTo.take(60),
                                    "reportDate" to t.reportDate.take(40),
                                    "updatedByUid" to uid,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                    attachSyncListeners(batch.commit(), OperationType.WRITE, "organisations/$orgId/schools/$schDocId/termInfo")
                    done += chunk.size
                    onProgress(done, totalOps, "Restored $done / $totalOps records…")
                }
            }

            val suffix = if (orgRepo.isCurrentlyOnline()) "synced cleanly." else "saved offline — will sync automatically when online."
            val summary = "Restored ${snapshot.schools.size} school(s), ${snapshot.students.size} student(s), and ${validMarks.size} mark(s) ($suffix)"
            orgRepo.logAuditNonBlocking(
                orgId = orgId,
                action = "LOCAL_DATA_MIGRATED",
                targetType = "migration",
                targetId = orgId,
                summary = summary.take(300)
            )
            onProgress(totalOps, totalOps, summary)
            Result.success(summary)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "organisations/$orgId/schools")
            Result.failure(e)
        }
    }

    // =========================================================================
    // SNAPSHOT PARSERS (Safe numeric coercion & ESTIMATE timestamps)
    // =========================================================================
    private fun parseSchool(doc: DocumentSnapshot): CloudSchoolRecord? {
        val name = doc.getString("name").orEmpty()
        if (name.isBlank()) return null
        val groups = (doc.get("classGroups") as? List<*>)
            ?.mapNotNull { CloudClassGroupItem.fromMap(it as? Map<*, *>) }
            ?.sortedBy { it.sortOrder }
            ?: emptyList()
        val classes = (doc.get("classes") as? List<*>)
            ?.mapNotNull { CloudSchoolClassItem.fromMap(it as? Map<*, *>) }
            ?.sortedBy { it.sortOrder }
            ?: emptyList()
        val rawOpenExams = doc.get("openExamsForTeachers") as? List<*>
        val parsedOpenExams = if (rawOpenExams == null) {
            Phase7AccessEvaluator.ALL_EXAM_KEYS
        } else {
            rawOpenExams.mapNotNull { (it as? String)?.trim()?.uppercase() }
                .filter { it in Phase7AccessEvaluator.ALL_EXAM_KEYS }
                .distinct()
        }
        val rawCtMap = doc.get("classTeacherNamesBySection") as? Map<*, *>
        val parsedCtMap = rawCtMap?.entries
            ?.mapNotNull { (k, v) ->
                val ks = (k as? String)?.trim().orEmpty()
                val vs = (v as? String)?.trim().orEmpty()
                if (ks.isNotEmpty() && vs.isNotEmpty()) ks to vs else null
            }
            ?.toMap()
            .orEmpty()
        val parsedAliases = (doc.get("renameAliases") as? List<*>)
            ?.mapNotNull { RenameAliasRecord.fromMap(it) }
            ?: emptyList()
        return CloudSchoolRecord(
            docId = doc.id,
            stableId = StableDocId.toLong(doc.id),
            name = name,
            address = doc.getString("address").orEmpty(),
            mobile = doc.getString("mobile").orEmpty(),
            email = doc.getString("email").orEmpty(),
            logoBase64 = doc.getString("logoBase64").orEmpty(),
            active = doc.getBoolean("active") ?: true,
            classGroups = groups,
            classes = classes,
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            printClassTeacherNameOnReports = doc.getBoolean("printClassTeacherNameOnReports") ?: false,
            checkReportCardsReadyBeforeBatch = doc.getBoolean("checkReportCardsReadyBeforeBatch") ?: false,
            openExamsForTeachers = parsedOpenExams,
            classTeacherNamesBySection = parsedCtMap,
            autoFillReportAttendance = doc.getBoolean("autoFillReportAttendance") ?: false,
            classTeacherAttendanceEditDaysBack = (doc.getLong("classTeacherAttendanceEditDaysBack") ?: 7L).toInt().coerceIn(0, 365),
            renameAliases = parsedAliases
        )
    }

    private fun parseStudent(doc: DocumentSnapshot, schoolDocId: String, stableSchoolId: Long): CloudStudentRecord {
        val classDocId = doc.getString("classId").orEmpty()
        val stableStudentId = StableDocId.toLong(doc.id)
        val stableClassId = if (classDocId.isNotBlank()) StableDocId.toLong("${schoolDocId}_cls_$classDocId") else 0L
        val rawStatus = doc.getString("status").orEmpty().uppercase()
        val parsedStatus = when (rawStatus) {
            "LEFT" -> "LEFT"
            "ARCHIVED" -> "ARCHIVED"
            else -> "ACTIVE"
        }
        return CloudStudentRecord(
            docId = doc.id,
            schoolDocId = schoolDocId,
            entity = StudentEntity(
                id = stableStudentId,
                schoolId = stableSchoolId,
                classId = stableClassId,
                session = doc.getString("session").orEmpty().ifBlank { "2026-2027" },
                admNo = doc.getString("admNo").orEmpty(),
                name = doc.getString("name").orEmpty(),
                fatherName = doc.getString("fatherName").orEmpty(),
                motherName = doc.getString("motherName").orEmpty(),
                dob = doc.getString("dob").orEmpty(),
                mobile = doc.getString("mobile").orEmpty(),
                address = doc.getString("address").orEmpty(),
                photoBase64 = doc.getString("photoBase64").orEmpty(),
                className = doc.getString("className").orEmpty(),
                section = doc.getString("section").orEmpty().ifBlank { "A" },
                rollNo = (doc.getLong("rollNo") ?: 1L).toInt(),
                isSample = doc.getBoolean("sample") ?: false,
                secondMobile = doc.getString("secondMobile").orEmpty(),
                admissionDate = doc.getString("admissionDate").orEmpty(),
                previousSchool = doc.getString("previousSchool").orEmpty(),
                siblingGroupId = doc.getString("siblingGroupId").orEmpty(),
                usesTransport = doc.getBoolean("usesTransport") ?: false,
                transportRouteId = doc.getString("transportRouteId").orEmpty(),
                transportRouteName = doc.getString("transportRouteName").orEmpty(),
                transportStopId = doc.getString("transportStopId").orEmpty(),
                transportStopName = doc.getString("transportStopName").orEmpty(),
                transportTripType = doc.getString("transportTripType").orEmpty().ifBlank { "BOTH_WAYS" },
                transportMonthlyAmount = (doc.getLong("transportMonthlyAmount") ?: 0L).toInt().coerceAtLeast(0),
                transportStartMonth = doc.getString("transportStartMonth").orEmpty(),
                transportEndMonth = doc.getString("transportEndMonth").orEmpty(),
                transportFeeOverridden = doc.getBoolean("transportFeeOverridden") ?: false,
                transportOverrideRemark = doc.getString("transportOverrideRemark").orEmpty(),
                transportPriorMonthlyAmount = (doc.getLong("transportPriorMonthlyAmount") ?: 0L).toInt().coerceAtLeast(0),
                transportFeeEffectiveFromMonth = doc.getString("transportFeeEffectiveFromMonth").orEmpty(),
                status = parsedStatus,
                leftDate = doc.getString("leftDate").orEmpty(),
                leftReason = doc.getString("leftReason").orEmpty()
            ),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun parseMark(doc: DocumentSnapshot, schoolDocId: String): CloudMarkRecord {
        val studentDocId = doc.getString("studentId").orEmpty()
        return CloudMarkRecord(
            docId = doc.id,
            schoolDocId = schoolDocId,
            studentDocId = studentDocId,
            className = doc.getString("className").orEmpty(),
            entity = MarkEntity(
                studentId = StableDocId.toLong(studentDocId),
                subjectName = doc.getString("subjectName").orEmpty(),
                componentKey = doc.getString("componentKey").orEmpty(),
                rawValue = doc.getString("rawValue").orEmpty()
            ),
            updatedByUid = doc.getString("updatedByUid").orEmpty(),
            updatedByName = doc.getString("updatedByName").orEmpty(),
            clientEditedAtMs = doc.getLong("clientEditedAtMs") ?: 0L,
            hasPendingWrites = doc.metadata.hasPendingWrites(),
            isFromCache = doc.metadata.isFromCache(),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun parseMarkEditLog(doc: DocumentSnapshot, schoolDocId: String): CloudMarkEditLog =
        CloudMarkEditLog(
            id = doc.id,
            markDocId = doc.getString("markDocId").orEmpty(),
            studentId = doc.getString("studentId").orEmpty(),
            studentName = doc.getString("studentName").orEmpty(),
            schoolId = doc.getString("schoolId").orEmpty().ifBlank { schoolDocId },
            className = doc.getString("className").orEmpty(),
            subjectName = doc.getString("subjectName").orEmpty(),
            componentKey = doc.getString("componentKey").orEmpty(),
            oldValue = doc.getString("oldValue").orEmpty(),
            newValue = doc.getString("newValue").orEmpty(),
            editorUid = doc.getString("editorUid").orEmpty(),
            editorName = doc.getString("editorName").orEmpty(),
            clientEditedAtMs = doc.getLong("clientEditedAtMs") ?: 0L,
            hasPendingWrites = doc.metadata.hasPendingWrites(),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )

    private fun parseCoScholastic(doc: DocumentSnapshot, schoolDocId: String): CloudCoScholasticRecord {
        val studentDocId = doc.getString("studentId").orEmpty()
        return CloudCoScholasticRecord(
            docId = doc.id,
            schoolDocId = schoolDocId,
            studentDocId = studentDocId,
            entity = CoScholasticEntity(
                studentId = StableDocId.toLong(studentDocId),
                termNo = (doc.getLong("termNo") ?: 1L).toInt(),
                areaCode = doc.getString("areaCode").orEmpty(),
                grade = doc.getString("grade").orEmpty()
            ),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun parseTermInfo(doc: DocumentSnapshot, schoolDocId: String): CloudTermInfoRecord {
        val studentDocId = doc.getString("studentId").orEmpty()
        return CloudTermInfoRecord(
            docId = doc.id,
            schoolDocId = schoolDocId,
            studentDocId = studentDocId,
            entity = TermInfoEntity(
                studentId = StableDocId.toLong(studentDocId),
                termNo = (doc.getLong("termNo") ?: 1L).toInt(),
                daysPresent = (doc.getLong("daysPresent") ?: 0L).toInt(),
                workingDays = (doc.getLong("workingDays") ?: 0L).toInt(),
                remarks = doc.getString("remarks").orEmpty(),
                promotedTo = doc.getString("promotedTo").orEmpty(),
                reportDate = doc.getString("reportDate").orEmpty()
            ),
            attendanceManualOverride = doc.getBoolean("attendanceManualOverride"),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    companion object {
        fun makeMarkDocId(studentDocId: String, subjectName: String, componentKey: String): String =
            "${StableDocId.sanitizeSegment(studentDocId)}_${StableDocId.sanitizeSegment(subjectName)}_${StableDocId.sanitizeSegment(componentKey)}"

        fun makeCoDocId(studentDocId: String, termNo: Int, areaCode: String): String =
            "${StableDocId.sanitizeSegment(studentDocId)}_T${termNo}_${StableDocId.sanitizeSegment(areaCode)}"

        fun makeTermInfoDocId(studentDocId: String, termNo: Int): String =
            "${StableDocId.sanitizeSegment(studentDocId)}_T$termNo"
    }
}

data class TermAttendanceRecalcItem(
    val studentDocId: String,
    val termNo: Int,
    val daysPresent: Int,
    val workingDays: Int,
    val existsInCloud: Boolean,
    val existingRemarks: String = "",
    val existingPromotedTo: String = "",
    val existingReportDate: String = ""
)

private data class CollectionSlice<T>(
    val items: List<T>,
    val pendingCount: Int,
    val isFromCache: Boolean
)
