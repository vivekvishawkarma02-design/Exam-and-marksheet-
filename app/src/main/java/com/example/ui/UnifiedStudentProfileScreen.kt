package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContactPhone
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.StudentEntity
import com.example.domain.AppModule
import com.example.domain.BirthdayPersonType
import com.example.domain.CoScholasticArea
import com.example.domain.ExamType
import com.example.domain.FeeHeadType
import com.example.domain.Phase19AccessEvaluator
import com.example.domain.Phase19RemarksPtmAndGateEngine
import com.example.domain.Phase6DateUtils
import com.example.domain.PhoneNormalizer
import com.example.domain.PhoneValidationResult
import com.example.domain.PromotionEngine
import com.example.domain.ReportCalculations
import com.example.domain.ResultStatus
import com.example.domain.SchoolBirthdayConfig
import com.example.domain.SchoolCalendarConfig
import com.example.domain.StudentAttendanceEngine
import com.example.domain.StudentAttendanceStatus
import com.example.domain.StudentFeeAccountSummary
import com.example.domain.StudentRangeAttendanceSummaryRow
import com.example.domain.StudentRegisterEngine
import com.example.domain.TransportEngine
import com.example.domain.TransportResolvedDisplay
import com.example.ui.designsystem.AdaptiveTitleText
import com.example.ui.designsystem.EmptyState
import com.example.ui.designsystem.GlassBackdropCanvas
import com.example.ui.designsystem.GlassButton
import com.example.ui.designsystem.GlassButtonVariant
import com.example.ui.designsystem.GlassCard
import com.example.ui.designsystem.GlassChip
import com.example.ui.designsystem.GlassScrollableTabStrip
import com.example.ui.designsystem.GlassTopBar
import com.example.ui.designsystem.LoadingState
import com.example.ui.designsystem.SectionHeader
import com.example.ui.theme.AppTheme
import com.example.ui.theme.calmEnterOnce
import kotlinx.coroutines.launch
import java.util.Locale

enum class StudentProfileTab(
    val id: String,
    val titleEn: String,
    val titleHi: String
) {
    OVERVIEW("OVERVIEW", "Overview", "विवरण"),
    FEES("FEES", "Fees", "शुल्क"),
    ATTENDANCE("ATTENDANCE", "Attendance", "उपस्थिति"),
    MARKS("MARKS", "Marks", "अंक"),
    TRANSPORT("TRANSPORT", "Transport", "परिवहन"),
    RECORDS("RECORDS", "Records", "रिकॉर्ड")
}

fun SchoolUiState.canViewStudentProfile(student: StudentEntity? = null): Boolean {
    if (canViewStudentRegister || canView(AppModule.STUDENTS)) return true
    if (canViewFees || canViewTransport || canViewCertificates || canViewBirthdays || canViewEnquiry || canViewSessionPromotion) return true
    if (canOpenStudentRemarksModule || canViewGateModule || canViewExams) return true
    if (student != null) {
        if (canViewSectionAttendance(activeSchoolDocId, student.className, student.section)) return true
        if (canViewMarksForStudent(student)) return true
    } else {
        if (canAccessStudentAttendance || canView(AppModule.MARKS) || canView(AppModule.REPORTS)) return true
    }
    return false
}

private fun SchoolUiState.teacherScopeMatchesStudent(student: StudentEntity): Boolean {
    val scope = effectiveOwnTeacherScope ?: return true
    val schDocId = schoolDocIdByLongId[student.schoolId].orEmpty().ifBlank { activeSchoolDocId }
    val normSec = student.section.trim().uppercase().ifBlank { "A" }
    if (scope.isClassTeacherOf(schDocId, student.className, normSec)) return true
    val prefix = "${schDocId.trim()}|${student.className.trim()}|$normSec|"
    return scope.assignedClassSectionSubjects.any { it.startsWith(prefix, ignoreCase = true) }
}

fun SchoolUiState.canViewMarksForStudent(student: StudentEntity): Boolean {
    if (!canView(AppModule.MARKS) && !canView(AppModule.REPORTS) && !canView(AppModule.CO_SCHOLASTIC)) return false
    return teacherScopeMatchesStudent(student)
}

fun SchoolUiState.canEditMarksForStudent(student: StudentEntity): Boolean {
    if (!canEdit(AppModule.MARKS)) return false
    return teacherScopeMatchesStudent(student)
}

fun SchoolUiState.canViewAttendanceForStudent(student: StudentEntity): Boolean {
    return canViewSectionAttendance(activeSchoolDocId, student.className, student.section)
}

fun SchoolUiState.canViewRemarksForStudent(student: StudentEntity): Boolean {
    if (activeOrg == null) return true
    return Phase19AccessEvaluator.canViewStudentRemarksForClass(
        member = accessProfile,
        teacherScope = effectiveOwnTeacherScope,
        schoolId = activeSchoolDocId,
        className = student.className,
        section = student.section
    )
}

fun SchoolUiState.visibleStudentProfileTabs(student: StudentEntity): List<StudentProfileTab> {
    val tabs = mutableListOf<StudentProfileTab>()
    if (canViewStudentProfile(student)) {
        tabs += StudentProfileTab.OVERVIEW
    }
    if (canViewFees) {
        tabs += StudentProfileTab.FEES
    }
    if (canViewAttendanceForStudent(student)) {
        tabs += StudentProfileTab.ATTENDANCE
    }
    if (canViewMarksForStudent(student)) {
        tabs += StudentProfileTab.MARKS
    }
    if (canViewTransport) {
        tabs += StudentProfileTab.TRANSPORT
    }
    val canViewAnyRecords = canViewCertificates ||
        canViewRemarksForStudent(student) ||
        canViewGateModule ||
        canViewExams ||
        canViewBirthdays ||
        canViewEnquiry ||
        canViewSessionPromotion ||
        canViewStudentRegister
    if (canViewAnyRecords) {
        tabs += StudentProfileTab.RECORDS
    }
    return tabs
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UnifiedStudentProfileScreen(
    studentId: Long?,
    uiState: SchoolUiState,
    viewModel: SchoolViewModel? = null,
    onBack: () -> Unit,
    onOpenFeeManagementForStudent: (StudentEntity) -> Unit = {},
    onOpenAttendanceForStudent: (StudentEntity) -> Unit = {},
    onOpenMarksForStudent: (StudentEntity) -> Unit = {},
    onOpenReportCardForStudent: (StudentEntity) -> Unit = {},
    onOpenCertificatesForStudent: (StudentEntity) -> Unit = {},
    onOpenRemarksForStudent: (StudentEntity) -> Unit = {},
    onOpenGatePassForStudent: (StudentEntity) -> Unit = {},
    onOpenExamsForStudent: (StudentEntity) -> Unit = {},
    onOpenBirthdaysForStudent: (StudentEntity) -> Unit = {},
    onOpenEnquiryForStudent: (StudentEntity) -> Unit = {},
    onOpenSessionPromotionForStudent: (StudentEntity) -> Unit = {},
    onOpenFeeRegisterForStudent: (StudentEntity) -> Unit = {},
    onOpenReceiptPdf: ((com.example.domain.FeeReceiptRecord) -> Unit)? = null,
    onOpenCertificatePdf: ((com.example.domain.SchoolCertificateRecord) -> Unit)? = null,
    onEditStudentClick: ((StudentEntity, Boolean) -> Unit)? = null,
    initialTab: StudentProfileTab? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isHindi = uiState.phase10HindiLabels

    if (viewModel != null) {
        val pdfState by viewModel.timetablePdfState.collectAsStateWithLifecycle()
        if (pdfState.isGenerating || pdfState.generatedFile != null || pdfState.error != null) {
            TimetablePdfPreviewDialog(
                pdfState = pdfState,
                onSavePdfToUri = viewModel::saveTimetablePdfToUri,
                onSaveZipToUri = viewModel::saveTimetableZipToUri,
                onDismiss = viewModel::clearTimetablePdfPreview
            )
        }
    }

    // Live single-source-of-truth lookup by studentId
    val student = remember(studentId, uiState.allStudents, uiState.selectedStudent) {
        if (studentId != null && studentId != 0L) {
            uiState.allStudents.firstOrNull { it.id == studentId }
                ?: uiState.selectedStudent?.takeIf { it.id == studentId }
        } else {
            uiState.selectedStudent ?: uiState.allStudents.firstOrNull()
        }
    }

    var showEditStudentDialog by rememberSaveable { mutableStateOf(false) }
    var focusTransportInEditDialog by rememberSaveable { mutableStateOf(false) }

    fun triggerEditStudent(target: StudentEntity, focusTransport: Boolean) {
        if (onEditStudentClick != null) {
            onEditStudentClick(target, focusTransport)
        } else {
            focusTransportInEditDialog = focusTransport
            showEditStudentDialog = true
        }
    }

    val schoolStudents = remember(uiState.allStudents, student?.schoolId, student?.session, uiState.activeSchool.id, uiState.filter.session) {
        val targetSchoolId = student?.schoolId ?: uiState.activeSchool.id
        val targetSession = student?.session ?: uiState.filter.session
        uiState.allStudents.filter {
            it.schoolId == targetSchoolId && it.session.equals(targetSession, ignoreCase = true)
        }
    }

    Scaffold(
        topBar = {
            GlassTopBar(
                title = student?.name?.ifBlank {
                    if (isHindi) "छात्र प्रोफाइल" else "Student Profile"
                } ?: if (isHindi) "छात्र प्रोफाइल" else "Student Profile",
                subtitle = student?.let {
                    "Class ${it.className}-${it.section.ifBlank { "A" }} • Roll ${it.rollNo} • Adm ${it.admNo.ifBlank { "—" }}"
                },
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                navigationContentDescription = if (isHindi) "वापस जाएँ" else "Back",
                onNavigationClick = onBack,
                actions = {
                    if (student != null && uiState.canEditStudentRegister) {
                        IconButton(
                            onClick = { triggerEditStudent(student, false) },
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("profile_topbar_edit_student_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = if (isHindi) "छात्र संपादित करें" else "Edit Student"
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        GlassBackdropCanvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("unified_student_profile_root")
        ) {
            if (student == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        title = if (isHindi) "छात्र नहीं मिला" else "Student not found",
                        message = if (isHindi) {
                            "यह छात्र रिकॉर्ड उपलब्ध नहीं है या हटाया जा चुका है।"
                        } else {
                            "This student record could not be found in the current school/session."
                        },
                        icon = Icons.Default.Person,
                        actionLabel = if (isHindi) "वापस जाएँ" else "Go Back",
                        onAction = onBack,
                        modifier = Modifier.testTag("student_profile_not_found_empty")
                    )
                }
                return@GlassBackdropCanvas
            }

            if (!uiState.canViewStudentProfile(student)) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        title = if (isHindi) "अनुमति नहीं है" else "No access to this student profile",
                        message = if (isHindi) {
                            "आपके पास इस छात्र की कक्षा या मॉड्यूल देखने की अनुमति नहीं है।"
                        } else {
                            "Your role does not have permission to view this student's profile."
                        },
                        icon = Icons.Default.WarningAmber,
                        actionLabel = if (isHindi) "वापस जाएँ" else "Go Back",
                        onAction = onBack,
                        modifier = Modifier.testTag("student_profile_no_access_empty")
                    )
                }
                return@GlassBackdropCanvas
            }

            val visibleTabs = remember(student, uiState) {
                uiState.visibleStudentProfileTabs(student)
            }
            val initialPageIndex = remember(visibleTabs, initialTab) {
                if (initialTab != null) {
                    visibleTabs.indexOf(initialTab).coerceAtLeast(0)
                } else 0
            }
            val pagerState = rememberPagerState(
                initialPage = initialPageIndex,
                pageCount = { visibleTabs.size.coerceAtLeast(1) }
            )

            val stuDocKey = remember(student.id, uiState.studentDocIdByLongId) {
                uiState.studentDocIdFor(student.id).ifBlank { student.id.toString() }
            }
            val schoolDocId = uiState.activeSchoolDocId
            val entityLookup = rememberEntityLookup(
                uiState = uiState,
                schoolDocId = schoolDocId,
                session = student.session.ifBlank { uiState.filter.session }
            )

            // Header chip computations (reusing existing engines only)
            val feeAccountSummary: StudentFeeAccountSummary? = remember(
                student,
                uiState.canViewFees,
                uiState.feeStructures,
                uiState.studentFeeOverrides,
                uiState.feeReceipts,
                uiState.transportRoutes
            ) {
                if (uiState.canViewFees) {
                    uiState.computeStudentFeeAccount(student)
                } else null
            }

            val todayIso = remember { Phase6DateUtils.todayIso() }
            val monthStartIso = remember(todayIso) { "${todayIso.take(7)}-01" }

            val currentMonthAttendanceSummary = remember(
                student,
                stuDocKey,
                schoolDocId,
                uiState.studentAttendanceSheets,
                uiState.schoolCalendars,
                todayIso
            ) {
                if (uiState.canViewAttendanceForStudent(student)) {
                    val cal = uiState.schoolCalendars.firstOrNull {
                        it.schoolId == schoolDocId && it.session.equals(student.session, ignoreCase = true)
                    } ?: SchoolCalendarConfig(schoolId = schoolDocId, session = student.session)
                    StudentAttendanceEngine.buildSectionRangeSummary(
                        students = listOf(stuDocKey to student),
                        schoolId = schoolDocId,
                        session = student.session,
                        calendar = cal,
                        sheets = uiState.studentAttendanceSheets,
                        startDate = monthStartIso,
                        endDate = todayIso
                    ).firstOrNull()
                } else null
            }

            val currentMonthMarkedDays = currentMonthAttendanceSummary?.let { row ->
                row.presentCount + row.lateCount + row.halfDayCount + row.leaveCount + row.absentCount
            } ?: 0

            val transportDisplay: TransportResolvedDisplay? = remember(
                student,
                uiState.canViewTransport,
                uiState.transportRoutes
            ) {
                if (uiState.canViewTransport) {
                    val schoolRoutes = uiState.transportRoutes.filter { it.schoolId == schoolDocId }
                    TransportEngine.resolveDisplay(student, schoolRoutes)
                } else null
            }

            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                // ==================== 1. HEADER (ALWAYS VISIBLE) ====================
                StudentProfileAlwaysVisibleHeader(
                    student = student,
                    entityLookup = entityLookup,
                    isHindi = isHindi,
                    isInitialized = uiState.isInitialized,
                    isOnline = uiState.isOnline,
                    canViewFees = uiState.canViewFees,
                    canViewAttendance = uiState.canViewAttendanceForStudent(student),
                    canViewTransport = uiState.canViewTransport,
                    feeAccountSummary = feeAccountSummary,
                    monthAttendancePercent = currentMonthAttendanceSummary?.attendancePercent,
                    monthMarkedDays = currentMonthMarkedDays,
                    transportDisplay = transportDisplay,
                    onCallMobile = { phone ->
                        val digits = phone.filter { it.isDigit() }
                        if (digits.isNotEmpty()) {
                            runCatching {
                                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits"))
                                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(intent)
                            }
                        }
                    },
                    onWhatsAppMobile = { phone ->
                        val waDigits = when (val v = PhoneNormalizer.normalizeIndianMobile(phone)) {
                            is PhoneValidationResult.Valid -> v.waMeDigits
                            is PhoneValidationResult.Invalid -> phone.filter { it.isDigit() }
                        }
                        if (waDigits.isNotEmpty()) {
                            val url = PhoneNormalizer.buildWaMeLink(waDigits, "")
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(intent)
                            }
                        }
                    },
                    onSelectTab = { targetTab ->
                        val idx = visibleTabs.indexOf(targetTab)
                        if (idx >= 0) {
                            scope.launch { pagerState.animateScrollToPage(idx) }
                        }
                    }
                )

                // ==================== 2. 6 SWIPEABLE TABS ====================
                if (visibleTabs.isNotEmpty()) {
                    GlassScrollableTabStrip(
                        selectedTabIndex = pagerState.currentPage.coerceIn(0, visibleTabs.lastIndex),
                        tabs = visibleTabs.map { tab ->
                            (if (isHindi) tab.titleHi else tab.titleEn) to "profile_tab_${tab.id}"
                        },
                        onSelectTab = { index ->
                            scope.launch { pagerState.animateScrollToPage(index) }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_profile_tab_row")
                    )

                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("student_profile_pager")
                    ) { pageIndex ->
                        // Compute each tab's data lazily only when that page is active (or adjacent)
                        val activeTab = visibleTabs.getOrNull(pageIndex) ?: StudentProfileTab.OVERVIEW
                        when (activeTab) {
                            StudentProfileTab.OVERVIEW -> StudentProfileOverviewTab(
                                student = student,
                                stuDocKey = stuDocKey,
                                schoolDocId = schoolDocId,
                                schoolStudents = schoolStudents,
                                entityLookup = entityLookup,
                                uiState = uiState,
                                viewModel = viewModel,
                                isHindi = isHindi,
                                onEditStudent = { triggerEditStudent(student, false) }
                            )

                            StudentProfileTab.FEES -> StudentProfileFeesViewOnlyTab(
                                student = student,
                                stuDocKey = stuDocKey,
                                schoolDocId = schoolDocId,
                                feeAccountSummary = feeAccountSummary,
                                uiState = uiState,
                                isHindi = isHindi,
                                onOpenFeeManagement = { onOpenFeeManagementForStudent(student) },
                                onOpenFeeRegister = { onOpenFeeRegisterForStudent(student) },
                                onOpenReceiptPdf = { receipt ->
                                    if (onOpenReceiptPdf != null) {
                                        onOpenReceiptPdf(receipt)
                                    } else {
                                        viewModel?.generateFeeReceiptPdfPreview(receipt)
                                    }
                                }
                            )

                            StudentProfileTab.ATTENDANCE -> StudentProfileAttendanceTab(
                                student = student,
                                stuDocKey = stuDocKey,
                                schoolDocId = schoolDocId,
                                currentMonthSummary = currentMonthAttendanceSummary,
                                currentMonthMarkedDays = currentMonthMarkedDays,
                                uiState = uiState,
                                isHindi = isHindi,
                                onOpenAttendanceSheet = { onOpenAttendanceForStudent(student) }
                            )

                            StudentProfileTab.MARKS -> StudentProfileMarksTab(
                                student = student,
                                uiState = uiState,
                                isHindi = isHindi,
                                onOpenMarksEntry = { onOpenMarksForStudent(student) },
                                onOpenReportCard = { onOpenReportCardForStudent(student) }
                            )

                            StudentProfileTab.TRANSPORT -> StudentProfileTransportTab(
                                student = student,
                                transportDisplay = transportDisplay,
                                feeAccountSummary = feeAccountSummary,
                                entityLookup = entityLookup,
                                uiState = uiState,
                                isHindi = isHindi,
                                onEditTransport = { triggerEditStudent(student, true) }
                            )

                            StudentProfileTab.RECORDS -> StudentProfileRecordsTab(
                                student = student,
                                stuDocKey = stuDocKey,
                                schoolDocId = schoolDocId,
                                todayIso = todayIso,
                                entityLookup = entityLookup,
                                uiState = uiState,
                                isHindi = isHindi,
                                onOpenCertificates = { onOpenCertificatesForStudent(student) },
                                onOpenCertificatePdf = { cert ->
                                    if (onOpenCertificatePdf != null) {
                                        onOpenCertificatePdf(cert)
                                    } else {
                                        viewModel?.generateCertificateA4Pdf(cert)
                                    }
                                },
                                onOpenRemarks = { onOpenRemarksForStudent(student) },
                                onOpenGatePass = { onOpenGatePassForStudent(student) },
                                onOpenExams = { onOpenExamsForStudent(student) },
                                onOpenBirthdays = { onOpenBirthdaysForStudent(student) },
                                onOpenEnquiry = { onOpenEnquiryForStudent(student) },
                                onOpenSessionPromotion = { onOpenSessionPromotionForStudent(student) }
                            )
                        }
                    }
                }
            }
        }
    }

    // ==================== ONE EDIT PATH: StudentRegisterAddEditDialog ====================
    if (showEditStudentDialog && student != null && viewModel != null) {
        StudentRegisterAddEditDialog(
            viewModel = viewModel,
            existingStudent = student,
            allSchoolStudents = schoolStudents,
            focusTransportSection = focusTransportInEditDialog,
            onDismiss = {
                showEditStudentDialog = false
                focusTransportInEditDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentProfileAlwaysVisibleHeader(
    student: StudentEntity,
    entityLookup: com.example.domain.EntityLookup,
    isHindi: Boolean,
    isInitialized: Boolean,
    isOnline: Boolean,
    canViewFees: Boolean,
    canViewAttendance: Boolean,
    canViewTransport: Boolean,
    feeAccountSummary: StudentFeeAccountSummary?,
    monthAttendancePercent: Double?,
    monthMarkedDays: Int,
    transportDisplay: TransportResolvedDisplay?,
    onCallMobile: (String) -> Unit,
    onWhatsAppMobile: (String) -> Unit,
    onSelectTab: (StudentProfileTab) -> Unit
) {
    val avatarBitmap = remember(student.photoBase64) {
        decodeBase64Thumbnail(student.photoBase64)
    }
    val primaryGuardianName = remember(student.fatherName, student.motherName) {
        when {
            student.fatherName.isNotBlank() && student.motherName.isNotBlank() ->
                "${student.fatherName} / ${student.motherName}"
            student.fatherName.isNotBlank() -> student.fatherName
            student.motherName.isNotBlank() -> student.motherName
            else -> ""
        }
    }
    val primaryMobile = student.mobile.ifBlank { student.secondMobile }
    val appColors = AppTheme.colors

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("student_profile_header_card"),
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (avatarBitmap != null) {
                    Image(
                        bitmap = avatarBitmap.asImageBitmap(),
                        contentDescription = student.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Text(
                        text = student.name.trim().take(1).uppercase(Locale.US).ifBlank { "S" },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                FlowRow(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AdaptiveTitleText(
                        text = student.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = appColors.textPrimary,
                        modifier = Modifier.testTag("profile_header_student_name")
                    )
                    val isActive = student.isActiveStatus
                    val isArchived = student.isArchived
                    val badgeBg = when {
                        isActive -> appColors.positiveAmountContainer
                        isArchived -> appColors.warningMoneyDue.copy(alpha = 0.16f)
                        else -> MaterialTheme.colorScheme.errorContainer
                    }
                    val badgeFg = when {
                        isActive -> appColors.positiveAmount
                        isArchived -> appColors.warningMoneyDue
                        else -> MaterialTheme.colorScheme.onErrorContainer
                    }
                    val badgeLabel = when {
                        isActive -> if (isHindi) "सक्रिय (Active)" else "Active"
                        isArchived -> if (isHindi) "संग्रहीत (Archived)" else "Archived"
                        else -> if (isHindi) "छोड़ दिया (Left)" else "Left"
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(badgeBg)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeFg,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.testTag("profile_header_status_badge")
                        )
                    }
                }

                val resolvedClass = entityLookup.resolveClassForStudent(student)
                Text(
                    text = "Class ${resolvedClass.classSectionCompact} • Roll ${student.rollNo} • Adm ${student.admNo.ifBlank { "—" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("profile_header_class_roll_adm")
                )

                if (!isOnline) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .testTag("profile_offline_indicator")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = "Offline data",
                            modifier = Modifier.size(13.dp),
                            tint = appColors.warningMoneyDue
                        )
                        Text(
                            text = if (isHindi) "ऑफ़लाइन कैश्ड डेटा" else "Offline data",
                            style = MaterialTheme.typography.labelSmall,
                            color = appColors.warningMoneyDue
                        )
                    }
                }
            }
        }

        // Guardian & One-tap Call / WhatsApp row
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (primaryGuardianName.isNotBlank()) {
                        if (isHindi) "अभिभावक: $primaryGuardianName" else "Guardian: $primaryGuardianName"
                    } else {
                        if (isHindi) "अभिभावक: दर्ज नहीं" else "Guardian: Not recorded"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("profile_header_guardian_name")
                )
                if (primaryMobile.isNotBlank()) {
                    Text(
                        text = primaryMobile,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (primaryMobile.isNotBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { onCallMobile(primaryMobile) },
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("profile_header_call_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Call,
                            contentDescription = if (isHindi) "अभिभावक को कॉल करें" else "Call Guardian",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = { onWhatsAppMobile(primaryMobile) },
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("profile_header_whatsapp_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = if (isHindi) "व्हाट्सएप संदेश भेजें" else "WhatsApp Guardian",
                            tint = appColors.positiveAmount
                        )
                    }
                }
            }
        }

        // Three status chips: Dues, Attendance % (this month), Transport
        Spacer(modifier = Modifier.height(8.dp))
        if (!isInitialized) {
            LoadingState(
                itemCount = 1,
                showHeaderSkeleton = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_chips_loading_skeleton")
            )
        } else {
            val duesLabel = when {
                !canViewFees -> if (isHindi) "बकाया: —" else "Dues: —"
                feeAccountSummary != null -> {
                    val due = feeAccountSummary.totalRemainingDue
                    if (isHindi) "बकाया: ₹$due" else "Dues: ₹$due"
                }
                else -> if (isHindi) "बकाया: ₹0" else "Dues: ₹0"
            }
            val hasPositiveDues = canViewFees && (feeAccountSummary?.totalRemainingDue ?: 0) > 0

            val attendanceLabel = when {
                !canViewAttendance -> if (isHindi) "उपस्थिति: —" else "Att: —"
                monthMarkedDays > 0 && monthAttendancePercent != null -> {
                    val pctText = ReportCalculations.formatNumber(monthAttendancePercent)
                    if (isHindi) "इस माह: $pctText%" else "Att: $pctText%"
                }
                else -> if (isHindi) "इस माह: 0%" else "Att: 0%"
            }

            val transportLabel = when {
                !canViewTransport -> if (isHindi) "बस: —" else "Bus: —"
                student.usesTransport -> {
                    val resolvedTr = entityLookup.resolveStudentTransport(student)
                    val rName = if (resolvedTr.isRouteRemoved) {
                        resolvedTr.routeNameWithStatus.takeIf { it.isNotBlank() }
                    } else {
                        transportDisplay?.routeName?.ifBlank { student.transportRouteName }?.takeIf { it.isNotBlank() && it != "No Route" }
                    }
                    if (rName != null) {
                        if (isHindi) "बस: हाँ ($rName)" else "Bus: Yes ($rName)"
                    } else {
                        if (isHindi) "बस: हाँ" else "Bus: Yes"
                    }
                }
                else -> if (isHindi) "बस: नहीं" else "Bus: No"
            }

            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_status_chips_row"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GlassChip(
                    label = duesLabel,
                    selected = hasPositiveDues,
                    enabled = canViewFees,
                    isWarning = hasPositiveDues,
                    onClick = { if (canViewFees) onSelectTab(StudentProfileTab.FEES) },
                    leadingIcon = Icons.Default.AccountBalanceWallet,
                    modifier = Modifier.testTag("profile_chip_dues")
                )
                GlassChip(
                    label = attendanceLabel,
                    selected = false,
                    enabled = canViewAttendance,
                    onClick = { if (canViewAttendance) onSelectTab(StudentProfileTab.ATTENDANCE) },
                    leadingIcon = Icons.Default.FactCheck,
                    modifier = Modifier.testTag("profile_chip_attendance")
                )
                GlassChip(
                    label = transportLabel,
                    selected = canViewTransport && student.usesTransport,
                    enabled = canViewTransport,
                    onClick = { if (canViewTransport) onSelectTab(StudentProfileTab.TRANSPORT) },
                    leadingIcon = Icons.Default.DirectionsBus,
                    modifier = Modifier.testTag("profile_chip_transport")
                )
            }
        }
    }
}

// =============================================================================
// TAB 1: OVERVIEW (Details, Guardian, Siblings, Authorised Pickups, Edit, PDFs)
// =============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentProfileOverviewTab(
    student: StudentEntity,
    stuDocKey: String,
    schoolDocId: String,
    schoolStudents: List<StudentEntity>,
    entityLookup: com.example.domain.EntityLookup,
    uiState: SchoolUiState,
    viewModel: SchoolViewModel?,
    isHindi: Boolean,
    onEditStudent: () -> Unit
) {
    val siblings = remember(student, schoolStudents) {
        StudentRegisterEngine.findSiblingsForStudent(student, schoolStudents)
    }
    val authorizedPickups = remember(student, stuDocKey, schoolDocId, uiState.authorizedPickups) {
        uiState.authorizedPickups.filter { p ->
            p.schoolId == schoolDocId && (
                p.studentId == stuDocKey ||
                    p.studentId == student.id.toString() ||
                    (student.admNo.isNotBlank() && p.studentAdmNo.equals(student.admNo, ignoreCase = true))
                )
        }
    }
    var showAllSiblings by rememberSaveable { mutableStateOf(false) }
    var showAllPickups by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
            .testTag("profile_overview_tab_content"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Primary action buttons: Edit Student (if canEditStudentRegister) + PDF actions
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (uiState.canEditStudentRegister) {
                GlassButton(
                    text = if (isHindi) "छात्र संपादित करें" else "Edit student",
                    onClick = onEditStudent,
                    leadingIcon = Icons.Default.Edit,
                    variant = GlassButtonVariant.Primary,
                    modifier = Modifier.testTag("profile_edit_student_btn")
                )
            }
            if (uiState.canViewStudentRegister || uiState.canView(AppModule.STUDENTS)) {
                GlassButton(
                    text = if (isHindi) "प्रवेश फॉर्म PDF" else "Admission Form PDF",
                    onClick = { viewModel?.generateStudentAdmissionFormPdf(student) },
                    leadingIcon = Icons.Default.Description,
                    variant = GlassButtonVariant.Secondary,
                    modifier = Modifier.testTag("profile_admission_pdf_btn")
                )
                GlassButton(
                    text = if (isHindi) "आईडी कार्ड PDF" else "ID Card PDF",
                    onClick = { viewModel?.generateStudentIdCardsPdf(listOf(student), student.name) },
                    leadingIcon = Icons.Default.Badge,
                    variant = GlassButtonVariant.Secondary,
                    modifier = Modifier.testTag("profile_id_card_pdf_btn")
                )
            }
        }

        // Student & Guardian Details Card
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_overview_details_card")
        ) {
            SectionHeader(
                title = if (isHindi) "छात्र व अभिभावक विवरण" else "Student & Guardian Details"
            )
            Spacer(modifier = Modifier.height(8.dp))
            ProfileKeyValueRow(
                label = if (isHindi) "प्रवेश संख्या (Admission No.)" else "Admission No.",
                value = student.admNo.ifBlank { "—" }
            )
            val resolvedClass = entityLookup.resolveClassForStudent(student)
            ProfileKeyValueRow(
                label = if (isHindi) "कक्षा व सेक्शन" else "Class & Section",
                value = "${resolvedClass.classSectionCompact} (Roll ${student.rollNo})"
            )
            ProfileKeyValueRow(
                label = if (isHindi) "सत्र (Session)" else "Academic Session",
                value = student.session
            )
            ProfileKeyValueRow(
                label = if (isHindi) "जन्म तिथि (DOB)" else "Date of Birth",
                value = student.dob.ifBlank { "—" }
            )
            ProfileKeyValueRow(
                label = if (isHindi) "पिता का नाम" else "Father's Name",
                value = student.fatherName.ifBlank { "—" }
            )
            ProfileKeyValueRow(
                label = if (isHindi) "माता का नाम" else "Mother's Name",
                value = student.motherName.ifBlank { "—" }
            )
            ProfileKeyValueRow(
                label = if (isHindi) "मोबाइल नंबर" else "Primary Mobile",
                value = student.mobile.ifBlank { "—" }
            )
            if (student.secondMobile.isNotBlank()) {
                ProfileKeyValueRow(
                    label = if (isHindi) "दूसरा मोबाइल" else "Second Mobile",
                    value = student.secondMobile
                )
            }
            ProfileKeyValueRow(
                label = if (isHindi) "पता (Address)" else "Address",
                value = student.address.ifBlank { "—" }
            )
            ProfileKeyValueRow(
                label = if (isHindi) "प्रवेश तिथि" else "Admission Date",
                value = student.admissionDate.ifBlank { "—" }
            )
            if (student.previousSchool.isNotBlank()) {
                ProfileKeyValueRow(
                    label = if (isHindi) "पिछला स्कूल" else "Previous School",
                    value = student.previousSchool
                )
            }
            if (!student.isActiveStatus) {
                ProfileKeyValueRow(
                    label = if (isHindi) "छोड़ने की तिथि / कारण" else "Left Date / Reason",
                    value = "${student.leftDate.ifBlank { "—" }} • ${student.leftReason.ifBlank { "—" }}"
                )
            }
        }

        // Siblings Card
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_overview_siblings_card")
        ) {
            SectionHeader(
                title = if (isHindi) "भाई-बहन (${siblings.size})" else "Siblings (${siblings.size})"
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (siblings.isEmpty()) {
                Text(
                    text = if (isHindi) "इस सत्र में कोई भाई-बहन लिंक नहीं है।" else "No linked siblings found in this session.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val visibleSiblings = if (showAllSiblings) siblings else siblings.take(5)
                visibleSiblings.forEach { sib ->
                    val sibClass = entityLookup.resolveClassForStudent(sib)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sib.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Class ${sibClass.classSectionCompact} • Roll ${sib.rollNo} • Adm ${sib.admNo.ifBlank { "—" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (siblings.size > 5) {
                    GlassButton(
                        text = if (showAllSiblings) {
                            if (isHindi) "कम दिखाएँ" else "Show less"
                        } else {
                            if (isHindi) "सभी देखें (${siblings.size})" else "See all (${siblings.size})"
                        },
                        onClick = { showAllSiblings = !showAllSiblings },
                        variant = GlassButtonVariant.Text,
                        modifier = Modifier.testTag("profile_siblings_see_all_btn")
                    )
                }
            }
        }

        // Authorised Pickups Card
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_overview_pickups_card")
        ) {
            SectionHeader(
                title = if (isHindi) "अधिकृत पिकअप व्यक्ति (${authorizedPickups.size})" else "Authorised Pickups (${authorizedPickups.size})"
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (authorizedPickups.isEmpty()) {
                Text(
                    text = if (isHindi) "कोई अधिकृत पिकअप व्यक्ति दर्ज नहीं है।" else "No authorised pickup persons added yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val visiblePickups = if (showAllPickups) authorizedPickups else authorizedPickups.take(5)
                visiblePickups.forEach { pickup ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${pickup.personName} (${pickup.relation})",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (pickup.mobile.isNotBlank()) {
                                Text(
                                    text = pickup.mobile,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                if (authorizedPickups.size > 5) {
                    GlassButton(
                        text = if (showAllPickups) {
                            if (isHindi) "कम दिखाएँ" else "Show less"
                        } else {
                            if (isHindi) "सभी देखें (${authorizedPickups.size})" else "See all (${authorizedPickups.size})"
                        },
                        onClick = { showAllPickups = !showAllPickups },
                        variant = GlassButtonVariant.Text,
                        modifier = Modifier.testTag("profile_pickups_see_all_btn")
                    )
                }
            }
        }
    }
}

// =============================================================================
// TAB 2: FEES (STRICTLY VIEW-ONLY — Collect Fee opens Fee Management preselected)
// =============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentProfileFeesViewOnlyTab(
    student: StudentEntity,
    stuDocKey: String,
    schoolDocId: String,
    feeAccountSummary: StudentFeeAccountSummary?,
    uiState: SchoolUiState,
    isHindi: Boolean,
    onOpenFeeManagement: () -> Unit,
    onOpenFeeRegister: () -> Unit = {},
    onOpenReceiptPdf: (com.example.domain.FeeReceiptRecord) -> Unit = {}
) {
    val account = feeAccountSummary ?: remember(student, uiState.feeStructures, uiState.studentFeeOverrides, uiState.feeReceipts) {
        uiState.computeStudentFeeAccount(student)
    }
    val override = remember(stuDocKey, schoolDocId, student.session, uiState.studentFeeOverrides) {
        uiState.feeOverrideForStudent(stuDocKey, schoolDocId, student.session)
    }
    val studentReceipts = remember(stuDocKey, schoolDocId, student.session, uiState.feeReceipts) {
        uiState.feeReceipts
            .filter {
                it.schoolId == schoolDocId &&
                    it.session.equals(student.session, ignoreCase = true) &&
                    it.studentId == stuDocKey
            }
            .sortedWith(
                compareByDescending<com.example.domain.FeeReceiptRecord> { it.receiptDateIso }
                    .thenByDescending { it.sequenceNo }
            )
    }

    var showAllCells by rememberSaveable { mutableStateOf(false) }
    var showAllReceipts by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
            .testTag("profile_fees_tab_content"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Primary actions: jump to Fee Management or Fee Register preselected to this student
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassButton(
                text = if (uiState.canEditFees) {
                    if (isHindi) "शुल्क जमा करें (Collect fee)" else "Collect fee"
                } else {
                    if (isHindi) "शुल्क प्रबंधन में खोलें" else "Open in Fee Management"
                },
                onClick = onOpenFeeManagement,
                leadingIcon = Icons.Default.AccountBalanceWallet,
                variant = GlassButtonVariant.Primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_collect_fee_btn")
            )
            GlassButton(
                text = if (isHindi) "शुल्क रजिस्टर में रसीदें देखें" else "Open in Fee Register",
                onClick = onOpenFeeRegister,
                leadingIcon = Icons.Default.Description,
                variant = GlassButtonVariant.Secondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_open_fee_register_btn")
            )
        }

        val appColors = AppTheme.colors

        // Summary Totals Card
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_fees_summary_card")
        ) {
            SectionHeader(
                title = if (isHindi) "शुल्क सारांश (केवल देखने हेतु)" else "Fee Summary (View-Only)"
            )
            Spacer(modifier = Modifier.height(8.dp))
            ProfileKeyValueRow(
                label = if (isHindi) "कुल निर्धारित शुल्क" else "Total Scheduled",
                value = "₹${account.totalScheduledFee}"
            )
            ProfileKeyValueRow(
                label = if (isHindi) "कुल जमा राशि" else "Total Paid",
                value = "₹${account.totalPaidOnGrid}"
            )
            if (account.totalConcessionOnGrid > 0) {
                ProfileKeyValueRow(
                    label = if (isHindi) "कुल छूट (Concession)" else "Total Concession",
                    value = "₹${account.totalConcessionOnGrid}"
                )
            }
            val prevDuePaid = account.previousSessionDueCell?.paidAmount ?: 0
            if (prevDuePaid > 0) {
                ProfileKeyValueRow(
                    label = if (isHindi) "पिछला सत्र बकाया जमा" else "Previous Session Due Paid",
                    value = "₹$prevDuePaid"
                )
            }
            ProfileKeyValueRow(
                label = if (isHindi) "कुल शेष बकाया (Net Balance Due)" else "Total Remaining Due",
                value = "₹${account.totalRemainingDue}",
                highlightWarning = account.totalRemainingDue > 0
            )
        }

        // Concessions & Overrides (View-only)
        if (override != null && (override.cellOverrides.isNotEmpty() || override.previousSessionDueAmount > 0 || override.remark.isNotBlank())) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_fees_overrides_card")
            ) {
                SectionHeader(
                    title = if (isHindi) "छूट व विशेष शुल्क नियम" else "Concessions & Overrides"
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (override.previousSessionDueAmount > 0) {
                    ProfileKeyValueRow(
                        label = override.previousSessionDueLabel.ifBlank { "Previous Session Due" },
                        value = "₹${override.previousSessionDueAmount}"
                    )
                }
                if (override.remark.isNotBlank()) {
                    ProfileKeyValueRow(
                        label = if (isHindi) "टिप्पणी" else "Remark",
                        value = override.remark
                    )
                }
                override.cellOverrides.entries.take(5).forEach { (key, amt) ->
                    ProfileKeyValueRow(
                        label = key,
                        value = "₹$amt"
                    )
                }
            }
        }

        // Monthly Fee Grid Summary (capped to 5 with See all)
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_fees_grid_card")
        ) {
            val allCells = account.allCells
            SectionHeader(
                title = if (isHindi) "मासिक व मदवार शुल्क (${allCells.size})" else "Monthly & Head-wise Grid (${allCells.size})"
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (allCells.isEmpty()) {
                Text(
                    text = if (isHindi) "इस कक्षा के लिए अभी कोई शुल्क संरचना सेट नहीं है।" else "No fee structure configured for this class yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val visibleCells = if (showAllCells) allCells else allCells.take(5)
                visibleCells.forEach { cell ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${cell.headType.label} • ${cell.monthCode}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Scheduled ₹${cell.scheduledAmount} • Paid ₹${cell.paidAmount}" +
                                    if (cell.concessionAllocated > 0) " • Conc ₹${cell.concessionAllocated}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = if (cell.remainingDue > 0) "Due ₹${cell.remainingDue}" else cell.state.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (cell.remainingDue > 0) appColors.warningMoneyDue else appColors.positiveAmount
                        )
                    }
                }
                if (allCells.size > 5) {
                    GlassButton(
                        text = if (showAllCells) {
                            if (isHindi) "कम दिखाएँ" else "Show less"
                        } else {
                            if (isHindi) "सभी देखें (${allCells.size})" else "See all (${allCells.size})"
                        },
                        onClick = { showAllCells = !showAllCells },
                        variant = GlassButtonVariant.Text,
                        modifier = Modifier.testTag("profile_fees_see_all_cells_btn")
                    )
                }
            }
        }

        // Receipts List (capped to 5 with See all)
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_fees_receipts_card")
        ) {
            SectionHeader(
                title = if (isHindi) "रसीदें (${studentReceipts.size})" else "Receipts (${studentReceipts.size})"
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (studentReceipts.isEmpty()) {
                Text(
                    text = if (isHindi) "इस सत्र में कोई शुल्क रसीद दर्ज नहीं है।" else "No fee receipts recorded for this student in this session.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val visibleReceipts = if (showAllReceipts) studentReceipts else studentReceipts.take(5)
                visibleReceipts.forEach { receipt ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenReceiptPdf(receipt) }
                            .padding(vertical = 6.dp, horizontal = 4.dp)
                            .testTag("profile_fee_receipt_row_${receipt.receiptNumber}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${receipt.receiptNumber} • ${receipt.receiptDateIso}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${receipt.paymentMode.label}" +
                                    if (receipt.isCancelled) " • CANCELLED" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (receipt.isCancelled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "₹${receipt.amountPaid}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (receipt.isCancelled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                            )
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = if (isHindi) "रसीद PDF" else "Receipt PDF",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                if (studentReceipts.size > 5) {
                    GlassButton(
                        text = if (showAllReceipts) {
                            if (isHindi) "कम दिखाएँ" else "Show less"
                        } else {
                            if (isHindi) "सभी रसीदें देखें (${studentReceipts.size})" else "See all (${studentReceipts.size})"
                        },
                        onClick = { showAllReceipts = !showAllReceipts },
                        variant = GlassButtonVariant.Text,
                        modifier = Modifier.testTag("profile_fees_see_all_receipts_btn")
                    )
                }
            }
        }
    }
}

// =============================================================================
// TAB 3: ATTENDANCE (Current Month, Term Summary, Last 5 Daily Entries)
// =============================================================================
@Composable
private fun StudentProfileAttendanceTab(
    student: StudentEntity,
    stuDocKey: String,
    schoolDocId: String,
    currentMonthSummary: StudentRangeAttendanceSummaryRow?,
    currentMonthMarkedDays: Int,
    uiState: SchoolUiState,
    isHindi: Boolean,
    onOpenAttendanceSheet: () -> Unit
) {
    val appColors = AppTheme.colors
    val term1Comp = remember(student.id, uiState.studentAttendanceSheets, uiState.schoolCalendars, uiState.allTermInfos) {
        uiState.computeStudentTermAttendance(student.id, 1)
    }
    val term2Comp = remember(student.id, uiState.studentAttendanceSheets, uiState.schoolCalendars, uiState.allTermInfos) {
        uiState.computeStudentTermAttendance(student.id, 2)
    }
    val term1Eff = remember(student.id, term1Comp, uiState.allTermInfos) {
        uiState.effectiveTermAttendanceForStudent(student.id, 1)
    }
    val term2Eff = remember(student.id, term2Comp, uiState.allTermInfos) {
        uiState.effectiveTermAttendanceForStudent(student.id, 2)
    }

    val dailyHistory = remember(stuDocKey, student, schoolDocId, uiState.studentAttendanceSheets) {
        uiState.studentAttendanceSheets
            .filter { sheet ->
                sheet.schoolId == schoolDocId &&
                    sheet.session.equals(student.session, ignoreCase = true) &&
                    sheet.className.equals(student.className, ignoreCase = true) &&
                    sheet.section.equals(student.section.ifBlank { "A" }, ignoreCase = true)
            }
            .mapNotNull { sheet ->
                val entry = sheet.entries[stuDocKey] ?: sheet.entries[student.id.toString()]
                if (entry != null) sheet.date to entry else null
            }
            .sortedByDescending { it.first }
    }

    var showAllDailyEntries by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
            .testTag("profile_attendance_tab_content"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GlassButton(
            text = if (isHindi) "उपस्थिति रजिस्टर खोलें" else "Open Attendance Sheet",
            onClick = onOpenAttendanceSheet,
            leadingIcon = Icons.Default.FactCheck,
            variant = GlassButtonVariant.Primary,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_open_attendance_btn")
        )

        // Current Month Summary Card
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_attendance_month_card")
        ) {
            SectionHeader(
                title = if (isHindi) "इस माह की उपस्थिति" else "This Month Summary"
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (currentMonthSummary == null || currentMonthMarkedDays == 0) {
                Text(
                    text = if (isHindi) "इस माह में अभी कोई दैनिक उपस्थिति दर्ज नहीं है।" else "No daily attendance marked for this month yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                ProfileKeyValueRow(
                    label = if (isHindi) "उपस्थिति प्रतिशत" else "Attendance %",
                    value = "${ReportCalculations.formatPercent(currentMonthSummary.attendancePercent)}% ($currentMonthMarkedDays/${currentMonthSummary.totalWorkingDays} days)"
                )
                ProfileKeyValueRow(
                    label = if (isHindi) "उपस्थित (Present / Late)" else "Present / Late",
                    value = "${currentMonthSummary.presentCount} P • ${currentMonthSummary.lateCount} L"
                )
                ProfileKeyValueRow(
                    label = if (isHindi) "अनुपस्थित / अर्ध-दिवस / छुट्टी" else "Absent / Half-day / Leave",
                    value = "${currentMonthSummary.absentCount} A • ${currentMonthSummary.halfDayCount} HD • ${currentMonthSummary.leaveCount} LV"
                )
            }
        }

        // Term-I & Term-II Report Card Attendance
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_attendance_terms_card")
        ) {
            SectionHeader(
                title = if (isHindi) "सत्र उपस्थिति (Term-I व Term-II)" else "Term Attendance Summary"
            )
            Spacer(modifier = Modifier.height(8.dp))
            ProfileKeyValueRow(
                label = "Term-I",
                value = "${term1Eff.daysPresent} / ${term1Eff.workingDays} days" +
                    if (term1Eff.isManual) " (Manual)" else ""
            )
            ProfileKeyValueRow(
                label = "Term-II",
                value = "${term2Eff.daysPresent} / ${term2Eff.workingDays} days" +
                    if (term2Eff.isManual) " (Manual)" else ""
            )
        }

        // Last 5 Daily Entries with See All toggle
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_attendance_recent_card")
        ) {
            SectionHeader(
                title = if (isHindi) "हाल की दैनिक उपस्थिति (${dailyHistory.size})" else "Recent Daily Attendance (${dailyHistory.size})"
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (dailyHistory.isEmpty()) {
                Text(
                    text = if (isHindi) "इस सत्र में कोई दैनिक उपस्थिति प्रविष्टि नहीं है।" else "No daily attendance entries recorded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val visibleEntries = if (showAllDailyEntries) dailyHistory else dailyHistory.take(5)
                visibleEntries.forEach { (dateIso, entry) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = dateIso,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            if (entry.reason.isNotBlank()) {
                                Text(
                                    text = entry.reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = "${entry.status.code} (${entry.status.label})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = when (entry.status) {
                                StudentAttendanceStatus.PRESENT, StudentAttendanceStatus.LATE -> appColors.positiveAmount
                                StudentAttendanceStatus.ABSENT -> MaterialTheme.colorScheme.error
                                else -> appColors.warningMoneyDue
                            }
                        )
                    }
                }
                if (dailyHistory.size > 5) {
                    GlassButton(
                        text = if (showAllDailyEntries) {
                            if (isHindi) "कम दिखाएँ" else "Show less"
                        } else {
                            if (isHindi) "सभी देखें (${dailyHistory.size})" else "See all (${dailyHistory.size})"
                        },
                        onClick = { showAllDailyEntries = !showAllDailyEntries },
                        variant = GlassButtonVariant.Text,
                        modifier = Modifier.testTag("profile_attendance_see_all_btn")
                    )
                }
            }
        }
    }
}

// =============================================================================
// TAB 4: MARKS (Per-Exam Marks, Co-Scholastic, Open Report Card / Marks Entry)
// =============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentProfileMarksTab(
    student: StudentEntity,
    uiState: SchoolUiState,
    isHindi: Boolean,
    onOpenMarksEntry: () -> Unit,
    onOpenReportCard: () -> Unit
) {
    val subjects = remember(student.className, student.schoolId, uiState.schoolClasses, uiState.subjects) {
        uiState.subjectsForClass(student.className, student.schoolId)
    }
    val marksMap = remember(student.id, uiState.allMarks) {
        uiState.marksMapForStudent(student.id)
    }
    val passPercent = uiState.settings.passPercent
    val performance = remember(student.id, subjects, marksMap, passPercent) {
        ReportCalculations.calculateStudentPerformance(
            studentId = student.id,
            subjects = subjects,
            marksBySubjectAndKey = marksMap,
            passPercent = passPercent
        )
    }
    val ut1Report = remember(subjects, marksMap, passPercent) {
        ReportCalculations.calculateSingleExamReport(ExamType.UT1, subjects, marksMap, passPercent)
    }
    val ut2Report = remember(subjects, marksMap, passPercent) {
        ReportCalculations.calculateSingleExamReport(ExamType.UT2, subjects, marksMap, passPercent)
    }
    val coScholasticT1 = remember(student.id, uiState.allCoScholastic) {
        uiState.coScholasticMapForStudent(student.id, 1)
    }
    val coScholasticT2 = remember(student.id, uiState.allCoScholastic) {
        uiState.coScholasticMapForStudent(student.id, 2)
    }

    var showAllSubjects by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
            .testTag("profile_marks_tab_content"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (uiState.canView(AppModule.REPORTS)) {
                GlassButton(
                    text = if (isHindi) "रिपोर्ट कार्ड खोलें" else "Open Report Card",
                    onClick = onOpenReportCard,
                    leadingIcon = Icons.Default.Description,
                    variant = GlassButtonVariant.Primary,
                    modifier = Modifier.testTag("profile_open_report_card_btn")
                )
            }
            if (uiState.canView(AppModule.MARKS)) {
                GlassButton(
                    text = if (isHindi) "अंक प्रविष्टि खोलें" else "Open Marks Entry",
                    onClick = onOpenMarksEntry,
                    leadingIcon = Icons.Default.EditNote,
                    variant = GlassButtonVariant.Secondary,
                    modifier = Modifier.testTag("profile_open_marks_entry_btn")
                )
            }
        }

        // Per-Exam Summary Card
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_marks_exams_card")
        ) {
            SectionHeader(
                title = if (isHindi) "परीक्षावार परिणाम सारांश" else "Per-Exam Performance Summary"
            )
            Spacer(modifier = Modifier.height(8.dp))
            ProfileKeyValueRow(
                label = "UT-1 (Max ${ut1Report.totalMax})",
                value = "${ReportCalculations.formatNumber(ut1Report.totalObtained)} / ${ut1Report.totalMax} (${ReportCalculations.formatPercent(ut1Report.percentage)}% • ${ut1Report.grade})"
            )
            ProfileKeyValueRow(
                label = "Term-I / Half-Yearly (Max ${performance.term1Max})",
                value = "${ReportCalculations.formatNumber(performance.term1Total)} / ${performance.term1Max} (${ReportCalculations.formatPercent(performance.term1Percentage)}% • ${performance.term1Grade} • ${performance.term1Result.label})"
            )
            ProfileKeyValueRow(
                label = "UT-2 (Max ${ut2Report.totalMax})",
                value = "${ReportCalculations.formatNumber(ut2Report.totalObtained)} / ${ut2Report.totalMax} (${ReportCalculations.formatPercent(ut2Report.percentage)}% • ${ut2Report.grade})"
            )
            ProfileKeyValueRow(
                label = "Term-II / Annual (Max ${performance.term2Max})",
                value = "${ReportCalculations.formatNumber(performance.term2Total)} / ${performance.term2Max} (${ReportCalculations.formatPercent(performance.term2Percentage)}% • ${performance.term2Grade} • ${performance.term2Result.label})"
            )
            ProfileKeyValueRow(
                label = if (isHindi) "कुल वार्षिक परिणाम (Grand Total)" else "Overall Grand Total",
                value = "${ReportCalculations.formatNumber(performance.overallTotal)} / ${performance.overallMax} (${ReportCalculations.formatPercent(performance.overallPercentage)}% • ${performance.overallGrade} • ${performance.overallResult.label})",
                highlightWarning = performance.overallResult == ResultStatus.FAIL
            )
        }

        // Subject-wise Marks Table (capped to 5 with See all)
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_marks_subjects_card")
        ) {
            SectionHeader(
                title = if (isHindi) "विषयवार अंक (${performance.subjects.size})" else "Subject-wise Marks (${performance.subjects.size})"
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (performance.subjects.isEmpty()) {
                Text(
                    text = if (isHindi) "इस कक्षा के लिए कोई विषय कॉन्फ़िगर नहीं है।" else "No subjects configured for this class.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val visibleSubjects = if (showAllSubjects) performance.subjects else performance.subjects.take(5)
                visibleSubjects.forEach { subj ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = subj.subjectName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Term-I: ${ReportCalculations.formatNumber(subj.t1Total)}/${subj.t1Max} (${subj.t1Grade}) • Term-II: ${ReportCalculations.formatNumber(subj.t2Total)}/${subj.t2Max} (${subj.t2Grade})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${ReportCalculations.formatNumber(subj.grandTotal)}/${subj.grandMax} (${subj.grandGrade})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (performance.subjects.size > 5) {
                    GlassButton(
                        text = if (showAllSubjects) {
                            if (isHindi) "कम दिखाएँ" else "Show less"
                        } else {
                            if (isHindi) "सभी विषय देखें (${performance.subjects.size})" else "See all (${performance.subjects.size})"
                        },
                        onClick = { showAllSubjects = !showAllSubjects },
                        variant = GlassButtonVariant.Text,
                        modifier = Modifier.testTag("profile_marks_see_all_subjects_btn")
                    )
                }
            }
        }

        // Co-Scholastic Grades
        if (coScholasticT1.isNotEmpty() || coScholasticT2.isNotEmpty()) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_marks_coscholastic_card")
            ) {
                SectionHeader(
                    title = if (isHindi) "सह-शैक्षिक ग्रेड (Co-Scholastic)" else "Co-Scholastic Grades"
                )
                Spacer(modifier = Modifier.height(6.dp))
                CoScholasticArea.entries.forEach { area ->
                    val g1 = coScholasticT1[area.code].orEmpty().ifBlank { "—" }
                    val g2 = coScholasticT2[area.code].orEmpty().ifBlank { "—" }
                    ProfileKeyValueRow(
                        label = area.shortLabel,
                        value = "T1: $g1 • T2: $g2"
                    )
                }
            }
        }
    }
}

// =============================================================================
// TAB 5: TRANSPORT (Route, Stop, Active Months, Transport Dues, Edit Transport)
// =============================================================================
@Composable
private fun StudentProfileTransportTab(
    student: StudentEntity,
    transportDisplay: TransportResolvedDisplay?,
    feeAccountSummary: StudentFeeAccountSummary?,
    entityLookup: com.example.domain.EntityLookup,
    uiState: SchoolUiState,
    isHindi: Boolean,
    onEditTransport: () -> Unit
) {
    val appColors = AppTheme.colors
    val resolved = transportDisplay ?: remember(student, uiState.transportRoutes, uiState.activeSchoolDocId) {
        TransportEngine.resolveDisplay(
            student = student,
            routes = uiState.transportRoutes.filter { it.schoolId == uiState.activeSchoolDocId }
        )
    }
    val resolvedRouteStop = remember(student, entityLookup) {
        entityLookup.resolveStudentTransport(student)
    }
    val routeValueText = if (resolvedRouteStop.isRouteRemoved) {
        resolvedRouteStop.routeNameWithStatus
    } else {
        resolved.routeName.ifBlank { student.transportRouteName.ifBlank { "—" } }
    }
    val stopValueText = if (resolvedRouteStop.isStopRemoved) {
        resolvedRouteStop.stopNameWithStatus
    } else {
        resolved.stopName.ifBlank { "—" }
    }
    val transportCells = remember(feeAccountSummary) {
        feeAccountSummary?.allCells?.filter { it.headType == FeeHeadType.TRANSPORT }.orEmpty()
    }
    val canEditTransportAssignment = uiState.canEditTransport || uiState.canEditStudentRegister
    var showAllTransportMonths by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
            .testTag("profile_transport_tab_content"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (canEditTransportAssignment) {
            GlassButton(
                text = if (isHindi) "परिवहन संपादित करें (Edit transport)" else "Edit transport",
                onClick = onEditTransport,
                leadingIcon = Icons.Default.DirectionsBus,
                variant = GlassButtonVariant.Primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_edit_transport_btn")
            )
        }

        if (!student.usesTransport) {
            EmptyState(
                title = if (isHindi) "परिवहन सुविधा नहीं है" else "Not using school transport",
                message = if (isHindi) {
                    "इस छात्र के लिए स्कूल बस / वैन आवंटित नहीं है।"
                } else {
                    "This student is not currently assigned to any school transport route."
                },
                icon = Icons.Default.DirectionsBus,
                actionLabel = if (canEditTransportAssignment) {
                    if (isHindi) "परिवहन जोड़ें" else "Edit transport"
                } else null,
                onAction = if (canEditTransportAssignment) onEditTransport else null,
                modifier = Modifier.testTag("profile_transport_empty_state")
            )
        } else {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_transport_details_card")
            ) {
                SectionHeader(
                    title = if (isHindi) "रूट व स्टॉप विवरण" else "Route & Stop Assignment"
                )
                Spacer(modifier = Modifier.height(8.dp))
                ProfileKeyValueRow(
                    label = if (isHindi) "रूट (Route)" else "Route",
                    value = routeValueText,
                    highlightWarning = resolvedRouteStop.isRouteRemoved
                )
                ProfileKeyValueRow(
                    label = if (isHindi) "स्टॉप (Stop)" else "Stop",
                    value = stopValueText,
                    highlightWarning = resolvedRouteStop.isStopRemoved
                )
                ProfileKeyValueRow(
                    label = if (isHindi) "यात्रा प्रकार (Trip Type)" else "Trip Type",
                    value = resolved.tripType.label(isHindi)
                )
                ProfileKeyValueRow(
                    label = if (isHindi) "मासिक परिवहन शुल्क" else "Effective Monthly Fee",
                    value = "₹${resolved.effectiveMonthlyFeeRs}" +
                        if (student.transportFeeOverridden) " (Override)" else ""
                )
                ProfileKeyValueRow(
                    label = if (isHindi) "सक्रिय माह" else "Active Months",
                    value = "${student.transportStartMonth.ifBlank { "Start" }} → ${student.transportEndMonth.ifBlank { "Ongoing" }}"
                )
                if (student.transportOverrideRemark.isNotBlank()) {
                    ProfileKeyValueRow(
                        label = if (isHindi) "विशेष टिप्पणी" else "Override Remark",
                        value = student.transportOverrideRemark
                    )
                }
                if (resolved.route != null && !resolved.route.active) {
                    Text(
                        text = if (isHindi) "चेतावनी: चयनित रूट निष्क्रिय है।" else "Warning: Assigned route is currently inactive.",
                        style = MaterialTheme.typography.bodySmall,
                        color = appColors.warningMoneyDue
                    )
                }
            }

            if (uiState.canViewFees) {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_transport_dues_card")
                ) {
                    val totalTransportDue = transportCells.sumOf { it.remainingDue }
                    SectionHeader(
                        title = if (isHindi) "परिवहन शुल्क बकाया (₹$totalTransportDue)" else "Transport Fee Dues (₹$totalTransportDue)"
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    if (transportCells.isEmpty()) {
                        Text(
                            text = if (isHindi) "कोई परिवहन शुल्क मद निर्धारित नहीं है।" else "No transport fee rows generated in fee account.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val visibleCells = if (showAllTransportMonths) transportCells else transportCells.take(5)
                        visibleCells.forEach { cell ->
                            ProfileKeyValueRow(
                                label = cell.monthCode,
                                value = "Scheduled ₹${cell.scheduledAmount} • Paid ₹${cell.paidAmount} • Due ₹${cell.remainingDue}",
                                highlightWarning = cell.remainingDue > 0
                            )
                        }
                        if (transportCells.size > 5) {
                            GlassButton(
                                text = if (showAllTransportMonths) {
                                    if (isHindi) "कम दिखाएँ" else "Show less"
                                } else {
                                    if (isHindi) "सभी माह देखें (${transportCells.size})" else "See all (${transportCells.size})"
                                },
                                onClick = { showAllTransportMonths = !showAllTransportMonths },
                                variant = GlassButtonVariant.Text,
                                modifier = Modifier.testTag("profile_transport_see_all_btn")
                            )
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// TAB 6: RECORDS (Certificates, Remarks & PTM, Gate Passes, Exam Seating &
// Admit Cards, Birthday & Wishes, Enquiry Origin, Promotion History)
// =============================================================================
@Composable
private fun StudentProfileRecordsTab(
    student: StudentEntity,
    stuDocKey: String,
    schoolDocId: String,
    todayIso: String,
    entityLookup: com.example.domain.EntityLookup,
    uiState: SchoolUiState,
    isHindi: Boolean,
    onOpenCertificates: () -> Unit,
    onOpenCertificatePdf: (com.example.domain.SchoolCertificateRecord) -> Unit = {},
    onOpenRemarks: () -> Unit,
    onOpenGatePass: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenBirthdays: () -> Unit,
    onOpenEnquiry: () -> Unit,
    onOpenSessionPromotion: () -> Unit
) {
    // 1. Certificates
    val certificates = remember(stuDocKey, student.admNo, schoolDocId, uiState.schoolCertificates) {
        uiState.schoolCertificates.filter { cert ->
            cert.schoolId == schoolDocId && (
                cert.studentId == stuDocKey ||
                    cert.studentId == student.id.toString() ||
                    (student.admNo.isNotBlank() && cert.studentAdmNo.equals(student.admNo, ignoreCase = true))
                )
        }.sortedByDescending { it.issueDateIso }
    }

    // 2. Remarks & PTM
    val canViewRemarks = remember(student, uiState) { uiState.canViewRemarksForStudent(student) }
    val remarks = remember(stuDocKey, student.admNo, schoolDocId, uiState.studentRemarks, canViewRemarks) {
        if (!canViewRemarks) emptyList()
        else {
            val raw = uiState.studentRemarks.filter { r ->
                r.schoolId == schoolDocId && (
                    r.studentId == stuDocKey ||
                        r.studentId == student.id.toString() ||
                        (student.admNo.isNotBlank() && r.studentAdmNo.equals(student.admNo, ignoreCase = true))
                    )
            }
            if (uiState.activeOrg == null) raw.sortedByDescending { it.dateIso }
            else Phase19RemarksPtmAndGateEngine.filterRemarksForViewer(
                allRemarks = raw,
                member = uiState.accessProfile,
                teacherScope = uiState.effectiveOwnTeacherScope,
                schoolId = schoolDocId
            ).sortedByDescending { it.dateIso }
        }
    }
    val ptmMeetings = remember(stuDocKey, student.admNo, schoolDocId, uiState.parentMeetings, canViewRemarks) {
        if (!canViewRemarks) emptyList()
        else {
            uiState.parentMeetings.mapNotNull { meeting ->
                if (meeting.schoolId != schoolDocId) return@mapNotNull null
                val entry = meeting.entries.firstOrNull { e ->
                    e.studentId == stuDocKey ||
                        e.studentId == student.id.toString() ||
                        (student.admNo.isNotBlank() && e.studentAdmNo.equals(student.admNo, ignoreCase = true))
                }
                if (entry != null) meeting to entry else null
            }.sortedByDescending { it.first.dateIso }
        }
    }

    // 3. Gate Passes
    val gatePasses = remember(stuDocKey, student.admNo, schoolDocId, uiState.gatePasses) {
        uiState.gatePasses.filter { gp ->
            gp.schoolId == schoolDocId && (
                gp.studentId == stuDocKey ||
                    gp.studentId == student.id.toString() ||
                    (student.admNo.isNotBlank() && gp.studentAdmNo.equals(student.admNo, ignoreCase = true))
                )
        }.sortedByDescending { it.dateIso }
    }

    // 4. Exam Seating & Admit Cards
    val examSeatings = remember(stuDocKey, student.admNo, schoolDocId, student.session, uiState.examSeatings) {
        uiState.examSeatings
            .filter { it.schoolId == schoolDocId && it.session.equals(student.session, ignoreCase = true) }
            .flatMap { plan ->
                plan.allocations.filter { a ->
                    a.studentDocId == stuDocKey ||
                        a.studentDocId == student.id.toString() ||
                        (student.admNo.isNotBlank() && a.studentAdmNo.equals(student.admNo, ignoreCase = true))
                }.map { alloc -> plan to alloc }
            }
    }
    val examSchedulesForClass = remember(student.className, schoolDocId, student.session, uiState.examSchedules) {
        uiState.examSchedules.filter { sch ->
            sch.schoolId == schoolDocId &&
                sch.session.equals(student.session, ignoreCase = true) &&
                sch.entries.any { it.className.equals(student.className, ignoreCase = true) }
        }
    }

    // 5. Birthday & Wishes status
    val birthdayConfig = remember(schoolDocId, uiState.schoolBirthdayConfigs) {
        uiState.schoolBirthdayConfigs.firstOrNull { it.schoolId == schoolDocId }
            ?: SchoolBirthdayConfig.defaultForSchool(schoolDocId)
    }
    val isExcludedFromBirthday = remember(student, birthdayConfig) {
        birthdayConfig.isStudentExcluded(student)
    }
    val studentBirthdayWishes = remember(stuDocKey, student.id, student.admNo, schoolDocId, uiState.birthdayWishes) {
        val admKey = "adm:${student.admNo.trim()}"
        uiState.birthdayWishes.filter { w ->
            w.schoolId == schoolDocId &&
                w.personType == BirthdayPersonType.STUDENT && (
                    w.personId == stuDocKey ||
                        w.personId == student.id.toString() ||
                        w.personId.equals("stu_${student.id}", ignoreCase = true) ||
                        (student.admNo.isNotBlank() && w.personId.equals(admKey, ignoreCase = true))
                    )
        }.sortedByDescending { it.celebrationDateIso }
    }

    // 6. Enquiry Origin
    val linkedEnquiries = remember(stuDocKey, student.admNo, student.name, student.mobile, schoolDocId, uiState.admissionEnquiries) {
        val stuLast10 = student.mobile.filter { it.isDigit() }.takeLast(10)
        uiState.admissionEnquiries.filter { enq ->
            enq.schoolId == schoolDocId && (
                enq.convertedStudentDocId == stuDocKey ||
                    enq.convertedStudentDocId == student.id.toString() ||
                    (student.admNo.isNotBlank() && enq.convertedStudentAdmNo.equals(student.admNo, ignoreCase = true)) ||
                    (enq.childName.equals(student.name, ignoreCase = true) &&
                        stuLast10.isNotBlank() &&
                        enq.mobile.filter { it.isDigit() }.takeLast(10) == stuLast10)
                )
        }
    }

    // 7. Session Promotion History
    val sessionHistory = remember(student, uiState.allStudents, uiState.promotionRecords) {
        val schoolAllSessionStudents = uiState.allStudents.filter { it.schoolId == student.schoolId }
        val schoolProms = uiState.promotionRecords.filter { it.schoolId == schoolDocId }
        PromotionEngine.buildStudentSessionHistory(
            admNo = student.admNo,
            studentName = student.name,
            fatherName = student.fatherName,
            allStudentsInSchool = schoolAllSessionStudents,
            promotionRecordsInSchool = schoolProms
        )
    }

    var showAllCerts by rememberSaveable { mutableStateOf(false) }
    var showAllRemarks by rememberSaveable { mutableStateOf(false) }
    var showAllGatePasses by rememberSaveable { mutableStateOf(false) }
    var showAllHistory by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
            .testTag("profile_records_tab_content"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Certificates Issued
        if (uiState.canViewCertificates) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_records_certificates_card")
            ) {
                SectionHeader(
                    title = if (isHindi) "जारी प्रमाणपत्र (${certificates.size})" else "Certificates Issued (${certificates.size})"
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (certificates.isEmpty()) {
                    Text(
                        text = if (isHindi) "इस छात्र के लिए कोई प्रमाणपत्र जारी नहीं हुआ है।" else "No certificates issued for this student yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val visible = if (showAllCerts) certificates else certificates.take(5)
                    visible.forEach { cert ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onOpenCertificatePdf(cert) }
                                .padding(vertical = 4.dp, horizontal = 4.dp)
                                .testTag("profile_records_cert_row_${cert.certificateNumber}"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                ProfileKeyValueRow(
                                    label = "${cert.certificateType.englishTitle} (${cert.certificateNumber})",
                                    value = "${cert.issueDateIso} • ${cert.status.name}"
                                )
                            }
                            IconButton(
                                onClick = { onOpenCertificatePdf(cert) },
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("profile_records_cert_pdf_btn_${cert.certificateNumber}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = if (isHindi) "प्रमाणपत्र PDF प्रिंट करें" else "Open / Reprint Certificate PDF",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    if (certificates.size > 5) {
                        GlassButton(
                            text = if (showAllCerts) "Show less" else "See all (${certificates.size})",
                            onClick = { showAllCerts = !showAllCerts },
                            variant = GlassButtonVariant.Text
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                GlassButton(
                    text = if (isHindi) "प्रमाणपत्र मॉड्यूल खोलें" else "Open Certificates",
                    onClick = onOpenCertificates,
                    leadingIcon = Icons.Default.Verified,
                    variant = GlassButtonVariant.Secondary,
                    modifier = Modifier.testTag("profile_records_open_certificates_btn")
                )
            }
        }

        // 2. Remarks & PTM
        if (canViewRemarks) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_records_remarks_ptm_card")
            ) {
                SectionHeader(
                    title = if (isHindi) "टिप्पणियाँ (${remarks.size}) व PTM (${ptmMeetings.size})" else "Remarks (${remarks.size}) & PTM (${ptmMeetings.size})"
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (remarks.isEmpty() && ptmMeetings.isEmpty()) {
                    Text(
                        text = if (isHindi) "कोई छात्र टिप्पणी या PTM रिकॉर्ड दर्ज नहीं है।" else "No remarks or PTM notes recorded for this student.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val visibleRemarks = if (showAllRemarks) remarks else remarks.take(5)
                    visibleRemarks.forEach { rem ->
                        ProfileKeyValueRow(
                            label = "${rem.dateIso} • ${rem.category}",
                            value = rem.note + if (rem.isCancelled) " (Cancelled)" else ""
                        )
                    }
                    ptmMeetings.take(3).forEach { (meeting, entry) ->
                        ProfileKeyValueRow(
                            label = "PTM ${meeting.dateIso} (${entry.status.labelEn})",
                            value = entry.discussionNote.ifBlank { entry.suggestionReason.ifBlank { meeting.title } }
                        )
                    }
                    if (remarks.size > 5) {
                        GlassButton(
                            text = if (showAllRemarks) "Show less" else "See all (${remarks.size})",
                            onClick = { showAllRemarks = !showAllRemarks },
                            variant = GlassButtonVariant.Text
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                GlassButton(
                    text = if (isHindi) "टिप्पणियाँ व PTM खोलें" else "Open Remarks & PTM",
                    onClick = onOpenRemarks,
                    leadingIcon = Icons.AutoMirrored.Filled.Assignment,
                    variant = GlassButtonVariant.Secondary,
                    modifier = Modifier.testTag("profile_records_open_remarks_btn")
                )
            }
        }

        // 3. Gate Passes / Early Leaves
        if (uiState.canViewGateModule) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_records_gate_passes_card")
            ) {
                SectionHeader(
                    title = if (isHindi) "गेट पास / जल्दी छुट्टी (${gatePasses.size})" else "Gate Passes / Early Leaves (${gatePasses.size})"
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (gatePasses.isEmpty()) {
                    Text(
                        text = if (isHindi) "कोई गेट पास जारी नहीं किया गया है।" else "No gate passes issued for this student.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val visiblePasses = if (showAllGatePasses) gatePasses else gatePasses.take(5)
                    visiblePasses.forEach { gp ->
                        val resolvedPickup = if (!gp.isOneTimePickup && gp.pickupPersonId.isNotBlank()) {
                            entityLookup.resolveAuthorizedPickup(
                                pickupPersonId = gp.pickupPersonId,
                                storedName = gp.pickupPersonName,
                                storedRelation = gp.pickupRelation,
                                storedMobile = gp.pickupMobile
                            )
                        } else null
                        val pickupNameLabel = resolvedPickup?.displayNameWithStatus ?: gp.pickupPersonName
                        val pickupRelationLabel = resolvedPickup?.relation ?: gp.pickupRelation
                        ProfileKeyValueRow(
                            label = "${gp.passNumber} • ${gp.dateIso} (${gp.leaveTime})",
                            value = "${gp.reason} • Picked by $pickupNameLabel ($pickupRelationLabel)"
                        )
                    }
                    if (gatePasses.size > 5) {
                        GlassButton(
                            text = if (showAllGatePasses) "Show less" else "See all (${gatePasses.size})",
                            onClick = { showAllGatePasses = !showAllGatePasses },
                            variant = GlassButtonVariant.Text
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                GlassButton(
                    text = if (isHindi) "गेट पास रजिस्टर खोलें" else "Open Gate Pass Register",
                    onClick = onOpenGatePass,
                    leadingIcon = Icons.Default.Badge,
                    variant = GlassButtonVariant.Secondary,
                    modifier = Modifier.testTag("profile_records_open_gate_pass_btn")
                )
            }
        }

        // 4. Exam Seating & Admit Cards
        if (uiState.canViewExams) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_records_exams_card")
            ) {
                SectionHeader(
                    title = if (isHindi) "परीक्षा बैठक व प्रवेश पत्र" else "Exam Seating & Admit Card Info"
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (examSeatings.isEmpty() && examSchedulesForClass.isEmpty()) {
                    Text(
                        text = if (isHindi) "इस सत्र में अभी कोई परीक्षा कक्ष आवंटित नहीं है।" else "No exam seating allocation or schedule recorded for this student yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    examSeatings.take(5).forEach { (plan, alloc) ->
                        val examTitle = uiState.examSchedules.firstOrNull { it.id == plan.examId }?.title
                            ?: plan.examId
                        val liveRoom = uiState.examRooms.firstOrNull { it.id == alloc.roomId }
                        val roomLabel = when {
                            liveRoom != null -> liveRoom.roomName.ifBlank { alloc.roomName }
                            alloc.roomId.isNotBlank() && uiState.examRooms.isNotEmpty() ->
                                com.example.domain.EntityLookup.formatRemovedLabel(alloc.roomName.ifBlank { alloc.roomId })
                            else -> alloc.roomName
                        }
                        ProfileKeyValueRow(
                            label = "$examTitle Seating",
                            value = "Room: $roomLabel • Seat #${alloc.seatNumber}"
                        )
                    }
                    examSchedulesForClass.take(4).forEach { sch ->
                        val paperCount = sch.entries.count { it.className.equals(student.className, ignoreCase = true) }
                        ProfileKeyValueRow(
                            label = "${sch.title} (${sch.examType.englishLabel})",
                            value = "$paperCount subject dates scheduled"
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                GlassButton(
                    text = if (isHindi) "परीक्षा व प्रवेश पत्र खोलें" else "Open Exams & Admit Cards",
                    onClick = onOpenExams,
                    leadingIcon = Icons.Default.EventNote,
                    variant = GlassButtonVariant.Secondary,
                    modifier = Modifier.testTag("profile_records_open_exams_btn")
                )
            }
        }

        // 5. Birthday & Wishes Status
        if (uiState.canViewBirthdays) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_records_birthdays_card")
            ) {
                SectionHeader(
                    title = if (isHindi) "जन्मदिन व बधाई स्थिति" else "Birthday & Wishes Status"
                )
                Spacer(modifier = Modifier.height(6.dp))
                ProfileKeyValueRow(
                    label = if (isHindi) "जन्म तिथि (DOB)" else "Date of Birth",
                    value = student.dob.ifBlank { if (isHindi) "दर्ज नहीं" else "Not recorded" }
                )
                ProfileKeyValueRow(
                    label = if (isHindi) "जन्मदिन सूची स्थिति" else "Birthday List Status",
                    value = if (isExcludedFromBirthday) {
                        if (isHindi) "सूची से बाहर (Excluded)" else "Excluded from wishes"
                    } else {
                        if (isHindi) "सक्रिय (Included)" else "Included in wishes"
                    }
                )
                if (studentBirthdayWishes.isNotEmpty()) {
                    val lastWish = studentBirthdayWishes.first()
                    ProfileKeyValueRow(
                        label = if (isHindi) "अंतिम बधाई" else "Last Wish Sent",
                        value = "${lastWish.celebrationDateIso} by ${lastWish.wishedByName}"
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                GlassButton(
                    text = if (isHindi) "जन्मदिन मॉड्यूल खोलें" else "Open Birthdays",
                    onClick = onOpenBirthdays,
                    leadingIcon = Icons.Default.Cake,
                    variant = GlassButtonVariant.Secondary,
                    modifier = Modifier.testTag("profile_records_open_birthdays_btn")
                )
            }
        }

        // 6. Admission Enquiry Origin
        if (uiState.canViewEnquiry) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_records_enquiry_card")
            ) {
                SectionHeader(
                    title = if (isHindi) "प्रवेश पूछताछ स्रोत (Enquiry Origin)" else "Admission Enquiry Origin"
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (linkedEnquiries.isEmpty()) {
                    Text(
                        text = if (isHindi) "सीधा प्रवेश (कोई पूर्व पूछताछ रिकॉर्ड लिंक नहीं है)।" else "Direct admission (no linked admission enquiry record).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    linkedEnquiries.take(3).forEach { enq ->
                        ProfileKeyValueRow(
                            label = "Enquiry on ${enq.enquiryDateIso} (${enq.source})",
                            value = "Status: ${enq.status.englishLabel} • Class ${enq.classWanted}"
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                GlassButton(
                    text = if (isHindi) "प्रवेश पूछताछ खोलें" else "Open Admission Enquiries",
                    onClick = onOpenEnquiry,
                    leadingIcon = Icons.Default.ContactPhone,
                    variant = GlassButtonVariant.Secondary,
                    modifier = Modifier.testTag("profile_records_open_enquiry_btn")
                )
            }
        }

        // 7. Session & Promotion History
        if (uiState.canViewSessionPromotion || uiState.canViewStudentRegister) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_records_promotion_history_card")
            ) {
                SectionHeader(
                    title = if (isHindi) "सत्र व प्रमोशन इतिहास (${sessionHistory.size})" else "Session & Promotion History (${sessionHistory.size})"
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (sessionHistory.isEmpty()) {
                    Text(
                        text = if (isHindi) "केवल वर्तमान सत्र (${student.session}) में दर्ज।" else "Recorded in current session (${student.session}).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val visibleHistory = if (showAllHistory) sessionHistory else sessionHistory.take(5)
                    visibleHistory.forEach { entry ->
                        ProfileKeyValueRow(
                            label = "${entry.session} • Class ${entry.className}${if (entry.section.isNotBlank()) "-${entry.section}" else ""}",
                            value = entry.statusLabel +
                                if (entry.carriedForwardDueRs > 0) " • Carried Due ₹${entry.carriedForwardDueRs}" else ""
                        )
                    }
                    if (sessionHistory.size > 5) {
                        GlassButton(
                            text = if (showAllHistory) "Show less" else "See all (${sessionHistory.size})",
                            onClick = { showAllHistory = !showAllHistory },
                            variant = GlassButtonVariant.Text
                        )
                    }
                }
                if (uiState.canViewSessionPromotion) {
                    Spacer(modifier = Modifier.height(6.dp))
                    GlassButton(
                        text = if (isHindi) "सत्र व प्रमोशन खोलें" else "Open Session & Promotion",
                        onClick = onOpenSessionPromotion,
                        leadingIcon = Icons.Default.School,
                        variant = GlassButtonVariant.Secondary,
                        modifier = Modifier.testTag("profile_records_open_promotion_btn")
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileKeyValueRow(
    label: String,
    value: String,
    highlightWarning: Boolean = false
) {
    val appColors = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .weight(0.45f)
                .padding(end = 8.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = if (highlightWarning) appColors.warningMoneyDue else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.55f)
        )
    }
}
