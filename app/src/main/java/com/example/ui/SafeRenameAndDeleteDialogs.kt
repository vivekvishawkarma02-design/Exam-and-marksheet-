package com.example.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.domain.CurrentSessionPropagationPlan
import com.example.domain.EntityLinkedRecordsSummary
import com.example.domain.NameAliasResolver
import com.example.domain.NameAliasSet
import com.example.domain.Phase6DateUtils
import com.example.domain.RenameAliasRecord
import com.example.domain.RenameTargetType
import kotlin.math.ceil

@Composable
fun SafeRenameAliasDialog(
    title: String,
    entityLabel: String,
    oldName: String,
    targetType: RenameTargetType,
    existingCurrentNames: List<String>,
    aliasSet: NameAliasSet,
    classNameScope: String = "",
    uppercaseResult: Boolean = false,
    isAdmin: Boolean,
    confirmLabel: String = "Rename with Alias",
    onConfirmRename: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var inputName by remember(oldName) { mutableStateOf(oldName) }
    val normalizedCandidate = remember(inputName, uppercaseResult) {
        val t = inputName.trim()
        if (uppercaseResult) t.uppercase() else t
    }
    val validation = remember(normalizedCandidate, oldName, existingCurrentNames, aliasSet, targetType, classNameScope) {
        NameAliasResolver.validateNameOrRename(
            targetType = targetType,
            oldName = oldName,
            newName = normalizedCandidate,
            existingCurrentNames = existingCurrentNames,
            aliasSet = aliasSet,
            classNameScope = classNameScope
        )
    }
    val unchanged = normalizedCandidate.equals(oldName.trim(), ignoreCase = true)

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .testTag("n5_rename_alias_dialog"),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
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
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Saves an alias ($oldName → new name) so past marks, fee structures, timetable, attendance & report cards keep working without altering legal/past history.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (!isAdmin) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Owner or Admin permission required to rename $entityLabel.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = inputName,
                    onValueChange = { inputName = it },
                    label = { Text("New $entityLabel Name") },
                    singleLine = true,
                    enabled = isAdmin,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("n5_rename_new_name_input")
                )

                if (!unchanged && !validation.isAllowed && validation.blockingReason != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("n5_rename_blocking_error")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = validation.blockingReason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                } else if (!unchanged && validation.warningMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("n5_rename_warning_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = validation.warningMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmRename(normalizedCandidate) },
                enabled = isAdmin && !unchanged && normalizedCandidate.isNotBlank() && validation.isAllowed,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("n5_rename_confirm_btn")
            ) {
                Text(confirmLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("n5_rename_cancel_btn")
            ) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SectionRenamePickerDialog(
    schoolName: String,
    classes: List<String>,
    sectionsProvider: (String) -> List<String>,
    aliasSet: NameAliasSet,
    isAdmin: Boolean,
    onConfirmSectionRename: (className: String, oldSection: String, newSection: String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedClass by remember(classes) { mutableStateOf("") } // "" means All classes
    val availableSections = remember(selectedClass, classes) {
        if (selectedClass.isNotBlank()) sectionsProvider(selectedClass)
        else (classes.flatMap { sectionsProvider(it) } + listOf("A", "B", "C")).distinct().sorted()
    }
    var oldSectionInput by remember(selectedClass) {
        mutableStateOf(availableSections.firstOrNull() ?: "A")
    }
    var newSectionInput by remember { mutableStateOf("") }

    val cleanOld = oldSectionInput.trim().uppercase()
    val cleanNew = newSectionInput.trim().uppercase()
    val validation = remember(cleanOld, cleanNew, availableSections, aliasSet, selectedClass) {
        if (cleanNew.isBlank()) null
        else NameAliasResolver.validateNameOrRename(
            targetType = RenameTargetType.SECTION,
            oldName = cleanOld,
            newName = cleanNew,
            existingCurrentNames = availableSections,
            aliasSet = aliasSet,
            classNameScope = selectedClass
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .testTag("n5_section_rename_dialog"),
        title = {
            Text(
                text = "Rename Section ($schoolName)",
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!isAdmin) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Owner or Admin permission required.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                Text("Scope Class (optional)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedClass.isBlank(),
                        onClick = { selectedClass = "" },
                        label = { Text("All Classes") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    classes.forEach { cls ->
                        FilterChip(
                            selected = selectedClass.equals(cls, ignoreCase = true),
                            onClick = { selectedClass = cls },
                            label = { Text(cls, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                Text("Old Section", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableSections.forEach { sec ->
                        FilterChip(
                            selected = cleanOld == sec.uppercase(),
                            onClick = { oldSectionInput = sec.uppercase() },
                            label = { Text(sec) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = oldSectionInput,
                    onValueChange = { oldSectionInput = it },
                    label = { Text("Current Section Name") },
                    singleLine = true,
                    enabled = isAdmin,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                )
                OutlinedTextField(
                    value = newSectionInput,
                    onValueChange = { newSectionInput = it },
                    label = { Text("New Section Name (e.g. ROSE, A1)") },
                    singleLine = true,
                    enabled = isAdmin,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("n5_section_new_name_input")
                )

                if (validation != null && !validation.isAllowed && validation.blockingReason != null) {
                    Text(
                        text = validation.blockingReason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (validation?.warningMessage != null) {
                    Text(
                        text = validation.warningMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmSectionRename(selectedClass, cleanOld, cleanNew) },
                enabled = isAdmin && cleanOld.isNotBlank() && cleanNew.isNotBlank() &&
                    cleanOld != cleanNew && validation?.isAllowed == true,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Save Section Alias")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun PropagationOfferAndRunDialog(
    alias: RenameAliasRecord,
    plan: CurrentSessionPropagationPlan,
    propagationState: PropagationProgressState,
    isAdmin: Boolean,
    initialShowPreviewStep: Boolean = false,
    onExportBackupUri: (Uri) -> Unit,
    onStartPropagation: () -> Unit,
    onDismiss: () -> Unit
) {
    var showPreviewStep by remember(alias.id, initialShowPreviewStep) { mutableStateOf(initialShowPreviewStep) }
    var typedConfirmation by remember(alias.id) { mutableStateOf("") }
    var backupRequestedNote by remember(alias.id) { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            backupRequestedNote = true
            onExportBackupUri(uri)
        }
    }

    val nonZeroCollections = remember(plan) {
        plan.collections.filter { it.docCount > 0 }
    }
    val estimatedBatches = remember(plan.totalWriteOps) {
        if (plan.totalWriteOps <= 0) 0
        else ceil(plan.totalWriteOps / CurrentSessionPropagationPlan.SAFE_BATCH_OP_LIMIT.toDouble()).toInt()
    }
    val nameMatchesExact = typedConfirmation.trim() == plan.newName.trim()
    val inProgressOrFinished = propagationState.isRunning ||
        propagationState.errorMessage != null ||
        propagationState.completedSummary != null

    AlertDialog(
        onDismissRequest = { if (!propagationState.isRunning) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .testTag("n5_propagation_dialog"),
        title = {
            Text(
                text = when {
                    propagationState.isRunning -> "Updating Current Session…"
                    propagationState.completedSummary != null -> "Session Update Complete"
                    propagationState.errorMessage != null -> "Update Stopped"
                    showPreviewStep -> "Preview Current Session Update"
                    else -> "Alias Saved Safely"
                },
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 470.dp)
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (inProgressOrFinished) {
                    val progressFraction = if (propagationState.totalOps > 0) {
                        (propagationState.doneOps.toFloat() / propagationState.totalOps.toFloat()).coerceIn(0f, 1f)
                    } else 0f

                    LinearProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("n5_propagation_progress_bar")
                    )
                    Text(
                        text = "${propagationState.doneOps} / ${propagationState.totalOps} write op(s) • Batch limit 400",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (propagationState.stepLabel.isNotBlank()) {
                        Text(
                            text = propagationState.stepLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    propagationState.errorMessage?.let { err ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("n5_propagation_error_box")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "$err\nAlready committed batches are saved. Safe to resume/retry.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    propagationState.completedSummary?.let { summary ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                } else if (!showPreviewStep) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${alias.targetType.label}: '${alias.oldName}' → '${alias.newName}'",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "All screens and reports already treat '${alias.oldName}' and '${alias.newName}' as the same name via this alias.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        text = if (plan.totalDocsToUpdate > 0) {
                            "Optional: ${plan.totalDocsToUpdate} document(s) in current session (${plan.session}) still use '${alias.oldName}'. You can preview and update them to '${plan.newName}' now, or leave history untouched."
                        } else {
                            "All current session (${plan.session}) records already use '${plan.newName}'."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )

                    if (isAdmin) {
                        OutlinedButton(
                            onClick = { showPreviewStep = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("n5_open_propagation_preview_btn")
                        ) {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Update current session records to the new name",
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    if (!isAdmin) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Only Owner or Admin can propagate renames.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("n5_propagation_preview_table")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Preview: Session ${plan.session} ('${plan.oldName}' → '${plan.newName}')",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            HorizontalDivider()
                            if (nonZeroCollections.isEmpty()) {
                                Text(
                                    text = "0 documents need changes — current session already matches '${plan.newName}'.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            } else {
                                nonZeroCollections.forEach { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = row.label,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${row.docCount} doc(s) (${row.writeOpsCount} ops)",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                HorizontalDivider()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Total ($estimatedBatches batch(es) ≤ 400 ops)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${plan.totalDocsToUpdate} doc(s)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            plan.preservedNotes.forEach { note ->
                                Text(
                                    text = "• $note",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (plan.totalDocsToUpdate > 0 && isAdmin) {
                        OutlinedButton(
                            onClick = {
                                val safeDate = Phase6DateUtils.todayIso().replace("-", "")
                                backupLauncher.launch("school_backup_before_rename_$safeDate.zip")
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("n5_export_backup_before_sync_btn")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (backupRequestedNote) "Backup Exported (Export Again)" else "Export Backup ZIP Before Starting",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedTextField(
                            value = typedConfirmation,
                            onValueChange = { typedConfirmation = it },
                            label = { Text("Type '${plan.newName}' to confirm") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("n5_confirm_new_name_input")
                        )
                    }
                }
            }
        },
        confirmButton = {
            when {
                propagationState.isRunning -> {
                    Button(onClick = {}, enabled = false, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Running…")
                    }
                }
                propagationState.errorMessage != null -> {
                    Button(
                        onClick = onStartPropagation,
                        enabled = isAdmin,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("n5_propagation_retry_btn")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Resume / Retry")
                    }
                }
                propagationState.completedSummary != null -> {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("n5_propagation_done_btn")
                    ) {
                        Text("Done")
                    }
                }
                showPreviewStep -> {
                    Button(
                        onClick = onStartPropagation,
                        enabled = isAdmin && plan.totalDocsToUpdate > 0 && nameMatchesExact,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("n5_confirm_run_propagation_btn")
                    ) {
                        Text("Confirm & Update (${plan.totalDocsToUpdate})")
                    }
                }
                else -> {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("n5_keep_alias_only_btn")
                    ) {
                        Text("Keep Alias Only")
                    }
                }
            }
        },
        dismissButton = {
            if (!propagationState.isRunning && propagationState.completedSummary == null) {
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (showPreviewStep) "Cancel" else "Close")
                }
            }
        }
    )
}

@Composable
fun EntitySafeDeleteDialog(
    summary: EntityLinkedRecordsSummary,
    isAdmin: Boolean,
    alternativeActionLabel: String? = null,
    onAlternativeAction: (() -> Unit)? = null,
    onConfirmHardDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val nonZero = summary.nonZeroModules
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .testTag("n5_safe_delete_dialog"),
        title = {
            Text(
                text = if (summary.canHardDelete) {
                    "Delete ${summary.entityTypeLabel}?"
                } else {
                    "${summary.entityTypeLabel} Has Linked Records"
                },
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 450.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = summary.entityTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                if (!isAdmin) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Only Owner or Admin can archive or delete records.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                if (nonZero.isEmpty() && summary.activeStudentsCount == 0) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "0 linked records found across all modules. Safe to delete permanently.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("n5_linked_modules_list")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Linked Records (${summary.totalLinkedRecords} total)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            HorizontalDivider()
                            nonZero.forEach { mod ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = mod.moduleLabel + if (mod.isImmutableHistory) " (Preserved)" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${mod.count}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (mod.isImmutableHistory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }

                    if (summary.recommendedAlternative.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = summary.recommendedAlternative,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (!summary.canHardDelete) {
                        Text(
                            text = "Permanent delete is blocked while linked records exist so history and financial audit trails stay intact.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!summary.canHardDelete && alternativeActionLabel != null && onAlternativeAction != null) {
                    Button(
                        onClick = onAlternativeAction,
                        enabled = isAdmin,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("n5_safe_archive_btn")
                    ) {
                        Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(alternativeActionLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else {
                    Button(
                        onClick = onConfirmHardDelete,
                        enabled = summary.canHardDelete && isAdmin,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("n5_confirm_hard_delete_btn")
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete Permanently", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("n5_safe_delete_cancel_btn")
            ) {
                Text("Cancel")
            }
        }
    )
}
