package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.ads.findActivityOrNull
import com.example.data.FullBackupData
import com.example.data.LegacyBackupPayload
import com.example.data.SubjectEntity
import com.example.data.cloud.LocalMigrationSummary
import com.example.domain.AppModule
import com.example.domain.ExamType
import com.example.domain.RenameAliasRecord
import com.example.domain.RenameTargetType
import kotlinx.coroutines.flow.MutableStateFlow
import com.example.ui.designsystem.GlassBackdropCanvas
import com.example.ui.designsystem.GlassCard
import com.example.ui.designsystem.GlassChip
import com.example.ui.designsystem.GlassIntensity
import com.example.ui.designsystem.GlassListItem
import com.example.ui.designsystem.GlassTopBar
import com.example.ui.designsystem.SectionHeader
import com.example.ui.theme.AbsentAmber
import com.example.ui.theme.AbsentAmberContainer
import com.example.ui.theme.AppearancePrefsStore
import com.example.ui.theme.LocalAppearanceController
import com.example.util.PdfExportHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsGroupDetailScreen(
    group: SettingsGroupId,
    uiState: SchoolUiState,
    viewModel: SchoolViewModel? = null,
    onBack: () -> Unit,
    onExecuteAction: (SettingsJumpAction) -> Unit = {},
    onManageSchools: () -> Unit = { onExecuteAction(SettingsJumpAction.OPEN_SCHOOLS) },
    localMigrationSummary: LocalMigrationSummary = LocalMigrationSummary(),
    onOpenLocalMigration: () -> Unit = {},
    onSwitchOrganisation: () -> Unit = {},
    onLeaveOrganisation: () -> Unit = {},
    onDeleteOrganisationClick: () -> Unit = {},
    onOpenLegalDoc: (LegalDocType) -> Unit = {},
    onOpenSubscriptionScreen: () -> Unit = { onExecuteAction(SettingsJumpAction.OPEN_SUBSCRIPTION) },
    onOpenZipBackupExport: () -> Unit = { onExecuteAction(SettingsJumpAction.OPEN_ZIP_BACKUP_EXPORT) },
    onSignOut: () -> Unit = {},
    onDeleteAccountClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val hi = uiState.phase10HindiLabels
    val canEditGroup = group.canEdit(uiState)

    GlassBackdropCanvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_group_detail_${group.id}")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            GlassTopBar(
                title = if (hi) group.titleHi else group.titleEn,
                subtitle = if (hi) group.descriptionHi else group.descriptionEn,
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                onNavigationClick = onBack,
                navigationContentDescription = if (hi) "वापस" else "Back",
                applyStatusBarInsets = false,
                actions = {
                    val badge = group.statusBadge(uiState)
                    if (!badge.isNullOrBlank()) {
                        GlassChip(
                            label = badge,
                            selected = true,
                            onClick = {}
                        )
                    }
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!canEditGroup) {
                    SettingsViewOnlyBanner(isHindi = hi)
                }

                when (group) {
                    SettingsGroupId.SCHOOL_PROFILE -> SettingsSchoolProfileGroupContent(
                        uiState = uiState,
                        onManageSchools = onManageSchools
                    )
                    SettingsGroupId.ACADEMIC_YEAR -> SettingsAcademicYearGroupContent(
                        uiState = uiState,
                        viewModel = viewModel,
                        onExecuteAction = onExecuteAction
                    )
                    SettingsGroupId.CLASSES_SUBJECTS -> SettingsClassesSubjectsGroupContent(
                        uiState = uiState,
                        viewModel = viewModel,
                        onExecuteAction = onExecuteAction
                    )
                    SettingsGroupId.MEMBERS_PERMISSIONS -> SettingsMembersPermissionsGroupContent(
                        uiState = uiState,
                        onExecuteAction = onExecuteAction
                    )
                    SettingsGroupId.FEES_MONEY_TRANSPORT -> SettingsFeesMoneyTransportGroupContent(
                        uiState = uiState,
                        onExecuteAction = onExecuteAction
                    )
                    SettingsGroupId.EXAMS_ATTENDANCE_REPORTS -> SettingsExamsAttendanceReportsGroupContent(
                        uiState = uiState,
                        viewModel = viewModel,
                        onExecuteAction = onExecuteAction
                    )
                    SettingsGroupId.APPEARANCE_LANGUAGE -> SettingsAppearanceLanguageGroupContent(
                        uiState = uiState,
                        viewModel = viewModel
                    )
                    SettingsGroupId.DATA_BACKUP_ACCOUNT -> SettingsDataBackupAccountGroupContent(
                        uiState = uiState,
                        viewModel = viewModel,
                        localMigrationSummary = localMigrationSummary,
                        onOpenLocalMigration = onOpenLocalMigration,
                        onSwitchOrganisation = onSwitchOrganisation,
                        onLeaveOrganisation = onLeaveOrganisation,
                        onDeleteOrganisationClick = onDeleteOrganisationClick,
                        onOpenLegalDoc = onOpenLegalDoc,
                        onOpenSubscriptionScreen = onOpenSubscriptionScreen,
                        onOpenZipBackupExport = onOpenZipBackupExport,
                        onSignOut = onSignOut,
                        onDeleteAccountClick = onDeleteAccountClick
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
internal fun SettingsViewOnlyBanner(isHindi: Boolean) {
    Surface(
        color = AbsentAmberContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, AbsentAmber.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_view_only_banner")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = AbsentAmber,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = if (isHindi) {
                    "केवल देखने की अनुमति (View-only): आप इन सेटिंग्स को देख सकते हैं। बदलाव करने के लिए Owner या Admin अनुमति आवश्यक है।"
                } else {
                    "View-only access: You can inspect these settings, but only an Owner or authorized Admin can modify them."
                },
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF4E2D00)
            )
        }
    }
}

@Composable
internal fun ScatteredConfigLinkList(
    entries: List<SettingsEntryMeta>,
    uiState: SchoolUiState,
    onExecuteAction: (SettingsJumpAction) -> Unit
) {
    val hi = uiState.phase10HindiLabels
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        entries.forEach { entry ->
            val canEditEntry = entry.canEdit(uiState)
            GlassListItem(
                headline = if (hi) entry.titleHi else entry.titleEn,
                supportingText = if (hi) entry.helperHi else entry.helperEn,
                overlineText = if (!canEditEntry) {
                    if (hi) "केवल देखें (View only)" else "View only"
                } else null,
                onClick = { onExecuteAction(entry.action) },
                leadingContent = {
                    Icon(
                        imageVector = entry.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingContent = {
                    GlassChip(
                        label = if (canEditEntry) {
                            if (hi) "खोलें" else "Open"
                        } else {
                            if (hi) "देखें" else "View"
                        },
                        selected = canEditEntry,
                        onClick = { onExecuteAction(entry.action) }
                    )
                },
                modifier = Modifier.testTag(entry.testTag)
            )
        }
    }
}

// =============================================================================
// GROUP 1: SCHOOL PROFILE
// =============================================================================

@Composable
private fun SettingsSchoolProfileGroupContent(
    uiState: SchoolUiState,
    onManageSchools: () -> Unit
) {
    val hi = uiState.phase10HindiLabels
    val canEditSettings = uiState.canEdit(AppModule.SETTINGS)
    val activeSchool = uiState.activeSchool

    SectionHeader(
        title = if (hi) "स्कूल, लोगो, पता व संपर्क विवरण" else "Schools, Logos, Address & Contact Info",
        subtitle = if (hi) {
            "रिपोर्ट कार्ड, शुल्क रसीद और प्रमाणपत्रों पर छपने वाला स्कूल विवरण।"
        } else {
            "School details printed on report cards, fee receipts, and certificates."
        }
    )

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_active_school_summary_card"),
        intensity = GlassIntensity.Subtle
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SchoolLogoAvatar(school = activeSchool, size = 50.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (hi) "स्कूल, लोगो व शाखाएँ" else "Schools, Logos & Classes",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Active: ${activeSchool.name}  •  ${uiState.activeSchools.size} active / ${uiState.schools.size} total",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                text = if (hi) {
                    "प्रत्येक स्कूल शाखा के लिए अपना नाम, पता, मोबाइल, ईमेल, लोगो (<200 KB) और कस्टम कक्षाएँ जोड़ें या बदलें।"
                } else {
                    "Add any number of schools with their own name, address, mobile, email, logo (<200 KB), and custom classes (such as 9th or 10th)."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            uiState.schools.forEach { school ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "${school.name}${if (school.id == activeSchool.id) " (Active)" else ""}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        val meta = listOfNotNull(
                            school.address.takeIf { it.isNotBlank() },
                            school.mobile.takeIf { it.isNotBlank() },
                            school.email.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (canEditSettings) {
                Button(
                    onClick = onManageSchools,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_manage_schools_button")
                ) {
                    Icon(Icons.Default.Apartment, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (hi) "स्कूल, लोगो व कक्षाएँ प्रबंधित करें" else "Manage Schools & Classes")
                }
            }
        }
    }
}

// =============================================================================
// GROUP 2: ACADEMIC YEAR
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsAcademicYearGroupContent(
    uiState: SchoolUiState,
    viewModel: SchoolViewModel?,
    onExecuteAction: (SettingsJumpAction) -> Unit
) {
    val hi = uiState.phase10HindiLabels
    val canEditSettings = uiState.canEdit(AppModule.SETTINGS)
    val settings = uiState.settings
    var showAddSessionDialog by remember { mutableStateOf(false) }

    SectionHeader(
        title = if (hi) "सक्रिय शैक्षणिक सत्र" else "Active Academic Session",
        subtitle = if (hi) {
            "सक्रिय सत्र बदलने पर छात्र रजिस्टर, शुल्क, उपस्थिति और अंक उसी सत्र के दिखेंगे।"
        } else {
            "Switching the active session updates student lists, fees, attendance, and marks across the app."
        }
    )

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_academic_sessions_card"),
        intensity = GlassIntensity.Subtle
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (hi) "शैक्षणिक सत्र (Academic Sessions)" else "Academic Sessions",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (hi) {
                            "वर्तमान सत्र चुनें (${uiState.filter.session}) या नया सत्र जोड़ें।"
                        } else {
                            "Select the active session (currently ${uiState.filter.session}) or add a new academic year."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (canEditSettings) {
                    TextButton(
                        onClick = { showAddSessionDialog = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("settings_add_session_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (hi) "नया सत्र" else "New Session")
                    }
                }
            }

            CompactDropdownSelector(
                label = if (hi) "सक्रिय सत्र" else "Active Session",
                selectedValue = uiState.filter.session,
                options = settings.sessionsList(),
                onSelect = { sess ->
                    if (canEditSettings) {
                        viewModel?.selectSession(sess)
                        viewModel?.updateSettings(settings.copy(currentSession = sess), "Active session: $sess")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                settings.sessionsList().forEach { session ->
                    val isCurrent = session == uiState.filter.session
                    FilterChip(
                        selected = isCurrent,
                        onClick = {
                            if (canEditSettings) {
                                viewModel?.selectSession(session)
                                viewModel?.updateSettings(settings.copy(currentSession = session), "Active session: $session")
                            }
                        },
                        enabled = canEditSettings,
                        label = { Text(session) },
                        leadingIcon = if (isCurrent) {
                            { Icon(Icons.Default.Check, contentDescription = null) }
                        } else null,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("session_chip_$session")
                    )
                }
            }
        }
    }

    val linkedEntries = remember(uiState) {
        SettingsCatalog.entriesForGroup(SettingsGroupId.ACADEMIC_YEAR, uiState)
            .filter { it.action != SettingsJumpAction.OPEN_GROUP_PAGE }
    }
    if (linkedEntries.isNotEmpty()) {
        SectionHeader(
            title = if (hi) "कैलेंडर, कार्य दिवस व नया सत्र प्रमोशन" else "Calendar, Term Working Days & Promotion Wizard",
            subtitle = if (hi) {
                "संबंधित मॉड्यूल की सेटिंग्स सीधे खोलने के लिए किसी कार्ड पर टैप करें।"
            } else {
                "Tap any entry below to open the corresponding academic year setup screen."
            }
        )
        ScatteredConfigLinkList(
            entries = linkedEntries,
            uiState = uiState,
            onExecuteAction = onExecuteAction
        )
    }

    if (showAddSessionDialog) {
        SingleInputDialog(
            title = "Add Academic Session",
            label = "Session (e.g. 2027-2028)",
            initialValue = "",
            confirmLabel = "Add",
            onConfirm = {
                viewModel?.addSession(it)
                showAddSessionDialog = false
            },
            onDismiss = { showAddSessionDialog = false }
        )
    }
}

// =============================================================================
// GROUP 3: CLASSES & SUBJECTS
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsClassesSubjectsGroupContent(
    uiState: SchoolUiState,
    viewModel: SchoolViewModel?,
    onExecuteAction: (SettingsJumpAction) -> Unit
) {
    val hi = uiState.phase10HindiLabels
    val canEditSettings = uiState.canEdit(AppModule.SETTINGS)
    val isAdmin = uiState.isAdmin
    val activeSchool = uiState.activeSchool
    val activeSchoolDocId = uiState.activeSchoolDocId
    val schoolRec = uiState.schoolRecordsByDocId[activeSchoolDocId]
    val aliasSet = uiState.aliasSetForSchool(activeSchoolDocId)
    val schoolGroups = uiState.activeSchoolGroups
    val propagationState by (viewModel?.propagationState ?: remember { MutableStateFlow(PropagationProgressState()) })
        .collectAsStateWithLifecycle()

    var selectedGroupId by remember(activeSchool.id, schoolGroups) {
        mutableLongStateOf(schoolGroups.firstOrNull()?.id ?: 0L)
    }
    val selectedGroup = schoolGroups.firstOrNull { it.id == selectedGroupId } ?: schoolGroups.firstOrNull()
    val groupSubjects = selectedGroup?.let { uiState.subjectsForGroupId(it.id) }.orEmpty()

    var showAddGroupDialog by remember { mutableStateOf(false) }
    var showAddSubjectDialog by remember { mutableStateOf(false) }
    var renamingSubject by remember { mutableStateOf<SubjectEntity?>(null) }
    var deletingSubject by remember { mutableStateOf<SubjectEntity?>(null) }
    var activePropagationAlias by remember { mutableStateOf<RenameAliasRecord?>(null) }

    val linkedEntries = remember(uiState) {
        SettingsCatalog.entriesForGroup(SettingsGroupId.CLASSES_SUBJECTS, uiState)
            .filter { it.action != SettingsJumpAction.OPEN_GROUP_PAGE }
    }
    if (linkedEntries.isNotEmpty()) {
        SectionHeader(
            title = if (hi) "कक्षा क्रम, विषय नियम, असाइनमेंट व पीरियड समय" else "Class Order, Subject Rules, Assignments & Periods",
            subtitle = if (hi) {
                "समय-सारिणी और प्रमोशन के लिए कक्षा व विषय नियम सीधे खोलें।"
            } else {
                "Open class promotion order, weekly subject rules, teacher assignments, and bell timings."
            }
        )
        ScatteredConfigLinkList(
            entries = linkedEntries,
            uiState = uiState,
            onExecuteAction = onExecuteAction
        )
    }

    SectionHeader(
        title = if (hi) "कक्षा समूह के अनुसार विषय" else "Subjects by Class Group",
        subtitle = if (hi) {
            "अंक प्रविष्टि और रिपोर्ट कार्ड के लिए प्रत्येक कक्षा समूह के विषय प्रबंधित करें।"
        } else {
            "Configure the subjects shown in Marks Entry and printed on Report Cards for each class group."
        }
    )

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_subjects_by_class_group_card"),
        intensity = GlassIntensity.Subtle
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Subjects (${activeSchool.name})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (hi) {
                            "समूह जोड़ें या विषयों के नाम व क्रम बदलें"
                        } else {
                            "Add groups or edit, rename & reorder subjects"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (canEditSettings) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(
                            onClick = { showAddGroupDialog = true },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("settings_add_class_group_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("Group")
                        }
                        if (selectedGroup != null && selectedGroup.templateKey.isNotEmpty()) {
                            TextButton(
                                onClick = { viewModel?.resetGroupSubjects(selectedGroup) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_reset_subjects_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("Defaults")
                            }
                        }
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                schoolGroups.forEach { grp ->
                    FilterChip(
                        selected = selectedGroup?.id == grp.id,
                        onClick = { selectedGroupId = grp.id },
                        label = { Text(grp.shortLabel) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondary,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("subject_group_chip_${grp.id}")
                    )
                }
            }

            if (groupSubjects.isEmpty()) {
                Text(
                    text = if (hi) "इस समूह में अभी कोई विषय नहीं है।" else "No subjects configured in this group yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                groupSubjects.forEachIndexed { idx, subject ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${idx + 1}.",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(24.dp)
                        )
                        Text(
                            text = subject.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                selectedGroup?.let { viewModel?.moveSubject(it.id, subject.id, moveUp = true) }
                            },
                            enabled = canEditSettings && idx > 0
                        ) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = {
                                selectedGroup?.let { viewModel?.moveSubject(it.id, subject.id, moveUp = false) }
                            },
                            enabled = canEditSettings && idx < groupSubjects.lastIndex
                        ) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = { renamingSubject = subject },
                            enabled = canEditSettings && isAdmin
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Rename subject", modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = { deletingSubject = subject },
                            enabled = canEditSettings && isAdmin
                        ) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "Delete subject",
                                tint = if (isAdmin) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (idx < groupSubjects.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }

            if (selectedGroup != null && canEditSettings) {
                OutlinedButton(
                    onClick = { showAddSubjectDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_add_subject_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Subject to ${selectedGroup.shortLabel}")
                }
            }
            if (isAdmin && schoolRec?.renameAliases?.isNotEmpty() == true) {
                HorizontalDivider()
                Text(
                    text = "Saved Class / Section / Subject Aliases (${schoolRec.renameAliases.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                schoolRec.renameAliases.takeLast(5).reversed().forEach { al ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${al.targetType.label}: ${al.oldName} → ${al.newName}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        TextButton(
                            onClick = {
                                viewModel?.clearPropagationState()
                                activePropagationAlias = al
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Sync Session")
                        }
                    }
                }
            }
        }
    }

    if (showAddGroupDialog) {
        AddClassGroupDialog(
            schoolName = activeSchool.name,
            onSave = { name, shortLabel, subs, onResult ->
                viewModel?.addClassGroup(activeSchool.id, name, shortLabel, subs, onResult)
            },
            onDismiss = { showAddGroupDialog = false }
        )
    }

    if (showAddSubjectDialog && selectedGroup != null) {
        SingleInputDialog(
            title = "Add Subject",
            label = "Subject Name",
            initialValue = "",
            confirmLabel = "Add",
            onConfirm = {
                viewModel?.addSubject(activeSchool.id, selectedGroup.id, it)
                showAddSubjectDialog = false
            },
            onDismiss = { showAddSubjectDialog = false }
        )
    }

    renamingSubject?.let { sub ->
        SafeRenameAliasDialog(
            title = "Rename Subject Safely",
            entityLabel = "Subject",
            oldName = sub.name,
            targetType = RenameTargetType.SUBJECT,
            existingCurrentNames = groupSubjects.map { it.name },
            aliasSet = aliasSet,
            uppercaseResult = true,
            isAdmin = isAdmin,
            onConfirmRename = { newName ->
                viewModel?.renameSubjectWithAlias(sub, newName) { ok, _, savedAlias ->
                    if (ok) {
                        renamingSubject = null
                        if (savedAlias != null) {
                            viewModel.clearPropagationState()
                            activePropagationAlias = savedAlias
                        }
                    }
                }
            },
            onDismiss = { renamingSubject = null }
        )
    }

    deletingSubject?.let { sub ->
        val summary = remember(sub, uiState.allMarks, uiState.subjectRules, uiState.classAssignments, uiState.timetableCells) {
            viewModel?.previewSubjectDeletion(sub)
        }
        if (summary != null) {
            EntitySafeDeleteDialog(
                summary = summary,
                isAdmin = isAdmin,
                onConfirmHardDelete = {
                    viewModel?.confirmDeleteSubject(sub)
                    deletingSubject = null
                },
                onDismiss = { deletingSubject = null }
            )
        }
    }

    activePropagationAlias?.let { alias ->
        val vm = viewModel
        if (vm != null) {
            val plan = remember(
                alias,
                uiState.allStudents,
                uiState.allMarks,
                uiState.feeStructures,
                uiState.classAssignments,
                uiState.subjectRules,
                uiState.timetableCells,
                uiState.substitutions,
                uiState.studentAttendanceSheets,
                uiState.examSchedules,
                uiState.allTeacherScopes,
                uiState.filter.session
            ) {
                vm.buildCurrentSessionPropagationPlan(alias)
            }
            PropagationOfferAndRunDialog(
                alias = alias,
                plan = plan,
                propagationState = propagationState,
                isAdmin = isAdmin,
                onExportBackupUri = { uri -> vm.exportBackupToUri(uri, allSchools = true) },
                onStartPropagation = { vm.runCurrentSessionPropagation(plan) },
                onDismiss = {
                    vm.clearPropagationState()
                    activePropagationAlias = null
                }
            )
        }
    }
}

// =============================================================================
// GROUP 4: MEMBERS & PERMISSIONS
// =============================================================================

@Composable
private fun SettingsMembersPermissionsGroupContent(
    uiState: SchoolUiState,
    onExecuteAction: (SettingsJumpAction) -> Unit
) {
    val hi = uiState.phase10HindiLabels
    val entries = remember(uiState) {
        SettingsCatalog.entriesForGroup(SettingsGroupId.MEMBERS_PERMISSIONS, uiState)
    }

    SectionHeader(
        title = if (hi) "स्टाफ़ सदस्य, भूमिकाएँ व मॉड्यूल अनुमतियाँ" else "Staff Members, Roles & Module Permissions",
        subtitle = if (hi) {
            "संगठन के सदस्यों, जॉइन अनुरोधों और प्रत्येक मॉड्यूल की View/Edit अनुमति प्रबंधित करें।"
        } else {
            "Manage organisation members, pending join requests, and View/Edit permissions for every module."
        }
    )

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_members_summary_card"),
        intensity = GlassIntensity.Subtle
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val activeCount = uiState.orgMembers.count { it.status == "active" }
            val pendingCount = uiState.pendingJoinRequestCount
            Text(
                text = if (hi) {
                    "सक्रिय सदस्य: $activeCount • लंबित जॉइन अनुरोध: $pendingCount"
                } else {
                    "Active members: $activeCount • Pending join requests: $pendingCount"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (hi) {
                    "आपकी वर्तमान भूमिका: ${uiState.currentMember?.orgRole?.label ?: "Member"}"
                } else {
                    "Your current role: ${uiState.currentMember?.orgRole?.label ?: "Member"}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    ScatteredConfigLinkList(
        entries = entries,
        uiState = uiState,
        onExecuteAction = onExecuteAction
    )
}

// =============================================================================
// GROUP 5: FEES, MONEY & TRANSPORT
// =============================================================================

@Composable
private fun SettingsFeesMoneyTransportGroupContent(
    uiState: SchoolUiState,
    onExecuteAction: (SettingsJumpAction) -> Unit
) {
    val hi = uiState.phase10HindiLabels
    val entries = remember(uiState) {
        SettingsCatalog.entriesForGroup(SettingsGroupId.FEES_MONEY_TRANSPORT, uiState)
    }

    SectionHeader(
        title = if (hi) "शुल्क, रोकड़ बही, परिवहन व वेतन नियम" else "Fees, Cash Book, Transport & Salary Setup",
        subtitle = if (hi) {
            "सभी वित्तीय व परिवहन नियमों को एक ही स्थान से खोलें और प्रबंधित करें।"
        } else {
            "Open and configure all financial, transport, salary, and enquiry templates from one place."
        }
    )

    ScatteredConfigLinkList(
        entries = entries,
        uiState = uiState,
        onExecuteAction = onExecuteAction
    )
}

// =============================================================================
// GROUP 6: EXAMS, ATTENDANCE & REPORTS
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsExamsAttendanceReportsGroupContent(
    uiState: SchoolUiState,
    viewModel: SchoolViewModel?,
    onExecuteAction: (SettingsJumpAction) -> Unit
) {
    val hi = uiState.phase10HindiLabels
    val canEditSettings = uiState.canEdit(AppModule.SETTINGS)
    val settings = uiState.settings
    val activeSchool = uiState.activeSchool
    var passPercentText by remember(settings.passPercent) { mutableStateOf(settings.passPercent.toString()) }

    val printCtName = uiState.activeSchoolPrintClassTeacherName
    val checkReady = uiState.activeSchoolCheckReportReady
    val openExams = uiState.activeSchoolOpenExams

    val schDocId = uiState.activeSchoolDocId
    val autoFillAttendance = uiState.activeSchoolAutoFillAttendance
    val savedDaysBack = uiState.activeSchoolClassTeacherDaysBack
    var daysBackText by remember(schDocId, savedDaysBack) { mutableStateOf(savedDaysBack.toString()) }

    SectionHeader(
        title = if (hi) "उत्तीर्ण प्रतिशत व रिपोर्ट कार्ड विकल्प" else "Pass Percentage & Report Card Options",
        subtitle = if (hi) {
            "10+30+60 परीक्षा योजना, उत्तीर्ण प्रतिशत और A4 रिपोर्ट कार्ड प्रिंट विकल्प।"
        } else {
            "Configure the 10+30+60 exam structure, pass percentage, and A4 report card print options."
        }
    )

    // 1. Pass % & Annual Card Options
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_exam_rules_card"),
        intensity = GlassIntensity.Subtle
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = if (hi) "उत्तीर्ण प्रतिशत व वार्षिक कार्ड विकल्प" else "Pass Percentage & Annual Card Options",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            OutlinedTextField(
                value = passPercentText,
                onValueChange = { raw ->
                    val cleaned = raw.filter { ch -> ch.isDigit() }.take(3)
                    passPercentText = cleaned
                    cleaned.toIntOrNull()?.takeIf { it in 1..100 }?.let { pct ->
                        if (pct != settings.passPercent && canEditSettings) {
                            viewModel?.updateSettings(settings.copy(passPercent = pct), "Pass % set to $pct%")
                        }
                    }
                },
                enabled = canEditSettings,
                label = { Text(if (hi) "उत्तीर्ण प्रतिशत (Pass %)" else "Pass %") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_pass_threshold_input")
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "Unified Exam Structure: IA (10) + U.T. (30) + Exam (60) = 100",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Used consistently for both Term-I and Term-II (Annual Grand Total = 200 per subject).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Show photo and admission no on Annual card",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Off by default to match the school's printed Annual card layout",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.showPhotoAndAdmOnAnnual,
                    onCheckedChange = { checked ->
                        viewModel?.updateSettings(
                            settings.copy(showPhotoAndAdmOnAnnual = checked),
                            if (checked) "Photo & Adm No. enabled on Annual card" else "Photo & Adm No. hidden on Annual card"
                        )
                    },
                    enabled = canEditSettings,
                    modifier = Modifier.testTag("toggle_photo_adm_annual")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Show Class Rank on Annual Card",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Ranked by overall total within school, session, class & section",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.showClassRank,
                    onCheckedChange = { checked ->
                        viewModel?.updateSettings(settings.copy(showClassRank = checked))
                    },
                    enabled = canEditSettings,
                    modifier = Modifier.testTag("toggle_class_rank")
                )
            }
        }
    }

    // 2. Per-School Report Card Links & Open Exams for Teachers
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_report_links_card"),
        intensity = GlassIntensity.Subtle
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Report Card Links & Open Exams (${activeSchool.name})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Per-school optional switches (both OFF by default so existing report card layouts stay untouched) and which exams teachers can enter marks for.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Print Class Teacher's name on reports",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Shows assigned Class Teacher name under \"CLASS TEACHER'S SIGN\" on UT, Half-Yearly & Annual PDFs",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = printCtName,
                    onCheckedChange = { checked ->
                        viewModel?.updateSchoolReportCardLinks(
                            schoolId = activeSchool.id,
                            printClassTeacherNameOnReports = checked,
                            checkReportCardsReadyBeforeBatch = checkReady,
                            openExamsForTeachers = openExams
                        )
                    },
                    enabled = canEditSettings,
                    modifier = Modifier.testTag("toggle_print_class_teacher_name")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "\"Report cards ready\" check before batch export",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Warns with a student list if marks, attendance, co-scholastic grades, or remarks are missing",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = checkReady,
                    onCheckedChange = { checked ->
                        viewModel?.updateSchoolReportCardLinks(
                            schoolId = activeSchool.id,
                            printClassTeacherNameOnReports = printCtName,
                            checkReportCardsReadyBeforeBatch = checked,
                            openExamsForTeachers = openExams
                        )
                    },
                    enabled = canEditSettings,
                    modifier = Modifier.testTag("toggle_report_cards_ready_check")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "Exams Open for Teacher Marks Entry",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Teachers can only edit marks for exams toggled ON below (Admins keep full access).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ExamType.entries.forEach { exam ->
                    val isOpen = openExams.any { it.equals(exam.name, ignoreCase = true) }
                    FilterChip(
                        selected = isOpen,
                        onClick = {
                            if (canEditSettings) {
                                val updated = if (isOpen) {
                                    openExams.filterNot { it.equals(exam.name, ignoreCase = true) }
                                } else {
                                    (openExams + exam.name).distinct()
                                }
                                viewModel?.updateSchoolReportCardLinks(
                                    schoolId = activeSchool.id,
                                    printClassTeacherNameOnReports = printCtName,
                                    checkReportCardsReadyBeforeBatch = checkReady,
                                    openExamsForTeachers = updated
                                )
                            }
                        },
                        enabled = canEditSettings,
                        label = { Text(if (isOpen) "${exam.label} • Open" else "${exam.label} • Closed") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("open_exam_chip_${exam.name}")
                    )
                }
            }
        }
    }

    // 3. Per-School Student Attendance Settings
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_student_attendance_card"),
        intensity = GlassIntensity.Subtle
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Student Attendance Settings (${activeSchool.name})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Controls how daily student attendance links to report cards and how many past days a Class Teacher may edit.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Fill report card attendance automatically from daily attendance",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "OFF by default so existing report cards stay untouched. When ON, manually typed values remain protected with a Manual badge.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = autoFillAttendance,
                    onCheckedChange = { checked ->
                        if (schDocId.isNotBlank()) {
                            viewModel?.updateSchoolAttendanceSettings(
                                schoolDocId = schDocId,
                                autoFillReportAttendance = checked,
                                classTeacherDaysBack = (daysBackText.toIntOrNull() ?: savedDaysBack).coerceIn(0, 365)
                            )
                        }
                    },
                    enabled = canEditSettings,
                    modifier = Modifier.testTag("toggle_autofill_report_attendance")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = daysBackText,
                    onValueChange = { daysBackText = it.filter(Char::isDigit).take(3) },
                    enabled = canEditSettings,
                    label = { Text("Class teacher edit limit (days back)") },
                    supportingText = { Text("Default 7 days (0–365). Admins always have unlimited access.") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_class_teacher_days_back")
                )
                Button(
                    onClick = {
                        val days = (daysBackText.toIntOrNull() ?: 7).coerceIn(0, 365)
                        daysBackText = days.toString()
                        if (schDocId.isNotBlank()) {
                            viewModel?.updateSchoolAttendanceSettings(
                                schoolDocId = schDocId,
                                autoFillReportAttendance = autoFillAttendance,
                                classTeacherDaysBack = days
                            )
                        }
                    },
                    enabled = canEditSettings,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("save_class_teacher_days_back_button")
                ) {
                    Text("Save")
                }
            }
        }
    }

    val linkedEntries = remember(uiState) {
        SettingsCatalog.entriesForGroup(SettingsGroupId.EXAMS_ATTENDANCE_REPORTS, uiState)
            .filter { it.action != SettingsJumpAction.OPEN_GROUP_PAGE }
    }
    if (linkedEntries.isNotEmpty()) {
        SectionHeader(
            title = if (hi) "छात्र टिप्पणी श्रेणियाँ व जन्मदिन सेटिंग्स" else "Remark Categories & Birthday Wishes Setup",
            subtitle = if (hi) {
                "टिप्पणी श्रेणियाँ और जन्मदिन बधाई टेम्पलेट खोलने के लिए नीचे टैप करें।"
            } else {
                "Open Student Remark Categories or Birthday Wishes & Exclusions setup."
            }
        )
        ScatteredConfigLinkList(
            entries = linkedEntries,
            uiState = uiState,
            onExecuteAction = onExecuteAction
        )
    }
}

// =============================================================================
// GROUP 7: APPEARANCE & LANGUAGE
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsAppearanceLanguageGroupContent(
    uiState: SchoolUiState,
    viewModel: SchoolViewModel?
) {
    val context = LocalContext.current
    val appearanceController = LocalAppearanceController.current
        ?: remember(context) { AppearancePrefsStore(context.applicationContext) }
    val appearanceSettings by appearanceController.settings.collectAsStateWithLifecycle()
    val hi = uiState.phase10HindiLabels

    SectionHeader(
        title = if (hi) "दिखावट" else "Appearance",
        subtitle = if (hi) {
            "डार्क मोड और लिक्विड ग्लास को तुरंत चालू या बंद करें।"
        } else {
            "Toggle Dark mode and Liquid glass surfaces instantly."
        }
    )

    AppearanceSettingsCard(
        settings = appearanceSettings,
        onDarkModeChange = appearanceController::setDarkMode,
        onLiquidGlassChange = appearanceController::setLiquidGlass,
        isHindi = hi
    )

    SectionHeader(
        title = if (hi) "ऐप प्रदर्शन भाषा" else "App Display Language",
        subtitle = if (hi) {
            "नेविगेशन बार, सेक्शन होम और मॉड्यूल स्क्रीन के लेबल हिंदी या अंग्रेज़ी में देखें।"
        } else {
            "Switch navigation bars, section cards, and module screens between Hindi and English labels."
        }
    )

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_language_card"),
        intensity = GlassIntensity.Subtle
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = if (hi) "भाषा चुनें (Display Language)" else "Display Language (Hindi / English)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = if (hi) {
                    "यह सेटिंग केवल इस फ़ोन पर लेबल भाषा बदलती है; आपका स्कूल डेटा सुरक्षित रहता है।"
                } else {
                    "Changes label language across navigation and screens on this device without altering your saved school data."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !uiState.phase10HindiLabels,
                    onClick = {
                        if (uiState.phase10HindiLabels) {
                            viewModel?.togglePhase10HindiLabels()
                        }
                    },
                    label = { Text("English") },
                    leadingIcon = if (!uiState.phase10HindiLabels) {
                        { Icon(Icons.Default.Check, contentDescription = null) }
                    } else null,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_language_chip_en")
                )
                FilterChip(
                    selected = uiState.phase10HindiLabels,
                    onClick = {
                        if (!uiState.phase10HindiLabels) {
                            viewModel?.togglePhase10HindiLabels()
                        }
                    },
                    label = { Text("हिंदी (Hindi)") },
                    leadingIcon = if (uiState.phase10HindiLabels) {
                        { Icon(Icons.Default.Check, contentDescription = null) }
                    } else null,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_language_chip_hi")
                )
            }
        }
    }
}

// =============================================================================
// GROUP 8: DATA, BACKUP & ACCOUNT
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsDataBackupAccountGroupContent(
    uiState: SchoolUiState,
    viewModel: SchoolViewModel?,
    localMigrationSummary: LocalMigrationSummary,
    onOpenLocalMigration: () -> Unit,
    onSwitchOrganisation: () -> Unit,
    onLeaveOrganisation: () -> Unit,
    onDeleteOrganisationClick: () -> Unit,
    onOpenLegalDoc: (LegalDocType) -> Unit,
    onOpenSubscriptionScreen: () -> Unit,
    onOpenZipBackupExport: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccountClick: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivityOrNull() }
    val fallbackAdsFlow = remember { MutableStateFlow(Phase16AdsUiState()) }
    val fallbackImportFlow = remember { MutableStateFlow<FullBackupData?>(null) }
    val fallbackLegacyFlow = remember { MutableStateFlow<LegacyBackupPayload?>(null) }
    val adsUiState by (viewModel?.adsUiState ?: fallbackAdsFlow).collectAsStateWithLifecycle()
    val pendingImport by (viewModel?.pendingImportBackup ?: fallbackImportFlow).collectAsStateWithLifecycle()
    val pendingLegacyImport by (viewModel?.pendingLegacyBackup ?: fallbackLegacyFlow).collectAsStateWithLifecycle()
    val isHindi = uiState.phase10HindiLabels
    val settings = uiState.settings
    val activeSchool = uiState.activeSchool
    val canEditSettings = uiState.canEdit(AppModule.SETTINGS)
    val canImportMarksCsv = canEditSettings || uiState.canEdit(AppModule.MARKS)

    var backupAllSchools by remember { mutableStateOf(true) }
    var showMarksCsvDialog by remember { mutableStateOf(false) }
    var confirmClearSample by remember { mutableStateOf(false) }
    var confirmLeaveOrg by remember { mutableStateOf(false) }
    var showPrivacyAdChoicesDialog by remember { mutableStateOf(false) }
    var privacyFeedback by remember { mutableStateOf<String?>(null) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel?.exportBackupToUri(uri, allSchools = backupAllSchools)
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel?.prepareBackupImportFromUri(uri)
    }

    SectionHeader(
        title = if (isHindi) "डेटा बैकअप व स्प्रेडशीट आयात/निर्यात" else "Data Backups & Spreadsheet Import/Export",
        subtitle = if (isHindi) {
            "JSON ऑफ़लाइन बैकअप, अंक CSV इम्पोर्ट और पूर्ण ZIP/CSV निर्यात अलग-अलग स्पष्ट कार्ड में।"
        } else {
            "Clearly separated tools for JSON Offline Backup, Marks CSV Import, and Full ZIP / CSV Export."
        }
    )

    // 1. JSON Offline Backup & Restore
    if (canEditSettings) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_backup_section_card"),
            intensity = GlassIntensity.Subtle
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Backup, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = if (isHindi) "1. ऑफ़लाइन बैकअप व रीस्टोर (JSON)" else "1. Offline Backup & Restore (JSON)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                val lastBackupLabel = if (settings.lastBackupEpochMs > 0L) {
                    val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
                    "Last backup: ${fmt.format(Date(settings.lastBackupEpochMs))}"
                } else {
                    "Last backup: Never backed up yet"
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (uiState.isBackupOverdue) AbsentAmberContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (uiState.isBackupOverdue) {
                            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = AbsentAmber, modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text(
                                text = lastBackupLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (uiState.isBackupOverdue) Color(0xFF4E2D00) else MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Backups include schools, logos, classes, subjects, students, marks, attendance, and settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (uiState.isBackupOverdue) Color(0xFF6B4200) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = backupAllSchools,
                        onClick = { backupAllSchools = true },
                        label = { Text("All Schools (${uiState.schools.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("backup_scope_all_schools")
                    )
                    FilterChip(
                        selected = !backupAllSchools,
                        onClick = { backupAllSchools = false },
                        label = {
                            Text(
                                text = activeSchool.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondary,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("backup_scope_active_school")
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val name = viewModel?.suggestedBackupFileName(backupAllSchools) ?: "school_backup.json"
                            exportBackupLauncher.launch(name)
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("export_backup_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save JSON", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            viewModel?.createShareableBackupFile(allSchools = backupAllSchools) { file ->
                                PdfExportHelper.shareFile(
                                    context = context,
                                    file = file,
                                    mimeType = "application/json",
                                    chooserTitle = "Share School Report Card Backup"
                                )
                            }
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("share_backup_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share JSON", maxLines = 1)
                    }
                }

                OutlinedButton(
                    onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("import_backup_button")
                ) {
                    Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Import Backup JSON (v3 or Older Backup)")
                }
            }
        }
    }

    // 2. Marks CSV Import & Sample Template (Separated from JSON Backup!)
    if (canImportMarksCsv) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_marks_csv_card"),
            intensity = GlassIntensity.Subtle
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isHindi) "2. अंक CSV इम्पोर्ट व सैंपल टेम्पलेट" else "2. Marks CSV Import & Sample Template",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (isHindi) {
                        "स्प्रेडशीट (CSV) से छात्रों के परीक्षा अंक इम्पोर्ट करें या सैंपल अंक CSV टेम्पलेट डाउनलोड करें।"
                    } else {
                        "Bulk import student exam scores from a CSV spreadsheet, or download the sample Marks CSV template."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = { showMarksCsvDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_import_marks_csv_button")
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Import Marks from CSV / Download Template")
                }
            }
        }
    }

    // 3. Full ZIP Backup & CSV Export Screen Link
    if (uiState.canUseBackupExport) {
        GlassListItem(
            headline = if (isHindi) "3. पूर्ण ZIP बैकअप व पठनीय CSV निर्यात" else "3. Full ZIP Backup & Human-Readable CSV Exports",
            supportingText = if (isHindi) {
                "backup.json के साथ 10 पठनीय CSV स्प्रेडशीट (छात्र, शुल्क, रोकड़, उपस्थिति, अंक) वाला ZIP बनाएँ या रीस्टोर करें।"
            } else {
                "Create or restore a full ZIP archive containing backup.json plus 10 human-readable CSV spreadsheets."
            },
            overlineText = if (uiState.backupReminderStatus.isOverdue30Days) {
                if (isHindi) "बैकअप लंबित" else "Backup overdue"
            } else null,
            onClick = onOpenZipBackupExport,
            leadingContent = {
                Icon(
                    imageVector = Icons.Default.Backup,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            trailingContent = {
                GlassChip(
                    label = if (isHindi) "खोलें" else "Open",
                    selected = true,
                    onClick = onOpenZipBackupExport
                )
            },
            modifier = Modifier.testTag("settings_open_zip_backup_export_card")
        )
    }

    // 4. Organisation & Cloud Account Card
    SectionHeader(
        title = if (isHindi) "संगठन व खाता नियंत्रण" else "Organisation & Account Controls",
        subtitle = if (isHindi) {
            "लॉगिन खाता, संगठन बदलें, साइन आउट या संगठन छोड़ें/हटाएँ।"
        } else {
            "Signed-in account details, organisation switching, sign out, and organisation membership actions."
        }
    )

    val activeOrg = uiState.activeOrg
    val member = uiState.currentMember
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_org_account_card"),
        intensity = GlassIntensity.Subtle
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeOrg?.name ?: "Organisation & Account",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val sub = buildString {
                        if (activeOrg != null) append("@${activeOrg.code}")
                        if (member != null) {
                            if (isNotEmpty()) append("  •  ")
                            append(member.orgRole.label)
                        }
                    }
                    if (sub.isNotBlank()) {
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                SyncStatusChip(status = uiState.syncStatus)
            }

            if (member != null) {
                Text(
                    text = "Signed in as ${member.name.ifBlank { member.email }} (${member.email})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (localMigrationSummary.hasDataToUpload && uiState.isAdmin) {
                Button(
                    onClick = onOpenLocalMigration,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_upload_local_data_button")
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Upload This Phone's Data (${localMigrationSummary.studentCount} students)")
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onSwitchOrganisation,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_switch_org_button"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Switch Org", maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_sign_out_button"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Sign Out", maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TextButton(
                    onClick = { onOpenLegalDoc(LegalDocType.PRIVACY_POLICY) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_privacy_policy_button")
                ) {
                    Icon(Icons.Default.PrivacyTip, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Privacy Policy", maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                TextButton(
                    onClick = { onOpenLegalDoc(LegalDocType.TERMS_OF_SERVICE) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_terms_button")
                ) {
                    Icon(Icons.Default.Gavel, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Terms", maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (activeOrg != null && !uiState.isOwner) {
                OutlinedButton(
                    onClick = { confirmLeaveOrg = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_leave_org_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Leave Organisation")
                }
            }

            if (activeOrg != null && uiState.isOwner) {
                OutlinedButton(
                    onClick = onDeleteOrganisationClick,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_delete_org_button")
                ) {
                    Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Delete Organisation (Requires Backup)")
                }
            }

            TextButton(
                onClick = onDeleteAccountClick,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("settings_delete_account_button")
            ) {
                Text("Delete My Account")
            }

            Text(
                text = "Cloud sync & cache: Your organisation's records are stored securely in Google Cloud Firestore and cached on-device for offline use. Signing out clears the local cloud cache on this phone.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    // 5. Subscription, Remove Ads & Privacy Choices
    SectionHeader(
        title = if (isHindi) "सदस्यता, विज्ञापन-मुक्त पास व गोपनीयता" else "Subscription, Ad-Free Pass & Privacy Choices",
        subtitle = if (isHindi) {
            "स्कूल के लिए विज्ञापन हटाएँ या गोपनीयता विकल्प देखें।"
        } else {
            "Manage ad-free plans for this school or review privacy and ad consent settings."
        }
    )

    RemoveAdsForEveryoneCard(
        effectiveSubscription = adsUiState.effectiveSubscription,
        isOwner = uiState.isOwner,
        isHindi = isHindi,
        onOpenSubscriptionScreen = onOpenSubscriptionScreen
    )

    if (adsUiState.rewardedOfferStatus.visible) {
        RewardedAdFreeCard(
            offerStatus = adsUiState.rewardedOfferStatus,
            isHindi = isHindi,
            isRewardedLoading = adsUiState.isRewardedLoading,
            onWatchConfirmed = { viewModel?.watchRewardedAdForAdFreeTime(activity) },
            testTagPrefix = "settings_rewarded"
        )
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_privacy_choices_card"),
        intensity = GlassIntensity.Subtle
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PrivacyTip,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = p10Label(isHindi, "गोपनीयता और विज्ञापन विकल्प", "Privacy and ad choices"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = p10Label(
                    isHindi,
                    "विज्ञापन सहमति विकल्प बदलें या अपने फोन की सेटिंग्स से व्यक्तिगत विज्ञापन बंद करें। कोई भी स्कूल या छात्र डेटा विज्ञापन SDK को नहीं भेजा जाता।",
                    "Manage your ad consent choices or opt out of personalised ads in device settings. No school or student data is ever sent to the ad SDK."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!privacyFeedback.isNullOrBlank()) {
                Text(
                    text = privacyFeedback!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Medium
                )
            }
            OutlinedButton(
                onClick = { showPrivacyAdChoicesDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("settings_privacy_ad_choices_button")
            ) {
                Icon(Icons.Default.PrivacyTip, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(p10Label(isHindi, "गोपनीयता और विज्ञापन विकल्प", "Privacy and ad choices"))
            }
        }
    }

    // 6. About & Legal Card
    SettingsAboutAndLegalCard(
        versionName = BuildConfig.VERSION_NAME,
        versionCode = BuildConfig.VERSION_CODE,
        onOpenLegalDoc = onOpenLegalDoc
    )

    // 7. Debug-only developer tools (Strictly excluded from production release builds)
    if (BuildConfig.DEBUG) {
        SectionHeader(
            title = "Developer Debug Tools (Debug Build Only)",
            subtitle = "Automatically stripped from production release builds."
        )

        DebugAdsSimulationSection(
            isHindi = isHindi,
            currentSimulation = adsUiState.debugSimulation,
            bypassInstallGrace = adsUiState.debugBypassInstallGrace,
            onSimulationChanged = { viewModel?.setDebugSubscriptionSimulation(it) },
            onBypassInstallGraceChanged = { viewModel?.setDebugBypassInstallGrace(it) }
        )

        if (canEditSettings) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.testTag("settings_debug_sample_data_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Sample Preview Data (Debug Only)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (uiState.sampleStudentCount > 0)
                            "${uiState.sampleStudentCount} sample student(s) (Nursery, 2nd, 6th) are loaded for quick report card preview."
                        else
                            "No sample students currently loaded.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (uiState.sampleStudentCount > 0) {
                            OutlinedButton(
                                onClick = { confirmClearSample = true },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("clear_sample_data_button")
                            ) {
                                Text("Clear Sample Data")
                            }
                        } else {
                            OutlinedButton(
                                onClick = { viewModel?.restoreSampleData() },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Load Sample Data into ${activeSchool.name}")
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialogs
    if (showPrivacyAdChoicesDialog) {
        PrivacyAndAdChoicesDialog(
            isHindi = isHindi,
            isPrivacyOptionsRequired = adsUiState.isPrivacyOptionsRequired,
            onDismiss = { showPrivacyAdChoicesDialog = false },
            onFeedback = { privacyFeedback = it }
        )
    }

    if (confirmLeaveOrg) {
        ConfirmDangerDialog(
            title = "Leave '${uiState.activeOrg?.name ?: "Organisation"}'?",
            message = "You will lose access to this organisation's schools and records unless an admin invites or approves you again.",
            confirmLabel = "Leave Organisation",
            onConfirm = {
                confirmLeaveOrg = false
                onLeaveOrganisation()
            },
            onDismiss = { confirmLeaveOrg = false }
        )
    }

    if (viewModel != null) {
        MarksCsvImportController(
            uiState = uiState,
            viewModel = viewModel,
            showSetupDialog = showMarksCsvDialog,
            onDismissSetupDialog = { showMarksCsvDialog = false }
        )
    }

    if (confirmClearSample) {
        ConfirmDangerDialog(
            title = "Clear Sample Data?",
            message = "Remove all ${uiState.sampleStudentCount} sample preview student(s) and their sample marks? Your real student records will not be touched.",
            confirmLabel = "Clear Sample Data",
            onConfirm = {
                viewModel?.clearSampleData()
                confirmClearSample = false
            },
            onDismiss = { confirmClearSample = false }
        )
    }

    pendingImport?.let { backup ->
        AlertDialog(
            onDismissRequest = { viewModel?.cancelPendingBackupImport() },
            title = { Text("Restore Multi-School Backup", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val schoolNames = backup.schools.joinToString(", ") { it.name }.ifEmpty { "None" }
                    Text(
                        text = "Backup contains ${backup.schools.size} school(s) ($schoolNames), ${backup.students.size} student(s), ${backup.marks.size} mark entries, and ${backup.subjects.size} subjects.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Choose how to import:",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "• Merge: keeps existing schools & students and merges matching school names and Admission Nos.\n• Replace All: clears current device data and restores the backup exactly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { viewModel?.confirmBackupImport(replaceAll = false) }) {
                        Text("Merge", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { viewModel?.confirmBackupImport(replaceAll = true) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Replace All")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel?.cancelPendingBackupImport() }) {
                    Text("Cancel")
                }
            }
        )
    }

    pendingLegacyImport?.let { legacy ->
        LegacyBackupMigrationDialog(
            payload = legacy,
            existingSchools = uiState.schools,
            onConfirm = { target -> viewModel?.confirmLegacyBackupImport(target) },
            onDismiss = { viewModel?.cancelPendingLegacyBackupImport() }
        )
    }
}
