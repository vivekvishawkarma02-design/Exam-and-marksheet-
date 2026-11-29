package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.LegacyBackupPayload
import com.example.data.LegacyImportTarget
import com.example.data.SchoolEntity
import com.example.data.cloud.LocalMigrationSummary
import com.example.domain.LegalConfig
import com.example.ui.designsystem.EmptyState
import com.example.ui.designsystem.GlassBackdropCanvas
import com.example.ui.designsystem.GlassChip
import com.example.ui.designsystem.GlassListItem
import com.example.ui.designsystem.GlassTextField
import com.example.ui.designsystem.GlassTopBar
import com.example.ui.designsystem.SectionHeader

@Composable
fun SettingsScreen(
    uiState: SchoolUiState,
    viewModel: SchoolViewModel? = null,
    focusBackupSection: Boolean = false,
    onBackupFocusConsumed: () -> Unit = {},
    onOpenGroup: ((SettingsGroupId) -> Unit)? = null,
    onExecuteJumpAction: ((SettingsJumpAction) -> Unit)? = null,
    onManageSchools: () -> Unit = {},
    localMigrationSummary: LocalMigrationSummary = LocalMigrationSummary(),
    onOpenLocalMigration: () -> Unit = {},
    onSwitchOrganisation: () -> Unit = {},
    onLeaveOrganisation: () -> Unit = {},
    onDeleteOrganisationClick: () -> Unit = {},
    onOpenLegalDoc: (LegalDocType) -> Unit = {},
    onOpenSubscriptionScreen: () -> Unit = {},
    onOpenZipBackupExport: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onDeleteAccountClick: () -> Unit = {},
    onOpenDesignPreview: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val hi = uiState.phase10HindiLabels
    var searchQuery by remember { mutableStateOf("") }
    var internalSelectedGroup by remember { mutableStateOf<SettingsGroupId?>(null) }

    val handleOpenGroup: (SettingsGroupId) -> Unit = { group ->
        if (onOpenGroup != null) {
            onOpenGroup(group)
        } else {
            internalSelectedGroup = group
        }
    }

    val handleJumpAction: (SettingsJumpAction) -> Unit = { action ->
        when {
            onExecuteJumpAction != null -> onExecuteJumpAction(action)
            action == SettingsJumpAction.OPEN_SCHOOLS -> onManageSchools()
            action == SettingsJumpAction.OPEN_SUBSCRIPTION -> onOpenSubscriptionScreen()
            action == SettingsJumpAction.OPEN_ZIP_BACKUP_EXPORT -> onOpenZipBackupExport()
            action == SettingsJumpAction.OPEN_DESIGN_PREVIEW -> onOpenDesignPreview?.invoke()
            else -> {}
        }
    }

    LaunchedEffect(focusBackupSection) {
        if (focusBackupSection) {
            handleOpenGroup(SettingsGroupId.DATA_BACKUP_ACCOUNT)
            onBackupFocusConsumed()
        }
    }

    // Fallback inline rendering when SettingsScreen is hosted standalone in unit tests without NavHost
    val activeInlineGroup = internalSelectedGroup
    if (activeInlineGroup != null && onOpenGroup == null) {
        SettingsGroupDetailScreen(
            group = activeInlineGroup,
            uiState = uiState,
            viewModel = viewModel,
            onBack = { internalSelectedGroup = null },
            onExecuteAction = handleJumpAction,
            onManageSchools = onManageSchools,
            localMigrationSummary = localMigrationSummary,
            onOpenLocalMigration = onOpenLocalMigration,
            onSwitchOrganisation = onSwitchOrganisation,
            onLeaveOrganisation = onLeaveOrganisation,
            onDeleteOrganisationClick = onDeleteOrganisationClick,
            onOpenLegalDoc = onOpenLegalDoc,
            onOpenSubscriptionScreen = onOpenSubscriptionScreen,
            onOpenZipBackupExport = onOpenZipBackupExport,
            onSignOut = onSignOut,
            onDeleteAccountClick = onDeleteAccountClick,
            onOpenDesignPreview = onOpenDesignPreview,
            modifier = modifier
        )
        return
    }

    if (onBack != null) {
        BackHandler(onBack = onBack)
    }

    val visibleGroups = remember(uiState) {
        SettingsCatalog.visibleGroups(uiState)
    }
    val matchingEntries = remember(searchQuery, uiState) {
        SettingsCatalog.searchEntries(searchQuery, uiState)
    }

    GlassBackdropCanvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_home_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            GlassTopBar(
                title = if (hi) "सेटिंग्स व खाता" else "Settings & Account",
                subtitle = if (hi) {
                    "${uiState.activeSchool.name} • ${uiState.filter.session}"
                } else {
                    "${uiState.activeSchool.name} • Session ${uiState.filter.session}"
                },
                navigationIcon = if (onBack != null) Icons.AutoMirrored.Filled.ArrowBack else null,
                onNavigationClick = onBack,
                navigationContentDescription = if (hi) "वापस" else "Back",
                applyStatusBarInsets = false,
                actions = {
                    SyncStatusChip(status = uiState.syncStatus)
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = if (hi) "सेटिंग खोजें (हिंदी या English)" else "Search settings (English or Hindi)",
                    placeholder = if (hi) {
                        "जैसे: शुल्क, वेतन, कैलेंडर, विषय, बैकअप, थीम..."
                    } else {
                        "e.g. Fee structure, Salary, Calendar, Subjects, Backup, Theme..."
                    },
                    singleLine = true,
                    leadingIcon = Icons.Default.Search,
                    trailingIcon = if (searchQuery.isNotBlank()) {
                        {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.testTag("settings_search_clear_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = if (hi) "साफ़ करें" else "Clear search"
                                )
                            }
                        }
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_search_input")
                )

                if (searchQuery.isNotBlank()) {
                    SectionHeader(
                        title = if (hi) {
                            "खोज परिणाम (${matchingEntries.size})"
                        } else {
                            "Search Results (${matchingEntries.size})"
                        },
                        subtitle = if (hi) {
                            "सीधे उस सेटिंग या मॉड्यूल स्क्रीन पर जाने के लिए टैप करें।"
                        } else {
                            "Tap any result to jump straight to that setting or config screen."
                        }
                    )

                    if (matchingEntries.isEmpty()) {
                        EmptyState(
                            title = if (hi) "कोई सेटिंग नहीं मिली" else "No matching settings",
                            message = if (hi) {
                                "'$searchQuery' के लिए कोई अनुमति प्राप्त सेटिंग नहीं मिली।"
                            } else {
                                "No accessible setting matched '$searchQuery'."
                            },
                            icon = Icons.Default.Search,
                            modifier = Modifier.testTag("settings_search_empty_state")
                        )
                    } else {
                        matchingEntries.forEach { entry ->
                            val canEditEntry = entry.canEdit(uiState)
                            val groupTitle = if (hi) entry.group.titleHi else entry.group.titleEn
                            val overline = if (!canEditEntry) {
                                if (hi) "$groupTitle • केवल देखें (View only)" else "$groupTitle • View only"
                            } else {
                                groupTitle
                            }
                            GlassListItem(
                                headline = if (hi) entry.titleHi else entry.titleEn,
                                supportingText = if (hi) entry.helperHi else entry.helperEn,
                                overlineText = overline,
                                onClick = {
                                    if (entry.action == SettingsJumpAction.OPEN_GROUP_PAGE) {
                                        handleOpenGroup(entry.group)
                                    } else {
                                        handleJumpAction(entry.action)
                                    }
                                },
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
                                        onClick = {
                                            if (entry.action == SettingsJumpAction.OPEN_GROUP_PAGE) {
                                                handleOpenGroup(entry.group)
                                            } else {
                                                handleJumpAction(entry.action)
                                            }
                                        }
                                    )
                                },
                                modifier = Modifier.testTag("search_result_${entry.id}")
                            )
                        }
                    }
                } else {
                    SectionHeader(
                        title = if (hi) "सेटिंग समूह (${visibleGroups.size})" else "Settings Groups (${visibleGroups.size})",
                        subtitle = if (hi) {
                            "स्कूल, सत्र, विषय, शुल्क, परीक्षा, थीम और बैकअप की सभी सेटिंग्स।"
                        } else {
                            "All school, session, class, fee, exam, appearance, and backup settings in clear groups."
                        }
                    )

                    visibleGroups.forEach { group ->
                        val canEditGroup = group.canEdit(uiState)
                        val badge = group.statusBadge(uiState)
                        val overline = if (!canEditGroup) {
                            if (hi) "केवल देखें (View only)" else "View only"
                        } else null

                        GlassListItem(
                            headline = if (hi) group.titleHi else group.titleEn,
                            supportingText = if (hi) group.descriptionHi else group.descriptionEn,
                            overlineText = overline,
                            badgeText = badge,
                            onClick = { handleOpenGroup(group) },
                            leadingContent = {
                                Icon(
                                    imageVector = group.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            modifier = Modifier.testTag(group.testTag)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
internal fun LegacyBackupMigrationDialog(
    payload: LegacyBackupPayload,
    existingSchools: List<SchoolEntity>,
    onConfirm: (LegacyImportTarget) -> Unit,
    onDismiss: () -> Unit
) {
    val suggested = payload.suggestedSchools.firstOrNull()
    var createNewSchool by remember { mutableStateOf(true) }
    var newSchoolName by remember { mutableStateOf(suggested?.suggestedName ?: "Imported School") }
    var newSchoolAddress by remember { mutableStateOf(suggested?.address ?: "") }
    var newSchoolMobile by remember { mutableStateOf(suggested?.mobile ?: "") }
    var newSchoolEmail by remember { mutableStateOf(suggested?.email ?: "") }
    var selectedExistingSchoolId by remember {
        mutableLongStateOf(existingSchools.firstOrNull()?.id ?: 0L)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Import Older Backup Format",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "This backup was created before multi-school support (${payload.students.size} student(s), ${payload.marks.size} marks, ${payload.termInfos.size} attendance records). Choose which school these students belong to:",
                    style = MaterialTheme.typography.bodyMedium
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { createNewSchool = true },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = createNewSchool, onClick = { createNewSchool = true })
                    Text("Create a new school from backup", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }

                if (createNewSchool) {
                    if (payload.suggestedSchools.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            payload.suggestedSchools.forEach { preset ->
                                FilterChip(
                                    selected = newSchoolName == preset.suggestedName,
                                    onClick = {
                                        newSchoolName = preset.suggestedName
                                        newSchoolAddress = preset.address
                                        newSchoolMobile = preset.mobile
                                        newSchoolEmail = preset.email
                                    },
                                    label = { Text(preset.suggestedName) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = newSchoolName,
                        onValueChange = { newSchoolName = it },
                        label = { Text("New School Name*") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("legacy_school_name_input")
                    )
                    OutlinedTextField(
                        value = newSchoolAddress,
                        onValueChange = { newSchoolAddress = it },
                        label = { Text("Address") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (existingSchools.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { createNewSchool = false },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                        RadioButton(selected = !createNewSchool, onClick = { createNewSchool = false })
                        Text("Attach to an existing school", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }

                    if (!createNewSchool) {
                        val currentName = existingSchools.firstOrNull { it.id == selectedExistingSchoolId }?.name
                            ?: existingSchools.first().name
                        CompactDropdownSelector(
                            label = "Target School",
                            selectedValue = currentName,
                            options = existingSchools.map { it.name },
                            onSelect = { chosen ->
                                existingSchools.firstOrNull { it.name == chosen }?.let {
                                    selectedExistingSchoolId = it.id
                                }
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val target = if (createNewSchool) {
                        LegacyImportTarget.CreateNewSchool(
                            name = newSchoolName.trim(),
                            address = newSchoolAddress.trim(),
                            mobile = newSchoolMobile.trim(),
                            email = newSchoolEmail.trim(),
                            logoBase64 = payload.suggestedSchools.firstOrNull {
                                it.suggestedName == newSchoolName.trim()
                            }?.logoBase64 ?: suggested?.logoBase64.orEmpty()
                        )
                    } else {
                        LegacyImportTarget.ExistingSchool(selectedExistingSchoolId)
                    }
                    onConfirm(target)
                },
                enabled = !createNewSchool || newSchoolName.isNotBlank(),
                modifier = Modifier.testTag("confirm_legacy_backup_import_button")
            ) {
                Text("Import All Data")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsAboutAndLegalCard(
    versionName: String,
    versionCode: Int,
    onOpenLegalDoc: (LegalDocType) -> Unit,
    onOpenDesignPreview: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_about_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "About ${stringResource(R.string.app_name)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Version $versionName (Build $versionCode)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("settings_about_version_text")
                    )
                }
            }

            val uriHandler = LocalUriHandler.current
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Support contact: ${LegalConfig.CONTACT_EMAIL_PLACEHOLDER}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        textDecoration = TextDecoration.Underline
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .testTag("settings_about_contact_email_link")
                        .clickable {
                            runCatching {
                                uriHandler.openUri("mailto:${LegalConfig.CONTACT_EMAIL_PLACEHOLDER}")
                            }
                        }
                )
                Text(
                    text = "Last updated: ${LegalConfig.LAST_UPDATED_EN} (${LegalConfig.LAST_UPDATED_HI})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onOpenLegalDoc(LegalDocType.PRIVACY_POLICY) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_about_privacy_button")
                ) {
                    Icon(Icons.Default.PrivacyTip, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Privacy Policy")
                }
                OutlinedButton(
                    onClick = { onOpenLegalDoc(LegalDocType.SUPPORT) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_about_support_button")
                ) {
                    Icon(Icons.Default.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Support & Help")
                }
                OutlinedButton(
                    onClick = { onOpenLegalDoc(LegalDocType.TERMS_OF_SERVICE) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_about_terms_button")
                ) {
                    Icon(Icons.Default.Gavel, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Terms")
                }
                OutlinedButton(
                    onClick = { onOpenLegalDoc(LegalDocType.DELETE_ACCOUNT) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_about_delete_account_button")
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Delete Account Info")
                }
                if (BuildConfig.DEBUG && onOpenDesignPreview != null) {
                    TextButton(
                        onClick = onOpenDesignPreview,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("settings_about_design_preview_button")
                    ) {
                        Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Design Preview (Debug)")
                    }
                }
            }
        }
    }
}

@Composable
internal fun SingleInputDialog(
    title: String,
    label: String,
    initialValue: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var value by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { if (value.isNotBlank()) onConfirm(value.trim()) },
                enabled = value.isNotBlank()
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
