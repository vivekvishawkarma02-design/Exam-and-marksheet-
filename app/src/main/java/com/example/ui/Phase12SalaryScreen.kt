package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.domain.AuthorDisplayHelper
import com.example.domain.EntityLookup
import com.example.domain.PaymentMode
import com.example.domain.Phase6DateUtils
import com.example.domain.SalaryAdvanceStatus
import com.example.domain.SalaryAuditLogRecord
import com.example.domain.SalaryComponentItem
import com.example.domain.SalaryMonthlyRecord
import com.example.domain.SalaryPaymentStatus
import com.example.domain.SalaryPerDayBasis
import com.example.domain.SalaryRuleConfig
import com.example.domain.SalarySlipPageSize
import com.example.domain.StaffSalaryAdvanceRecord
import com.example.domain.StaffSalaryProfileRecord
import com.example.ui.designsystem.AdaptiveLayoutRules
import com.example.ui.designsystem.AdaptiveTitleText
import com.example.ui.designsystem.AppIcons
import com.example.ui.designsystem.CollapsibleGlassSection
import com.example.ui.designsystem.EmptyState
import com.example.ui.designsystem.GlassBackdropCanvas
import com.example.ui.designsystem.GlassButton
import com.example.ui.designsystem.GlassButtonVariant
import com.example.ui.designsystem.GlassCard
import com.example.ui.designsystem.GlassChip
import com.example.ui.designsystem.GlassDialog
import com.example.ui.designsystem.GlassIntensity
import com.example.ui.designsystem.GlassSurface
import com.example.ui.designsystem.GlassTextField
import com.example.ui.designsystem.GlassTopBar
import com.example.ui.designsystem.KeyNumberSummaryCard
import com.example.ui.designsystem.StickyGlassActionBar
import com.example.ui.designsystem.SummaryDetailMetric
import com.example.ui.theme.AppTheme
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun Phase12SalaryScreen(
    uiState: SchoolUiState,
    viewModel: SchoolViewModel,
    initialTabIndex: Int? = null,
    onInitialJumpConsumed: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val colors = AppTheme.colors
    val spacing = AppTheme.spacing
    val glass = AppTheme.glass
    val isHindi = uiState.phase10HindiLabels
    val schoolDocId = uiState.activeSchoolDocId
    val canView = uiState.canViewSalary
    val canEdit = uiState.canEditSalary
    val isOwner = uiState.isSalaryOwner
    val entityLookup = rememberEntityLookup(uiState)

    var selectedTab by remember { mutableIntStateOf((initialTabIndex ?: 0).coerceIn(0, 3)) }
    LaunchedEffect(initialTabIndex) {
        if (initialTabIndex != null) {
            selectedTab = initialTabIndex.coerceIn(0, 3)
            onInitialJumpConsumed()
        }
    }
    var selectedYearMonth by remember {
        mutableStateOf(Phase6DateUtils.todayIso().take(7).ifBlank { "2026-04" })
    }

    val ruleConfig = remember(uiState.salaryRuleConfigs, schoolDocId) {
        uiState.salaryRuleConfigForSchool(schoolDocId)
    }
    val isMonthLocked = remember(uiState.salaryMonthLocks, schoolDocId, selectedYearMonth) {
        uiState.isSalaryMonthLocked(schoolDocId, selectedYearMonth)
    }
    val profilesForSchool = remember(uiState.staffSalaryProfiles, schoolDocId) {
        uiState.staffSalaryProfiles.filter { it.appliesToSchool(schoolDocId) }
    }
    val monthlyRecordsForMonth = remember(uiState.salaryMonthlyRecords, schoolDocId, selectedYearMonth) {
        uiState.salaryMonthlyRecords
            .filter { it.schoolId == schoolDocId && it.yearMonth == selectedYearMonth }
            .sortedBy { it.staffName.lowercase() }
    }
    val advancesForSchool = remember(uiState.staffSalaryAdvances, schoolDocId) {
        uiState.staffSalaryAdvances.filter { it.schoolId == schoolDocId }
    }
    val auditLogsForSchool = remember(uiState.salaryAuditLogs, schoolDocId) {
        uiState.salaryAuditLogs.filter { it.schoolId == schoolDocId }
    }

    var editingProfile by remember { mutableStateOf<StaffSalaryProfileRecord?>(null) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var adjustingRecord by remember { mutableStateOf<SalaryMonthlyRecord?>(null) }
    var payingRecord by remember { mutableStateOf<SalaryMonthlyRecord?>(null) }
    var showIssueAdvanceDialog by remember { mutableStateOf(false) }
    var repayingAdvance by remember { mutableStateOf<StaffSalaryAdvanceRecord?>(null) }
    var showLockMonthDialog by remember { mutableStateOf(false) }
    var showComputeLockedMonthDialog by remember { mutableStateOf(false) }

    GlassBackdropCanvas(
        modifier = Modifier
            .fillMaxSize()
            .testTag("salary_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            GlassTopBar(
                title = p10Label(isHindi, "स्टाफ वेतन (Staff Salary)", "Staff Salary"),
                subtitle = p10Label(
                    isHindi,
                    "${uiState.activeSchool.name} • गोपनीय (Owner / अधिकृत सदस्य)",
                    "${uiState.activeSchool.name} • Sensitive Access"
                ),
                onNavigationClick = onBack,
                navigationContentDescription = "Back",
                backTestTag = "salary_back_button",
                applyStatusBarInsets = false,
                actions = {
                    Phase10LanguageToggleChip(
                        isHindi = isHindi,
                        onToggle = { viewModel.togglePhase10HindiLabels() },
                        modifier = Modifier.padding(end = spacing.xs)
                    )
                }
            )

            if (!canView) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(spacing.lg),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        icon = AppIcons.Salary,
                        title = p10Label(isHindi, "गोपनीय पहुँच", "Restricted Module"),
                        message = p10Label(
                            isHindi,
                            "वेतन मॉड्यूल गोपनीय है। केवल Owner या Owner द्वारा अनुमति प्राप्त सदस्य इसे देख सकते हैं।",
                            "Salary data is restricted. Only the Owner or an explicitly granted member has access."
                        )
                    )
                }
            } else {
                GlassSurface(
                    shape = RoundedCornerShape(0.dp),
                    intensity = GlassIntensity.Regular,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    PrimaryScrollableTabRow(
                        selectedTabIndex = selectedTab,
                        edgePadding = spacing.md,
                        containerColor = if (glass.glassEnabled) Color.Transparent else colors.solidSurface,
                        contentColor = colors.primaryAccent,
                        divider = {
                            HorizontalDivider(color = colors.solidBorder.copy(alpha = 0.6f))
                        }
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            selectedContentColor = colors.primaryAccent,
                            unselectedContentColor = colors.textSecondary,
                            text = {
                                Text(
                                    text = p10Label(
                                        isHindi,
                                        "मासिक वेतन (${monthlyRecordsForMonth.size})",
                                        "Monthly Sheet (${monthlyRecordsForMonth.size})"
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("salary_tab_monthly")
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            selectedContentColor = colors.primaryAccent,
                            unselectedContentColor = colors.textSecondary,
                            text = {
                                Text(
                                    text = p10Label(
                                        isHindi,
                                        "स्टाफ सेटअप (${profilesForSchool.size})",
                                        "Staff Setup (${profilesForSchool.size})"
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("salary_tab_setup")
                        )
                        Tab(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            selectedContentColor = colors.primaryAccent,
                            unselectedContentColor = colors.textSecondary,
                            text = {
                                val activeAdvCount = advancesForSchool.count { it.status == SalaryAdvanceStatus.ACTIVE }
                                Text(
                                    text = p10Label(
                                        isHindi,
                                        "अग्रिम / लोन ($activeAdvCount)",
                                        "Advances ($activeAdvCount)"
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("salary_tab_advances")
                        )
                        Tab(
                            selected = selectedTab == 3,
                            onClick = { selectedTab = 3 },
                            selectedContentColor = colors.primaryAccent,
                            unselectedContentColor = colors.textSecondary,
                            text = {
                                Text(
                                    text = p10Label(isHindi, "नियम व लॉग", "Rules & Audit"),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("salary_tab_rules")
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        0 -> MonthlySalarySheetTab(
                            isHindi = isHindi,
                            canEdit = canEdit,
                            isOwner = isOwner,
                            selectedYearMonth = selectedYearMonth,
                            onChangeYearMonth = { selectedYearMonth = it },
                            isMonthLocked = isMonthLocked,
                            ruleConfig = ruleConfig,
                            records = monthlyRecordsForMonth,
                            profilesCount = profilesForSchool.count { it.active },
                            entityLookup = entityLookup,
                            onPullAndCompute = {
                                if (isMonthLocked) {
                                    showComputeLockedMonthDialog = true
                                } else {
                                    viewModel.pullAttendanceAndComputeMonthlySalarySheet(selectedYearMonth)
                                }
                            },
                            onToggleLockClick = { showLockMonthDialog = true },
                            onEditRulesClick = { selectedTab = 3 },
                            onGoToSetupClick = { selectedTab = 1 },
                            onAdjustRecord = { adjustingRecord = it },
                            onMarkPaidRecord = { payingRecord = it },
                            onPrintSlip = { rec, size ->
                                viewModel.generateSalarySlipPdfAndPreview(rec, size)
                            },
                            onPrintMonthSummary = {
                                viewModel.generateSalaryMonthSummaryPdfAndPreview(selectedYearMonth)
                            },
                            onExportCsv = {
                                viewModel.exportSalaryMonthCsvFile(selectedYearMonth) { csvFile ->
                                    runCatching {
                                        val uri = FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            csvFile
                                        )
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/csv"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Share Salary CSV"))
                                    }
                                }
                            }
                        )

                        1 -> StaffSalarySetupTab(
                            isHindi = isHindi,
                            canEdit = canEdit,
                            profiles = profilesForSchool,
                            entityLookup = entityLookup,
                            onSyncTeachers = { viewModel.syncTeachersToSalaryProfiles() },
                            onAddStaff = {
                                editingProfile = null
                                showProfileDialog = true
                            },
                            onEditStaff = {
                                editingProfile = it
                                showProfileDialog = true
                            },
                            onDeleteStaff = { viewModel.deleteStaffSalaryProfileForActiveSchool(it) }
                        )

                        2 -> StaffSalaryAdvancesTab(
                            isHindi = isHindi,
                            canEdit = canEdit,
                            advances = advancesForSchool,
                            profiles = profilesForSchool,
                            entityLookup = entityLookup,
                            onIssueAdvanceClick = { showIssueAdvanceDialog = true },
                            onRepayAdvanceClick = { repayingAdvance = it }
                        )

                        3 -> SalaryRulesAndAuditTab(
                            isHindi = isHindi,
                            canEdit = canEdit,
                            isOwner = isOwner,
                            ruleConfig = ruleConfig,
                            auditLogs = auditLogsForSchool,
                            deletedUserUids = uiState.deletedUserUids,
                            onSaveRuleConfig = { updated ->
                                viewModel.saveSalaryRuleConfigForActiveSchool(updated)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showProfileDialog) {
        StaffSalaryProfileEditorDialog(
            existing = editingProfile,
            ruleConfig = ruleConfig,
            schoolDocId = schoolDocId,
            isHindi = isHindi,
            onDismiss = { showProfileDialog = false },
            onSave = { updatedProfile ->
                viewModel.saveStaffSalaryProfileForActiveSchool(updatedProfile) { ok, _ ->
                    if (ok) showProfileDialog = false
                }
            }
        )
    }

    if (adjustingRecord != null) {
        SalaryRecordAdjustDialog(
            record = adjustingRecord!!,
            isMonthLocked = isMonthLocked,
            isHindi = isHindi,
            entityLookup = entityLookup,
            onDismiss = { adjustingRecord = null },
            onSave = { p, a, lv, hd, lt, advDed, manAdj, remark, lockReason, setError ->
                viewModel.updateSingleStaffMonthlySalary(
                    existingRecord = adjustingRecord!!,
                    presentDays = p,
                    absentDays = a,
                    onLeaveDays = lv,
                    halfDays = hd,
                    lateDays = lt,
                    advanceDeductionRs = advDed,
                    manualAdjustmentRs = manAdj,
                    adjustmentRemark = remark,
                    lockOverrideReason = lockReason
                ) { ok, msg ->
                    if (ok) adjustingRecord = null else setError(msg)
                }
            }
        )
    }

    if (payingRecord != null) {
        SalaryMarkPaidDialog(
            record = payingRecord!!,
            isMonthLocked = isMonthLocked,
            isHindi = isHindi,
            entityLookup = entityLookup,
            onDismiss = { payingRecord = null },
            onConfirmPay = { dateIso, mode, ref, lockReason, setError ->
                viewModel.markStaffSalaryPaid(
                    record = payingRecord!!,
                    paidDateIso = dateIso,
                    paymentMode = mode,
                    paymentReference = ref,
                    lockOverrideReason = lockReason
                ) { ok, msg ->
                    if (ok) payingRecord = null else setError(msg)
                }
            }
        )
    }

    if (showIssueAdvanceDialog) {
        IssueSalaryAdvanceDialog(
            profiles = profilesForSchool,
            isHindi = isHindi,
            entityLookup = entityLookup,
            onDismiss = { showIssueAdvanceDialog = false },
            onSave = { staff, dateIso, principal, instalment, mode, note, setError ->
                viewModel.issueStaffSalaryAdvance(
                    staffId = staff.staffId,
                    staffName = entityLookup.resolveStaff(staff.staffId, staff.linkedMemberUid, staff.staffName, staff.isTeachingStaff).name,
                    staffUid = staff.linkedMemberUid,
                    advanceDateIso = dateIso,
                    principalAmountRs = principal,
                    monthlyInstalmentRs = instalment,
                    paymentMode = mode,
                    note = note
                ) { ok, msg ->
                    if (ok) showIssueAdvanceDialog = false else setError(msg)
                }
            }
        )
    }

    if (repayingAdvance != null) {
        ManualAdvanceRepaymentDialog(
            advance = repayingAdvance!!,
            isHindi = isHindi,
            entityLookup = entityLookup,
            onDismiss = { repayingAdvance = null },
            onSave = { amountRs, dateIso, mode, note, setError ->
                viewModel.recordStaffAdvanceManualRepayment(
                    advance = repayingAdvance!!,
                    repaymentAmountRs = amountRs,
                    dateIso = dateIso,
                    paymentMode = mode,
                    note = note
                ) { ok, msg ->
                    if (ok) repayingAdvance = null else setError(msg)
                }
            }
        )
    }

    if (showLockMonthDialog) {
        SalaryMonthLockDialog(
            yearMonth = selectedYearMonth,
            currentlyLocked = isMonthLocked,
            isHindi = isHindi,
            onDismiss = { showLockMonthDialog = false },
            onConfirm = { note, setError ->
                viewModel.setFinishedSalaryMonthLock(
                    yearMonth = selectedYearMonth,
                    locked = !isMonthLocked,
                    note = note
                ) { ok, msg ->
                    if (ok) showLockMonthDialog = false else setError(msg)
                }
            }
        )
    }

    if (showComputeLockedMonthDialog) {
        PostLockReasonPromptDialog(
            yearMonth = selectedYearMonth,
            isHindi = isHindi,
            onDismiss = { showComputeLockedMonthDialog = false },
            onConfirm = { reason ->
                viewModel.pullAttendanceAndComputeMonthlySalarySheet(
                    yearMonth = selectedYearMonth,
                    lockOverrideReason = reason
                ) { ok, _ ->
                    if (ok) showComputeLockedMonthDialog = false
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MonthlySalarySheetTab(
    isHindi: Boolean,
    canEdit: Boolean,
    isOwner: Boolean,
    selectedYearMonth: String,
    onChangeYearMonth: (String) -> Unit,
    isMonthLocked: Boolean,
    ruleConfig: SalaryRuleConfig,
    records: List<SalaryMonthlyRecord>,
    profilesCount: Int,
    entityLookup: EntityLookup,
    onPullAndCompute: () -> Unit,
    onToggleLockClick: () -> Unit,
    onEditRulesClick: () -> Unit,
    onGoToSetupClick: () -> Unit,
    onAdjustRecord: (SalaryMonthlyRecord) -> Unit,
    onMarkPaidRecord: (SalaryMonthlyRecord) -> Unit,
    onPrintSlip: (SalaryMonthlyRecord, SalarySlipPageSize) -> Unit,
    onPrintMonthSummary: () -> Unit,
    onExportCsv: () -> Unit
) {
    val colors = AppTheme.colors
    val spacing = AppTheme.spacing
    val radii = AppTheme.radii

    val totalNet = records.sumOf { it.netPayableRs }
    val totalPaid = records.filter { it.status == SalaryPaymentStatus.PAID }.sumOf { it.netPayableRs }
    val totalPending = (totalNet - totalPaid).coerceAtLeast(0)

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(
                start = spacing.lg,
                end = spacing.lg,
                top = spacing.md,
                bottom = spacing.lg
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            // Month Selector + Owner Lock Control
            item {
                GlassCard(intensity = GlassIntensity.Regular) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = { onChangeYearMonth(stepYearMonth(selectedYearMonth, -1)) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Previous month",
                                tint = colors.primaryAccent
                            )
                        }
                        Text(
                            text = selectedYearMonth,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(
                            onClick = { onChangeYearMonth(stepYearMonth(selectedYearMonth, 1)) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Next month",
                                tint = colors.primaryAccent
                            )
                        }
                    }

                    if (isOwner) {
                        GlassButton(
                            text = if (isMonthLocked) p10Label(isHindi, "माह लॉक है", "Locked")
                            else p10Label(isHindi, "माह लॉक करें", "Lock Month"),
                            onClick = onToggleLockClick,
                            leadingIcon = if (isMonthLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                            variant = GlassButtonVariant.Secondary,
                            isDestructive = isMonthLocked,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("salary_lock_month_button")
                        )
                    } else if (isMonthLocked) {
                        GlassSurface(
                            tintOverride = colors.negativeAmountContainer,
                            shape = RoundedCornerShape(radii.sm),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = colors.negativeAmount,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = p10Label(isHindi, "माह लॉक है", "Month Locked"),
                                    color = colors.negativeAmount,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Monthly Key Number Summary Card + Active Rule Banner
            item {
                KeyNumberSummaryCard(
                    title = p10Label(isHindi, "मासिक वेतन सारांश", "Monthly Payroll Summary"),
                    subtitle = "$selectedYearMonth • ${records.size} staff",
                    keyLabel = p10Label(isHindi, "कुल शुद्ध वेतन", "Total Net Salary"),
                    keyValue = "₹$totalNet",
                    keyValueTestTag = "salary_total_net_value",
                    leadingIcon = AppIcons.Salary,
                    isWarning = totalPending > 0,
                    badgeText = if (totalPending > 0) p10Label(isHindi, "बकाया", "Due")
                    else p10Label(isHindi, "पूर्ण", "Settled"),
                    details = listOf(
                        SummaryDetailMetric(
                            label = p10Label(isHindi, "भुगतान पूर्ण (Cash Book)", "Paid (in Cash Book)"),
                            value = "₹$totalPaid",
                            accentColor = colors.positiveAmount,
                            testTag = "salary_total_paid_metric"
                        ),
                        SummaryDetailMetric(
                            label = p10Label(isHindi, "बकाया वेतन", "Pending"),
                            value = "₹$totalPending",
                            accentColor = if (totalPending > 0) colors.warningMoneyDue else colors.positiveAmount,
                            testTag = "salary_total_pending_metric"
                        )
                    ),
                    extraContent = {
                        GlassSurface(
                            shape = RoundedCornerShape(radii.md),
                            intensity = GlassIntensity.Subtle,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(spacing.sm)
                            ) {
                                val tight = AdaptiveLayoutRules.isTightLayout(maxWidth, LocalDensity.current.fontScale)
                                if (tight) {
                                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                                        Text(
                                            text = p10Label(
                                                isHindi,
                                                "सक्रिय उपस्थिति नियम (Phase 7):",
                                                "Active Attendance Deduction Rule (Phase 7):"
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.primaryAccent
                                        )
                                        Text(
                                            text = ruleConfig.ruleSummaryText(isHindi),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary
                                        )
                                        GlassButton(
                                            text = p10Label(isHindi, "नियम बदलें", "Edit Rule"),
                                            onClick = onEditRulesClick,
                                            leadingIcon = Icons.Filled.Tune,
                                            variant = GlassButtonVariant.Text,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = p10Label(
                                                    isHindi,
                                                    "सक्रिय उपस्थिति व कटौती नियम (Phase 7):",
                                                    "Active Attendance Deduction Rule (Phase 7):"
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.primaryAccent
                                            )
                                            Text(
                                                text = ruleConfig.ruleSummaryText(isHindi),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.textSecondary
                                            )
                                        }
                                        GlassButton(
                                            text = p10Label(isHindi, "नियम", "Rule"),
                                            onClick = onEditRulesClick,
                                            leadingIcon = Icons.Filled.Tune,
                                            variant = GlassButtonVariant.Text
                                        )
                                    }
                                }
                            }
                        }
                    }
                )
            }

            if (records.isEmpty()) {
                item {
                    EmptyState(
                        icon = AppIcons.Salary,
                        title = p10Label(isHindi, "वेतन पत्रक तैयार नहीं", "No Monthly Sheet Yet"),
                        message = if (profilesCount == 0) {
                            p10Label(
                                isHindi,
                                "अभी किसी स्टाफ का वेतन सेटअप नहीं है। पहले 'स्टाफ सेटअप' टैब में शिक्षकों को इम्पोर्ट या जोड़ें।",
                                "No staff salary profiles found yet. Import teachers or add staff in the Staff Setup tab first."
                            )
                        } else {
                            p10Label(
                                isHindi,
                                "$selectedYearMonth के लिए वेतन पत्रक तैयार करने हेतु नीचे 'उपस्थिति से वेतन गणना करें' दबाएँ।",
                                "Tap 'Pull Attendance & Compute' below to generate the salary sheet for $selectedYearMonth."
                            )
                        },
                        actionLabel = if (profilesCount == 0) p10Label(isHindi, "स्टाफ सेटअप खोलें", "Open Staff Setup") else null,
                        onAction = if (profilesCount == 0) onGoToSetupClick else null
                    )
                }
            } else {
                items(records, key = { it.id }) { rec ->
                    StaffMonthlySalaryCard(
                        record = rec,
                        isHindi = isHindi,
                        canEdit = canEdit,
                        entityLookup = entityLookup,
                        onAdjust = { onAdjustRecord(rec) },
                        onMarkPaid = { onMarkPaidRecord(rec) },
                        onPrintA4 = { onPrintSlip(rec, SalarySlipPageSize.A4) },
                        onPrintA5 = { onPrintSlip(rec, SalarySlipPageSize.A5) }
                    )
                }
            }
        }

        if (canEdit || records.isNotEmpty()) {
            StickyGlassActionBar(applyNavigationBarInsets = false) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val tight = AdaptiveLayoutRules.isTightLayout(maxWidth, LocalDensity.current.fontScale)
                    if (tight) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs)
                        ) {
                            if (canEdit) {
                                GlassButton(
                                    text = p10Label(
                                        isHindi,
                                        "उपस्थिति से वेतन गणना करें",
                                        "Pull Attendance & Compute"
                                    ),
                                    onClick = onPullAndCompute,
                                    leadingIcon = Icons.Filled.Sync,
                                    variant = GlassButtonVariant.Primary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("salary_compute_sheet_button")
                                )
                            }
                            if (records.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                                ) {
                                    GlassButton(
                                        text = p10Label(isHindi, "माह सारांश PDF", "Month PDF"),
                                        onClick = onPrintMonthSummary,
                                        leadingIcon = Icons.Filled.PictureAsPdf,
                                        variant = GlassButtonVariant.Secondary,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("salary_month_pdf_button")
                                    )
                                    GlassButton(
                                        text = "CSV",
                                        onClick = onExportCsv,
                                        leadingIcon = Icons.Filled.Share,
                                        variant = GlassButtonVariant.Secondary,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("salary_export_csv_button")
                                    )
                                }
                            }
                        }
                    } else {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs)
                        ) {
                            if (canEdit) {
                                GlassButton(
                                    text = p10Label(
                                        isHindi,
                                        "उपस्थिति से वेतन गणना करें",
                                        "Pull Attendance & Compute"
                                    ),
                                    onClick = onPullAndCompute,
                                    leadingIcon = Icons.Filled.Sync,
                                    variant = GlassButtonVariant.Primary,
                                    modifier = Modifier.testTag("salary_compute_sheet_button")
                                )
                            }
                            if (records.isNotEmpty()) {
                                GlassButton(
                                    text = p10Label(isHindi, "माह सारांश PDF", "Month PDF"),
                                    onClick = onPrintMonthSummary,
                                    leadingIcon = Icons.Filled.PictureAsPdf,
                                    variant = GlassButtonVariant.Secondary,
                                    modifier = Modifier.testTag("salary_month_pdf_button")
                                )
                                GlassButton(
                                    text = "CSV",
                                    onClick = onExportCsv,
                                    leadingIcon = Icons.Filled.Share,
                                    variant = GlassButtonVariant.Secondary,
                                    modifier = Modifier.testTag("salary_export_csv_button")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffMonthlySalaryCard(
    record: SalaryMonthlyRecord,
    isHindi: Boolean,
    canEdit: Boolean,
    entityLookup: EntityLookup,
    onAdjust: () -> Unit,
    onMarkPaid: () -> Unit,
    onPrintA4: () -> Unit,
    onPrintA5: () -> Unit
) {
    val colors = AppTheme.colors
    val spacing = AppTheme.spacing
    val radii = AppTheme.radii
    val isPaid = record.status == SalaryPaymentStatus.PAID
    val resolvedStaff = entityLookup.resolveStaff(
        staffId = record.staffId,
        staffUid = record.staffUid,
        storedName = record.staffName
    )

    GlassCard(
        intensity = GlassIntensity.Regular,
        borderOverride = if (isPaid) BorderStroke(1.dp, colors.positiveAmount.copy(alpha = 0.55f)) else null
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                AdaptiveTitleText(
                    text = resolvedStaff.displayNameWithStatus,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    maxLines = 2
                )
                Text(
                    text = "${record.designation} • Basic ₹${record.basicSalaryRs} + Allowances ₹${record.totalAllowancesRs}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
            Surface(
                color = if (isPaid) colors.positiveAmountContainer else colors.warningMoneyDueContainer,
                shape = RoundedCornerShape(radii.sm)
            ) {
                Text(
                    text = if (isPaid) p10Label(isHindi, "भुगतान पूर्ण", "PAID")
                    else p10Label(isHindi, "बकाया", "PENDING"),
                    color = if (isPaid) colors.positiveAmount else colors.warningMoneyDue,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = spacing.sm, vertical = 5.dp)
                )
            }
        }

        GlassSurface(
            intensity = GlassIntensity.Subtle,
            shape = RoundedCornerShape(radii.sm),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = p10Label(
                    isHindi,
                    "उपस्थिति: उपस्थित ${record.presentDays} • अनुपस्थित ${record.absentDays} • छुट्टी ${record.onLeaveDays} (मुफ्त ${record.freeLeavesApplied}) • हाफ-डे ${record.halfDays} • देरी ${record.lateDays} • कटौती योग्य दिन: ${record.unpaidAbsenceDays}",
                    "Attendance: P ${record.presentDays} • A ${record.absentDays} • Leave ${record.onLeaveDays} (Free ${record.freeLeavesApplied}) • Half ${record.halfDays} • Late ${record.lateDays} • Unpaid Days: ${record.unpaidAbsenceDays}"
                ),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.padding(spacing.sm)
            )
        }

        Text(
            text = "Gross: ₹${record.grossEarningsRs}  |  Att. Ded: -₹${record.attendanceDeductionRs}  |  Fixed Ded: -₹${record.totalFixedDeductionsRs}  |  Advance Ded: -₹${record.advanceDeductionRs}",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textPrimary
        )

        if (record.manualAdjustmentRs != 0) {
            val sign = if (record.manualAdjustmentRs > 0) "+" else ""
            Text(
                text = p10Label(
                    isHindi,
                    "हस्त समायोजन (Manual Adjustment): ${sign}₹${record.manualAdjustmentRs} • कारण: ${record.adjustmentRemark}",
                    "Manual Adjustment: ${sign}₹${record.manualAdjustmentRs} • Remark: ${record.adjustmentRemark}"
                ),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.primaryAccent
            )
        }

        if (record.lastLockOverrideReason.isNotBlank()) {
            Text(
                text = p10Label(
                    isHindi,
                    "लॉक के बाद संशोधन कारण: ${record.lastLockOverrideReason}",
                    "Post-lock change reason: ${record.lastLockOverrideReason}"
                ),
                style = MaterialTheme.typography.labelSmall,
                color = colors.negativeAmount
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val tight = AdaptiveLayoutRules.isTightLayout(maxWidth, LocalDensity.current.fontScale)
            if (tight) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = p10Label(isHindi, "शुद्ध देय वेतन: ₹${record.netPayableRs}", "Net Salary: ₹${record.netPayableRs}"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.primaryAccent,
                        modifier = Modifier.testTag("salary_net_value_${record.staffId}")
                    )
                    if (isPaid) {
                        Text(
                            text = "${record.paidDateIso} • ${record.paymentMode.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.positiveAmount
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = p10Label(isHindi, "शुद्ध देय वेतन: ₹${record.netPayableRs}", "Net Salary: ₹${record.netPayableRs}"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.primaryAccent,
                        modifier = Modifier.testTag("salary_net_value_${record.staffId}")
                    )
                    if (isPaid) {
                        Text(
                            text = "${record.paidDateIso} • ${record.paymentMode.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.positiveAmount
                        )
                    }
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            if (canEdit) {
                GlassButton(
                    text = p10Label(isHindi, "संशोधन", "Adjust"),
                    onClick = onAdjust,
                    leadingIcon = Icons.Filled.Edit,
                    variant = GlassButtonVariant.Secondary,
                    modifier = Modifier.testTag("salary_adjust_${record.staffId}")
                )
                GlassButton(
                    text = if (isPaid) p10Label(isHindi, "भुगतान बदलें", "Update Pay")
                    else p10Label(isHindi, "भुगतान करें", "Mark Paid"),
                    onClick = onMarkPaid,
                    leadingIcon = AppIcons.Salary,
                    variant = GlassButtonVariant.Primary,
                    modifier = Modifier.testTag("salary_pay_${record.staffId}")
                )
            }
            GlassButton(
                text = "A4 Slip",
                onClick = onPrintA4,
                leadingIcon = Icons.Filled.PictureAsPdf,
                variant = GlassButtonVariant.Secondary,
                modifier = Modifier.testTag("salary_slip_a4_${record.staffId}")
            )
            GlassButton(
                text = "A5 Slip",
                onClick = onPrintA5,
                leadingIcon = Icons.Filled.PictureAsPdf,
                variant = GlassButtonVariant.Secondary,
                modifier = Modifier.testTag("salary_slip_a5_${record.staffId}")
            )
        }
    }
}

@Composable
internal fun StaffSalarySetupTab(
    isHindi: Boolean,
    canEdit: Boolean,
    profiles: List<StaffSalaryProfileRecord>,
    entityLookup: EntityLookup,
    onSyncTeachers: () -> Unit,
    onAddStaff: () -> Unit,
    onEditStaff: (StaffSalaryProfileRecord) -> Unit,
    onDeleteStaff: (StaffSalaryProfileRecord) -> Unit
) {
    val colors = AppTheme.colors
    val spacing = AppTheme.spacing

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(
                start = spacing.lg,
                end = spacing.lg,
                top = spacing.md,
                bottom = spacing.lg
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            if (profiles.isEmpty()) {
                item {
                    EmptyState(
                        icon = AppIcons.Students,
                        title = p10Label(isHindi, "कोई स्टाफ सेटअप नहीं", "No Staff Salary Profiles"),
                        message = p10Label(
                            isHindi,
                            "शिक्षकों या गैर-शैक्षणिक स्टाफ (क्लर्क, ड्राइवर, चपरासी आदि) का वेतन सेटअप जोड़ने के लिए नीचे बटन दबाएँ।",
                            "Tap 'Import Teachers' or 'Add Staff' below to configure basic salary, allowances, and deductions."
                        )
                    )
                }
            } else {
                items(profiles, key = { it.id }) { prof ->
                    val resolvedStaff = entityLookup.resolveStaff(
                        staffId = prof.staffId,
                        staffUid = prof.linkedMemberUid,
                        storedName = prof.staffName,
                        isTeachingStaff = prof.isTeachingStaff
                    )
                    GlassCard(intensity = GlassIntensity.Regular) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                AdaptiveTitleText(
                                    text = resolvedStaff.displayNameWithStatus,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    maxLines = 2
                                )
                                Text(
                                    text = "${prof.designation} • " +
                                        (if (prof.allSchools) p10Label(isHindi, "सभी स्कूल", "All Schools") else p10Label(isHindi, "यह स्कूल", "This School")) +
                                        (if (prof.joiningDateIso.isNotBlank()) " • Joining: ${prof.joiningDateIso}" else ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                            if (canEdit) {
                                Row {
                                    IconButton(
                                        onClick = { onEditStaff(prof) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = "Edit staff salary",
                                            tint = colors.primaryAccent
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteStaff(prof) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "Delete staff salary",
                                            tint = colors.negativeAmount
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = "Basic: ₹${prof.basicMonthlySalaryRs}  |  Allowances: +₹${prof.totalAllowancesRs}  |  Fixed Deductions: -₹${prof.totalFixedDeductionsRs}  |  Gross: ₹${prof.grossMonthlySalaryRs}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                    }
                }
            }
        }

        if (canEdit) {
            StickyGlassActionBar(applyNavigationBarInsets = false) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val tight = AdaptiveLayoutRules.isTightLayout(maxWidth, LocalDensity.current.fontScale)
                    if (tight) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs)
                        ) {
                            GlassButton(
                                text = p10Label(isHindi, "नया स्टाफ जोड़ें", "Add Staff"),
                                onClick = onAddStaff,
                                leadingIcon = Icons.Filled.Add,
                                variant = GlassButtonVariant.Primary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("salary_add_staff_button")
                            )
                            GlassButton(
                                text = p10Label(isHindi, "शिक्षक इम्पोर्ट करें", "Import Teachers"),
                                onClick = onSyncTeachers,
                                leadingIcon = Icons.Filled.Sync,
                                variant = GlassButtonVariant.Secondary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("salary_sync_teachers_button")
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                        ) {
                            GlassButton(
                                text = p10Label(isHindi, "शिक्षक इम्पोर्ट करें", "Import Teachers"),
                                onClick = onSyncTeachers,
                                leadingIcon = Icons.Filled.Sync,
                                variant = GlassButtonVariant.Secondary,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("salary_sync_teachers_button")
                            )
                            GlassButton(
                                text = p10Label(isHindi, "नया स्टाफ जोड़ें", "Add Staff"),
                                onClick = onAddStaff,
                                leadingIcon = Icons.Filled.Add,
                                variant = GlassButtonVariant.Primary,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("salary_add_staff_button")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StaffSalaryAdvancesTab(
    isHindi: Boolean,
    canEdit: Boolean,
    advances: List<StaffSalaryAdvanceRecord>,
    profiles: List<StaffSalaryProfileRecord>,
    entityLookup: EntityLookup,
    onIssueAdvanceClick: () -> Unit,
    onRepayAdvanceClick: (StaffSalaryAdvanceRecord) -> Unit
) {
    val colors = AppTheme.colors
    val spacing = AppTheme.spacing
    val radii = AppTheme.radii

    val totalOutstanding = advances
        .filter { it.status == SalaryAdvanceStatus.ACTIVE }
        .sumOf { it.remainingBalanceRs }
    val activeCount = advances.count { it.status == SalaryAdvanceStatus.ACTIVE }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(
                start = spacing.lg,
                end = spacing.lg,
                top = spacing.md,
                bottom = spacing.lg
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            item {
                KeyNumberSummaryCard(
                    title = p10Label(isHindi, "स्टाफ अग्रिम व लोन", "Staff Advances & Loans"),
                    keyLabel = p10Label(isHindi, "कुल बकाया अग्रिम / लोन", "Total Outstanding Advances"),
                    keyValue = "₹$totalOutstanding",
                    keyValueTestTag = "salary_advances_outstanding_value",
                    leadingIcon = AppIcons.Salary,
                    isWarning = totalOutstanding > 0,
                    badgeText = p10Label(isHindi, "$activeCount सक्रिय", "$activeCount Active"),
                    details = listOf(
                        SummaryDetailMetric(
                            label = p10Label(isHindi, "कुल रिकॉर्ड", "Total Records"),
                            value = "${advances.size}"
                        ),
                        SummaryDetailMetric(
                            label = p10Label(isHindi, "बकाया अग्रिम", "Active Advances"),
                            value = "$activeCount"
                        )
                    )
                )
            }

            if (advances.isEmpty()) {
                item {
                    EmptyState(
                        icon = AppIcons.Salary,
                        title = p10Label(isHindi, "कोई अग्रिम दर्ज नहीं", "No Advances Recorded"),
                        message = p10Label(
                            isHindi,
                            "कोई अग्रिम या लोन दर्ज नहीं है। अग्रिम देने पर हर महीने की वेतन पर्ची से किस्त अपने-आप कट सकती है।",
                            "No staff advances or loans recorded yet. Advances can deduct an automatic monthly instalment on the salary sheet."
                        )
                    )
                }
            } else {
                items(advances, key = { it.id }) { adv ->
                    val isClosed = adv.status == SalaryAdvanceStatus.CLOSED || adv.remainingBalanceRs <= 0
                    val progress = if (adv.principalAmountRs > 0) {
                        (adv.repaidAmountRs.toFloat() / adv.principalAmountRs.toFloat()).coerceIn(0f, 1f)
                    } else 1f
                    val resolvedStaff = entityLookup.resolveStaff(
                        staffId = adv.staffId,
                        staffUid = adv.staffUid,
                        storedName = adv.staffName
                    )

                    GlassCard(intensity = GlassIntensity.Regular) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                AdaptiveTitleText(
                                    text = resolvedStaff.displayNameWithStatus,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    maxLines = 2
                                )
                                Text(
                                    text = "${adv.advanceDateIso} • ${adv.paymentMode.label}" +
                                        if (adv.note.isNotBlank()) " • ${adv.note}" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                            Surface(
                                color = if (isClosed) colors.positiveAmountContainer else colors.warningMoneyDueContainer,
                                shape = RoundedCornerShape(radii.sm)
                            ) {
                                Text(
                                    text = if (isClosed) adv.status.hindiLabel else "Balance ₹${adv.remainingBalanceRs}",
                                    color = if (isClosed) colors.positiveAmount else colors.warningMoneyDue,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = spacing.sm, vertical = 4.dp)
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { progress },
                            color = if (isClosed) colors.positiveAmount else colors.primaryAccent,
                            trackColor = colors.solidBorder.copy(alpha = 0.35f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                        )

                        Text(
                            text = p10Label(
                                isHindi,
                                "मूल राशि: ₹${adv.principalAmountRs} • चुकाया गया: ₹${adv.repaidAmountRs} • शेष: ₹${adv.remainingBalanceRs} • मासिक किस्त: ₹${adv.monthlyInstalmentRs}",
                                "Principal: ₹${adv.principalAmountRs} • Repaid: ₹${adv.repaidAmountRs} • Balance: ₹${adv.remainingBalanceRs} • Monthly Instalment: ₹${adv.monthlyInstalmentRs}"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textPrimary
                        )

                        if (adv.repayments.isNotEmpty()) {
                            Text(
                                text = adv.repayments.takeLast(3).joinToString("  |  ") {
                                    "${it.dateIso}: ₹${it.amountRs} (${if (it.isAutoFromSalarySlip) "Auto Slip" else "Manual"})"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }

                        if (canEdit && !isClosed) {
                            GlassButton(
                                text = p10Label(isHindi, "किस्त / वापसी दर्ज करें", "Record Repayment"),
                                onClick = { onRepayAdvanceClick(adv) },
                                leadingIcon = AppIcons.Salary,
                                variant = GlassButtonVariant.Secondary,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        if (canEdit && profiles.isNotEmpty()) {
            StickyGlassActionBar(applyNavigationBarInsets = false) {
                GlassButton(
                    text = p10Label(isHindi, "अग्रिम दें", "Give Advance"),
                    onClick = onIssueAdvanceClick,
                    leadingIcon = Icons.Filled.Add,
                    variant = GlassButtonVariant.Primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("salary_issue_advance_button")
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SalaryRulesAndAuditTab(
    isHindi: Boolean,
    canEdit: Boolean,
    isOwner: Boolean,
    ruleConfig: SalaryRuleConfig,
    auditLogs: List<SalaryAuditLogRecord>,
    deletedUserUids: Set<String> = emptySet(),
    onSaveRuleConfig: (SalaryRuleConfig) -> Unit
) {
    val colors = AppTheme.colors
    val spacing = AppTheme.spacing

    var perDayBasis by remember(ruleConfig) { mutableStateOf(ruleConfig.perDayBasis) }
    var freeLeavesText by remember(ruleConfig) { mutableStateOf(ruleConfig.freeLeavesPerMonth.toString()) }
    var halfDayWeightText by remember(ruleConfig) { mutableStateOf(ruleConfig.halfDayAbsenceWeight.toString()) }
    var halfDayUsesFreeLeave by remember(ruleConfig) { mutableStateOf(ruleConfig.halfDayConsumesFreeLeave) }
    var lateDaysPenaltyText by remember(ruleConfig) { mutableStateOf(ruleConfig.lateDaysPerHalfDayPenalty.toString()) }
    var fixedPerDayText by remember(ruleConfig) { mutableStateOf(ruleConfig.fixedPerAbsentDayDeductionRs.toString()) }
    var allowTeacherSelfView by remember(ruleConfig) { mutableStateOf(ruleConfig.allowTeachersToViewOwnSlips) }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(
                start = spacing.lg,
                end = spacing.lg,
                top = spacing.md,
                bottom = spacing.lg
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            item {
                CollapsibleGlassSection(
                    title = p10Label(
                        isHindi,
                        "स्कूल वेतन व उपस्थिति कटौती नियम",
                        "Per-School Attendance & Salary Rules"
                    ),
                    subtitle = p10Label(
                        isHindi,
                        "छुट्टी, हाफ-डे, देरी व शिक्षक पहुँच सेटिंग",
                        "Leaves, half-day, late rules & slip visibility"
                    ),
                    leadingIcon = Icons.Filled.Tune,
                    initiallyExpanded = true
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        SalaryPerDayBasis.entries.forEach { basis ->
                            GlassChip(
                                label = if (isHindi) basis.hindiLabel else basis.englishLabel,
                                selected = perDayBasis == basis,
                                onClick = { if (canEdit) perDayBasis = basis }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            GlassTextField(
                                value = freeLeavesText,
                                onValueChange = { if (canEdit) freeLeavesText = it.filter { c -> c.isDigit() } },
                                label = p10Label(isHindi, "मुफ्त छुट्टी / माह", "Free Leaves / Month"),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            GlassTextField(
                                value = halfDayWeightText,
                                onValueChange = { if (canEdit) halfDayWeightText = it },
                                label = p10Label(isHindi, "हाफ-डे भार (0.5)", "Half-Day Weight"),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            GlassTextField(
                                value = lateDaysPenaltyText,
                                onValueChange = { if (canEdit) lateDaysPenaltyText = it.filter { c -> c.isDigit() } },
                                label = p10Label(isHindi, "कितनी देरी पर 0.5 दिन कटे (0=बंद)", "Lates per 0.5d Ded (0=Off)"),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            GlassTextField(
                                value = fixedPerDayText,
                                onValueChange = { if (canEdit) fixedPerDayText = it.filter { c -> c.isDigit() } },
                                label = p10Label(isHindi, "निश्चित ₹/दिन (0=ऑटो)", "Fixed ₹/Day (0=Auto)"),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = p10Label(
                                isHindi,
                                "हाफ-डे को पहले मुफ्त छुट्टी में समायोजित करें",
                                "Half-days consume remaining free leave balance first"
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = halfDayUsesFreeLeave,
                            onCheckedChange = { if (canEdit) halfDayUsesFreeLeave = it }
                        )
                    }

                    HorizontalDivider(color = colors.solidBorder.copy(alpha = 0.55f))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = p10Label(
                                    isHindi,
                                    "शिक्षकों को अपनी वेतन पर्ची देखने की अनुमति दें (केवल Owner)",
                                    "Allow teachers to view their own salary slips (Owner only)"
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary
                            )
                            Text(
                                text = p10Label(
                                    isHindi,
                                    "चालू करने पर शिक्षक केवल अपनी स्वयं की वेतन पर्ची देख और डाउनलोड कर सकेंगे।",
                                    "When enabled, teachers see only their own salary slips on Teacher Home."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        Switch(
                            checked = allowTeacherSelfView,
                            enabled = isOwner,
                            onCheckedChange = { if (isOwner) allowTeacherSelfView = it },
                            modifier = Modifier.testTag("salary_teacher_self_view_switch")
                        )
                    }
                }
            }

            item {
                AdaptiveTitleText(
                    text = p10Label(isHindi, "वेतन ऑडिट लॉग (${auditLogs.size})", "Salary Audit Log (${auditLogs.size})"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            }

            if (auditLogs.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Filled.History,
                        title = p10Label(isHindi, "कोई ऑडिट लॉग नहीं", "No Audit Entries Yet"),
                        message = p10Label(
                            isHindi,
                            "वेतन में किए गए लॉक, अनलॉक या संशोधन बदलाव यहाँ दिखेंगे।",
                            "Salary locks, unlocks, and post-lock overrides will appear here."
                        )
                    )
                }
            } else {
                items(auditLogs.take(40), key = { it.id }) { log ->
                    GlassCard(intensity = GlassIntensity.Subtle) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = log.action,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.primaryAccent
                            )
                            Text(
                                text = log.yearMonth,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                        Text(
                            text = log.summary,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                        if (log.reason.isNotBlank()) {
                            Text(
                                text = "Reason: ${log.reason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        val actorLabel = AuthorDisplayHelper.resolveAuthorName(
                            authorUid = log.actorUid,
                            storedName = log.actorName,
                            deletedUserUids = deletedUserUids,
                            fallback = ""
                        )
                        if (actorLabel.isNotBlank()) {
                            Text(
                                text = "By: $actorLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }
        }

        if (canEdit) {
            StickyGlassActionBar(applyNavigationBarInsets = false) {
                GlassButton(
                    text = p10Label(isHindi, "वेतन नियम सेव करें", "Save Salary Rules"),
                    onClick = {
                        onSaveRuleConfig(
                            ruleConfig.copy(
                                perDayBasis = perDayBasis,
                                freeLeavesPerMonth = freeLeavesText.toIntOrNull()?.coerceIn(0, 31) ?: 1,
                                halfDayAbsenceWeight = halfDayWeightText.toDoubleOrNull()?.coerceIn(0.0, 1.0) ?: 0.5,
                                halfDayConsumesFreeLeave = halfDayUsesFreeLeave,
                                lateDaysPerHalfDayPenalty = lateDaysPenaltyText.toIntOrNull()?.coerceIn(0, 31) ?: 3,
                                fixedPerAbsentDayDeductionRs = fixedPerDayText.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                                allowTeachersToViewOwnSlips = if (isOwner) allowTeacherSelfView else ruleConfig.allowTeachersToViewOwnSlips
                            )
                        )
                    },
                    leadingIcon = Icons.Filled.Save,
                    variant = GlassButtonVariant.Primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("salary_save_rules_button")
                )
            }
        }
    }
}

/**
 * Displayed on Teacher Home (`DashboardScreen.kt`) when the Owner enables teacher self-slip access
 * and the logged-in teacher has at least one salary slip.
 */
@Composable
fun TeacherOwnSalarySlipsCard(
    slips: List<SalaryMonthlyRecord>,
    isHindi: Boolean,
    onPrintSlip: (SalaryMonthlyRecord, SalarySlipPageSize) -> Unit,
    modifier: Modifier = Modifier
) {
    if (slips.isEmpty()) return
    val colors = AppTheme.colors
    val spacing = AppTheme.spacing
    val radii = AppTheme.radii

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("teacher_own_salary_slips_card"),
        intensity = GlassIntensity.Prominent
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Icon(
                imageVector = AppIcons.Salary,
                contentDescription = null,
                tint = colors.primaryAccent
            )
            Column(modifier = Modifier.weight(1f)) {
                AdaptiveTitleText(
                    text = p10Label(isHindi, "मेरी वेतन पर्ची (My Salary Slips)", "My Salary Slips"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Text(
                    text = p10Label(
                        isHindi,
                        "Owner द्वारा आपके लिए सक्षम • केवल आपकी स्वयं की पर्ची",
                        "Enabled by Owner • Your personal salary slips"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }

        slips.take(4).forEach { slip ->
            GlassSurface(
                shape = RoundedCornerShape(radii.sm),
                intensity = GlassIntensity.Subtle,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "${slip.yearMonth}  •  Net ₹${slip.netPayableRs}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "P:${slip.presentDays} A:${slip.absentDays} Lv:${slip.onLeaveDays} • ${slip.status.wireValue}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                    ) {
                        GlassButton(
                            text = "A4 PDF",
                            onClick = { onPrintSlip(slip, SalarySlipPageSize.A4) },
                            leadingIcon = Icons.Filled.PictureAsPdf,
                            variant = GlassButtonVariant.Secondary,
                            modifier = Modifier.weight(1f)
                        )
                        GlassButton(
                            text = "A5 PDF",
                            onClick = { onPrintSlip(slip, SalarySlipPageSize.A5) },
                            leadingIcon = Icons.Filled.PictureAsPdf,
                            variant = GlassButtonVariant.Secondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffSalaryProfileEditorDialog(
    existing: StaffSalaryProfileRecord?,
    ruleConfig: SalaryRuleConfig,
    schoolDocId: String,
    isHindi: Boolean,
    onDismiss: () -> Unit,
    onSave: (StaffSalaryProfileRecord) -> Unit
) {
    val colors = AppTheme.colors
    val spacing = AppTheme.spacing

    var name by remember { mutableStateOf(existing?.staffName.orEmpty()) }
    var designation by remember { mutableStateOf(existing?.designation ?: "Teacher") }
    var isTeaching by remember { mutableStateOf(existing?.isTeachingStaff ?: true) }
    var joiningDate by remember { mutableStateOf(existing?.joiningDateIso.orEmpty()) }
    var basicSalary by remember { mutableStateOf((existing?.basicMonthlySalaryRs ?: 15000).toString()) }
    var allSchools by remember { mutableStateOf(existing?.allSchools ?: false) }

    val allowances = remember {
        mutableStateListOf<SalaryComponentItem>().apply {
            addAll(existing?.allowances?.takeIf { it.isNotEmpty() } ?: ruleConfig.defaultAllowances)
        }
    }
    val deductions = remember {
        mutableStateListOf<SalaryComponentItem>().apply {
            addAll(existing?.fixedDeductions?.takeIf { it.isNotEmpty() } ?: ruleConfig.defaultDeductions)
        }
    }
    var newAllowanceName by remember { mutableStateOf("") }
    var newDeductionName by remember { mutableStateOf("") }

    val roles = listOf("Teacher", "Clerk", "Accountant", "Driver", "Peon", "Guard")

    GlassDialog(
        onDismissRequest = onDismiss,
        title = if (existing == null) p10Label(isHindi, "नया स्टाफ वेतन सेटअप", "Add Staff Salary Setup")
        else p10Label(isHindi, "वेतन सेटअप संपादित करें", "Edit Staff Salary Setup"),
        icon = AppIcons.Salary,
        confirmLabel = p10Label(isHindi, "सेव करें", "Save"),
        onConfirm = {
            val base = existing ?: StaffSalaryProfileRecord(primarySchoolId = schoolDocId)
            onSave(
                base.copy(
                    staffName = name.trim(),
                    designation = designation.trim().ifBlank { "Staff" },
                    isTeachingStaff = isTeaching,
                    joiningDateIso = joiningDate.trim(),
                    allSchools = allSchools,
                    primarySchoolId = schoolDocId,
                    basicMonthlySalaryRs = basicSalary.toIntOrNull() ?: 0,
                    allowances = allowances.toList(),
                    fixedDeductions = deductions.toList()
                )
            )
        },
        dismissLabel = p10Label(isHindi, "रद्द करें", "Cancel")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            GlassTextField(
                value = name,
                onValueChange = { name = it },
                label = p10Label(isHindi, "स्टाफ का नाम", "Staff Name"),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                roles.forEach { role ->
                    GlassChip(
                        label = role,
                        selected = designation.equals(role, ignoreCase = true),
                        onClick = {
                            designation = role
                            isTeaching = role == "Teacher"
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    GlassTextField(
                        value = basicSalary,
                        onValueChange = { basicSalary = it.filter { c -> c.isDigit() } },
                        label = p10Label(isHindi, "बेसिक मासिक वेतन ₹", "Basic Salary ₹"),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    GlassTextField(
                        value = joiningDate,
                        onValueChange = { joiningDate = it },
                        label = p10Label(isHindi, "नियुक्ति तिथि (YYYY-MM-DD)", "Joining Date"),
                        singleLine = true
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = allSchools, onCheckedChange = { allSchools = it })
                Text(
                    text = p10Label(isHindi, "सभी स्कूलों में नियुक्त (All Schools)", "Assigned to All Schools"),
                    color = colors.textPrimary
                )
            }

            CollapsibleGlassSection(
                title = p10Label(isHindi, "भत्ते (Allowances ₹)", "Allowances (₹)"),
                badgeText = "${allowances.size}",
                initiallyExpanded = true
            ) {
                allowances.forEachIndexed { idx, item ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                    ) {
                        Text(
                            text = item.name,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textPrimary
                        )
                        Box(modifier = Modifier.width(110.dp)) {
                            GlassTextField(
                                value = item.amountRs.toString(),
                                onValueChange = { v ->
                                    allowances[idx] = item.copy(amountRs = v.filter { it.isDigit() }.toIntOrNull() ?: 0)
                                },
                                label = "₹",
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        GlassTextField(
                            value = newAllowanceName,
                            onValueChange = { newAllowanceName = it },
                            label = p10Label(isHindi, "नया भत्ता जोड़ें", "New Allowance"),
                            singleLine = true
                        )
                    }
                    GlassButton(
                        text = "+ Add",
                        onClick = {
                            if (newAllowanceName.isNotBlank()) {
                                allowances.add(SalaryComponentItem(name = newAllowanceName.trim(), amountRs = 0))
                                newAllowanceName = ""
                            }
                        },
                        variant = GlassButtonVariant.Text
                    )
                }
            }

            CollapsibleGlassSection(
                title = p10Label(isHindi, "निश्चित कटौती (Fixed Deductions ₹)", "Fixed Deductions (₹)"),
                badgeText = "${deductions.size}",
                initiallyExpanded = false
            ) {
                deductions.forEachIndexed { idx, item ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                    ) {
                        Text(
                            text = item.name,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textPrimary
                        )
                        Box(modifier = Modifier.width(110.dp)) {
                            GlassTextField(
                                value = item.amountRs.toString(),
                                onValueChange = { v ->
                                    deductions[idx] = item.copy(amountRs = v.filter { it.isDigit() }.toIntOrNull() ?: 0)
                                },
                                label = "₹",
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        GlassTextField(
                            value = newDeductionName,
                            onValueChange = { newDeductionName = it },
                            label = p10Label(isHindi, "नई कटौती जोड़ें", "New Deduction"),
                            singleLine = true
                        )
                    }
                    GlassButton(
                        text = "+ Add",
                        onClick = {
                            if (newDeductionName.isNotBlank()) {
                                deductions.add(SalaryComponentItem(name = newDeductionName.trim(), amountRs = 0))
                                newDeductionName = ""
                            }
                        },
                        variant = GlassButtonVariant.Text
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SalaryRecordAdjustDialog(
    record: SalaryMonthlyRecord,
    isMonthLocked: Boolean,
    isHindi: Boolean,
    entityLookup: EntityLookup,
    onDismiss: () -> Unit,
    onSave: (Int, Int, Int, Int, Int, Int, Int, String, String, (String) -> Unit) -> Unit
) {
    val colors = AppTheme.colors
    val spacing = AppTheme.spacing
    val resolvedStaff = entityLookup.resolveStaff(
        staffId = record.staffId,
        staffUid = record.staffUid,
        storedName = record.staffName
    )
    var present by remember { mutableStateOf(record.presentDays.toString()) }
    var absent by remember { mutableStateOf(record.absentDays.toString()) }
    var leave by remember { mutableStateOf(record.onLeaveDays.toString()) }
    var halfDay by remember { mutableStateOf(record.halfDays.toString()) }
    var late by remember { mutableStateOf(record.lateDays.toString()) }
    var advanceDed by remember { mutableStateOf(record.advanceDeductionRs.toString()) }
    var isBonus by remember { mutableStateOf(record.manualAdjustmentRs >= 0) }
    var manualAdjAbs by remember { mutableStateOf(kotlin.math.abs(record.manualAdjustmentRs).toString()) }
    var remark by remember { mutableStateOf(record.adjustmentRemark) }
    var lockReason by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = p10Label(isHindi, "वेतन संशोधन: ${resolvedStaff.displayNameWithStatus}", "Adjust Salary: ${resolvedStaff.displayNameWithStatus}"),
        icon = Icons.Filled.Edit,
        confirmLabel = p10Label(isHindi, "सेव करें", "Save"),
        onConfirm = {
            val adjAbs = manualAdjAbs.toIntOrNull() ?: 0
            val signedAdj = if (isBonus) adjAbs else -adjAbs
            onSave(
                present.toIntOrNull() ?: 0,
                absent.toIntOrNull() ?: 0,
                leave.toIntOrNull() ?: 0,
                halfDay.toIntOrNull() ?: 0,
                late.toIntOrNull() ?: 0,
                advanceDed.toIntOrNull() ?: 0,
                signedAdj,
                remark,
                lockReason
            ) { errorText = it }
        },
        dismissLabel = p10Label(isHindi, "रद्द करें", "Cancel")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    GlassTextField(
                        value = present,
                        onValueChange = { present = it.filter { c -> c.isDigit() } },
                        label = "Present",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    GlassTextField(
                        value = absent,
                        onValueChange = { absent = it.filter { c -> c.isDigit() } },
                        label = "Absent",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    GlassTextField(
                        value = leave,
                        onValueChange = { leave = it.filter { c -> c.isDigit() } },
                        label = "Leave",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    GlassTextField(
                        value = halfDay,
                        onValueChange = { halfDay = it.filter { c -> c.isDigit() } },
                        label = "Half-Day",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    GlassTextField(
                        value = late,
                        onValueChange = { late = it.filter { c -> c.isDigit() } },
                        label = "Late",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    GlassTextField(
                        value = advanceDed,
                        onValueChange = { advanceDed = it.filter { c -> c.isDigit() } },
                        label = "Adv. Ded ₹",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            }

            HorizontalDivider(color = colors.solidBorder.copy(alpha = 0.55f))
            Text(
                text = p10Label(isHindi, "हस्त समायोजन (Manual Adjustment)", "Hand Adjustment"),
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                GlassChip(
                    label = p10Label(isHindi, "+ बोनस / जोड़ें", "+ Bonus / Add"),
                    selected = isBonus,
                    onClick = { isBonus = true }
                )
                GlassChip(
                    label = p10Label(isHindi, "- अतिरिक्त कटौती", "- Extra Deduct"),
                    selected = !isBonus,
                    isWarning = !isBonus,
                    onClick = { isBonus = false }
                )
            }
            GlassTextField(
                value = manualAdjAbs,
                onValueChange = { manualAdjAbs = it.filter { c -> c.isDigit() }; errorText = null },
                label = p10Label(isHindi, "समायोजन राशि ₹", "Adjustment Amount ₹"),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            GlassTextField(
                value = remark,
                onValueChange = { remark = it; errorText = null },
                label = p10Label(isHindi, "टिप्पणी / कारण (अनिवार्य यदि राशि > 0)", "Remark (Mandatory when adjusted)"),
                modifier = Modifier.fillMaxWidth()
            )

            if (isMonthLocked) {
                GlassTextField(
                    value = lockReason,
                    onValueChange = { lockReason = it; errorText = null },
                    label = p10Label(isHindi, "लॉक माह में बदलाव का कारण (अनिवार्य)", "Reason for changing locked month (Required)"),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (errorText != null) {
                Text(errorText!!, color = colors.negativeAmount, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SalaryMarkPaidDialog(
    record: SalaryMonthlyRecord,
    isMonthLocked: Boolean,
    isHindi: Boolean,
    entityLookup: EntityLookup,
    onDismiss: () -> Unit,
    onConfirmPay: (String, PaymentMode, String, String, (String) -> Unit) -> Unit
) {
    val colors = AppTheme.colors
    val spacing = AppTheme.spacing
    val resolvedStaff = entityLookup.resolveStaff(
        staffId = record.staffId,
        staffUid = record.staffUid,
        storedName = record.staffName
    )
    var dateIso by remember { mutableStateOf(record.paidDateIso.ifBlank { Phase6DateUtils.todayIso() }) }
    var mode by remember { mutableStateOf(record.paymentMode) }
    var ref by remember { mutableStateOf(record.paymentReference) }
    var lockReason by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = p10Label(isHindi, "वेतन भुगतान करें: ₹${record.netPayableRs}", "Pay Salary: ₹${record.netPayableRs}"),
        icon = AppIcons.Salary,
        confirmLabel = p10Label(isHindi, "भुगतान पूर्ण करें", "Confirm Paid"),
        onConfirm = { onConfirmPay(dateIso, mode, ref, lockReason) { errorText = it } },
        dismissLabel = p10Label(isHindi, "रद्द करें", "Cancel")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Text(
                text = "${resolvedStaff.displayNameWithStatus} (${record.yearMonth})" +
                    if (record.advanceDeductionRs > 0) " • Advance Instalment ₹${record.advanceDeductionRs} will be deducted automatically" else "",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            GlassTextField(
                value = dateIso,
                onValueChange = { dateIso = it; errorText = null },
                label = p10Label(isHindi, "भुगतान तिथि (YYYY-MM-DD)", "Paid Date (YYYY-MM-DD)"),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                PaymentMode.entries.forEach { pm ->
                    GlassChip(
                        label = pm.label,
                        selected = mode == pm,
                        onClick = { mode = pm }
                    )
                }
            }
            GlassTextField(
                value = ref,
                onValueChange = { ref = it },
                label = p10Label(isHindi, "भुगतान संदर्भ / चेक / UPI नं.", "Reference / UTR / Cheque No."),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (isMonthLocked) {
                GlassTextField(
                    value = lockReason,
                    onValueChange = { lockReason = it; errorText = null },
                    label = p10Label(isHindi, "लॉक माह में बदलाव का कारण (अनिवार्य)", "Reason for locked month change"),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Text(
                text = p10Label(
                    isHindi,
                    "नोट: यह भुगतान कैश बुक (Phase 10) में अपने-आप खर्च के रूप में दिखेगा (दोबारा दर्ज करने की आवश्यकता नहीं)।",
                    "Note: This salary payment automatically appears in the Phase 10 Cash Book as an expense without double entry."
                ),
                style = MaterialTheme.typography.labelSmall,
                color = colors.positiveAmount
            )
            if (errorText != null) {
                Text(errorText!!, color = colors.negativeAmount, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IssueSalaryAdvanceDialog(
    profiles: List<StaffSalaryProfileRecord>,
    isHindi: Boolean,
    entityLookup: EntityLookup,
    onDismiss: () -> Unit,
    onSave: (StaffSalaryProfileRecord, String, Int, Int, PaymentMode, String, (String) -> Unit) -> Unit
) {
    val colors = AppTheme.colors
    val spacing = AppTheme.spacing
    var selectedStaff by remember { mutableStateOf(profiles.firstOrNull()) }
    var dateIso by remember { mutableStateOf(Phase6DateUtils.todayIso()) }
    var principal by remember { mutableStateOf("") }
    var instalment by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(PaymentMode.CASH) }
    var note by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = p10Label(isHindi, "स्टाफ अग्रिम / लोन दें", "Give Staff Advance / Loan"),
        icon = AppIcons.Salary,
        confirmLabel = p10Label(isHindi, "सेव करें", "Save"),
        onConfirm = {
            val staff = selectedStaff
            if (staff == null) {
                errorText = "Select a staff member"
                return@GlassDialog
            }
            onSave(
                staff,
                dateIso,
                principal.toIntOrNull() ?: 0,
                instalment.toIntOrNull() ?: 0,
                mode,
                note
            ) { errorText = it }
        },
        dismissLabel = p10Label(isHindi, "रद्द करें", "Cancel")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Text(
                text = p10Label(isHindi, "स्टाफ चुनें:", "Select Staff:"),
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                profiles.forEach { prof ->
                    val resolvedStaff = entityLookup.resolveStaff(prof.staffId, prof.linkedMemberUid, prof.staffName, prof.isTeachingStaff)
                    GlassChip(
                        label = resolvedStaff.displayNameWithStatus,
                        selected = selectedStaff?.staffId == prof.staffId,
                        onClick = { selectedStaff = prof }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    GlassTextField(
                        value = principal,
                        onValueChange = { principal = it.filter { c -> c.isDigit() }; errorText = null },
                        label = p10Label(isHindi, "अग्रिम राशि ₹", "Advance Amount ₹"),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    GlassTextField(
                        value = instalment,
                        onValueChange = { instalment = it.filter { c -> c.isDigit() } },
                        label = p10Label(isHindi, "मासिक किस्त ₹", "Monthly Ded. ₹"),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            }
            GlassTextField(
                value = dateIso,
                onValueChange = { dateIso = it },
                label = "Date (YYYY-MM-DD)",
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                PaymentMode.entries.forEach { pm ->
                    GlassChip(label = pm.label, selected = mode == pm, onClick = { mode = pm })
                }
            }
            GlassTextField(
                value = note,
                onValueChange = { note = it },
                label = p10Label(isHindi, "विवरण / कारण", "Note / Reason"),
                modifier = Modifier.fillMaxWidth()
            )
            if (errorText != null) {
                Text(errorText!!, color = colors.negativeAmount, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManualAdvanceRepaymentDialog(
    advance: StaffSalaryAdvanceRecord,
    isHindi: Boolean,
    entityLookup: EntityLookup,
    onDismiss: () -> Unit,
    onSave: (Int, String, PaymentMode, String, (String) -> Unit) -> Unit
) {
    val colors = AppTheme.colors
    val spacing = AppTheme.spacing
    val resolvedStaff = entityLookup.resolveStaff(advance.staffId, advance.staffUid, advance.staffName)
    var amount by remember { mutableStateOf(advance.suggestedCurrentMonthDeductionRs.toString()) }
    var dateIso by remember { mutableStateOf(Phase6DateUtils.todayIso()) }
    var mode by remember { mutableStateOf(PaymentMode.CASH) }
    var note by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = p10Label(isHindi, "अग्रिम वापसी: ${resolvedStaff.displayNameWithStatus}", "Advance Repayment: ${resolvedStaff.displayNameWithStatus}"),
        icon = AppIcons.Salary,
        confirmLabel = p10Label(isHindi, "सेव करें", "Save"),
        onConfirm = {
            onSave(amount.toIntOrNull() ?: 0, dateIso, mode, note) { errorText = it }
        },
        dismissLabel = p10Label(isHindi, "रद्द करें", "Cancel")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Text(
                text = "Remaining Balance: ₹${advance.remainingBalanceRs}",
                fontWeight = FontWeight.Bold,
                color = colors.primaryAccent
            )
            GlassTextField(
                value = amount,
                onValueChange = { amount = it.filter { c -> c.isDigit() }; errorText = null },
                label = p10Label(isHindi, "वापसी राशि ₹", "Repayment Amount ₹"),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            GlassTextField(
                value = dateIso,
                onValueChange = { dateIso = it },
                label = "Date (YYYY-MM-DD)",
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                PaymentMode.entries.forEach { pm ->
                    GlassChip(label = pm.label, selected = mode == pm, onClick = { mode = pm })
                }
            }
            GlassTextField(
                value = note,
                onValueChange = { note = it },
                label = p10Label(isHindi, "टिप्पणी", "Note"),
                modifier = Modifier.fillMaxWidth()
            )
            if (errorText != null) {
                Text(errorText!!, color = colors.negativeAmount, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun SalaryMonthLockDialog(
    yearMonth: String,
    currentlyLocked: Boolean,
    isHindi: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, (String) -> Unit) -> Unit
) {
    val colors = AppTheme.colors
    val spacing = AppTheme.spacing
    var note by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = if (currentlyLocked) p10Label(isHindi, "वेतन माह अनलॉक करें ($yearMonth)", "Unlock Salary Month ($yearMonth)")
        else p10Label(isHindi, "वेतन माह लॉक करें ($yearMonth)", "Lock Finished Salary Month ($yearMonth)"),
        icon = if (currentlyLocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
        confirmLabel = if (currentlyLocked) "Unlock" else "Lock Month",
        onConfirm = { onConfirm(note) { errorText = it } },
        dismissLabel = p10Label(isHindi, "रद्द करें", "Cancel"),
        isDestructiveConfirm = !currentlyLocked
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Text(
                text = if (currentlyLocked) {
                    p10Label(
                        isHindi,
                        "लॉक किए गए माह को अनलॉक करने के लिए कारण दर्ज करना अनिवार्य है। यह ऑडिट लॉग में दर्ज होगा।",
                        "Please enter a mandatory reason to unlock this finished month. This will be recorded in the salary audit log."
                    )
                } else {
                    p10Label(
                        isHindi,
                        "माह लॉक करने के बाद किसी भी संशोधन के लिए कारण देना अनिवार्य होगा और हर बदलाव ऑडिट लॉग में दर्ज होगा।",
                        "Once locked by the Owner, any future changes to $yearMonth will require a mandatory reason and will be logged."
                    )
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
            GlassTextField(
                value = note,
                onValueChange = { note = it; errorText = null },
                label = if (currentlyLocked) p10Label(isHindi, "अनलॉक का कारण (अनिवार्य)", "Unlock Reason (Required)")
                else p10Label(isHindi, "टिप्पणी (वैकल्पिक)", "Note (Optional)"),
                modifier = Modifier.fillMaxWidth()
            )
            if (errorText != null) {
                Text(errorText!!, color = colors.negativeAmount, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun PostLockReasonPromptDialog(
    yearMonth: String,
    isHindi: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val colors = AppTheme.colors
    val spacing = AppTheme.spacing
    var reason by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = p10Label(isHindi, "लॉक माह ($yearMonth) में बदलाव का कारण", "Reason for Locked Month ($yearMonth) Change"),
        icon = Icons.Filled.Lock,
        confirmLabel = p10Label(isHindi, "पुष्टि करें", "Confirm & Log"),
        onConfirm = {
            if (reason.trim().isEmpty()) {
                errorText = "Reason is required for locked month changes."
            } else {
                onConfirm(reason.trim())
            }
        },
        dismissLabel = p10Label(isHindi, "रद्द करें", "Cancel")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Text(
                text = p10Label(
                    isHindi,
                    "यह माह लॉक है। पुनः गणना या बदलाव करने के लिए कारण लिखें (ऑडिट लॉग में दर्ज होगा)।",
                    "This month is locked. Please enter a reason to recompute and log this change."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
            GlassTextField(
                value = reason,
                onValueChange = { reason = it; errorText = null },
                label = p10Label(isHindi, "कारण (अनिवार्य)", "Reason (Mandatory)"),
                modifier = Modifier.fillMaxWidth()
            )
            if (errorText != null) {
                Text(errorText!!, color = colors.negativeAmount, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private fun stepYearMonth(yearMonth: String, deltaMonths: Int): String {
    val parts = yearMonth.split("-")
    val y = parts.getOrNull(0)?.toIntOrNull() ?: 2026
    val m = parts.getOrNull(1)?.toIntOrNull() ?: 1
    val totalMonths = y * 12 + (m - 1) + deltaMonths
    val newY = totalMonths / 12
    val newM = (totalMonths % 12) + 1
    return String.format(Locale.US, "%04d-%02d", newY, newM)
}
