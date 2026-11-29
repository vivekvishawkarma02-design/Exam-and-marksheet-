package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AssignmentLate
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ContactPhone
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import com.example.data.StudentEntity
import com.example.domain.AppModule
import com.example.domain.FirstTimeGuideStepId
import com.example.domain.OrgRole
import com.example.domain.PendingMarksItem
import com.example.domain.Phase6DateUtils
import com.example.domain.SalaryMonthlyRecord
import com.example.domain.SalarySlipPageSize
import com.example.domain.TodayHomePersona
import com.example.domain.TodayQuickActionId
import com.example.ui.designsystem.AdaptiveLayoutRules
import com.example.ui.designsystem.AdaptiveTitleText
import com.example.ui.designsystem.GlassBackdropCanvas
import com.example.ui.designsystem.GlassButton
import com.example.ui.designsystem.GlassButtonVariant
import com.example.ui.designsystem.GlassCard
import com.example.ui.designsystem.GlassIntensity
import com.example.ui.theme.AbsentAmber
import com.example.ui.theme.AbsentAmberContainer
import com.example.ui.theme.AnimatedSummaryNumber
import com.example.ui.theme.AppTheme
import com.example.ui.theme.FailRed
import com.example.ui.theme.FailRedContainer
import com.example.ui.theme.calmEnterOnce
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    uiState: SchoolUiState,
    onSessionSelected: (String) -> Unit,
    onClassSelected: (String) -> Unit,
    onSectionSelected: (String) -> Unit,
    onStudentSelected: (Long?) -> Unit,
    onDeleteLegacyMarks: () -> Unit,
    onNavigateToSchools: () -> Unit,
    onNavigateToStudents: () -> Unit,
    onNavigateToMarks: () -> Unit,
    onNavigateToCoScholastic: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToBackup: () -> Unit,
    onOpenStudentMarks: (StudentEntity) -> Unit,
    onOpenStudentCoScholastic: (StudentEntity) -> Unit,
    onOpenStudentReport: (StudentEntity) -> Unit,
    onNavigateToMembers: () -> Unit = {},
    onNavigateToTeachers: () -> Unit = {},
    onNavigateToTimetable: () -> Unit = {},
    onNavigateToPendingMarks: () -> Unit = {},
    onNavigateToWorkloadReport: () -> Unit = {},
    onNavigateToTeacherAttendance: () -> Unit = {},
    onNavigateToStudentAttendance: (String?, String?) -> Unit = { _, _ -> },
    onTakeStudentAttendanceSection: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onNavigateToStudentRegister: () -> Unit = {},
    onNavigateToFeeManagement: () -> Unit = {},
    onNavigateToCertificates: () -> Unit = {},
    onNavigateToCashBook: () -> Unit = {},
    onNavigateToEnquiry: () -> Unit = {},
    onNavigateToExams: () -> Unit = {},
    onNavigateToStock: () -> Unit = {},
    onNavigateToTransport: () -> Unit = {},
    onNavigateToTransportVehiclesDocs: () -> Unit = onNavigateToTransport,
    onNavigateToSalary: () -> Unit = {},
    onNavigateToSessionPromotion: () -> Unit = {},
    onNavigateToBulkImport: () -> Unit = {},
    onNavigateToBackupExport: () -> Unit = {},
    onNavigateToResultAnalysis: () -> Unit = {},
    onNavigateToClassDiary: () -> Unit = {},
    onNavigateToBirthdays: () -> Unit = {},
    onNavigateToStudentRemarks: () -> Unit = {},
    onNavigateToGatePass: () -> Unit = {},
    onPrintOwnSalarySlip: (SalaryMonthlyRecord, SalarySlipPageSize) -> Unit = { _, _ -> },
    onOpenPendingMarksItem: (PendingMarksItem) -> Unit = {},
    onOpenCoScholasticSection: (String, String, String) -> Unit = { _, _, _ -> },
    onEditOwnTeacherProfile: () -> Unit = {},
    onOpenFeeManagementTab: (Int, StudentEntity?) -> Unit = { _, _ -> },
    onOpenTimetableSubstitutions: (String) -> Unit = {},
    onToggleHindiLabels: () -> Unit = {},
    onSyncStatusClick: () -> Unit = {},
    onSkipFirstTimeGuide: () -> Unit = {},
    onReopenFirstTimeGuide: () -> Unit = {},
    todayIsoOverride: String? = null,
    adsUiState: Phase16AdsUiState = Phase16AdsUiState(),
    onWatchRewardedAd: () -> Unit = {},
    showOwnerLapsedSubscriptionNotice: Boolean = false,
    onOpenSubscriptionScreen: () -> Unit = {},
    onDismissLapsedSubscriptionNotice: () -> Unit = {},
    onOpenExamDuties: () -> Unit = {},
    onOpenStudentProfile: ((StudentEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val filtered = uiState.filteredStudents
    val selectedStudent = uiState.selectedStudent
    val activeSchool = uiState.activeSchool
    val activeClassName = uiState.effectiveClassName
    val isHindi = uiState.phase10HindiLabels
    val todayIso = remember(todayIsoOverride) { todayIsoOverride ?: Phase6DateUtils.todayIso() }
    val todaySnapshot = remember(uiState, todayIso) {
        uiState.buildTodayHomeSnapshot(todayIso)
    }

    var showLegacyConfirm by remember { mutableStateOf(false) }
    var studentSearchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(DashboardStatusFilter.ALL) }
    var onlyActiveClass by remember { mutableStateOf(false) }

    val canViewStudents = uiState.canView(AppModule.STUDENTS)
    val canViewMarks = uiState.canView(AppModule.MARKS)
    val canViewCoScholastic = uiState.canView(AppModule.CO_SCHOLASTIC)
    val canViewReports = uiState.canView(AppModule.REPORTS)
    val canEditSettings = uiState.canEdit(AppModule.SETTINGS)
    val canViewAcademicDirectory = canViewStudents || canViewMarks || canViewReports

    val allSessionSummaries = remember(
        uiState.schools,
        uiState.schoolClasses,
        uiState.classGroups,
        uiState.allStudents,
        uiState.allMarks,
        uiState.subjects,
        uiState.filter.schoolId,
        uiState.filter.session,
        uiState.settings
    ) {
        uiState.allSessionStudentSummaries()
    }

    val scopedSummaries = remember(allSessionSummaries, onlyActiveClass, activeClassName, uiState.filter.section) {
        if (!onlyActiveClass) {
            allSessionSummaries
        } else {
            allSessionSummaries.filter {
                it.student.className.equals(activeClassName, ignoreCase = true) &&
                    it.student.section.equals(uiState.filter.section, ignoreCase = true)
            }
        }
    }

    val passCount = remember(scopedSummaries) {
        scopedSummaries.count { it.status == StudentAcademicStatus.PASS }
    }
    val needsAttentionCount = remember(scopedSummaries) {
        scopedSummaries.count { it.status == StudentAcademicStatus.NEEDS_ATTENTION }
    }
    val pendingCount = remember(scopedSummaries) {
        scopedSummaries.count { it.status == StudentAcademicStatus.PENDING }
    }

    val displayedSummaries = remember(scopedSummaries, statusFilter, studentSearchQuery) {
        val q = studentSearchQuery.trim()
        scopedSummaries.filter { item ->
            val statusMatches = when (statusFilter) {
                DashboardStatusFilter.ALL -> true
                DashboardStatusFilter.PASS -> item.status == StudentAcademicStatus.PASS
                DashboardStatusFilter.NEEDS_ATTENTION -> item.status == StudentAcademicStatus.NEEDS_ATTENTION
                DashboardStatusFilter.PENDING -> item.status == StudentAcademicStatus.PENDING
            }
            val queryMatches = q.isEmpty() ||
                item.student.name.contains(q, ignoreCase = true) ||
                item.student.className.contains(q, ignoreCase = true) ||
                "${item.student.className}-${item.student.section}".contains(q, ignoreCase = true) ||
                item.student.admNo.contains(q, ignoreCase = true) ||
                item.student.rollNo.toString() == q ||
                item.schoolName.contains(q, ignoreCase = true)
            statusMatches && queryMatches
        }
    }

    val hasBottomQuickBar = todaySnapshot.quickActions.isNotEmpty()
    val colors = AppTheme.colors

    GlassBackdropCanvas(
        modifier = modifier.fillMaxSize()
    ) {
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 14.dp,
                bottom = 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Phase 13: Today Hero Header (School + Date + Role + Bilingual Sync Status + Language Toggle)
            item {
                val classBadge = if (canViewAcademicDirectory) {
                    p10Label(
                        isHindi,
                        "कक्षा ${activeClassName.ifBlank { "—" }}-${uiState.filter.section}",
                        "Class ${activeClassName.ifBlank { "—" }}-${uiState.filter.section}"
                    )
                } else ""
                TodayHeroHeaderCard(
                    activeSchool = activeSchool,
                    activeClassLabel = classBadge,
                    session = uiState.filter.session,
                    dateIso = todayIso,
                    persona = todaySnapshot.persona,
                    syncUiState = uiState.syncUiState,
                    isHindi = isHindi,
                    guideState = todaySnapshot.firstTimeGuide,
                    onToggleLanguage = onToggleHindiLabels,
                    onSyncStatusClick = onSyncStatusClick,
                    onReopenSetupGuide = onReopenFirstTimeGuide
                )
            }

            if (showOwnerLapsedSubscriptionNotice) {
                item {
                    OwnerLapsedSubscriptionNoticeBanner(
                        subscription = adsUiState.effectiveSubscription,
                        isHindi = isHindi,
                        onOpenSubscriptionScreen = onOpenSubscriptionScreen,
                        onDismiss = onDismissLapsedSubscriptionNotice
                    )
                }
            }

            // Phase 13: First-Time Setup Guide (8 auto-ticking steps, shown until all done or skipped)
            if (todaySnapshot.firstTimeGuide.shouldShowExpandedCard) {
                item {
                    FirstTimeSetupGuideCard(
                        guideState = todaySnapshot.firstTimeGuide,
                        isHindi = isHindi,
                        onStepClick = { stepId ->
                            when (stepId) {
                                FirstTimeGuideStepId.CREATE_SCHOOL,
                                FirstTimeGuideStepId.ADD_LOGO,
                                FirstTimeGuideStepId.CREATE_CLASSES_SECTIONS -> onNavigateToSchools()
                                FirstTimeGuideStepId.ADD_STUDENTS -> onNavigateToStudents()
                                FirstTimeGuideStepId.SET_FEE_STRUCTURE -> onOpenFeeManagementTab(1, null)
                                FirstTimeGuideStepId.ADD_TEACHERS -> onNavigateToTeachers()
                                FirstTimeGuideStepId.SET_TIMETABLE -> onNavigateToTimetable()
                                FirstTimeGuideStepId.ADD_FIRST_FEE_RECEIPT -> onOpenFeeManagementTab(0, null)
                            }
                        },
                        onSkipGuide = onSkipFirstTimeGuide
                    )
                }
            }

            // Phase 13: Role-Aware Today Home Section
            when (todaySnapshot.persona) {
                TodayHomePersona.OWNER_ADMIN, TodayHomePersona.GENERAL_STAFF -> {
                    item {
                        OwnerAdminTodaySection(
                            tiles = todaySnapshot.ownerAdminTiles,
                            dateIso = todayIso,
                            isHindi = isHindi,
                            onOpenStudentAttendance = onNavigateToStudentAttendance,
                            onTakeAttendanceForSection = { sec ->
                                onTakeStudentAttendanceSection(sec.schoolDocId, sec.className, sec.section, todayIso)
                            },
                            onOpenFeeCollection = { onOpenFeeManagementTab(0, null) },
                            onOpenFeeDuesReport = { onOpenFeeManagementTab(2, null) },
                            onOpenCashBook = onNavigateToCashBook,
                            onOpenTeacherSubstitutions = { onOpenTimetableSubstitutions(todayIso) },
                            onOpenTeacherAttendance = onNavigateToTeacherAttendance,
                            onOpenEnquiry = onNavigateToEnquiry,
                            onOpenStock = onNavigateToStock,
                            onOpenExams = onNavigateToExams
                        )
                    }
                    // Phase 14: Last Backup Date + 30-Day Reminder card on Today Home (Owner & Admin only)
                    if (uiState.canUseBackupExport) {
                        item {
                            val backupStatus = uiState.backupReminderStatus
                            DashboardActionGlassTile(
                                icon = Icons.Default.Backup,
                                iconContentDescription = "Backup status",
                                iconTint = if (backupStatus.isOverdue30Days) colors.negativeAmount else colors.primaryAccent,
                                title = p10Label(isHindi, backupStatus.headlineHi, backupStatus.headlineEn),
                                subtitle = p10Label(isHindi, backupStatus.subtextHi, backupStatus.subtextEn),
                                actionLabel = p10Label(isHindi, "बैकअप लें", "Backup"),
                                actionVariant = GlassButtonVariant.Primary,
                                actionTestTag = "today_backup_now_btn",
                                onAction = onNavigateToBackupExport,
                                tintOverride = if (backupStatus.isOverdue30Days) {
                                    colors.negativeAmountContainer.copy(alpha = 0.72f)
                                } else null,
                                modifier = Modifier.testTag("today_backup_reminder_card")
                            )
                        }
                    }
                }
                TodayHomePersona.FEE_CLERK -> {
                    val clerkData = todaySnapshot.feeClerkData
                    if (clerkData != null) {
                        item {
                            FeeClerkTodayHeroSection(
                                feeClerkData = clerkData,
                                students = uiState.sessionStudents,
                                isHindi = isHindi,
                                onCollectFeeForStudent = { student ->
                                    onOpenFeeManagementTab(0, student)
                                },
                                onOpenFeeCollection = { onOpenFeeManagementTab(0, null) },
                                onOpenSendQueue = { onOpenFeeManagementTab(3, null) }
                            )
                        }
                    }
                }
                TodayHomePersona.TEACHER -> {
                    val tData = todaySnapshot.teacherData
                    if (tData != null) {
                        item {
                            TeacherTodayHeroSection(
                                teacherData = tData,
                                dateIso = todayIso,
                                isHindi = isHindi,
                                canViewMarks = canViewMarks,
                                canViewTimetable = uiState.canView(AppModule.TIMETABLE),
                                onTakeAttendance = onTakeStudentAttendanceSection,
                                onOpenPendingMarks = onNavigateToPendingMarks,
                                onOpenLeaveTab = { onOpenTimetableSubstitutions(todayIso) },
                                onOpenExamDuties = onOpenExamDuties
                            )
                        }
                    }
                }
            }

            // Phase 18: "Diary not written today" tile on Today Home for Owner and Admins
            if (uiState.canViewDiaryNotWrittenToday && uiState.canViewClassDiary) {
                item {
                    val missingDiaryList = remember(uiState.allStudents, uiState.classAssignments, uiState.classDiaryEntries, todayIso) {
                        uiState.diaryNotWrittenTodayForActiveSchool(todayIso)
                    }
                    DashboardActionGlassTile(
                        icon = Icons.Default.MenuBook,
                        iconContentDescription = "Class Diary status",
                        iconTint = if (missingDiaryList.isEmpty()) colors.primaryAccent else AbsentAmber,
                        title = if (missingDiaryList.isEmpty()) {
                            p10Label(isHindi, "कक्षा डायरी: आज सभी कक्षाओं में लिखी गई", "Class Diary: Written for all classes today")
                        } else {
                            p10Label(
                                isHindi,
                                "आज डायरी नहीं लिखी गई: ${missingDiaryList.size} कक्षा/सेक्शन",
                                "Diary not written today: ${missingDiaryList.size} class-section(s)"
                            )
                        },
                        subtitle = if (missingDiaryList.isNotEmpty()) {
                            missingDiaryList.take(5).joinToString(", ") { "${it.className}-${it.section}" } +
                                if (missingDiaryList.size > 5) " +${missingDiaryList.size - 5}" else ""
                        } else null,
                        actionLabel = p10Label(isHindi, "डायरी खोलें", "Open Diary"),
                        actionVariant = GlassButtonVariant.Primary,
                        actionTestTag = "today_open_class_diary_btn",
                        onAction = onNavigateToClassDiary,
                        onCardClick = onNavigateToClassDiary,
                        tintOverride = if (missingDiaryList.isNotEmpty()) AbsentAmberContainer.copy(alpha = 0.85f) else null,
                        modifier = Modifier.testTag("today_diary_not_written_tile")
                    )
                }
            }

            // Phase 18: Today's Birthdays & Next 7 Days count tile on Today Home
            if (uiState.canViewBirthdays && uiState.activeSchoolBirthdayConfig.birthdayWishesEnabled) {
                item {
                    val bdaySummary = remember(
                        uiState.allStudents,
                        uiState.effectivePhase12Teachers,
                        uiState.schoolBirthdayConfigs,
                        uiState.birthdayWishes,
                        todayIso
                    ) {
                        uiState.birthdaySummaryForActiveSchool(todayIso)
                    }
                    val todayCount = bdaySummary.todayItems.size
                    val next7Count = bdaySummary.upcoming7DaysItems.size
                    val subLine = if (todayCount > 0) {
                        bdaySummary.todayItems.take(3).joinToString(", ") { "${it.name} (${it.classGroupLabel})" }
                    } else {
                        p10Label(
                            isHindi,
                            "व्हाट्सएप बधाई और जन्मदिन कार्ड भेजने के लिए टैप करें",
                            "Tap to view birthdays, send WhatsApp wishes or share card"
                        )
                    }
                    DashboardActionGlassTile(
                        icon = Icons.Default.Cake,
                        iconContentDescription = "Birthdays today",
                        iconTint = colors.primaryAccent,
                        title = p10Label(
                            isHindi,
                            "🎂 आज के जन्मदिन: $todayCount • अगले 7 दिन: $next7Count",
                            "🎂 Today's Birthdays: $todayCount • Next 7 Days: $next7Count"
                        ),
                        subtitle = subLine,
                        actionLabel = p10Label(isHindi, "जन्मदिन", "Birthdays"),
                        actionVariant = GlassButtonVariant.Secondary,
                        actionTestTag = "today_open_birthdays_btn",
                        onAction = onNavigateToBirthdays,
                        onCardClick = onNavigateToBirthdays,
                        modifier = Modifier.testTag("today_birthdays_tile")
                    )
                }
            }

            // Phase 19: Today's Visitors & Early Leaves Tile on Today Home
            if (uiState.canViewGateModule) {
                item {
                    val gateSummary = remember(
                        uiState.gatePasses,
                        uiState.visitorEntries,
                        uiState.activeSchoolDocId,
                        todayIso
                    ) {
                        uiState.todayGateSummaryForActiveSchool(
                            todayIso = todayIso,
                            schoolDocId = uiState.activeSchoolDocId
                        )
                    }
                    DashboardActionGlassTile(
                        icon = Icons.Default.Badge,
                        iconContentDescription = "Gate pass and visitors today",
                        iconTint = colors.primaryAccent,
                        title = p10Label(
                            isHindi,
                            "🚪 आज गेट: जल्दी छुट्टी ${gateSummary.todayEarlyLeavesCount} • आगंतुक ${gateSummary.todayVisitorsTotal} (${gateSummary.todayVisitorsInside} अंदर)",
                            "🚪 Today's Gate: Early Leaves ${gateSummary.todayEarlyLeavesCount} • Visitors ${gateSummary.todayVisitorsTotal} (${gateSummary.todayVisitorsInside} Inside)"
                        ),
                        subtitle = p10Label(
                            isHindi,
                            "A5 गेट पास जारी करने या आगंतुक प्रवेश/बाहर दर्ज करने के लिए टैप करें",
                            "Tap to issue A5 early leave pass or check in / sign out visitors"
                        ),
                        actionLabel = p10Label(isHindi, "गेट खोलें", "Open Gate"),
                        actionVariant = GlassButtonVariant.Secondary,
                        actionTestTag = "today_open_gate_btn",
                        onAction = onNavigateToGatePass,
                        onCardClick = onNavigateToGatePass,
                        modifier = Modifier.testTag("today_gate_visitors_tile")
                    )
                }
            }

            // Transport Vehicle Documents Expiring / Expired Tile on Today Home (Transport access only)
            todaySnapshot.transportDocsTile?.let { docTile ->
                item {
                    val hasExpired = docTile.expiredCount > 0
                    val hasAlert = docTile.totalAlertCount > 0
                    GlassCard(
                        onClick = onNavigateToTransportVehiclesDocs,
                        tintOverride = when {
                            hasExpired -> colors.negativeAmountContainer.copy(alpha = 0.72f)
                            hasAlert -> AbsentAmberContainer.copy(alpha = 0.82f)
                            else -> null
                        },
                        modifier = Modifier.testTag("today_transport_docs_tile")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DirectionsBus,
                                contentDescription = "Transport vehicle documents",
                                tint = when {
                                    hasExpired -> colors.negativeAmount
                                    hasAlert -> AbsentAmber
                                    else -> colors.primaryAccent
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                AdaptiveTitleText(
                                    text = when {
                                        hasExpired && docTile.expiringSoonCount > 0 -> p10Label(
                                            isHindi,
                                            "🚌 वाहन कागज़ात: ${docTile.expiredCount} समाप्त • ${docTile.expiringSoonCount} जल्द समाप्त (30 दिन)",
                                            "🚌 Vehicle Docs: ${docTile.expiredCount} Expired • ${docTile.expiringSoonCount} Expiring Soon"
                                        )
                                        hasExpired -> p10Label(
                                            isHindi,
                                            "🚌 वाहन कागज़ात: ${docTile.expiredCount} समाप्त हो चुके",
                                            "🚌 Vehicle Docs: ${docTile.expiredCount} Expired"
                                        )
                                        hasAlert -> p10Label(
                                            isHindi,
                                            "🚌 वाहन कागज़ात: ${docTile.expiringSoonCount} जल्द समाप्त होने वाले",
                                            "🚌 Vehicle Docs: ${docTile.expiringSoonCount} Expiring Within 30 Days"
                                        )
                                        else -> p10Label(
                                            isHindi,
                                            "🚌 वाहन कागज़ात: सभी वैध हैं",
                                            "🚌 Vehicle Docs: All Valid"
                                        )
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary
                                )
                                if (docTile.topAlertLines.isNotEmpty()) {
                                    Text(
                                        text = docTile.topAlertLines.joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        GlassButton(
                            text = p10Label(isHindi, "वाहन व कागज़ात खोलें", "Open Vehicle Docs"),
                            onClick = onNavigateToTransportVehiclesDocs,
                            variant = GlassButtonVariant.Secondary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("today_open_transport_docs_btn")
                        )
                    }
                }
            }

            // Phase 7: Teacher "My Day" Home Card (for any member linked to a Phase 4 Teacher profile)
            if (uiState.resolveOwnLinkedTeacher() != null) {
                item {
                    TeacherMyDayHomeCard(
                        uiState = uiState,
                        onOpenTimetable = onNavigateToTimetable,
                        onOpenPendingMarks = onNavigateToPendingMarks,
                        onOpenMarksForItem = onOpenPendingMarksItem,
                        onOpenCoScholasticForSection = onOpenCoScholasticSection
                    )
                }
            }

            // Phase 11: Teacher "My Exam Duties" Home Card (visible whenever this teacher has invigilator duties)
            if (uiState.ownExamDuties.isNotEmpty()) {
                item {
                    TeacherMyExamDutiesHomeCard(
                        duties = uiState.ownExamDuties,
                        isHindi = uiState.phase10HindiLabels
                    )
                }
            }

            // Phase 12: Teacher "My Salary Slips" Home Card (visible only when Owner enables teacher self-view and this teacher has slips)
            if (uiState.ownTeacherSalarySlips.isNotEmpty()) {
                item {
                    TeacherOwnSalarySlipsCard(
                        slips = uiState.ownTeacherSalarySlips,
                        isHindi = uiState.phase10HindiLabels,
                        onPrintSlip = onPrintOwnSalarySlip
                    )
                }
            }

            // Phase 8: Class Teacher Student Attendance Home Card (for non-Teacher personas who also happen to be class teacher;
            // Teachers already have the big Take Attendance CTA in TeacherTodayHeroSection above)
            if (todaySnapshot.persona != TodayHomePersona.TEACHER &&
                uiState.effectiveOwnTeacherScope?.classTeacherSections?.isNotEmpty() == true
            ) {
                item {
                    ClassTeacherAttendanceHomeCard(
                        uiState = uiState,
                        onTakeAttendance = onTakeStudentAttendanceSection
                    )
                }
            }

            // Phase 7: Admin / Non-restricted Pending Marks Summary Tile by Exam
            if (canViewMarks && !uiState.isTeacherRestricted && todaySnapshot.persona == TodayHomePersona.OWNER_ADMIN) {
                item {
                    AdminPendingMarksSummaryCard(
                        uiState = uiState,
                        onOpenPendingMarks = onNavigateToPendingMarks
                    )
                }
            }

        // Teacher Own Profile Summary Card (visible to Teachers so they can view/update their own profile)
        val member = uiState.currentMember
        if (member != null && member.orgRole == OrgRole.TEACHER) {
            item {
                GlassCard(
                    borderOverride = BorderStroke(1.dp, colors.primaryAccent.copy(alpha = 0.35f)),
                    modifier = Modifier.testTag("teacher_profile_dashboard_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StudentPhotoThumbnail(
                            photoBase64 = member.teacherPhotoBase64,
                            studentName = member.name.ifBlank { "T" },
                            size = 46.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            AdaptiveTitleText(
                                text = "My Teacher Profile",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.primaryAccent
                            )
                            Text(
                                text = member.name.ifBlank { member.email },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subSummary = member.requestedSubjects.joinToString(", ").ifBlank { "No subjects listed" }
                            val clsSummary = member.requestedClasses.joinToString(", ").ifBlank { "No classes listed" }
                            Text(
                                text = "Classes: $clsSummary  •  Subjects: $subSummary",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (member.assignedClassSubjects.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        ) {
                            Text(
                                text = "Marks editing restricted to ${member.assignedClassSubjects.size} assigned class-subject scope(s).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    GlassButton(
                        text = "Update My Teacher Profile",
                        onClick = onEditOwnTeacherProfile,
                        variant = GlassButtonVariant.Secondary,
                        leadingIcon = Icons.Default.Person,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_teacher_profile_button")
                    )
                }
            }
        }

        // One-time Legacy Exam Structure Warning (only for admins / settings editors)
        if (uiState.legacyMarksCount > 0 && canEditSettings) {
            item {
                GlassCard(
                    tintOverride = FailRedContainer,
                    borderOverride = BorderStroke(1.dp, FailRed.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("legacy_marks_warning_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = FailRed)
                        AdaptiveTitleText(
                            text = "Old Exam Structure Data Detected (${uiState.legacyMarksCount} entries)",
                            style = MaterialTheme.typography.titleSmall,
                            color = FailRed,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = "This app now uses one unified 10 + 30 + 60 exam structure for both terms (no Note Book, Subject Enrich, or Periodic Test). Delete the old-structure records now to keep calculations clean.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF5A1212)
                    )
                    GlassButton(
                        text = "Review & Delete Old Marks",
                        onClick = { showLegacyConfirm = true },
                        isDestructive = true,
                        modifier = Modifier.testTag("delete_legacy_marks_button")
                    )
                }
            }
        }

        // Backup 30-day reminder banner (only for settings editors)
        if (uiState.isBackupOverdue && canEditSettings) {
            item {
                GlassCard(
                    onClick = { onNavigateToBackup() },
                    tintOverride = AbsentAmberContainer,
                    borderOverride = BorderStroke(1.dp, AbsentAmber.copy(alpha = 0.35f)),
                    modifier = Modifier.testTag("dashboard_backup_warning")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = "Backup reminder",
                            tint = AbsentAmber,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (uiState.settings.lastBackupEpochMs == 0L)
                                    "No JSON backup exported yet"
                                else
                                    "JSON backup is over 30 days old",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF4E2D00)
                            )
                            Text(
                                text = "Tap here to save an offline JSON backup of your organisation's cloud data.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF6B4200)
                            )
                        }
                    }
                }
            }
        }

        // Quick Context Pickers (shown when member can view academic modules)
        if (canViewAcademicDirectory) {
            item {
                GlassCard {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AdaptiveTitleText(
                            text = "Active Class & Student",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryAccent
                        )
                        Text(
                            text = "10 / 30 / 60  •  ${uiState.subjectsForClass(activeClassName).size} Subjects",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.secondaryAccent,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    SessionClassSectionBar(
                        uiState = uiState,
                        onSessionSelected = onSessionSelected,
                        onClassSelected = onClassSelected,
                        onSectionSelected = onSectionSelected
                    )
                    val studentOptions = if (filtered.isEmpty()) {
                        listOf("No students in Class $activeClassName-${uiState.filter.section}")
                    } else {
                        filtered.map { "Roll ${it.rollNo} • ${it.name}" }
                    }
                    val currentLabel = selectedStudent?.let { "Roll ${it.rollNo} • ${it.name}" }
                        ?: studentOptions.first()

                    CompactDropdownSelector(
                        label = "Selected Student (${filtered.size} in section)",
                        selectedValue = currentLabel,
                        options = studentOptions,
                        onSelect = { chosen ->
                            val idx = studentOptions.indexOf(chosen)
                            if (idx in filtered.indices) {
                                onStudentSelected(filtered[idx].id)
                            }
                        },
                        testTag = "picker_student"
                    )
                }
            }

            // KPI Summary Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassCard(
                        intensity = GlassIntensity.Subtle,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Students (${uiState.filter.session})",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        AnimatedSummaryNumber(
                            targetValue = uiState.sessionStudents.size,
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.primaryAccent,
                            key = "dash_students_${uiState.filter.schoolId}_${uiState.filter.session}"
                        )
                        Text(
                            text = "${filtered.size} in Class $activeClassName-${uiState.filter.section}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    GlassCard(
                        intensity = GlassIntensity.Subtle,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Marks Entered",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        AnimatedSummaryNumber(
                            targetValue = uiState.marksCompletionPercent,
                            formatter = { "$it%" },
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.secondaryAccent,
                            key = "dash_marks_pct_${uiState.filter.schoolId}_${uiState.filter.session}"
                        )
                        LinearProgressIndicator(
                            progress = { uiState.marksCompletionPercent / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = colors.secondaryAccent,
                            trackColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    }
                }
            }
        } else if (uiState.canView(AppModule.TIMETABLE)) {
            item {
                GlassCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = colors.primaryAccent,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            AdaptiveTitleText(
                                text = "Timetable Access Enabled",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.primaryAccent
                            )
                            Text(
                                text = if (uiState.canEdit(AppModule.TIMETABLE)) {
                                    "View and edit class, teacher, and master timetables, check conflicts, and export offline A4 PDFs."
                                } else {
                                    "View class, teacher, and master timetables, check free teachers, and print offline A4 PDFs."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                    GlassButton(
                        text = "Open Timetable",
                        onClick = onNavigateToTimetable,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_timetable_card_button")
                    )
                }
            }
        }

        // Phase 16A: Optional "Watch ads to remove ads for a while" card (hidden for paid orgs / offline)
        if (adsUiState.rewardedOfferStatus.visible) {
            item {
                RewardedAdFreeCard(
                    offerStatus = adsUiState.rewardedOfferStatus,
                    isHindi = isHindi,
                    isRewardedLoading = adsUiState.isRewardedLoading,
                    onWatchConfirmed = onWatchRewardedAd,
                    compact = true,
                    testTagPrefix = "today_home_rewarded"
                )
            }
        }

        // Student Dashboard Summary List (only shown if member has Students, Marks, or Reports access)
        if (canViewAcademicDirectory) {
            item {
                StudentDashboardHeaderControls(
                    totalCount = scopedSummaries.size,
                    passCount = passCount,
                    needsAttentionCount = needsAttentionCount,
                    pendingCount = pendingCount,
                    activeClassLabel = "$activeClassName-${uiState.filter.section}",
                    searchQuery = studentSearchQuery,
                    onSearchQueryChange = { studentSearchQuery = it },
                    statusFilter = statusFilter,
                    onStatusFilterSelected = { statusFilter = it },
                    onlyActiveClass = onlyActiveClass,
                    onToggleOnlyActiveClass = { onlyActiveClass = !onlyActiveClass },
                    onManageAllStudents = onNavigateToStudents,
                    showManageButton = canViewStudents || uiState.canViewStudentRegister
                )
            }

            if (displayedSummaries.isEmpty()) {
                item {
                    StudentDashboardEmptyCard(
                        hasAnySessionStudents = allSessionSummaries.isNotEmpty(),
                        onClearFilters = {
                            studentSearchQuery = ""
                            statusFilter = DashboardStatusFilter.ALL
                            onlyActiveClass = false
                        },
                        onNavigateToStudents = onNavigateToStudents,
                        canManageStudents = uiState.canEditStudentRegister || uiState.canEdit(AppModule.STUDENTS)
                    )
                }
            } else {
                itemsIndexed(displayedSummaries, key = { _, item -> "dash_st_${item.student.id}" }) { index, summary ->
                    Box(modifier = Modifier.calmEnterOnce(index)) {
                        StudentSummaryDashboardCard(
                            summary = summary,
                            isCurrentlySelected = selectedStudent?.id == summary.student.id,
                            onOpenMarks = onOpenStudentMarks,
                            onOpenCoScholastic = onOpenStudentCoScholastic,
                            onOpenReport = onOpenStudentReport,
                            onOpenProfile = onOpenStudentProfile,
                            canOpenMarks = canViewMarks,
                            canOpenCoScholastic = canViewCoScholastic,
                            canOpenReport = canViewReports
                        )
                    }
                }
            }
        }
        }

        // Phase 13: Role-Aware Floating Quick Actions Bar (Top 3 Most-Used Actions)
        if (hasBottomQuickBar) {
            Phase13QuickActionsBar(
                actions = todaySnapshot.quickActions,
                isHindi = isHindi,
                onActionClick = { actionId ->
                    when (actionId) {
                        TodayQuickActionId.TAKE_STUDENT_ATTENDANCE -> {
                            val firstTarget = todaySnapshot.teacherData?.classAttendanceTargets?.firstOrNull()
                            if (todaySnapshot.persona == TodayHomePersona.TEACHER && firstTarget != null) {
                                onTakeStudentAttendanceSection(
                                    firstTarget.schoolDocId,
                                    firstTarget.className,
                                    firstTarget.section,
                                    todayIso
                                )
                            } else {
                                onNavigateToStudentAttendance(uiState.activeSchoolDocId, todayIso)
                            }
                        }
                        TodayQuickActionId.COLLECT_FEE -> onOpenFeeManagementTab(0, null)
                        TodayQuickActionId.SEND_FEE_QUEUE -> onOpenFeeManagementTab(3, null)
                        TodayQuickActionId.ENTER_MARKS -> onNavigateToMarks()
                        TodayQuickActionId.PENDING_MARKS -> onNavigateToPendingMarks()
                        TodayQuickActionId.TIMETABLE -> onNavigateToTimetable()
                        TodayQuickActionId.TEACHER_LEAVE -> onOpenTimetableSubstitutions(todayIso)
                        TodayQuickActionId.CASH_BOOK -> onNavigateToCashBook()
                        TodayQuickActionId.ENQUIRY -> onNavigateToEnquiry()
                        TodayQuickActionId.STOCK -> onNavigateToStock()
                        TodayQuickActionId.EXAMS -> onNavigateToExams()
                        TodayQuickActionId.STUDENT_REGISTER -> onNavigateToStudentRegister()
                        TodayQuickActionId.CERTIFICATES -> onNavigateToCertificates()
                        TodayQuickActionId.SCHOOLS -> onNavigateToSchools()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Phase 16A: Adaptive Banner strictly pinned at bottom of Today Home (fixed reserved height; collapses to 0.dp when offline/paid/ad-free)
        AdaptiveAdBannerSlot(
            eligibility = adsUiState.bannerEligibility(com.example.domain.AdScreenSurface.TODAY_HOME),
            canRequestAds = adsUiState.canRequestAdsFromConsent,
            bannerUnitId = adsUiState.unitIds.bannerId,
            testTagPrefix = "today_home"
        )
    }
    }

    if (showLegacyConfirm) {
        ConfirmDangerDialog(
            title = "Delete Old Exam Structure Marks?",
            message = "Permanently delete ${uiState.legacyMarksCount} legacy Note Book, Subject Enrich, and Periodic Test records? Your unified 10/30/60 marks will not be affected.",
            confirmLabel = "Delete Old Data",
            onConfirm = {
                onDeleteLegacyMarks()
                showLegacyConfirm = false
            },
            onDismiss = { showLegacyConfirm = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DashboardActionGlassTile(
    icon: ImageVector,
    iconContentDescription: String,
    iconTint: Color,
    title: String,
    subtitle: String?,
    actionLabel: String,
    actionVariant: GlassButtonVariant,
    actionTestTag: String,
    onAction: () -> Unit,
    onCardClick: (() -> Unit)? = null,
    tintOverride: Color? = null,
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colors
    val fontScale = LocalDensity.current.fontScale

    GlassCard(
        onClick = onCardClick,
        tintOverride = tintOverride,
        modifier = modifier
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val shouldStack = AdaptiveLayoutRules.isTightLayout(maxWidth, fontScale)
            if (shouldStack) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = iconContentDescription,
                            tint = iconTint
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            AdaptiveTitleText(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary
                            )
                            if (!subtitle.isNullOrBlank()) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    GlassButton(
                        text = actionLabel,
                        onClick = onAction,
                        variant = actionVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(actionTestTag)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = iconContentDescription,
                        tint = iconTint
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        AdaptiveTitleText(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    GlassButton(
                        text = actionLabel,
                        onClick = onAction,
                        variant = actionVariant,
                        modifier = Modifier.testTag(actionTestTag)
                    )
                }
            }
        }
    }
}
