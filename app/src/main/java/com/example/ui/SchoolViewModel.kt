package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AppDatabase
import com.example.data.ClassGroupEntity
import com.example.data.CoScholasticEntity
import com.example.data.FullBackupData
import com.example.data.LegacyBackupPayload
import com.example.data.LegacyImportTarget
import com.example.data.MarkEntity
import com.example.data.MarkUndoSnapshot
import com.example.data.ReportCardRepository
import com.example.data.SchoolClassEntity
import com.example.data.SchoolEntity
import com.example.data.SchoolSettingsEntity
import com.example.data.SchoolTemplateSource
import com.example.data.StudentEntity
import com.example.data.SubjectEntity
import com.example.data.TermInfoEntity
import com.example.data.cloud.CloudAuditLog
import com.example.data.cloud.CloudClassGroupItem
import com.example.data.cloud.CloudInviteCode
import com.example.data.cloud.CloudJoinRequest
import com.example.data.cloud.CloudMarkEditLog
import com.example.data.cloud.CloudMarkRecord
import com.example.data.cloud.CloudMember
import com.example.data.cloud.CloudOrganisation
import com.example.data.cloud.CloudPhase4Snapshot
import com.example.data.cloud.CloudSchoolAcademicSnapshot
import com.example.data.cloud.CloudSchoolClassItem
import com.example.data.cloud.CloudSchoolRecord
import com.example.data.cloud.CloudSchoolsSnapshot
import com.example.data.cloud.CloudTimetableSnapshot
import com.example.data.cloud.FirestoreProvider
import com.example.data.cloud.MigrationProgress
import com.example.data.cloud.NetworkConnectivityMonitor
import com.example.data.cloud.OfflinePrefsStore
import com.example.data.cloud.OrgAcademicRepository
import com.example.data.cloud.OrgCloudRepository
import com.example.data.cloud.CloudPhase6Snapshot
import com.example.data.cloud.CloudPhase7Snapshot
import com.example.data.cloud.CloudPhase8Snapshot
import com.example.data.cloud.CloudPhase9Snapshot
import com.example.data.cloud.CloudPhase10Snapshot
import com.example.data.cloud.CloudPhase11Snapshot
import com.example.data.cloud.CloudPhase12Snapshot
import com.example.data.cloud.CloudPhase14Snapshot
import com.example.data.cloud.CloudPhase18Snapshot
import com.example.data.cloud.CloudPhase19Snapshot
import com.example.data.cloud.CloudSavedRole
import com.example.data.cloud.CloudSignaturesSnapshot
import com.example.data.cloud.Phase4Repository
import com.example.data.cloud.Phase6Repository
import com.example.data.cloud.Phase7Repository
import com.example.data.cloud.Phase8Repository
import com.example.data.cloud.Phase9Repository
import com.example.data.cloud.Phase10Repository
import com.example.data.cloud.Phase11Repository
import com.example.data.cloud.Phase12Repository
import com.example.data.cloud.Phase14Repository
import com.example.data.cloud.Phase18Repository
import com.example.data.cloud.Phase19Repository
import com.example.data.cloud.SignatureRepository
import com.example.data.cloud.StableDocId
import com.example.data.cloud.TermAttendanceRecalcItem
import com.example.data.cloud.TimetableRepository
import com.example.domain.AdmissionEnquiryRecord
import com.example.domain.AppModule
import com.example.domain.CashBookAuditLogRecord
import com.example.domain.CashBookDayClosingRecord
import com.example.domain.CashBookEntryRecord
import com.example.domain.CashBookSettingsConfig
import com.example.domain.EnquirySettingsConfig
import com.example.domain.EntityLookup
import com.example.domain.ExamInvigilatorDutyRecord
import com.example.domain.ExamRoomRecord
import com.example.domain.ExamScheduleRecord
import com.example.domain.ExamSeatingRecord
import com.example.domain.Phase10AccessEvaluator
import com.example.domain.Phase11AccessEvaluator
import com.example.domain.Phase12AccessEvaluator
import com.example.domain.Phase13TodayHomeEngine
import com.example.domain.Phase14AccessEvaluator
import com.example.domain.BackupExportLogRecord
import com.example.domain.BackupReminderEngine
import com.example.domain.BackupReminderStatus
import com.example.domain.BulkImportLogRecord
import com.example.domain.PromotionRecord
import com.example.domain.SchoolClassOrderConfig
import com.example.domain.SessionTransitionRecord
import com.example.domain.TodayHomePermissions
import com.example.domain.TodayHomeSnapshot
import com.example.domain.SalaryAuditLogRecord
import com.example.domain.SalaryMonthLockRecord
import com.example.domain.SalaryMonthlyRecord
import com.example.domain.SalaryRuleConfig
import com.example.domain.SchoolCertificateRecord
import com.example.domain.StaffSalaryAdvanceRecord
import com.example.domain.StaffSalaryEngine
import com.example.domain.StaffSalaryProfileRecord
import com.example.domain.StockEngine
import com.example.domain.StockItemSummary
import com.example.domain.StockTransactionRecord
import com.example.domain.TransportRouteRecord
import com.example.domain.TransportSettingsConfig
import com.example.domain.TransportVehicleDocumentRecord
import com.example.domain.BirthdayOccurrenceItem
import com.example.domain.BirthdaySummaryBundle
import com.example.domain.BirthdayWishRecord
import com.example.domain.ClassDiaryEntryRecord
import com.example.domain.ClassDiaryHistoryRecord
import com.example.domain.DiaryMissingClassSection
import com.example.domain.Phase18AccessEvaluator
import com.example.domain.Phase18DiaryAndBirthdayEngine
import com.example.domain.SchoolBirthdayConfig
import com.example.domain.AuthorizedPickupPerson
import com.example.domain.GatePassRecord
import com.example.domain.ParentMeetingRecord
import com.example.domain.Phase19AccessEvaluator
import com.example.domain.Phase19RemarksPtmAndGateEngine
import com.example.domain.Phase19TodayGateSummary
import com.example.domain.SchoolRemarkCategoryConfig
import com.example.domain.StudentRemarkRecord
import com.example.domain.VisitorEntryRecord
import com.example.domain.ResolvedDocumentSignatures
import com.example.domain.SchoolSignaturePrintConfig
import com.example.domain.SchoolSignatureVersion
import com.example.domain.SignatureDocumentType
import com.example.domain.SignatureEngine
import com.example.domain.SignatureSlot
import com.example.domain.AssignmentWarning
import com.example.domain.AttendanceConflictNotice
import com.example.domain.AttendanceSummary
import com.example.domain.AuthorDisplayHelper
import com.example.domain.AutoGenerateConfig
import com.example.domain.AutoGenerateEngine
import com.example.domain.AutoGenerateProgress
import com.example.domain.AutoGenerateResult
import com.example.domain.ClassReportReadinessResult
import com.example.domain.ClassSectionAssignment
import com.example.domain.DayOfWeekCode
import com.example.domain.DefaultSchoolTemplate
import com.example.domain.DefaultSubjects
import com.example.domain.EntityDeletionAnalyzer
import com.example.domain.ExamType
import com.example.domain.LeaveReason
import com.example.domain.LeaveStatus
import com.example.domain.LocalPendingMarkEdit
import com.example.domain.LocalPendingPhase6Edit
import com.example.domain.LocalPendingTimetableEdit
import com.example.domain.MarkComponent
import com.example.domain.MarkConflictNotice
import com.example.domain.MarkValidationResult
import com.example.domain.MemberAccessProfile
import com.example.domain.MemberPermissions
import com.example.domain.MemberStatus
import com.example.domain.NameAliasResolver
import com.example.domain.NameAliasSet
import com.example.domain.OfflineSyncEngine
import com.example.domain.OrgAccessEvaluator
import com.example.domain.OrgRole
import com.example.domain.PendingMarksEngine
import com.example.domain.PendingMarksExamSummary
import com.example.domain.PendingMarksItem
import com.example.domain.Phase4Validator
import com.example.domain.Phase6ConflictNotice
import com.example.domain.Phase6DateUtils
import com.example.domain.Phase7AccessEvaluator
import com.example.domain.RenameTargetType
import com.example.domain.ReportCalculations
import com.example.domain.ReportReadinessEngine
import com.example.domain.ReportType
import com.example.domain.ResultAnalysisAccessEvaluator
import com.example.domain.ResultStatus
import com.example.domain.SchoolAcademicBundleForPending
import com.example.domain.SchoolPeriodStructure
import com.example.domain.ServerMarkObservation
import com.example.domain.SlipLayoutMode
import com.example.domain.StudentPerformanceReport
import com.example.domain.SubjectRule
import com.example.domain.SubstituteCandidate
import com.example.domain.SubstitutionEngine
import com.example.domain.SubstitutionNeedItem
import com.example.domain.SubstitutionRecord
import com.example.domain.SyncStatus
import com.example.domain.SyncUiState
import com.example.domain.TeacherAccessScope
import com.example.domain.TeacherAttendanceEngine
import com.example.domain.TeacherAttendanceRecord
import com.example.domain.TeacherAttendanceStatus
import com.example.domain.TeacherDailyAttendanceRow
import com.example.domain.TeacherLeaveRecord
import com.example.domain.TeacherMonthlyAttendanceSummaryRow
import com.example.domain.TeacherMyDayEngine
import com.example.domain.TeacherMyDaySummary
import com.example.domain.TeacherProfile
import com.example.domain.TeacherWorkloadReportRow
import com.example.domain.TeacherWorkloadSummary
import com.example.domain.TimetableCell
import com.example.domain.TimetableConflictNotice
import com.example.domain.TimetableEngine
import com.example.domain.TimetableHardConflict
import com.example.domain.TimetableUndoSnapshot
import com.example.domain.WorkloadReportEngine
import com.example.domain.WorkloadReportPeriodMode
import com.example.domain.DayCalendarStatus
import com.example.domain.EffectiveTermAttendance
import com.example.domain.LowAttendanceStudentRow
import com.example.domain.SchoolCalendarConfig
import com.example.domain.SchoolCalendarEngine
import com.example.domain.SchoolTodayAttendanceSummary
import com.example.domain.SectionDailyAttendanceStatus
import com.example.domain.StudentAttendanceAccessEvaluator
import com.example.domain.StudentAttendanceEditLog
import com.example.domain.StudentAttendanceEngine
import com.example.domain.StudentAttendanceEntry
import com.example.domain.StudentAttendanceSheet
import com.example.domain.StudentAttendanceStatus
import com.example.domain.StudentRangeAttendanceSummaryRow
import com.example.domain.StudentTermAttendanceComputation
import com.example.domain.WorkingDayExceptionEntry
import com.example.domain.FeeAuditLogRecord
import com.example.domain.FeeCollectionEngine
import com.example.domain.FeeMessageSentLog
import com.example.domain.FeeReceiptRecord
import com.example.domain.FeeStructureConfig
import com.example.domain.HomeDailyPermissions
import com.example.domain.HomeDailyWorkEngine
import com.example.domain.HomeDailyWorkSnapshot
import com.example.domain.Phase9AccessEvaluator
import com.example.domain.SchoolNoticeRecord
import com.example.domain.StudentFeeAccountSummary
import com.example.domain.StudentFeeOverride
import com.example.util.BackupAndCsvManager
import com.example.util.ClassTimetablePrintBundle
import com.example.util.DailyAttendancePdfBundle
import com.example.util.LowAttendancePdfBundle
import com.example.util.MarksCsvIssue
import com.example.util.MasterClassSectionRow
import com.example.util.MasterTimetablePrintBundle
import com.example.util.MonthlyRegisterPdfBundle
import com.example.util.OperationType
import com.example.util.ParsedBackupResult
import com.example.util.PdfExportHelper
import com.example.util.PdfReportGenerator
import com.example.util.StudentAttendancePdfGenerator
import com.example.util.StudentReportBundle
import com.example.util.StudentSummaryRangePdfBundle
import com.example.util.SubstitutionPdfGenerator
import com.example.util.SubstitutionSlipPrintBundle
import com.example.util.TeacherAttendanceMonthlyPrintBundle
import com.example.util.TeacherAttendancePdfGenerator
import com.example.util.TeacherTimetablePrintBundle
import com.example.util.TimetablePdfGenerator
import com.example.util.TimetablePrintOrientation
import com.example.util.WorkloadReportPdfGenerator
import com.example.util.WorkloadReportPrintBundle
import com.example.util.MembersActionErrorDialogState
import com.example.util.buildMembersActionErrorDialogState
import com.example.util.buildSyncErrorDetails
import com.example.util.friendlyFirestoreErrorMessage
import com.example.util.handleFirestoreError
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

// State models and SchoolUiState moved to SchoolUiState.kt & SchoolUiStateExtensions.kt (pure restructure, zero API change).


@OptIn(ExperimentalCoroutinesApi::class)
class SchoolViewModel(
    internal val appContext: Application,
    val orgId: String,
    internal val currentUserId: String,
    internal val orgRepo: OrgCloudRepository,
    internal val academicRepo: OrgAcademicRepository,
    internal val phase4Repo: Phase4Repository,
    internal val timetableRepo: TimetableRepository,
    internal val phase6Repo: Phase6Repository,
    internal val phase7Repo: Phase7Repository,
    internal val phase8Repo: Phase8Repository,
    internal val localRepo: ReportCardRepository,
    internal val connectivityMonitor: NetworkConnectivityMonitor,
    internal val offlinePrefs: OfflinePrefsStore,
    internal val phase9Repo: Phase9Repository = Phase9Repository(orgRepo),
    internal val phase10Repo: Phase10Repository = Phase10Repository(orgRepo),
    internal val phase11Repo: Phase11Repository = Phase11Repository(orgRepo),
    internal val phase12Repo: Phase12Repository = Phase12Repository(orgRepo),
    internal val phase14Repo: Phase14Repository = Phase14Repository(orgRepo),
    internal val phase18Repo: Phase18Repository = Phase18Repository(orgRepo),
    internal val phase19Repo: Phase19Repository = Phase19Repository(orgRepo),
    internal val signatureRepo: SignatureRepository = SignatureRepository(orgRepo),
    private val startCloudObservers: Boolean = true,
    initialUiStateForTest: SchoolUiState? = null
) : ViewModel() {

    private val _testUiStateOverride = MutableStateFlow(initialUiStateForTest)

    internal fun setUiStateForTest(state: SchoolUiState?) {
        _testUiStateOverride.value = state
    }

    internal val _filter = MutableStateFlow(FilterSelection())
    internal val _lastUndo = MutableStateFlow<MarkUndoSnapshot?>(null)
    internal val _isInitialized = MutableStateFlow(false)
    internal val _membershipRevoked = MutableStateFlow(false)
    internal val _markConflicts = MutableStateFlow<List<MarkConflictNotice>>(emptyList())
    internal val _timetableConflicts = MutableStateFlow<List<TimetableConflictNotice>>(emptyList())
    internal val _phase6Conflicts = MutableStateFlow<List<Phase6ConflictNotice>>(emptyList())
    internal val _observerRestartTick = MutableStateFlow(0)

    internal val _propagationState = MutableStateFlow(PropagationProgressState())
    val propagationState: StateFlow<PropagationProgressState> = _propagationState.asStateFlow()

    internal fun currentMarksByDocId(): Map<String, CloudMarkRecord> =
        _academicSnapshot.value.marks.associateBy { it.docId }

    internal val _pdfState = MutableStateFlow(PdfPreviewState())
    val pdfState: StateFlow<PdfPreviewState> = _pdfState.asStateFlow()

    internal val _timetablePdfState = MutableStateFlow(TimetablePdfPreviewState())
    val timetablePdfState: StateFlow<TimetablePdfPreviewState> = _timetablePdfState.asStateFlow()

    internal val _autoGenerateProgress = MutableStateFlow(AutoGenerateProgress())
    val autoGenerateProgress: StateFlow<AutoGenerateProgress> = _autoGenerateProgress.asStateFlow()

    internal val _autoGenerateResult = MutableStateFlow<AutoGenerateResult?>(null)
    val autoGenerateResult: StateFlow<AutoGenerateResult?> = _autoGenerateResult.asStateFlow()

    internal var autoGenerateJob: Job? = null
    internal val autoGenerateCancelFlag = AtomicBoolean(false)

    private val _snackbar = MutableSharedFlow<String>(extraBufferCapacity = 12)
    val snackbar: SharedFlow<String> = _snackbar.asSharedFlow()

    internal val _pendingImportBackup = MutableStateFlow<FullBackupData?>(null)
    val pendingImportBackup: StateFlow<FullBackupData?> = _pendingImportBackup.asStateFlow()

    internal val _pendingLegacyBackup = MutableStateFlow<LegacyBackupPayload?>(null)
    val pendingLegacyBackup: StateFlow<LegacyBackupPayload?> = _pendingLegacyBackup.asStateFlow()

    internal val _pendingMarksCsvImport = MutableStateFlow<MarksCsvImportPreview?>(null)
    val pendingMarksCsvImport: StateFlow<MarksCsvImportPreview?> = _pendingMarksCsvImport.asStateFlow()

    internal val _migrationProgress = MutableStateFlow(MigrationProgress())
    val migrationProgress: StateFlow<MigrationProgress> = _migrationProgress.asStateFlow()

    internal val _deleteOrgBackupExported = MutableStateFlow(false)
    val deleteOrgBackupExported: StateFlow<Boolean> = _deleteOrgBackupExported.asStateFlow()

    internal val _deleteOrgState = MutableStateFlow(DeleteOrgUiState())
    val deleteOrgState: StateFlow<DeleteOrgUiState> = _deleteOrgState.asStateFlow()

    internal val _membersActionErrorDialog = MutableStateFlow<MembersActionErrorDialogState?>(null)
    val membersActionErrorDialog: StateFlow<MembersActionErrorDialogState?> = _membersActionErrorDialog.asStateFlow()

    fun showMembersActionErrorDialog(dialog: MembersActionErrorDialogState) {
        _membersActionErrorDialog.value = dialog
    }

    fun dismissMembersActionErrorDialog() {
        _membersActionErrorDialog.value = null
        _testUiStateOverride.value = _testUiStateOverride.value?.copy(membersActionErrorDialog = null)
    }

    internal val _orgState = MutableStateFlow<CloudOrganisation?>(null)
    internal val _ownMember = MutableStateFlow<CloudMember?>(null)
    internal val _schoolsSnapshot = MutableStateFlow(CloudSchoolsSnapshot())
    internal val _academicSnapshot = MutableStateFlow(CloudSchoolAcademicSnapshot())
    internal val _phase4Snapshot = MutableStateFlow(CloudPhase4Snapshot())
    internal val _timetableSnapshot = MutableStateFlow(CloudTimetableSnapshot())
    internal val _phase6Snapshot = MutableStateFlow(CloudPhase6Snapshot())
    internal val _phase7Snapshot = MutableStateFlow(CloudPhase7Snapshot())
    internal val _phase8Snapshot = MutableStateFlow(CloudPhase8Snapshot())
    internal val _phase9Snapshot = MutableStateFlow(CloudPhase9Snapshot())
    internal val _phase10Snapshot = MutableStateFlow(CloudPhase10Snapshot())
    internal val _phase11Snapshot = MutableStateFlow(CloudPhase11Snapshot())
    internal val _phase12Snapshot = MutableStateFlow(CloudPhase12Snapshot())
    internal val _phase14Snapshot = MutableStateFlow(CloudPhase14Snapshot())
    internal val _phase18Snapshot = MutableStateFlow(CloudPhase18Snapshot())
    internal val _phase19Snapshot = MutableStateFlow(CloudPhase19Snapshot())
    internal val _signaturesSnapshot = MutableStateFlow(CloudSignaturesSnapshot())
    internal val _reportPrintSignaturesOverride = MutableStateFlow<Boolean?>(null)
    val reportPrintSignaturesOverride: StateFlow<Boolean?> = _reportPrintSignaturesOverride.asStateFlow()

    fun setReportPrintSignaturesOverride(enabled: Boolean?) {
        _reportPrintSignaturesOverride.value = enabled
    }

    internal val _phase10HindiLabels = MutableStateFlow(offlinePrefs.getHindiLabelsEnabled(true))
    internal val _firstTimeGuideSkipped = MutableStateFlow(offlinePrefs.isFirstTimeGuideSkipped(currentUserId, orgId))
    internal val _attendanceConflicts = MutableStateFlow<List<AttendanceConflictNotice>>(emptyList())
    internal val _multiSchoolPendingBundles = MutableStateFlow<List<SchoolAcademicBundleForPending>>(emptyList())
    internal val _orgMembers = MutableStateFlow<List<CloudMember>>(emptyList())
    internal val _joinRequests = MutableStateFlow<List<CloudJoinRequest>>(emptyList())
    internal val _inviteCodes = MutableStateFlow<List<CloudInviteCode>>(emptyList())
    internal val _savedRoles = MutableStateFlow<List<CloudSavedRole>>(emptyList())
    internal val _auditLogs = MutableStateFlow<List<CloudAuditLog>>(emptyList())
    internal val _deletedUserUids = MutableStateFlow<Set<String>>(emptySet())
    internal val _isOnline = MutableStateFlow(connectivityMonitor.isCurrentlyOnline())

    // Phase 16A/16B: Ads with Ad-Free Time & School Subscription (isolated StateFlows; zero disruption to SchoolUiState)
    internal val _remoteAdsConfig = MutableStateFlow(com.example.domain.RemoteAdsConfig())
    internal val _serverClockOffsetMs = MutableStateFlow(offlinePrefs.getLastKnownServerOffsetMs())
    internal val _adsClockTickMs = MutableStateFlow(System.currentTimeMillis())
    internal val _localRewardedState = MutableStateFlow(offlinePrefs.loadCachedRewardedAdFreeState(currentUserId, orgId))
    internal val _interstitialFreqState = MutableStateFlow(offlinePrefs.loadInterstitialFrequencyState())
    internal val _debugSubSimulation = MutableStateFlow(
        if (com.example.BuildConfig.DEBUG) offlinePrefs.getDebugSubscriptionSimulation()
        else com.example.domain.DebugSubscriptionSimulation.FOLLOW_SERVER
    )
    internal val _debugBypassInstallGrace = MutableStateFlow(
        if (com.example.BuildConfig.DEBUG) offlinePrefs.getDebugBypassInstallGrace() else false
    )
    internal val _dismissedLapsedNoticeMarkerMs = MutableStateFlow(
        offlinePrefs.getDismissedLapsedNoticeMarker(orgId)
    )
    val dismissedLapsedNoticeMarkerMs: StateFlow<Long> = _dismissedLapsedNoticeMarkerMs.asStateFlow()

    internal val _billingUiState = MutableStateFlow(
        com.example.domain.PlayBillingUiSnapshot(
            hasQueuedOfflineVerification = offlinePrefs.loadPendingPurchaseVerifications(orgId).isNotEmpty()
        )
    )
    val billingUiState: StateFlow<com.example.domain.PlayBillingUiSnapshot> = _billingUiState.asStateFlow()
    internal var playBillingManager: com.example.billing.Phase16PlayBillingManager? = null
    internal var lastSelectedBasePlanId: String = ""

    private val _phase16ControlFlow = combine(
        _remoteAdsConfig,
        _serverClockOffsetMs,
        _adsClockTickMs,
        _debugSubSimulation,
        _debugBypassInstallGrace
    ) { remoteCfg, offsetMs, tickMs, debugSim, debugBypass ->
        Phase16ControlSnapshot(remoteCfg, offsetMs, tickMs, debugSim, debugBypass)
    }

    private val _phase16SdkFlow = combine(
        com.example.ads.Phase16AdMobController.canRequestAds,
        com.example.ads.Phase16AdMobController.isPrivacyOptionsRequired,
        com.example.ads.Phase16AdMobController.isRewardedLoading,
        _localRewardedState,
        _interstitialFreqState
    ) { canReq, privacyReq, rewardedLoading, localRewarded, interstitialFreq ->
        Phase16SdkSnapshot(canReq, privacyReq, rewardedLoading, localRewarded, interstitialFreq)
    }

    val adsUiState: StateFlow<Phase16AdsUiState> = combine(
        _orgState,
        _ownMember,
        _isOnline,
        _phase16ControlFlow,
        _phase16SdkFlow
    ) { org, member, online, ctrl, sdk ->
        val unitIds = com.example.ads.AdMobRequestFactory.currentBuildUnitIds()
        val serverNow = com.example.domain.Phase16AdsPolicyEngine.serverNowMs(ctrl.tickMs, ctrl.offsetMs)
        val firstInstallMs = offlinePrefs.getOrInitFirstInstallMs(serverNow)
        val baseSub = org?.subscription?.toDomain() ?: offlinePrefs.getCachedOrgSubscription(orgId)
        val effectiveSub = com.example.domain.Phase16AdsPolicyEngine.resolveEffectiveSubscription(
            orgSubscription = baseSub,
            isDebugBuild = com.example.BuildConfig.DEBUG,
            debugSimulation = ctrl.debugSim
        )
        val cloudRewarded = member?.toRewardedAdFreeState() ?: com.example.domain.RewardedAdFreeState.EMPTY
        val mergedRewarded = com.example.domain.RewardedLadderEngine.mergeMonotonic(sdk.localRewarded, cloudRewarded)
        Phase16AdsUiState(
            orgSubscription = baseSub,
            effectiveSubscription = effectiveSub,
            rewardedState = mergedRewarded,
            remoteConfig = ctrl.remoteCfg,
            unitIds = unitIds,
            interstitialFrequency = sdk.interstitialFreq,
            isOnline = online,
            firstInstallServerMs = firstInstallMs,
            serverNowMs = serverNow,
            canRequestAdsFromConsent = sdk.canReq,
            isPrivacyOptionsRequired = sdk.privacyReq,
            isRewardedLoading = sdk.rewardedLoading,
            debugSimulation = if (com.example.BuildConfig.DEBUG) ctrl.debugSim else com.example.domain.DebugSubscriptionSimulation.FOLLOW_SERVER,
            debugBypassInstallGrace = com.example.BuildConfig.DEBUG && ctrl.debugBypass
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = Phase16AdsUiState(isOnline = connectivityMonitor.isCurrentlyOnline())
    )

    // In-memory lookups from stable Long IDs back to Firestore doc IDs
    internal var schoolRecordsByLongId: Map<Long, CloudSchoolRecord> = emptyMap()
    internal var studentDocIdByLongId: Map<Long, Pair<String, StudentEntity>> = emptyMap()
    internal var existingMarkValuesByDocId: Map<String, String> = emptyMap()
    internal var existingMarkDocIds: Set<String> = emptySet()
    internal var existingCoDocIds: Set<String> = emptySet()
    internal var existingTermInfoDocIds: Set<String> = emptySet()
    internal var sessionInitializedFromOrg = false
    internal var seenActiveMemberOnce = false
    internal var previousConfirmedProfile: MemberAccessProfile? = null
    internal var isResettingCache = false
    internal var lastSyncedScopeSignature: String = ""

    private val coreCloudFlow = combine(
        _orgState,
        _ownMember,
        _schoolsSnapshot,
        _academicSnapshot,
        _isOnline
    ) { org, member, schoolsSnap, academicSnap, online ->
        CloudCoreBundle(org, member, schoolsSnap, academicSnap, online)
    }

    private val combinedSyncErrorFlow = combine(
        combine(academicRepo.syncError, phase4Repo.syncError, timetableRepo.syncError) { a, b, c -> a ?: b ?: c },
        combine(phase6Repo.syncError, phase7Repo.syncError, phase8Repo.syncError, phase18Repo.syncError, phase19Repo.syncError) { d, e, f, p18, p19 -> d ?: e ?: f ?: p18 ?: p19 },
        combine(phase9Repo.syncError, phase10Repo.syncError, phase11Repo.syncError, phase12Repo.syncError, phase14Repo.syncError) { p9, p10, p11, p12, p14 -> p9 ?: p10 ?: p11 ?: p12 ?: p14 },
        signatureRepo.syncError
    ) { left, right, p914Err, sigErr -> left ?: right ?: p914Err ?: sigErr }

    private val phase4To6Flow = combine(
        _phase4Snapshot,
        _timetableSnapshot,
        _timetableConflicts,
        _phase6Snapshot,
        _phase6Conflicts
    ) { p4, tt, ttConflicts, p6, p6Conflicts ->
        Phase4And5Bundle(p4, tt, ttConflicts, p6, p6Conflicts)
    }

    private val phase12And14Flow = combine(
        _phase12Snapshot,
        _phase14Snapshot,
        _phase18Snapshot,
        _phase19Snapshot,
        _signaturesSnapshot
    ) { p12, p14, p18, p19, sigs -> Phase12To19Quad(p12, p14, p18, p19, sigs) }

    private val phase10And11Flow = combine(
        _phase10Snapshot,
        _phase11Snapshot,
        phase12And14Flow,
        _phase10HindiLabels,
        _firstTimeGuideSkipped
    ) { p10, p11, p1219, hindiLabels, guideSkipped ->
        Phase10To12Slice(p10, p11, p1219.phase12, p1219.phase14, p1219.phase18, p1219.phase19, p1219.signatures, hindiLabels, guideSkipped)
    }

    private val phase8To10Flow = combine(
        _phase8Snapshot,
        _attendanceConflicts,
        _phase9Snapshot,
        phase10And11Flow
    ) { p8, attConflicts, p9, p1012 ->
        Phase8To10Bundle(p8, attConflicts, p9, p1012.phase10, p1012.phase11, p1012.phase12, p1012.phase14, p1012.phase18, p1012.phase19, p1012.signatures, p1012.phase10HindiLabels, p1012.firstTimeGuideSkipped)
    }

    private val phase4To8Flow = combine(
        phase4To6Flow,
        _phase7Snapshot,
        _multiSchoolPendingBundles,
        phase8To10Flow
    ) { p46, p7, pendingBundles, p810 ->
        Phase7And8Bundle(
            p46 = p46,
            phase7 = p7,
            multiSchoolPendingBundles = pendingBundles,
            phase8 = p810.phase8,
            attendanceConflicts = p810.attendanceConflicts,
            phase9 = p810.phase9,
            phase10 = p810.phase10,
            phase11 = p810.phase11,
            phase12 = p810.phase12,
            phase14 = p810.phase14,
            phase18 = p810.phase18,
            phase19 = p810.phase19,
            signatures = p810.signatures,
            phase10HindiLabels = p810.phase10HindiLabels,
            firstTimeGuideSkipped = p810.firstTimeGuideSkipped
        )
    }

    private val syncExtrasFlow = combine(
        combine(combinedSyncErrorFlow, academicRepo.lastSyncedAtMs) { err, ts -> err to ts },
        _markConflicts,
        _isInitialized,
        _membershipRevoked,
        _deletedUserUids
    ) { errTs, conflicts, init, rev, deletedUids ->
        SyncExtrasBundle(errTs.first, errTs.second, conflicts, init, rev, deletedUids)
    }

    private val adminCollectionsFlow = combine(
        _orgMembers,
        _joinRequests,
        combine(_inviteCodes, _savedRoles) { invites, roles -> invites to roles },
        _auditLogs,
        phase4To8Flow
    ) { members, reqs, invitesAndRoles, logs, p78 ->
        AdminAndPhase4Bundle(
            members = members,
            joinRequests = reqs,
            inviteCodes = invitesAndRoles.first,
            savedRoles = invitesAndRoles.second,
            auditLogs = logs,
            phase4 = p78.p46.phase4,
            timetable = p78.p46.timetable,
            timetableConflicts = p78.p46.timetableConflicts,
            phase6 = p78.p46.phase6,
            phase6Conflicts = p78.p46.phase6Conflicts,
            phase7 = p78.phase7,
            multiSchoolPendingBundles = p78.multiSchoolPendingBundles,
            phase8 = p78.phase8,
            attendanceConflicts = p78.attendanceConflicts,
            phase9 = p78.phase9,
            phase10 = p78.phase10,
            phase11 = p78.phase11,
            phase12 = p78.phase12,
            phase14 = p78.phase14,
            phase18 = p78.phase18,
            phase19 = p78.phase19,
            signatures = p78.signatures,
            phase10HindiLabels = p78.phase10HindiLabels,
            firstTimeGuideSkipped = p78.firstTimeGuideSkipped
        )
    }

    private val computedUiStateFlow = combine(
        coreCloudFlow,
        adminCollectionsFlow,
        _filter,
        _lastUndo,
        syncExtrasFlow
    ) { core, admin, filter, undo, extras ->
        val schoolsRecords = core.schoolsSnap.schools
        val schools = schoolsRecords.map { it.toSchoolEntity() }
        val groups = schoolsRecords.flatMap { it.toClassGroupEntities() }
        val classes = schoolsRecords.flatMap { it.toSchoolClassEntities() }
        val subjects = schoolsRecords.flatMap { it.toSubjectEntities() }
        val settings = core.org?.settings?.toEntity() ?: SchoolSettingsEntity()

        val resolvedSchool = schools.firstOrNull { it.id == filter.schoolId }
            ?: schools.firstOrNull { it.active }
            ?: schools.firstOrNull()
        val resolvedSchoolId = resolvedSchool?.id ?: filter.schoolId

        val classesForResolved = classes
            .filter { it.schoolId == resolvedSchoolId }
            .sortedBy { it.sortOrder }
        val resolvedClassName = classesForResolved
            .firstOrNull { it.name.equals(filter.className, ignoreCase = true) }?.name
            ?: classesForResolved.firstOrNull()?.name
            ?: filter.className

        val students = core.academicSnap.students.map { it.entity }
        val marks = core.academicSnap.marks.map { it.entity }
        val coScholastic = core.academicSnap.coScholastic.map { it.entity }
        val termInfos = core.academicSnap.termInfos.map { it.entity }
        val totalPendingCount = core.schoolsSnap.pendingWriteCount +
            core.academicSnap.pendingWriteCount +
            admin.phase4.pendingWriteCount +
            admin.timetable.pendingWriteCount +
            admin.phase6.pendingWriteCount +
            admin.phase7.pendingWriteCount +
            admin.phase8.pendingWriteCount +
            admin.phase9.pendingWriteCount +
            admin.phase10.pendingWriteCount +
            admin.phase11.pendingWriteCount +
            admin.phase12.pendingWriteCount +
            admin.phase14.pendingWriteCount +
            admin.phase18.pendingWriteCount +
            admin.phase19.pendingWriteCount +
            admin.signatures.pendingWriteCount

        val syncUi = OfflineSyncEngine.computeSyncUiState(
            isOnline = core.isOnline,
            pendingCount = totalPendingCount,
            syncErrorMessage = extras.syncError,
            lastSyncedAtMs = extras.lastSyncedAtMs
        )

        SchoolUiState(
            isInitialized = extras.isInitialized,
            schools = schools,
            classGroups = groups,
            schoolClasses = classes,
            settings = settings,
            filter = filter.copy(
                schoolId = resolvedSchoolId,
                className = resolvedClassName
            ),
            subjects = subjects,
            allStudents = students,
            allMarks = marks,
            allCoScholastic = coScholastic,
            allTermInfos = termInfos,
            sampleStudentCount = students.count { it.isSample },
            legacyMarksCount = marks.count { it.componentKey !in MarkComponent.validKeys },
            lastMarkUndo = undo,
            activeOrg = core.org,
            currentMember = core.member,
            orgMembers = admin.members,
            joinRequests = admin.joinRequests,
            inviteCodes = admin.inviteCodes,
            savedRoles = admin.savedRoles,
            auditLogs = admin.auditLogs,
            syncStatus = syncUi.status,
            syncUiState = syncUi,
            isOnline = core.isOnline,
            markEditLogs = core.academicSnap.markEditLogs,
            markConflicts = extras.conflicts,
            membershipRevoked = extras.membershipRevoked,
            schoolDocIdByLongId = schoolsRecords.associate { it.stableId to it.docId },
            teachers = admin.phase4.teachers,
            periodStructuresBySchool = admin.phase4.periodStructuresBySchool,
            classAssignments = admin.phase4.classAssignments,
            subjectRules = admin.phase4.subjectRules,
            timetableCells = admin.timetable.cells,
            timetableLayoutsBySchool = admin.timetable.layoutsBySchool,
            timetableConflicts = admin.timetableConflicts,
            teacherLeaves = admin.phase6.leaves,
            substitutions = admin.phase6.substitutions,
            undoSnapshots = admin.phase6.undoSnapshots,
            ownLinkedTeacher = admin.phase6.ownLinkedTeacher ?: admin.phase7.ownLinkedTeacherProfile,
            phase6Conflicts = admin.phase6Conflicts,
            ownTeacherScope = admin.phase7.ownTeacherScope,
            allTeacherScopes = admin.phase7.allTeacherScopes,
            teacherAttendanceRecords = admin.phase7.teacherAttendanceRecords,
            multiSchoolPendingBundles = admin.multiSchoolPendingBundles,
            schoolRecordsByDocId = schoolsRecords.associateBy { it.docId },
            schoolCalendars = admin.phase8.schoolCalendars,
            studentAttendanceSheets = admin.phase8.studentAttendanceSheets,
            studentAttendanceEditLogs = admin.phase8.attendanceEditLogs,
            attendanceConflictNotices = admin.attendanceConflicts,
            termInfoManualOverrideByStudentTerm = core.academicSnap.termInfos.associate {
                (it.entity.studentId to it.entity.termNo) to it.attendanceManualOverride
            },
            studentDocIdByLongId = core.academicSnap.students.associate { it.entity.id to it.docId },
            feeStructures = admin.phase9.feeStructures,
            studentFeeOverrides = admin.phase9.studentFeeOverrides,
            feeReceipts = admin.phase9.feeReceipts,
            feeMessageSentLogs = admin.phase9.messageSentLogs,
            schoolNotices = admin.phase9.schoolNotices,
            feeAuditLogs = admin.phase9.feeAuditLogs,
            deviceNodeCode = offlinePrefs.getOrCreateDeviceNodeCode(currentUserId),
            schoolCertificates = admin.phase10.certificates,
            cashBookSettingsList = admin.phase10.cashBookSettings,
            cashBookEntries = StaffSalaryEngine.mergeCashBookEntriesWithPaidSalaries(
                schoolId = "",
                cashBookEntries = (admin.phase10.cashBookEntries + admin.phase11.transportCashBookEntries).distinctBy { it.id },
                salaryRecords = admin.phase12.salaryMonthlyRecords
            ),
            cashBookDayClosings = admin.phase10.cashBookDayClosings,
            cashBookAuditLogs = (admin.phase10.cashBookAuditLogs + admin.phase11.transportCashBookAuditLogs)
                .distinctBy { it.id }
                .sortedByDescending { it.clientCreatedAtMs },
            cashBookFeeReceipts = admin.phase10.cashBookFeeReceipts,
            admissionEnquiries = admin.phase10.enquiries,
            enquirySettingsList = admin.phase10.enquirySettings,
            phase10HindiLabels = admin.phase10HindiLabels,
            examSchedules = admin.phase11.examSchedules,
            examRooms = admin.phase11.examRooms,
            examSeatings = admin.phase11.examSeatings,
            examDuties = admin.phase11.examDuties,
            stockTransactions = admin.phase11.stockTransactions,
            transportRoutes = admin.phase11.transportRoutes,
            transportVehicleDocuments = admin.phase11.transportVehicleDocuments,
            transportSettingsList = admin.phase11.transportSettings,
            transportCashBookEntries = admin.phase11.transportCashBookEntries,
            transportCashBookAuditLogs = admin.phase11.transportCashBookAuditLogs,
            phase11FeeStructures = admin.phase11.sharedFeeStructures,
            phase11FeeReceipts = admin.phase11.sharedFeeReceipts,
            phase11FeeOverrides = admin.phase11.sharedFeeOverrides,
            phase11Teachers = admin.phase11.sharedTeachers,
            phase11TeacherLeaves = admin.phase11.sharedTeacherLeaves,
            salaryRuleConfigs = admin.phase12.salaryRuleConfigs,
            staffSalaryProfiles = admin.phase12.staffSalaryProfiles,
            salaryMonthlyRecords = admin.phase12.salaryMonthlyRecords,
            staffSalaryAdvances = admin.phase12.staffSalaryAdvances,
            salaryMonthLocks = admin.phase12.salaryMonthLocks,
            salaryAuditLogs = admin.phase12.salaryAuditLogs,
            ownTeacherSalarySlips = admin.phase12.ownTeacherSalarySlips,
            phase12Teachers = admin.phase12.sharedTeachers,
            phase12TeacherAttendance = admin.phase12.sharedTeacherAttendance,
            phase12TeacherLeaves = admin.phase12.sharedTeacherLeaves,
            isFirstTimeGuideSkipped = admin.firstTimeGuideSkipped,
            schoolClassOrders = admin.phase14.schoolClassOrders,
            sessionTransitions = admin.phase14.sessionTransitions,
            promotionRecords = admin.phase14.promotionRecords,
            bulkImportLogs = admin.phase14.bulkImportLogs,
            backupExportLogs = admin.phase14.backupExportLogs,
            phase14FeeStructures = admin.phase14.sharedFeeStructures,
            phase14FeeOverrides = admin.phase14.sharedFeeOverrides,
            phase14FeeReceipts = admin.phase14.sharedFeeReceipts,
            phase14SchoolCalendars = admin.phase14.sharedSchoolCalendars,
            deletedUserUids = extras.deletedUserUids,
            classDiaryEntries = admin.phase18.classDiaryEntries,
            classDiaryHistory = admin.phase18.classDiaryHistory,
            schoolBirthdayConfigs = admin.phase18.schoolBirthdayConfigs,
            birthdayWishes = admin.phase18.birthdayWishes,
            studentRemarks = admin.phase19.studentRemarks,
            remarkCategoryConfigs = admin.phase19.remarkCategoryConfigs,
            parentMeetings = admin.phase19.parentMeetings,
            authorizedPickups = admin.phase19.authorizedPickups,
            gatePasses = admin.phase19.gatePasses,
            visitorEntries = admin.phase19.visitorEntries,
            schoolSignatures = admin.signatures.signatures,
            schoolSignaturePrintConfigs = admin.signatures.printConfigs
        )
    }

    val uiState: StateFlow<SchoolUiState> = combine(
        computedUiStateFlow,
        _testUiStateOverride,
        _membersActionErrorDialog
    ) { computed, override, errDialog ->
        val base = override ?: computed
        if (errDialog != null) base.copy(membersActionErrorDialog = errDialog) else base
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = initialUiStateForTest ?: SchoolUiState()
    )

    init {
        if (startCloudObservers) {
            startObservers()
        }
    }

    // Observers, conflict evaluators, cache-reset handlers, and sync controls moved to SchoolViewModelObservers.kt.


    internal fun emitMessage(message: String) {
        _snackbar.tryEmit(message)
    }

    internal fun activeSchoolRecord(schoolId: Long = uiState.value.activeSchool.id): CloudSchoolRecord? =
        schoolRecordsByLongId[schoolId]

    // Schools/Classes, Students/Marks, and Members/Org actions moved to
    // SchoolViewModelSchoolsAndClasses.kt, SchoolViewModelStudentsAndMarks.kt, and SchoolViewModelMembersAndOrg.kt.

    // Reports/Backup, Timetable/Leaves, and Attendance/Workload actions moved to
    // SchoolViewModelReportsAndBackup.kt, SchoolViewModelTimetableAndLeaves.kt, and SchoolViewModelAttendanceAndWorkload.kt.


    // Phase 16A/16B ads and Google Play subscription billing actions moved to SchoolViewModelAdsAndBilling.kt.


    override fun onCleared() {
        playBillingManager?.destroy()
        playBillingManager = null
        super.onCleared()
    }

    companion object {
        fun provideFactory(
            appContext: Application,
            orgId: String,
            currentUserId: String,
            orgRepo: OrgCloudRepository,
            academicRepo: OrgAcademicRepository,
            phase4Repo: Phase4Repository,
            timetableRepo: TimetableRepository,
            phase6Repo: Phase6Repository,
            phase7Repo: Phase7Repository,
            phase8Repo: Phase8Repository,
            localRepo: ReportCardRepository,
            connectivityMonitor: NetworkConnectivityMonitor,
            offlinePrefs: OfflinePrefsStore
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SchoolViewModel(
                    appContext = appContext,
                    orgId = orgId,
                    currentUserId = currentUserId,
                    orgRepo = orgRepo,
                    academicRepo = academicRepo,
                    phase4Repo = phase4Repo,
                    timetableRepo = timetableRepo,
                    phase6Repo = phase6Repo,
                    phase7Repo = phase7Repo,
                    phase8Repo = phase8Repo,
                    localRepo = localRepo,
                    connectivityMonitor = connectivityMonitor,
                    offlinePrefs = offlinePrefs
                )
            }
        }
    }
}

private data class Phase4And5Bundle(
    val phase4: CloudPhase4Snapshot,
    val timetable: CloudTimetableSnapshot,
    val timetableConflicts: List<TimetableConflictNotice>,
    val phase6: CloudPhase6Snapshot,
    val phase6Conflicts: List<Phase6ConflictNotice>
)

private data class Phase12To19Quad(
    val phase12: CloudPhase12Snapshot,
    val phase14: CloudPhase14Snapshot,
    val phase18: CloudPhase18Snapshot,
    val phase19: CloudPhase19Snapshot,
    val signatures: CloudSignaturesSnapshot
)

private data class Phase10To12Slice(
    val phase10: CloudPhase10Snapshot,
    val phase11: CloudPhase11Snapshot,
    val phase12: CloudPhase12Snapshot,
    val phase14: CloudPhase14Snapshot,
    val phase18: CloudPhase18Snapshot,
    val phase19: CloudPhase19Snapshot,
    val signatures: CloudSignaturesSnapshot,
    val phase10HindiLabels: Boolean,
    val firstTimeGuideSkipped: Boolean
)

private data class Phase8To10Bundle(
    val phase8: CloudPhase8Snapshot,
    val attendanceConflicts: List<AttendanceConflictNotice>,
    val phase9: CloudPhase9Snapshot,
    val phase10: CloudPhase10Snapshot,
    val phase11: CloudPhase11Snapshot,
    val phase12: CloudPhase12Snapshot,
    val phase14: CloudPhase14Snapshot,
    val phase18: CloudPhase18Snapshot,
    val phase19: CloudPhase19Snapshot,
    val signatures: CloudSignaturesSnapshot,
    val phase10HindiLabels: Boolean,
    val firstTimeGuideSkipped: Boolean
)

private data class Phase7And8Bundle(
    val p46: Phase4And5Bundle,
    val phase7: CloudPhase7Snapshot,
    val multiSchoolPendingBundles: List<SchoolAcademicBundleForPending>,
    val phase8: CloudPhase8Snapshot,
    val attendanceConflicts: List<AttendanceConflictNotice>,
    val phase9: CloudPhase9Snapshot,
    val phase10: CloudPhase10Snapshot,
    val phase11: CloudPhase11Snapshot,
    val phase12: CloudPhase12Snapshot,
    val phase14: CloudPhase14Snapshot,
    val phase18: CloudPhase18Snapshot,
    val phase19: CloudPhase19Snapshot,
    val signatures: CloudSignaturesSnapshot,
    val phase10HindiLabels: Boolean,
    val firstTimeGuideSkipped: Boolean
)

private data class AdminAndPhase4Bundle(
    val members: List<CloudMember>,
    val joinRequests: List<CloudJoinRequest>,
    val inviteCodes: List<CloudInviteCode>,
    val savedRoles: List<CloudSavedRole>,
    val auditLogs: List<CloudAuditLog>,
    val phase4: CloudPhase4Snapshot,
    val timetable: CloudTimetableSnapshot,
    val timetableConflicts: List<TimetableConflictNotice>,
    val phase6: CloudPhase6Snapshot,
    val phase6Conflicts: List<Phase6ConflictNotice>,
    val phase7: CloudPhase7Snapshot,
    val multiSchoolPendingBundles: List<SchoolAcademicBundleForPending>,
    val phase8: CloudPhase8Snapshot,
    val attendanceConflicts: List<AttendanceConflictNotice>,
    val phase9: CloudPhase9Snapshot,
    val phase10: CloudPhase10Snapshot,
    val phase11: CloudPhase11Snapshot,
    val phase12: CloudPhase12Snapshot,
    val phase14: CloudPhase14Snapshot,
    val phase18: CloudPhase18Snapshot,
    val phase19: CloudPhase19Snapshot,
    val signatures: CloudSignaturesSnapshot,
    val phase10HindiLabels: Boolean,
    val firstTimeGuideSkipped: Boolean
)

private data class CloudCoreBundle(
    val org: CloudOrganisation?,
    val member: CloudMember?,
    val schoolsSnap: CloudSchoolsSnapshot,
    val academicSnap: CloudSchoolAcademicSnapshot,
    val isOnline: Boolean
)

private data class SyncExtrasBundle(
    val syncError: String?,
    val lastSyncedAtMs: Long,
    val conflicts: List<MarkConflictNotice>,
    val isInitialized: Boolean,
    val membershipRevoked: Boolean,
    val deletedUserUids: Set<String>
)

private data class Phase16ControlSnapshot(
    val remoteCfg: com.example.domain.RemoteAdsConfig,
    val offsetMs: Long,
    val tickMs: Long,
    val debugSim: com.example.domain.DebugSubscriptionSimulation,
    val debugBypass: Boolean
)

private data class Phase16SdkSnapshot(
    val canReq: Boolean,
    val privacyReq: Boolean,
    val rewardedLoading: Boolean,
    val localRewarded: com.example.domain.RewardedAdFreeState,
    val interstitialFreq: com.example.domain.InterstitialFrequencyState
)
