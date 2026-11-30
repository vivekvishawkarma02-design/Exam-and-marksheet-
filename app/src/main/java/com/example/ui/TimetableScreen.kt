package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.AppModule
import com.example.domain.DayOfWeekCode
import com.example.domain.PeriodSlot
import com.example.domain.SubjectWeeklyProgress
import com.example.domain.TeacherPickerOption
import com.example.domain.TeacherSlotAvailability
import com.example.domain.TimetableCell
import com.example.domain.TimetableConflictNotice
import com.example.domain.TimetableEngine
import com.example.domain.TimetableHardConflict
import com.example.ui.designsystem.AdaptiveActionItem
import com.example.ui.designsystem.AdaptiveActionRow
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
import com.example.ui.designsystem.GlassScrollableTabStrip
import com.example.ui.designsystem.GlassSurface
import com.example.ui.designsystem.GlassTopBar
import com.example.ui.theme.AppTheme

private enum class TimetableTab(val label: String, val tag: String) {
    CLASS("Class", "tt_tab_class"),
    TEACHER("Teacher", "tt_tab_teacher"),
    MASTER("Master", "tt_tab_master"),
    FREE("Free", "tt_tab_free"),
    LEAVE_SUBS("Leave & Subs", "tt_tab_leave_subs")
}

internal data class CellEditTarget(
    val schoolDocId: String,
    val className: String,
    val section: String,
    val day: DayOfWeekCode,
    val slot: PeriodSlot,
    val rowIndex: Int,
    val existingCell: TimetableCell?
)

@Composable
fun TimetableScreen(
    uiState: SchoolUiState,
    viewModel: SchoolViewModel,
    onBack: () -> Unit,
    initialTabIndex: Int? = null,
    initialSubsDate: String? = null,
    onInitialJumpConsumed: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colors
    val radii = AppTheme.radii
    val fontScale = LocalDensity.current.fontScale
    val canEdit = uiState.canEdit(AppModule.TIMETABLE)
    val pdfState by viewModel.timetablePdfState.collectAsStateWithLifecycle()
    val autoGenProgress by viewModel.autoGenerateProgress.collectAsStateWithLifecycle()
    val autoGenResult by viewModel.autoGenerateResult.collectAsStateWithLifecycle()
    val adsUiState by viewModel.adsUiState.collectAsStateWithLifecycle()

    var activeTab by remember {
        mutableStateOf(
            TimetableTab.entries.getOrNull(initialTabIndex ?: 0) ?: TimetableTab.CLASS
        )
    }
    var pendingSubDate by remember { mutableStateOf(initialSubsDate) }

    LaunchedEffect(initialTabIndex, initialSubsDate) {
        if (initialTabIndex != null) {
            activeTab = TimetableTab.entries.getOrNull(initialTabIndex) ?: TimetableTab.CLASS
            if (!initialSubsDate.isNullOrBlank()) {
                pendingSubDate = initialSubsDate
            }
            onInitialJumpConsumed()
        }
    }

    val accessibleSchools = remember(uiState.activeSchools) { uiState.activeSchools }
    var selectedSchoolDocId by remember(uiState.activeSchoolDocId) {
        mutableStateOf(
            uiState.activeSchoolDocId.ifBlank {
                accessibleSchools.firstOrNull()?.let { uiState.schoolDocIdByLongId[it.id] }.orEmpty()
            }
        )
    }
    LaunchedEffect(accessibleSchools, uiState.schoolDocIdByLongId) {
        if (selectedSchoolDocId.isBlank() || accessibleSchools.none { uiState.schoolDocIdByLongId[it.id] == selectedSchoolDocId }) {
            selectedSchoolDocId = uiState.activeSchoolDocId.ifBlank {
                accessibleSchools.firstOrNull()?.let { uiState.schoolDocIdByLongId[it.id] }.orEmpty()
            }
        }
    }

    val selectedSchoolLongId = remember(selectedSchoolDocId, uiState.schoolDocIdByLongId) {
        uiState.schoolDocIdByLongId.entries.firstOrNull { it.value == selectedSchoolDocId }?.key
            ?: uiState.activeSchool.id
    }
    val classesInSchool = remember(selectedSchoolLongId, uiState.schoolClasses) {
        uiState.classesForSchool(selectedSchoolLongId)
    }
    var selectedClassName by remember(selectedSchoolDocId, classesInSchool) {
        mutableStateOf(
            classesInSchool.firstOrNull { it.name.equals(uiState.effectiveClassName, ignoreCase = true) }?.name
                ?: classesInSchool.firstOrNull()?.name.orEmpty()
        )
    }
    LaunchedEffect(classesInSchool) {
        if (classesInSchool.isNotEmpty() && classesInSchool.none { it.name.equals(selectedClassName, ignoreCase = true) }) {
            selectedClassName = classesInSchool.first().name
        }
    }

    val sectionsForClass = remember(selectedSchoolLongId, selectedClassName, uiState.allStudents, uiState.classAssignments, uiState.timetableCells) {
        uiState.sectionsForSchoolClass(selectedSchoolLongId, selectedClassName).ifEmpty { listOf("A") }
    }
    var selectedSection by remember(selectedSchoolDocId, selectedClassName) {
        mutableStateOf(
            sectionsForClass.firstOrNull { it.equals(uiState.filter.section, ignoreCase = true) }
                ?: sectionsForClass.firstOrNull()
                ?: "A"
        )
    }
    LaunchedEffect(sectionsForClass) {
        if (selectedSection !in sectionsForClass) {
            selectedSection = sectionsForClass.firstOrNull() ?: "A"
        }
    }

    val availableTeachers = remember(uiState.teachers, uiState.timetableCells) {
        uiState.availableTimetableTeachers()
    }
    var selectedTeacherId by remember(availableTeachers) {
        mutableStateOf(availableTeachers.firstOrNull()?.id.orEmpty())
    }
    LaunchedEffect(availableTeachers) {
        if (selectedTeacherId.isBlank() || availableTeachers.none { it.id == selectedTeacherId }) {
            selectedTeacherId = availableTeachers.firstOrNull()?.id.orEmpty()
        }
    }

    val allClashes = remember(
        uiState.activeSessionTimetableCells,
        uiState.teachers,
        uiState.effectivePeriodStructuresBySchool,
        uiState.schoolNamesByDocId
    ) {
        uiState.timetableClashes()
    }
    val clashCellIds = remember(allClashes) {
        allClashes.flatMap { it.involvedCellIds }.toSet()
    }

    var editingTarget by remember { mutableStateOf<CellEditTarget?>(null) }
    var showClashReportDialog by remember { mutableStateOf(false) }
    var showConflictNoticeDialog by remember { mutableStateOf(false) }
    var showPrintHubDialog by remember { mutableStateOf(false) }
    var showAutoGenerateConfigDialog by remember { mutableStateOf(false) }

    fun jumpToCell(cell: TimetableCell, openEditorImmediately: Boolean) {
        selectedSchoolDocId = cell.schoolId
        selectedClassName = cell.className
        selectedSection = cell.section
        activeTab = TimetableTab.CLASS
        if (openEditorImmediately) {
            val struct = uiState.periodStructureForSchool(cell.schoolId)
            val rows = TimetableEngine.buildGridRows(struct)
            val rowIdx = rows.indexOfFirst { row -> row.slotByDay[cell.day]?.id == cell.slotId }
            val resolvedSlot = if (rowIdx >= 0) {
                rows[rowIdx].slotByDay[cell.day]
            } else {
                TimetableEngine.resolveSlot(cell.schoolId, cell.day, cell.slotId, uiState.effectivePeriodStructuresBySchool)
            }
            if (resolvedSlot != null) {
                editingTarget = CellEditTarget(
                    schoolDocId = cell.schoolId,
                    className = cell.className,
                    section = cell.section,
                    day = cell.day,
                    slot = resolvedSlot,
                    rowIndex = rowIdx.coerceAtLeast(0),
                    existingCell = cell
                )
            }
        }
    }

    GlassBackdropCanvas(modifier = modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isTightHeader = AdaptiveLayoutRules.isTightLayout(maxWidth, fontScale)

            Column(modifier = Modifier.fillMaxSize()) {
                GlassTopBar(
                    title = "Timetable",
                    subtitle = "Session ${uiState.filter.session} • ${if (canEdit) "Edit mode" else "View only"}",
                    onNavigationClick = onBack,
                    backTestTag = "tt_back_button",
                    applyStatusBarInsets = false,
                    actions = {
                        if (!isTightHeader) {
                            ClashReportBadgePill(
                                clashCount = allClashes.size,
                                onClick = { showClashReportDialog = true },
                                modifier = Modifier.testTag("tt_clash_report_button")
                            )
                        }
                        IconButton(
                            onClick = { showPrintHubDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("tt_print_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Print,
                                contentDescription = "Print or export timetable PDF",
                                tint = colors.primaryAccent
                            )
                        }
                    }
                )

                if (isTightHeader) {
                    GlassSurface(
                        shape = RoundedCornerShape(0.dp),
                        intensity = GlassIntensity.Regular,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Conflict Check",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                            ClashReportBadgePill(
                                clashCount = allClashes.size,
                                onClick = { showClashReportDialog = true },
                                modifier = Modifier.testTag("tt_clash_report_button")
                            )
                        }
                    }
                }

                if (uiState.timetableConflicts.isNotEmpty()) {
                    GlassSurface(
                        shape = RoundedCornerShape(0.dp),
                        intensity = GlassIntensity.Regular,
                        tintOverride = colors.warningMoneyDueContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tt_conflict_notice_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = "Sync overwrite notice",
                                tint = colors.warningMoneyDue,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Some timetable changes were replaced (${uiState.timetableConflicts.size}).",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { showConflictNoticeDialog = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("tt_conflict_view_button")
                            ) {
                                Text("Details", color = colors.warningMoneyDue, fontWeight = FontWeight.Bold)
                            }
                            IconButton(
                                onClick = viewModel::dismissTimetableConflictBanner,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("tt_conflict_dismiss_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss notice",
                                    tint = colors.warningMoneyDue,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                GlassScrollableTabStrip(
                    selectedTabIndex = activeTab.ordinal,
                    tabs = TimetableTab.entries.map { tab ->
                        val tabLabel = if (tab == TimetableTab.LEAVE_SUBS && canEdit && uiState.pendingLeaveRequestCount > 0) {
                            "${tab.label} (${uiState.pendingLeaveRequestCount})"
                        } else {
                            tab.label
                        }
                        tabLabel to tab.tag
                    },
                    onSelectTab = { idx -> activeTab = TimetableTab.entries[idx] }
                )

                if (canEdit && (activeTab == TimetableTab.CLASS || activeTab == TimetableTab.MASTER)) {
                    val undoSnap = uiState.latestUndoSnapshotForSchool(selectedSchoolDocId)
                    GlassSurface(
                        shape = RoundedCornerShape(0.dp),
                        intensity = GlassIntensity.Subtle,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val actionItems = buildList {
                            add(
                                AdaptiveActionItem(
                                    id = "autogen",
                                    label = "Auto-generate",
                                    icon = Icons.Default.AutoAwesome,
                                    variant = GlassButtonVariant.Primary,
                                    testTag = "tt_autogen_button",
                                    onClick = { showAutoGenerateConfigDialog = true }
                                )
                            )
                            if (undoSnap != null) {
                                add(
                                    AdaptiveActionItem(
                                        id = "undo_autogen",
                                        label = "Undo",
                                        icon = Icons.AutoMirrored.Filled.Undo,
                                        variant = GlassButtonVariant.Secondary,
                                        testTag = "tt_undo_autogen_button",
                                        onClick = { viewModel.undoAutoGenerate(selectedSchoolDocId) }
                                    )
                                )
                            }
                        }
                        AdaptiveActionRow(
                            actions = actionItems,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (activeTab) {
                        TimetableTab.CLASS -> {
                            ClassTimetableTab(
                                uiState = uiState,
                                canEdit = canEdit,
                                selectedSchoolDocId = selectedSchoolDocId,
                                onSelectSchoolDocId = { selectedSchoolDocId = it },
                                selectedClassName = selectedClassName,
                                onSelectClassName = { selectedClassName = it },
                                selectedSection = selectedSection,
                                onSelectSection = { selectedSection = it },
                                sectionsForClass = sectionsForClass,
                                clashCellIds = clashCellIds,
                                onCellClick = { target -> editingTarget = target }
                            )
                        }

                        TimetableTab.TEACHER -> {
                            TeacherTimetableTab(
                                uiState = uiState,
                                selectedTeacherId = selectedTeacherId,
                                onSelectTeacherId = { selectedTeacherId = it },
                                clashCellIds = clashCellIds,
                                onJumpToCell = { cell -> jumpToCell(cell, openEditorImmediately = canEdit) },
                                onPrintTeacher = {
                                    if (selectedTeacherId.isNotBlank()) {
                                        viewModel.generateTeacherTimetablePdf(selectedTeacherId)
                                    }
                                }
                            )
                        }

                        TimetableTab.MASTER -> {
                            MasterTimetableTab(
                                uiState = uiState,
                                selectedSchoolDocId = selectedSchoolDocId,
                                onSelectSchoolDocId = { selectedSchoolDocId = it },
                                clashCellIds = clashCellIds,
                                onJumpToClassSection = { cls, sec ->
                                    selectedClassName = cls
                                    selectedSection = sec
                                    activeTab = TimetableTab.CLASS
                                },
                                onJumpToCell = { cell -> jumpToCell(cell, openEditorImmediately = canEdit) },
                                onPrintMaster = {
                                    if (selectedSchoolDocId.isNotBlank()) {
                                        viewModel.generateMasterTimetablePdf(selectedSchoolDocId)
                                    }
                                }
                            )
                        }

                        TimetableTab.FREE -> {
                            FreePeriodsTab(
                                uiState = uiState,
                                selectedSchoolDocId = selectedSchoolDocId,
                                onSelectSchoolDocId = { selectedSchoolDocId = it }
                            )
                        }

                        TimetableTab.LEAVE_SUBS -> {
                            Phase6LeaveAndSubsTab(
                                uiState = uiState,
                                viewModel = viewModel,
                                canEdit = canEdit,
                                selectedSchoolDocId = selectedSchoolDocId,
                                onSelectSchoolDocId = { selectedSchoolDocId = it },
                                initialDateIso = pendingSubDate,
                                onInitialDateConsumed = { pendingSubDate = null }
                            )
                        }
                    }
                }

                val allowTimetableBannerNow = activeTab != TimetableTab.LEAVE_SUBS &&
                    editingTarget == null &&
                    !showAutoGenerateConfigDialog &&
                    !autoGenProgress.isRunning &&
                    autoGenResult == null &&
                    pdfState.generatedFile == null &&
                    pdfState.generatedZipFile == null &&
                    !pdfState.isGenerating
                if (allowTimetableBannerNow) {
                    AdaptiveAdBannerSlot(
                        eligibility = adsUiState.bannerEligibility(com.example.domain.AdScreenSurface.TIMETABLE_VIEW),
                        canRequestAds = adsUiState.canRequestAdsFromConsent,
                        bannerUnitId = adsUiState.unitIds.bannerId,
                        testTagPrefix = "timetable_view"
                    )
                }
            }
        }
    }

    if (showAutoGenerateConfigDialog && canEdit) {
        val lockedCount = uiState.activeSessionTimetableCells.count {
            it.schoolId == selectedSchoolDocId && it.locked
        }
        AutoGenerateConfigDialog(
            schoolDocId = selectedSchoolDocId,
            schoolName = uiState.schoolNameByDocId(selectedSchoolDocId),
            selectedClassName = selectedClassName,
            selectedSection = selectedSection,
            session = uiState.filter.session,
            lockedCellsCount = lockedCount,
            onStart = { config ->
                showAutoGenerateConfigDialog = false
                viewModel.startAutoGenerate(config)
            },
            onDismiss = { showAutoGenerateConfigDialog = false }
        )
    }

    if (autoGenProgress.isRunning) {
        AutoGenerateProgressDialog(
            progress = autoGenProgress,
            onCancel = viewModel::cancelAutoGenerate
        )
    }

    autoGenResult?.let { result ->
        AutoGenerateResultDialog(
            result = result,
            onApply = { viewModel.applyAutoGenerateResult(result) },
            onRegenerateNewSeed = { newCfg -> viewModel.startAutoGenerate(newCfg) },
            onDismiss = viewModel::dismissAutoGenerateResult
        )
    }

    editingTarget?.let { target ->
        val freshCell = uiState.activeSessionTimetableCells.firstOrNull {
            it.schoolId == target.schoolDocId &&
                it.className.equals(target.className, ignoreCase = true) &&
                it.section.equals(target.section, ignoreCase = true) &&
                it.day == target.day &&
                it.slotId == target.slot.id
        }
        TimetableCellEditorDialog(
            uiState = uiState,
            target = target.copy(existingCell = freshCell),
            canEdit = canEdit,
            onSave = { subjectName, teacherId, locked ->
                viewModel.saveTimetableCell(
                    schoolDocId = target.schoolDocId,
                    className = target.className,
                    section = target.section,
                    day = target.day,
                    slotId = target.slot.id,
                    subjectName = subjectName,
                    teacherId = teacherId,
                    locked = locked
                ) { ok, _ ->
                    if (ok) editingTarget = null
                }
            },
            onToggleLock = { cell ->
                viewModel.toggleTimetableCellLock(cell)
            },
            onClear = { cell ->
                viewModel.clearTimetableCell(cell) {
                    editingTarget = null
                }
            },
            onCopyToDays = { subjectName, teacherId, targetDays, onDone ->
                viewModel.copyTimetableCellToDays(
                    sourceSchoolDocId = target.schoolDocId,
                    className = target.className,
                    section = target.section,
                    rowIndex = target.rowIndex,
                    subjectName = subjectName,
                    teacherId = teacherId,
                    targetDays = targetDays,
                    onCompleted = onDone
                )
            },
            onDismiss = { editingTarget = null }
        )
    }

    if (showClashReportDialog) {
        TimetableClashReportDialog(
            clashes = allClashes,
            canEdit = canEdit,
            onJumpToCell = { cell ->
                showClashReportDialog = false
                jumpToCell(cell, openEditorImmediately = canEdit)
            },
            onDismiss = { showClashReportDialog = false }
        )
    }

    if (showConflictNoticeDialog) {
        TimetableConflictNoticeDialog(
            conflicts = uiState.timetableConflicts,
            schoolNamesByDocId = uiState.schoolNamesByDocId,
            onDismiss = { showConflictNoticeDialog = false },
            onClearAll = {
                viewModel.dismissTimetableConflictBanner()
                showConflictNoticeDialog = false
            }
        )
    }

    if (showPrintHubDialog) {
        TimetablePrintHubDialog(
            schoolName = uiState.schoolNameByDocId(selectedSchoolDocId),
            className = selectedClassName,
            section = selectedSection,
            selectedTeacherName = availableTeachers.firstOrNull { it.id == selectedTeacherId }?.name.orEmpty(),
            hasSelectedTeacher = selectedTeacherId.isNotBlank(),
            onPrintClass = { orientation ->
                showPrintHubDialog = false
                viewModel.generateClassTimetablePdf(selectedSchoolDocId, selectedClassName, selectedSection, orientation)
            },
            onBatchAllClasses = { orientation, includeZip ->
                showPrintHubDialog = false
                viewModel.generateBatchAllClassesTimetable(selectedSchoolDocId, orientation, includeZip)
            },
            onPrintTeacher = {
                showPrintHubDialog = false
                if (selectedTeacherId.isNotBlank()) {
                    viewModel.generateTeacherTimetablePdf(selectedTeacherId)
                }
            },
            onBatchAllTeachers = { includeZip ->
                showPrintHubDialog = false
                viewModel.generateBatchAllTeachersTimetable(includeZip)
            },
            onPrintMaster = {
                showPrintHubDialog = false
                viewModel.generateMasterTimetablePdf(selectedSchoolDocId)
            },
            onDismiss = { showPrintHubDialog = false }
        )
    }

    if (pdfState.isGenerating || pdfState.generatedFile != null || pdfState.error != null) {
        TimetablePdfPreviewDialog(
            pdfState = pdfState,
            onSavePdfToUri = viewModel::saveTimetablePdfToUri,
            onSaveZipToUri = viewModel::saveTimetableZipToUri,
            onDismiss = viewModel::clearTimetablePdfPreview
        )
    }
}

@Composable
private fun ClashReportBadgePill(
    clashCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colors
    val radii = AppTheme.radii
    Surface(
        shape = RoundedCornerShape(radii.pill),
        color = if (clashCount > 0) colors.negativeAmountContainer else colors.positiveAmountContainer,
        border = BorderStroke(
            1.dp,
            if (clashCount > 0) colors.negativeAmount.copy(alpha = 0.55f) else colors.positiveAmount.copy(alpha = 0.45f)
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (clashCount > 0) Icons.Default.WarningAmber else Icons.Default.CheckCircle,
                contentDescription = "Clash report",
                tint = if (clashCount > 0) colors.negativeAmount else colors.positiveAmount,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (clashCount > 0) "$clashCount Clash${if (clashCount > 1) "es" else ""}" else "0 Clashes",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (clashCount > 0) colors.negativeAmount else colors.positiveAmount,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClassTimetableTab(
    uiState: SchoolUiState,
    canEdit: Boolean,
    selectedSchoolDocId: String,
    onSelectSchoolDocId: (String) -> Unit,
    selectedClassName: String,
    onSelectClassName: (String) -> Unit,
    selectedSection: String,
    onSelectSection: (String) -> Unit,
    sectionsForClass: List<String>,
    clashCellIds: Set<String>,
    onCellClick: (CellEditTarget) -> Unit
) {
    val colors = AppTheme.colors
    val fontScale = LocalDensity.current.fontScale
    val schoolLongId = uiState.schoolDocIdByLongId.entries.firstOrNull { it.value == selectedSchoolDocId }?.key
        ?: uiState.activeSchool.id
    val classesInSchool = remember(schoolLongId, uiState.schoolClasses) { uiState.classesForSchool(schoolLongId) }
    val periodStructure = remember(selectedSchoolDocId, uiState.effectivePeriodStructuresBySchool) {
        uiState.periodStructureForSchool(selectedSchoolDocId)
    }
    val workingDays = remember(periodStructure) {
        periodStructure.workingDays.sortedBy { it.sortOrder }.ifEmpty { DayOfWeekCode.defaultWorkingDays }
    }
    val gridRows = remember(periodStructure) { TimetableEngine.buildGridRows(periodStructure) }

    val classCells = remember(
        uiState.activeSessionTimetableCells,
        selectedSchoolDocId,
        selectedClassName,
        selectedSection
    ) {
        uiState.activeSessionTimetableCells.filter {
            it.schoolId == selectedSchoolDocId &&
                it.className.equals(selectedClassName, ignoreCase = true) &&
                it.section.equals(selectedSection, ignoreCase = true)
        }
    }
    val cellLookup = remember(classCells) {
        classCells.associateBy { it.day to it.slotId }
    }

    val classSubjects = remember(schoolLongId, selectedClassName, uiState.subjects, uiState.schoolClasses, uiState.classGroups) {
        uiState.subjectsForClass(selectedClassName, schoolLongId)
    }
    val progressList = remember(
        selectedSchoolDocId,
        uiState.filter.session,
        selectedClassName,
        selectedSection,
        classSubjects,
        uiState.activeSessionTimetableCells,
        uiState.classAssignments
    ) {
        TimetableEngine.buildClassSubjectProgress(
            schoolId = selectedSchoolDocId,
            session = uiState.filter.session,
            className = selectedClassName,
            section = selectedSection,
            classSubjects = classSubjects,
            cellsInSession = uiState.activeSessionTimetableCells,
            classAssignments = uiState.classAssignments
        )
    }

    val assignment = remember(uiState.classAssignments, selectedSchoolDocId, selectedClassName, selectedSection) {
        uiState.classAssignments.firstOrNull {
            it.schoolId == selectedSchoolDocId &&
                it.className.equals(selectedClassName, ignoreCase = true) &&
                it.section.equals(selectedSection, ignoreCase = true)
        }
    }
    val entityLookup = rememberEntityLookup(uiState, schoolDocId = selectedSchoolDocId)
    val classTeacherName = remember(assignment, entityLookup) {
        assignment?.classTeacherId?.takeIf { it.isNotBlank() }?.let { ctId ->
            entityLookup.resolveTeacher(ctId).displayNameWithStatus
        }.orEmpty()
    }

    var zoomScale by remember { mutableFloatStateOf(1f) }
    var forceMatrixView by remember { mutableStateOf(false) }
    var selectedDayCard by remember(workingDays) { mutableStateOf(workingDays.first()) }
    LaunchedEffect(workingDays) {
        if (selectedDayCard !in workingDays) selectedDayCard = workingDays.first()
    }

    val hScroll = rememberScrollState()
    val vScroll = rememberScrollState()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useCardsByDefault = maxWidth < 460.dp || fontScale > AdaptiveLayoutRules.LARGE_FONT_SCALE_THRESHOLD
        val showMatrix = !useCardsByDefault || forceMatrixView

        Column(modifier = Modifier.fillMaxSize()) {
            GlassCard(
                intensity = GlassIntensity.Regular,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val stackPickers = AdaptiveLayoutRules.isTightLayout(maxWidth, fontScale)
                    if (stackPickers) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (uiState.activeSchools.size > 1) {
                                val schoolOptions = uiState.activeSchools.map { it.name }
                                val currentSchoolName = uiState.schoolNameByDocId(selectedSchoolDocId)
                                CompactDropdownSelector(
                                    label = "School",
                                    selectedValue = currentSchoolName,
                                    options = schoolOptions,
                                    onSelect = { picked ->
                                        val sch = uiState.activeSchools.firstOrNull { it.name == picked }
                                        sch?.let { s -> uiState.schoolDocIdByLongId[s.id]?.let(onSelectSchoolDocId) }
                                    },
                                    testTag = "tt_school_picker"
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    CompactDropdownSelector(
                                        label = "Class",
                                        selectedValue = selectedClassName.ifBlank { "—" },
                                        options = classesInSchool.map { it.name }.ifEmpty { listOf("—") },
                                        onSelect = onSelectClassName,
                                        testTag = "tt_class_picker"
                                    )
                                }
                                Box(modifier = Modifier.weight(0.8f)) {
                                    CompactDropdownSelector(
                                        label = "Sec",
                                        selectedValue = selectedSection,
                                        options = sectionsForClass,
                                        onSelect = onSelectSection,
                                        testTag = "tt_section_picker"
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (uiState.activeSchools.size > 1) {
                                val schoolOptions = uiState.activeSchools.map { it.name }
                                val currentSchoolName = uiState.schoolNameByDocId(selectedSchoolDocId)
                                Box(modifier = Modifier.weight(1.3f)) {
                                    CompactDropdownSelector(
                                        label = "School",
                                        selectedValue = currentSchoolName,
                                        options = schoolOptions,
                                        onSelect = { picked ->
                                            val sch = uiState.activeSchools.firstOrNull { it.name == picked }
                                            sch?.let { s -> uiState.schoolDocIdByLongId[s.id]?.let(onSelectSchoolDocId) }
                                        },
                                        testTag = "tt_school_picker"
                                    )
                                }
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                CompactDropdownSelector(
                                    label = "Class",
                                    selectedValue = selectedClassName.ifBlank { "—" },
                                    options = classesInSchool.map { it.name }.ifEmpty { listOf("—") },
                                    onSelect = onSelectClassName,
                                    testTag = "tt_class_picker"
                                )
                            }
                            Box(modifier = Modifier.weight(0.75f)) {
                                CompactDropdownSelector(
                                    label = "Sec",
                                    selectedValue = selectedSection,
                                    options = sectionsForClass,
                                    onSelect = onSelectSection,
                                    testTag = "tt_section_picker"
                                )
                            }
                        }
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = buildString {
                            append("Class $selectedClassName-$selectedSection")
                            if (classTeacherName.isNotBlank()) append(" • CT: $classTeacherName")
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primaryAccent,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (useCardsByDefault) {
                            GlassChip(
                                label = if (forceMatrixView) "Cards" else "Grid",
                                selected = forceMatrixView,
                                leadingIcon = if (forceMatrixView) Icons.Default.ViewAgenda else Icons.Default.GridView,
                                onClick = { forceMatrixView = !forceMatrixView }
                            )
                        }
                        if (showMatrix) {
                            TimetableZoomControls(
                                zoomScale = zoomScale,
                                onZoomChange = { zoomScale = it }
                            )
                        }
                    }
                }

                if (progressList.isNotEmpty()) {
                    CollapsibleGlassSection(
                        title = "Weekly Subject Allocation",
                        badgeText = "${progressList.size}",
                        initiallyExpanded = false
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            progressList.forEach { prog ->
                                SubjectProgressPill(progress = prog)
                            }
                        }
                    }
                }
            }

            if (selectedClassName.isBlank() || gridRows.isEmpty()) {
                EmptyState(
                    icon = AppIcons.Timetable,
                    title = "Timetable not configured",
                    message = "Configure classes and period structure to view or edit the timetable.",
                    modifier = Modifier.weight(1f)
                )
                return@Column
            }

            if (!showMatrix) {
                // Readable stacked day cards on phones / large fonts
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("tt_class_grid")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        workingDays.forEach { day ->
                            GlassChip(
                                label = day.shortLabel,
                                selected = selectedDayCard == day,
                                onClick = { selectedDayCard = day }
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(gridRows, key = { "card_${selectedDayCard.wireValue}_${it.rowIndex}" }) { row ->
                            val daySlot = row.slotByDay[selectedDayCard]
                            val cell = daySlot?.let { cellLookup[selectedDayCard to it.id] }
                            val hasClash = cell != null && cell.id in clashCellIds
                            val resolvedTeacherLabel = if (cell != null && (cell.teacherId.isNotBlank() || cell.teacherName.isNotBlank())) {
                                entityLookup.resolveTeacher(cell.teacherId, cell.teacherName).displayNameWithStatus
                            } else ""

                            if (!row.isEditablePeriodRow) {
                                GlassSurface(
                                    shape = RoundedCornerShape(AppTheme.radii.md),
                                    intensity = GlassIntensity.Subtle,
                                    tintOverride = colors.solidSubtleSurface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = row.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textSecondary
                                        )
                                        Text(
                                            text = row.timeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary
                                        )
                                    }
                                }
                            } else {
                                GlassCard(
                                    onClick = if (daySlot != null) {
                                        {
                                            onCellClick(
                                                CellEditTarget(
                                                    schoolDocId = selectedSchoolDocId,
                                                    className = selectedClassName,
                                                    section = selectedSection,
                                                    day = selectedDayCard,
                                                    slot = daySlot,
                                                    rowIndex = row.rowIndex,
                                                    existingCell = cell
                                                )
                                            )
                                        }
                                    } else null,
                                    intensity = GlassIntensity.Regular,
                                    tintOverride = if (hasClash) colors.negativeAmountContainer else null,
                                    borderOverride = when {
                                        hasClash -> BorderStroke(1.2.dp, colors.negativeAmount)
                                        cell?.locked == true -> BorderStroke(1.2.dp, colors.primaryAccent)
                                        else -> null
                                    },
                                    modifier = if (daySlot != null) {
                                        Modifier.testTag("tt_cell_${selectedDayCard.wireValue}_${row.rowIndex}")
                                    } else Modifier
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "${row.label} • ${row.timeLabel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.textSecondary
                                            )
                                            when {
                                                daySlot == null -> Text(
                                                    text = "Not scheduled",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = colors.textSecondary
                                                )
                                                cell == null -> Text(
                                                    text = if (canEdit) "+ Tap to assign period" else "Free period",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = colors.primaryAccent
                                                )
                                                else -> {
                                                    AdaptiveTitleText(
                                                        text = cell.subjectName,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (hasClash) colors.negativeAmount else colors.textPrimary,
                                                        maxLines = 2
                                                    )
                                                    Text(
                                                        text = resolvedTeacherLabel.ifBlank {
                                                            cell.teacherName.ifBlank { TimetableEngine.shortTeacherName(cell.teacherId) }
                                                        },
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = if (hasClash) colors.negativeAmount else colors.textSecondary
                                                    )
                                                }
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            if (hasClash) {
                                                Icon(
                                                    imageVector = Icons.Default.ErrorOutline,
                                                    contentDescription = "Clash detected",
                                                    tint = colors.negativeAmount
                                                )
                                            }
                                            if (cell?.locked == true) {
                                                Icon(
                                                    imageVector = Icons.Default.Lock,
                                                    contentDescription = "Locked",
                                                    tint = colors.primaryAccent
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // 2D Scrollable + Zoomable Grid
                val timeColWidth = (88f * zoomScale).dp
                val dayColWidth = (116f * zoomScale).dp
                val headerHeight = 44.dp
                val periodRowHeight = (66f * zoomScale).coerceAtLeast(52f).dp
                val breakRowHeight = (36f * zoomScale).coerceAtLeast(30f).dp

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, _, zoom, _ ->
                                if (zoom != 1f) {
                                    zoomScale = (zoomScale * zoom).coerceIn(0.75f, 1.5f)
                                }
                            }
                        }
                        .testTag("tt_class_grid")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primary)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(timeColWidth)
                                .height(headerHeight)
                                .border(0.5.dp, MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Period",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                maxLines = 1
                            )
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(hScroll)
                        ) {
                            workingDays.forEach { day ->
                                Box(
                                    modifier = Modifier
                                        .width(dayColWidth)
                                        .height(headerHeight)
                                        .border(0.5.dp, MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = day.shortLabel.uppercase(),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(vScroll)
                    ) {
                        Column(modifier = Modifier.width(timeColWidth)) {
                            gridRows.forEach { row ->
                                val rowH = if (row.isEditablePeriodRow) periodRowHeight else breakRowHeight
                                val bg = if (row.isEditablePeriodRow) colors.solidSurface else colors.solidSubtleSurface
                                Box(
                                    modifier = Modifier
                                        .width(timeColWidth)
                                        .height(rowH)
                                        .background(bg)
                                        .border(0.5.dp, colors.solidBorder)
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = row.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontSize = (11f * zoomScale.coerceIn(0.85f, 1.2f)).sp
                                        )
                                        Text(
                                            text = row.timeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontSize = (9.5f * zoomScale.coerceIn(0.85f, 1.15f)).sp
                                        )
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(hScroll)
                        ) {
                            gridRows.forEach { row ->
                                val rowH = if (row.isEditablePeriodRow) periodRowHeight else breakRowHeight
                                if (!row.isEditablePeriodRow) {
                                    Box(
                                        modifier = Modifier
                                            .width(dayColWidth * workingDays.size)
                                            .height(rowH)
                                            .background(colors.solidSubtleSurface.copy(alpha = 0.8f))
                                            .border(0.5.dp, colors.solidBorder),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${row.label}  (${row.timeLabel})",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else {
                                    Row {
                                        workingDays.forEach { day ->
                                            val daySlot = row.slotByDay[day]
                                            val cell = daySlot?.let { cellLookup[day to it.id] }
                                            val hasClash = cell != null && cell.id in clashCellIds
                                            val resolvedTeacherLabel = if (cell != null && (cell.teacherId.isNotBlank() || cell.teacherName.isNotBlank())) {
                                                entityLookup.resolveTeacher(cell.teacherId, cell.teacherName).displayNameWithStatus
                                            } else ""
                                            ClassTimetableGridCell(
                                                daySlot = daySlot,
                                                cell = cell,
                                                resolvedTeacherLabel = resolvedTeacherLabel,
                                                hasClash = hasClash,
                                                canEdit = canEdit,
                                                zoomScale = zoomScale,
                                                width = dayColWidth,
                                                height = rowH,
                                                testTag = "tt_cell_${day.wireValue}_${row.rowIndex}",
                                                onClick = {
                                                    if (daySlot != null) {
                                                        onCellClick(
                                                            CellEditTarget(
                                                                schoolDocId = selectedSchoolDocId,
                                                                className = selectedClassName,
                                                                section = selectedSection,
                                                                day = day,
                                                                slot = daySlot,
                                                                rowIndex = row.rowIndex,
                                                                existingCell = cell
                                                            )
                                                        )
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassTimetableGridCell(
    daySlot: PeriodSlot?,
    cell: TimetableCell?,
    resolvedTeacherLabel: String = "",
    hasClash: Boolean,
    canEdit: Boolean,
    zoomScale: Float,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    val bgColor = when {
        daySlot == null -> colors.solidSubtleSurface.copy(alpha = 0.5f)
        hasClash -> colors.negativeAmountContainer
        cell != null -> colors.solidSurface
        else -> colors.solidSubtleSurface.copy(alpha = 0.25f)
    }
    val borderColor = when {
        hasClash -> colors.negativeAmount
        cell?.locked == true -> colors.primaryAccent
        else -> colors.solidBorder
    }
    val borderWidth = if (hasClash || cell?.locked == true) 1.2.dp else 0.5.dp

    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .background(bgColor)
            .border(borderWidth, borderColor)
            .then(
                if (daySlot != null) {
                    Modifier
                        .testTag(testTag)
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        when {
            daySlot == null -> {
                Text(
                    text = "—",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            cell == null -> {
                Text(
                    text = if (canEdit) "+ Add" else "Free",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            else -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = cell.subjectName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (hasClash) colors.negativeAmount else colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = (12f * zoomScale.coerceIn(0.85f, 1.25f)).sp,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = resolvedTeacherLabel.ifBlank {
                            cell.teacherName.ifBlank { TimetableEngine.shortTeacherName(cell.teacherId) }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasClash) colors.negativeAmount else colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = (10.5f * zoomScale.coerceIn(0.85f, 1.2f)).sp,
                        textAlign = TextAlign.Center
                    )
                }
                if (cell.locked) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Locked",
                        tint = colors.primaryAccent,
                        modifier = Modifier
                            .size(13.dp)
                            .align(Alignment.TopEnd)
                    )
                }
                if (hasClash) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = "Clash detected",
                        tint = colors.negativeAmount,
                        modifier = Modifier
                            .size(14.dp)
                            .align(Alignment.TopStart)
                    )
                } else if (cell.hasPendingWrites) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(colors.warningMoneyDue)
                            .align(Alignment.TopStart)
                    )
                }
            }
        }
    }
}

@Composable
internal fun TimetableZoomControls(
    zoomScale: Float,
    onZoomChange: (Float) -> Unit
) {
    val colors = AppTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        IconButton(
            onClick = { onZoomChange((zoomScale - 0.15f).coerceIn(0.75f, 1.5f)) },
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("tt_zoom_out")
        ) {
            Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out", modifier = Modifier.size(20.dp))
        }
        Text(
            text = "${(zoomScale * 100).toInt()}%",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.textSecondary,
            modifier = Modifier
                .clickable { onZoomChange(1f) }
                .padding(horizontal = 4.dp)
        )
        IconButton(
            onClick = { onZoomChange((zoomScale + 0.15f).coerceIn(0.75f, 1.5f)) },
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("tt_zoom_in")
        ) {
            Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in", modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun SubjectProgressPill(progress: SubjectWeeklyProgress) {
    val colors = AppTheme.colors
    val (bg, fg) = when {
        progress.isExactMatch -> colors.positiveAmountContainer to colors.positiveAmount
        progress.isOver -> colors.negativeAmountContainer to colors.negativeAmount
        progress.assignedCount > 0 && progress.placedCount > 0 -> colors.warningMoneyDueContainer to colors.warningMoneyDue
        else -> colors.solidSubtleSurface to colors.textSecondary
    }
    Surface(
        shape = RoundedCornerShape(AppTheme.radii.pill),
        color = bg,
        border = BorderStroke(0.8.dp, fg.copy(alpha = 0.35f))
    ) {
        Text(
            text = progress.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimetableCellEditorDialog(
    uiState: SchoolUiState,
    target: CellEditTarget,
    canEdit: Boolean,
    onSave: (subjectName: String, teacherId: String, locked: Boolean) -> Unit,
    onToggleLock: (TimetableCell) -> Unit,
    onClear: (TimetableCell) -> Unit,
    onCopyToDays: (subjectName: String, teacherId: String, targetDays: Collection<DayOfWeekCode>, onDone: (Int, List<String>) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = AppTheme.colors
    val radii = AppTheme.radii
    val existing = target.existingCell
    val schoolLongId = uiState.schoolDocIdByLongId.entries.firstOrNull { it.value == target.schoolDocId }?.key
        ?: uiState.activeSchool.id
    val classSubjects = remember(schoolLongId, target.className, existing?.subjectName, uiState.subjects, uiState.classAssignments) {
        buildList {
            uiState.subjectsForClass(target.className, schoolLongId).forEach { add(it) }
            uiState.classAssignments.firstOrNull {
                it.schoolId == target.schoolDocId &&
                    it.className.equals(target.className, ignoreCase = true) &&
                    it.section.equals(target.section, ignoreCase = true)
            }?.subjectAssignments?.forEach { sa ->
                if (none { it.equals(sa.subjectName, ignoreCase = true) }) add(sa.subjectName)
            }
            existing?.subjectName?.takeIf { it.isNotBlank() }?.let { exSub ->
                if (none { it.equals(exSub, ignoreCase = true) }) add(exSub)
            }
        }
    }

    var selectedSubject by remember(existing?.id) {
        mutableStateOf(existing?.subjectName?.ifBlank { classSubjects.firstOrNull().orEmpty() } ?: classSubjects.firstOrNull().orEmpty())
    }
    var selectedTeacherId by remember(existing?.id) {
        mutableStateOf(existing?.teacherId.orEmpty())
    }
    var lockedFlag by remember(existing?.id, existing?.locked) {
        mutableStateOf(existing?.locked == true)
    }
    var showCopyDialog by remember { mutableStateOf(false) }

    val cellId = remember(target, uiState.filter.session) {
        TimetableEngine.makeCellDocId(
            schoolId = target.schoolDocId,
            session = uiState.filter.session,
            className = target.className,
            section = target.section,
            day = target.day,
            slotId = target.slot.id
        )
    }

    val teacherOptions = remember(
        target,
        selectedSubject,
        uiState.teachers,
        uiState.activeSessionTimetableCells,
        uiState.effectivePeriodStructuresBySchool,
        uiState.classAssignments,
        uiState.schoolNamesByDocId
    ) {
        TimetableEngine.buildTeacherPickerOptions(
            schoolId = target.schoolDocId,
            session = uiState.filter.session,
            className = target.className,
            section = target.section,
            day = target.day,
            slotId = target.slot.id,
            subjectName = selectedSubject,
            currentCellId = cellId,
            teachers = uiState.availableTimetableTeachers(),
            cellsInSession = uiState.activeSessionTimetableCells,
            periodStructuresBySchool = uiState.effectivePeriodStructuresBySchool,
            classAssignments = uiState.classAssignments,
            schoolNamesById = uiState.schoolNamesByDocId
        )
    }

    LaunchedEffect(selectedSubject) {
        if (existing == null && selectedTeacherId.isBlank()) {
            val assignedFree = teacherOptions.firstOrNull {
                it.tier == 0 && it.availability == TeacherSlotAvailability.FREE
            } ?: teacherOptions.firstOrNull { it.tier == 0 }
            if (assignedFree != null) {
                selectedTeacherId = assignedFree.teacher.id
            }
        }
    }

    val selectedTeacherName = remember(selectedTeacherId, teacherOptions) {
        teacherOptions.firstOrNull { it.teacher.id == selectedTeacherId }?.teacher?.name.orEmpty()
    }
    val validation = remember(
        cellId,
        target,
        selectedSubject,
        selectedTeacherId,
        selectedTeacherName,
        lockedFlag,
        uiState.activeSessionTimetableCells,
        uiState.teachers,
        uiState.effectivePeriodStructuresBySchool,
        uiState.classAssignments,
        uiState.subjectRules,
        uiState.schoolNamesByDocId
    ) {
        TimetableEngine.validateCellPlacement(
            candidate = TimetableCell(
                id = cellId,
                schoolId = target.schoolDocId,
                session = uiState.filter.session,
                className = target.className,
                section = target.section,
                day = target.day,
                slotId = target.slot.id,
                subjectName = selectedSubject,
                teacherId = selectedTeacherId,
                teacherName = selectedTeacherName,
                locked = lockedFlag
            ),
            existingCellsInSession = uiState.activeSessionTimetableCells,
            teachers = uiState.teachers,
            periodStructuresBySchool = uiState.effectivePeriodStructuresBySchool,
            classAssignments = uiState.classAssignments,
            subjectRules = uiState.subjectRules,
            schoolNamesById = uiState.schoolNamesByDocId,
            allowReplaceSameCellId = true
        )
    }

    val isLockedForEdit = existing?.locked == true && lockedFlag

    GlassDialog(
        onDismissRequest = onDismiss,
        title = "${target.className}-${target.section} • ${target.day.fullLabel}",
        subtitle = "${target.slot.label} (${target.slot.startTimeFormatted}–${target.slot.endTimeFormatted})",
        confirmLabel = if (!canEdit) "Close" else if (validation.softWarnings.isNotEmpty()) "Save Anyway" else "Save",
        onConfirm = {
            if (canEdit) {
                onSave(selectedSubject, selectedTeacherId, lockedFlag)
            } else {
                onDismiss()
            }
        },
        confirmEnabled = !canEdit || (!isLockedForEdit && selectedSubject.isNotBlank() && validation.canSave),
        dismissLabel = if (canEdit) "Cancel" else null,
        onDismiss = if (canEdit) onDismiss else null,
        confirmTestTag = "tt_editor_save_button"
    ) {
        if (!canEdit) {
            if (existing == null) {
                Text("This period is currently free.", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
            } else {
                val entityLookup = rememberEntityLookup(uiState, schoolDocId = target.schoolDocId)
                val resolvedExistingTeacher = if (existing.teacherId.isNotBlank() || existing.teacherName.isNotBlank()) {
                    entityLookup.resolveTeacher(existing.teacherId, existing.teacherName).displayNameWithStatus
                } else {
                    "Unassigned"
                }
                Text("Subject: ${existing.subjectName}", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                Text("Teacher: $resolvedExistingTeacher", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                if (existing.locked) {
                    Text("Status: Locked", style = MaterialTheme.typography.labelMedium, color = colors.primaryAccent)
                }
            }
        } else {
            if (existing != null) {
                GlassSurface(
                    shape = RoundedCornerShape(radii.md),
                    intensity = GlassIntensity.Subtle,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (lockedFlag) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = null,
                                tint = colors.primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (lockedFlag) "Locked (unlock to change)" else "Unlocked",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textPrimary
                            )
                        }
                        Switch(
                            checked = lockedFlag,
                            onCheckedChange = { newLocked ->
                                lockedFlag = newLocked
                                onToggleLock(existing)
                            },
                            modifier = Modifier.testTag("tt_editor_lock_switch")
                        )
                    }
                }
            }

            Text(
                text = "1. Select Subject",
                style = MaterialTheme.typography.labelLarge,
                color = colors.primaryAccent
            )
            if (classSubjects.isEmpty()) {
                Text(
                    text = "No subjects configured for Class ${target.className}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.negativeAmount
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    classSubjects.forEach { subj ->
                        GlassChip(
                            label = subj,
                            selected = selectedSubject.equals(subj, ignoreCase = true),
                            enabled = !isLockedForEdit,
                            onClick = {
                                selectedSubject = subj
                                val assigned = teacherOptions.firstOrNull {
                                    it.tier == 0 && it.availability == TeacherSlotAvailability.FREE
                                }
                                if (existing == null && assigned != null) {
                                    selectedTeacherId = assigned.teacher.id
                                }
                            }
                        )
                    }
                }
            }

            Text(
                text = "2. Select Teacher (${teacherOptions.size})",
                style = MaterialTheme.typography.labelLarge,
                color = colors.primaryAccent
            )
            if (teacherOptions.isEmpty()) {
                Text(
                    text = "No teachers found yet. Add teachers in Teachers & Setup first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    var lastTier = -1
                    teacherOptions.forEach { opt ->
                        if (opt.tier != lastTier) {
                            lastTier = opt.tier
                            val sectionTitle = when (opt.tier) {
                                0 -> "Assigned to ${target.className}-${target.section} • $selectedSubject"
                                1 -> "Others who can teach $selectedSubject"
                                else -> "Other teachers"
                            }
                            Text(
                                text = sectionTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        TeacherPickerRow(
                            option = opt,
                            selected = selectedTeacherId == opt.teacher.id,
                            enabled = !isLockedForEdit,
                            onClick = { selectedTeacherId = opt.teacher.id }
                        )
                    }
                }
            }

            if (validation.hardConflicts.isNotEmpty()) {
                GlassSurface(
                    shape = RoundedCornerShape(radii.md),
                    intensity = GlassIntensity.Regular,
                    tintOverride = colors.negativeAmountContainer,
                    borderOverride = BorderStroke(1.dp, colors.negativeAmount.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tt_editor_hard_conflict_box")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = colors.negativeAmount, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Hard Conflict — Cannot Save",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.negativeAmount,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        validation.hardConflicts.forEach { hc ->
                            Text(
                                text = "• ${hc.message}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.negativeAmount
                            )
                        }
                    }
                }
            }

            if (validation.softWarnings.isNotEmpty()) {
                GlassSurface(
                    shape = RoundedCornerShape(radii.md),
                    intensity = GlassIntensity.Regular,
                    tintOverride = colors.warningMoneyDueContainer,
                    borderOverride = BorderStroke(1.dp, colors.warningMoneyDue.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tt_editor_soft_warning_box")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = colors.warningMoneyDue, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Soft Warning (Save Allowed)",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.warningMoneyDue,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        validation.softWarnings.forEach { sw ->
                            Text(
                                text = "• ${sw.message}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textPrimary
                            )
                        }
                    }
                }
            }

            if (existing != null || (selectedSubject.isNotBlank() && validation.canSave)) {
                val secondaryActions = buildList {
                    add(
                        AdaptiveActionItem(
                            id = "copy_days",
                            label = "Copy Days",
                            icon = Icons.Default.ContentCopy,
                            variant = GlassButtonVariant.Secondary,
                            enabled = selectedSubject.isNotBlank() && validation.canSave,
                            testTag = "tt_editor_copy_button",
                            onClick = { showCopyDialog = true }
                        )
                    )
                    if (existing != null) {
                        add(
                            AdaptiveActionItem(
                                id = "clear_cell",
                                label = "Clear Cell",
                                icon = Icons.Default.DeleteOutline,
                                variant = GlassButtonVariant.Secondary,
                                enabled = !existing.locked,
                                isDestructive = true,
                                testTag = "tt_editor_clear_button",
                                onClick = { onClear(existing) }
                            )
                        )
                    }
                }
                AdaptiveActionRow(actions = secondaryActions)
            }
        }
    }

    if (showCopyDialog) {
        val structure = uiState.periodStructureForSchool(target.schoolDocId)
        val otherDays = structure.workingDays.sortedBy { it.sortOrder }.filter { it != target.day }
        CopyCellToDaysDialog(
            sourceDay = target.day,
            candidateDays = otherDays,
            subjectName = selectedSubject,
            teacherName = selectedTeacherName,
            onConfirmCopy = { chosenDays ->
                onCopyToDays(selectedSubject, selectedTeacherId, chosenDays) { _, _ ->
                    showCopyDialog = false
                }
            },
            onDismiss = { showCopyDialog = false }
        )
    }
}

@Composable
private fun TeacherPickerRow(
    option: TeacherPickerOption,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    val radii = AppTheme.radii
    val (badgeBg, badgeFg) = when (option.availability) {
        TeacherSlotAvailability.FREE -> colors.positiveAmountContainer to colors.positiveAmount
        TeacherSlotAvailability.BUSY -> colors.negativeAmountContainer to colors.negativeAmount
        TeacherSlotAvailability.OFF_DAY -> colors.warningMoneyDueContainer to colors.warningMoneyDue
        TeacherSlotAvailability.DAILY_LIMIT_REACHED -> colors.negativeAmountContainer to colors.negativeAmount
        TeacherSlotAvailability.INACTIVE -> colors.solidSubtleSurface to colors.textSecondary
    }

    GlassCard(
        onClick = onClick,
        enabled = enabled,
        intensity = GlassIntensity.Subtle,
        shape = RoundedCornerShape(radii.sm),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        tintOverride = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else null,
        borderOverride = BorderStroke(
            width = if (selected) 1.5.dp else 0.8.dp,
            color = if (selected) colors.primaryAccent else colors.solidBorder
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = option.teacher.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = option.statusDetail,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeFg,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(radii.xs),
                color = badgeBg
            ) {
                Text(
                    text = when (option.availability) {
                        TeacherSlotAvailability.FREE -> "Free"
                        TeacherSlotAvailability.BUSY -> "Busy"
                        TeacherSlotAvailability.OFF_DAY -> "Off Day"
                        TeacherSlotAvailability.DAILY_LIMIT_REACHED -> "Limit"
                        TeacherSlotAvailability.INACTIVE -> "Inactive"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun CopyCellToDaysDialog(
    sourceDay: DayOfWeekCode,
    candidateDays: List<DayOfWeekCode>,
    subjectName: String,
    teacherName: String,
    onConfirmCopy: (Set<DayOfWeekCode>) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = AppTheme.colors
    var selectedDays by remember { mutableStateOf(emptySet<DayOfWeekCode>()) }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = "Copy Cell to Other Days",
        subtitle = "Copy $subjectName${if (teacherName.isNotBlank()) " ($teacherName)" else ""} from ${sourceDay.fullLabel}",
        icon = Icons.Default.ContentCopy,
        confirmLabel = "Copy (${selectedDays.size})",
        onConfirm = { onConfirmCopy(selectedDays) },
        confirmEnabled = selectedDays.isNotEmpty(),
        dismissLabel = "Cancel",
        onDismiss = onDismiss,
        confirmTestTag = "tt_copy_confirm_button"
    ) {
        candidateDays.forEach { day ->
            val checked = day in selectedDays
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable {
                        selectedDays = if (checked) selectedDays - day else selectedDays + day
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = {
                        selectedDays = if (it) selectedDays + day else selectedDays - day
                    }
                )
                Text(day.fullLabel, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
            }
        }
        Text(
            text = "Days with hard conflicts or locked cells will be skipped automatically.",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary
        )
    }
}

@Composable
private fun TimetableClashReportDialog(
    clashes: List<TimetableHardConflict>,
    canEdit: Boolean,
    onJumpToCell: (TimetableCell) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = AppTheme.colors
    GlassDialog(
        onDismissRequest = onDismiss,
        title = if (clashes.isNotEmpty()) "Clash Report (${clashes.size})" else "No Timetable Clashes",
        icon = if (clashes.isNotEmpty()) Icons.Default.WarningAmber else Icons.Default.CheckCircle,
        confirmLabel = "Close",
        onConfirm = onDismiss,
        dismissLabel = null,
        onDismiss = null
    ) {
        if (clashes.isEmpty()) {
            Text(
                text = "All scheduled periods across every school in this organisation pass hard conflict checks (no double-booked teachers, no class overlaps, no off-day or daily-limit violations).",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(clashes) { clash ->
                    GlassCard(
                        intensity = GlassIntensity.Regular,
                        tintOverride = colors.negativeAmountContainer,
                        borderOverride = BorderStroke(1.dp, colors.negativeAmount.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = clash.type.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.negativeAmount,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = clash.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textPrimary
                        )
                        val jumpActions = buildList {
                            clash.primaryCell?.let { cellA ->
                                add(
                                    AdaptiveActionItem(
                                        id = "fix_a",
                                        label = if (canEdit) "Fix ${cellA.classSectionLabel}" else "View ${cellA.classSectionLabel}",
                                        variant = GlassButtonVariant.Secondary,
                                        onClick = { onJumpToCell(cellA) }
                                    )
                                )
                            }
                            clash.conflictingCell?.let { cellB ->
                                add(
                                    AdaptiveActionItem(
                                        id = "fix_b",
                                        label = if (canEdit) "Fix ${cellB.classSectionLabel}" else "View ${cellB.classSectionLabel}",
                                        variant = GlassButtonVariant.Secondary,
                                        onClick = { onJumpToCell(cellB) }
                                    )
                                )
                            }
                        }
                        if (jumpActions.isNotEmpty()) {
                            AdaptiveActionRow(actions = jumpActions)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimetableConflictNoticeDialog(
    conflicts: List<TimetableConflictNotice>,
    schoolNamesByDocId: Map<String, String>,
    onDismiss: () -> Unit,
    onClearAll: () -> Unit
) {
    val colors = AppTheme.colors
    GlassDialog(
        onDismissRequest = onDismiss,
        title = "Replaced Offline Edits",
        icon = Icons.Default.WarningAmber,
        confirmLabel = "Acknowledge & Clear",
        onConfirm = onClearAll,
        dismissLabel = "Close",
        onDismiss = onDismiss
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(conflicts) { c ->
                GlassCard(
                    intensity = GlassIntensity.Regular,
                    tintOverride = colors.warningMoneyDueContainer
                ) {
                    Text(
                        text = "${c.classSectionLabel} (${schoolNamesByDocId[c.schoolId] ?: c.schoolId}) • ${c.day.shortLabel}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.warningMoneyDue
                    )
                    Text(
                        text = "Your offline edit: ${c.yourSummary}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Newer edit kept (${c.winnerName}): ${c.winningSummary}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                }
            }
        }
    }
}
