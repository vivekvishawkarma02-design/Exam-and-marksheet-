package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.cloud.CloudAuditLog
import com.example.data.cloud.CloudInviteCode
import com.example.data.cloud.CloudJoinRequest
import com.example.data.cloud.CloudMember
import com.example.domain.AccessLevel
import com.example.domain.AppModule
import com.example.domain.MemberPermissions
import com.example.domain.OrgAccessEvaluator
import com.example.domain.OrgRole
import com.example.ui.designsystem.AdaptiveLabel
import com.example.ui.designsystem.AdaptiveLayoutRules
import com.example.ui.designsystem.AdaptiveTitleText
import com.example.ui.designsystem.GlassBackdropCanvas
import com.example.ui.designsystem.GlassButton
import com.example.ui.designsystem.GlassButtonVariant
import com.example.ui.designsystem.GlassCard
import com.example.ui.designsystem.GlassChip
import com.example.ui.designsystem.GlassDialog
import com.example.ui.designsystem.GlassIntensity
import com.example.ui.designsystem.GlassSurface
import com.example.ui.theme.AbsentAmber
import com.example.ui.theme.AbsentAmberContainer
import com.example.ui.theme.AppTheme
import com.example.ui.theme.FailRed
import com.example.ui.theme.FailRedContainer
import com.example.ui.theme.PassGreen
import com.example.ui.theme.PassGreenContainer
import com.example.ui.theme.calmEnterOnce
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MembersScreen(
    uiState: SchoolUiState,
    viewModel: SchoolViewModel,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }
    val context = LocalContext.current
    val canEditMembers = uiState.canManageMembers()
    val isAdmin = uiState.isAdmin
    val isOwner = uiState.isOwner

    val tabs = remember(isAdmin) {
        buildList {
            add("Members (${uiState.orgMembers.size})")
            add("Requests (${uiState.pendingJoinRequestCount})")
            add("Invites")
            if (isAdmin) add("Audit Log")
        }
    }
    var selectedTab by remember { mutableIntStateOf(0) }
    if (selectedTab >= tabs.size) selectedTab = 0

    var editingMember by remember { mutableStateOf<CloudMember?>(null) }
    var removingMember by remember { mutableStateOf<CloudMember?>(null) }
    var transferTarget by remember { mutableStateOf<CloudMember?>(null) }
    var approvingRequest by remember { mutableStateOf<CloudJoinRequest?>(null) }
    var showCreateInviteDialog by remember { mutableStateOf(false) }

    val schoolItems = remember(uiState.schools, uiState.schoolDocIdByLongId) {
        uiState.schools.mapNotNull { sch ->
            val docId = uiState.schoolDocIdByLongId[sch.id] ?: return@mapNotNull null
            docId to sch.name
        }
    }

    val fontScale = LocalDensity.current.fontScale
    val colors = AppTheme.colors
    val spacing = AppTheme.spacing

    GlassBackdropCanvas(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header + Org Code Copy Bar
            GlassSurface(
                shape = RectangleShape,
                intensity = GlassIntensity.Prominent,
                modifier = Modifier.fillMaxWidth()
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val isTight = AdaptiveLayoutRules.isTightLayout(maxWidth, fontScale)
                    val orgCode = uiState.activeOrg?.code.orEmpty()
                    Column {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = spacing.lg, vertical = spacing.md),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                            ) {
                                if (onBack != null) {
                                    IconButton(
                                        onClick = onBack,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(48.dp)
                                            .testTag("members_back_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = "Back",
                                            tint = colors.primaryAccent
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    AdaptiveTitleText(
                                        text = "Members & Access",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = colors.primaryAccent,
                                        maxLines = 2
                                    )
                                    Text(
                                        text = "Org Code: @$orgCode • ${uiState.orgMembers.size} active member(s)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (orgCode.isNotBlank() && !isTight) {
                                    AdaptiveLabel(
                                        fullText = "Copy Code",
                                        shortText = "Copy",
                                        icon = Icons.Default.ContentCopy,
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("Org Code", orgCode))
                                        },
                                        modifier = Modifier.testTag("copy_org_code_button")
                                    )
                                }
                            }
                            if (orgCode.isNotBlank() && isTight) {
                                GlassButton(
                                    text = "Copy Code (@$orgCode)",
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Org Code", orgCode))
                                    },
                                    variant = GlassButtonVariant.Secondary,
                                    leadingIcon = Icons.Default.ContentCopy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("copy_org_code_button")
                                )
                            }
                        }

                        ScrollableTabRow(
                            selectedTabIndex = selectedTab,
                            edgePadding = spacing.md,
                            containerColor = Color.Transparent
                        ) {
                            tabs.forEachIndexed { idx, label ->
                                Tab(
                                    selected = selectedTab == idx,
                                    onClick = { selectedTab = idx },
                                    text = {
                                        Text(
                                            text = label,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("members_tab_$idx")
                                )
                            }
                        }
                    }
                }
            }

            if (!uiState.isOnline) {
                OfflineActionNoticeBanner(
                    message = "You are offline. Cached member details are visible, while approvals, invite codes, role changes, and removals require an internet connection.",
                    modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.sm)
                )
            }

            when (selectedTab) {
                0 -> {
                    // MEMBERS DIRECTORY
                    if (uiState.orgMembers.isEmpty()) {
                        Box(modifier = Modifier.padding(spacing.lg)) {
                            EmptyStatePanel(
                                icon = Icons.Default.People,
                                title = "No members found",
                                message = "Share your Organisation Code or create a one-time invite code to onboard staff."
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(spacing.lg),
                            verticalArrangement = Arrangement.spacedBy(spacing.md)
                        ) {
                            itemsIndexed(uiState.orgMembers, key = { _, it -> it.uid }) { idx, member ->
                                val isSelf = member.uid == uiState.currentMember?.uid
                                val canEditThis = canEditMembers &&
                                    OrgAccessEvaluator.canEditTargetMember(uiState.accessProfile, member.toAccessProfile())
                                val canRemoveThis = isAdmin &&
                                    OrgAccessEvaluator.canRemoveMember(
                                        uiState.accessProfile,
                                        member.toAccessProfile(),
                                        uiState.orgMembers.map { it.toAccessProfile() }
                                    ) == null
                                val canTransferThis = isOwner &&
                                    OrgAccessEvaluator.canTransferOwnership(uiState.accessProfile, member.toAccessProfile()) == null

                                MemberCard(
                                    member = member,
                                    isSelf = isSelf,
                                    schoolNamesByDocId = schoolItems.toMap(),
                                    canEdit = canEditThis,
                                    canRemove = canRemoveThis,
                                    canTransferOwnership = canTransferThis,
                                    onEdit = { editingMember = member },
                                    onRemove = { removingMember = member },
                                    onTransfer = { transferTarget = member },
                                    modifier = Modifier.calmEnterOnce(index = idx)
                                )
                            }
                        }
                    }
                }

                1 -> {
                    // PENDING & RECENT JOIN REQUESTS
                    val pendingOnly = uiState.joinRequests.filter { it.status == "pending" }
                    if (pendingOnly.isEmpty()) {
                        Box(modifier = Modifier.padding(spacing.lg)) {
                            EmptyStatePanel(
                                icon = Icons.Default.PersonAdd,
                                title = "No pending join requests",
                                message = "When a teacher or staff member requests to join using '@${uiState.activeOrg?.code.orEmpty()}', their request and message will appear here."
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(spacing.lg),
                            verticalArrangement = Arrangement.spacedBy(spacing.md)
                        ) {
                            itemsIndexed(pendingOnly, key = { _, it -> it.uid }) { idx, req ->
                                JoinRequestAdminCard(
                                    request = req,
                                    canApprove = canEditMembers,
                                    onApproveClick = { approvingRequest = req },
                                    onRejectClick = { viewModel.rejectJoinRequest(req) },
                                    modifier = Modifier.calmEnterOnce(index = idx)
                                )
                            }
                        }
                    }
                }

                2 -> {
                    // ONE-TIME INVITE CODES
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.md)
                    ) {
                        if (isAdmin) {
                            item {
                                GlassButton(
                                    text = "Create One-Time Invite Code",
                                    onClick = { showCreateInviteDialog = true },
                                    variant = GlassButtonVariant.Primary,
                                    leadingIcon = Icons.Default.Add,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("create_invite_code_button")
                                )
                            }
                        }
                        if (uiState.inviteCodes.isEmpty()) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Default.Key,
                                    title = "No invite codes yet",
                                    message = "Create a one-time invite code with preset role, schools, and permissions so a trusted staff member can join immediately without waiting."
                                )
                            }
                        } else {
                            itemsIndexed(uiState.inviteCodes, key = { _, it -> it.code }) { idx, inv ->
                                InviteCodeCard(
                                    invite = inv,
                                    orgCode = uiState.activeOrg?.code.orEmpty(),
                                    canRevoke = isAdmin,
                                    onCopy = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val text = "Org Code: ${uiState.activeOrg?.code.orEmpty()} | Invite Code: ${inv.code}"
                                        cm.setPrimaryClip(ClipData.newPlainText("School Invite", text))
                                    },
                                    onRevoke = { viewModel.deleteInviteCode(inv.code) },
                                    modifier = Modifier.calmEnterOnce(index = idx)
                                )
                            }
                        }
                    }
                }

                3 -> {
                    // AUDIT LOG (Admins ONLY)
                    if (uiState.auditLogs.isEmpty()) {
                        Box(modifier = Modifier.padding(spacing.lg)) {
                            EmptyStatePanel(
                                icon = Icons.Default.History,
                                title = "No audit log entries yet",
                                message = "Key actions (member approvals, role changes, marks edits, school updates) are logged automatically here."
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(spacing.lg),
                            verticalArrangement = Arrangement.spacedBy(spacing.sm)
                        ) {
                            itemsIndexed(uiState.auditLogs, key = { _, it -> it.id }) { idx, log ->
                                AuditLogRowCard(
                                    log = log,
                                    deletedUserUids = uiState.deletedUserUids,
                                    modifier = Modifier.calmEnterOnce(index = idx)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialog: Edit Existing Member Access
    editingMember?.let { member ->
        MemberAccessEditorDialog(
            title = "Edit Access: ${member.name}",
            subtitle = member.email.ifBlank { member.uid },
            initialRole = member.orgRole,
            initialAllSchools = member.allSchools,
            initialSelectedSchools = member.schools,
            initialPermissions = member.parsedPermissions,
            availableSchools = schoolItems,
            actorIsOwner = isOwner,
            confirmLabel = "Save Access",
            onConfirm = { role, allSchools, schools, perms ->
                viewModel.updateMemberAccess(
                    targetMember = member,
                    newRole = role,
                    allSchools = allSchools,
                    allowedSchoolIds = schools,
                    permissions = perms
                ) { ok, _ ->
                    if (ok) editingMember = null
                }
            },
            onDismiss = { editingMember = null }
        )
    }

    // Dialog: Approve Pending Join Request (choose role, schools, permissions)
    approvingRequest?.let { req ->
        val defaultRole = req.roleEnum
        MemberAccessEditorDialog(
            title = "Approve ${req.name}",
            subtitle = if (req.message.isNotBlank()) "Message: \"${req.message}\"" else "Requested role: ${defaultRole.label}",
            initialRole = defaultRole,
            initialAllSchools = defaultRole == OrgRole.ADMIN,
            initialSelectedSchools = schoolItems.firstOrNull()?.first?.let { listOf(it) } ?: emptyList(),
            initialPermissions = MemberPermissions.presetFor(defaultRole),
            availableSchools = schoolItems,
            actorIsOwner = isOwner,
            confirmLabel = "Approve & Grant Access",
            onConfirm = { role, allSchools, schools, perms ->
                viewModel.approveJoinRequest(
                    request = req,
                    assignedRole = role,
                    allSchools = allSchools,
                    allowedSchoolIds = schools,
                    permissions = perms
                )
                approvingRequest = null
            },
            onDismiss = { approvingRequest = null }
        )
    }

    // Dialog: Create One-Time Invite Code
    if (showCreateInviteDialog) {
        CreateInviteDialog(
            availableSchools = schoolItems,
            onCreate = { role, allSchools, schools, perms, hours ->
                viewModel.createInviteCode(role, allSchools, schools, perms, hours) {
                    showCreateInviteDialog = false
                }
            },
            onDismiss = { showCreateInviteDialog = false }
        )
    }

    // Dialog: Confirm Remove Member
    removingMember?.let { target ->
        ConfirmDangerDialog(
            title = "Remove ${target.name}?",
            message = "This immediately revokes ${target.name}'s access on the server. If their phone is offline, revocation takes effect the next time they connect to the internet.",
            confirmLabel = "Remove Member",
            onConfirm = {
                viewModel.removeMember(target)
                removingMember = null
            },
            onDismiss = { removingMember = null }
        )
    }

    // Dialog: Confirm Transfer Ownership
    transferTarget?.let { target ->
        ConfirmDangerDialog(
            title = "Transfer Ownership to ${target.name}?",
            message = "${target.name} will become the sole Owner of '${uiState.activeOrg?.name.orEmpty()}' and you will become an Admin. Only the new Owner will be able to delete the organisation or transfer ownership again.",
            confirmLabel = "Transfer Ownership",
            onConfirm = {
                viewModel.transferOwnership(target) {
                    transferTarget = null
                }
            },
            onDismiss = { transferTarget = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemberCard(
    member: CloudMember,
    isSelf: Boolean,
    schoolNamesByDocId: Map<String, String>,
    canEdit: Boolean,
    canRemove: Boolean,
    canTransferOwnership: Boolean,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
    onTransfer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colors
    val spacing = AppTheme.spacing
    val lastActiveMs = member.lastActiveAt?.toDate()?.time ?: 0L
    val isRecentlyOnline = lastActiveMs > 0L && (System.currentTimeMillis() - lastActiveMs) < 5 * 60_000L
    val lastActiveText = when {
        isRecentlyOnline -> "Online now"
        lastActiveMs > 0L -> "Last active ${SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(lastActiveMs))}"
        else -> "Joined recently"
    }
    val schoolsLabel = if (member.orgRole == OrgRole.OWNER || member.orgRole == OrgRole.ADMIN || member.allSchools) {
        "All schools"
    } else if (member.schools.isEmpty()) {
        "No schools assigned"
    } else {
        member.schools.mapNotNull { schoolNamesByDocId[it] }.ifEmpty { member.schools }.joinToString(", ")
    }

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("member_card_${member.uid}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                StudentPhotoThumbnail(
                    photoBase64 = member.teacherPhotoBase64,
                    studentName = member.name.ifBlank { "M" },
                    size = 44.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AdaptiveTitleText(
                            text = if (isSelf) "${member.name} (You)" else member.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = CircleShape,
                            color = if (isRecentlyOnline) PassGreen else MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.size(8.dp)
                        ) {}
                    }
                    Text(
                        text = "${member.email.ifBlank { member.mobile }} • $lastActiveText",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (member.orgRole == OrgRole.OWNER) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = member.orgRole.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (member.orgRole == OrgRole.OWNER) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "Schools: $schoolsLabel",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )

            if (member.orgRole == OrgRole.TEACHER && (member.requestedSubjects.isNotEmpty() || member.requestedClasses.isNotEmpty())) {
                Text(
                    text = "Requested: ${member.requestedClasses.joinToString(", ")} • ${member.requestedSubjects.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            if (canEdit || canRemove || canTransferOwnership) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    if (canEdit) {
                        GlassButton(
                            text = "Edit Access",
                            onClick = onEdit,
                            variant = GlassButtonVariant.Secondary,
                            leadingIcon = Icons.Default.Edit,
                            modifier = Modifier.testTag("edit_member_${member.uid}")
                        )
                    }
                    if (canTransferOwnership) {
                        GlassButton(
                            text = "Make Owner",
                            onClick = onTransfer,
                            variant = GlassButtonVariant.Secondary,
                            leadingIcon = Icons.Default.SwapHoriz,
                            modifier = Modifier.testTag("transfer_owner_${member.uid}")
                        )
                    }
                    if (canRemove) {
                        IconButton(
                            onClick = onRemove,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .testTag("remove_member_${member.uid}")
                        ) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "Remove member",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JoinRequestAdminCard(
    request: CloudJoinRequest,
    canApprove: Boolean,
    onApproveClick: () -> Unit,
    onRejectClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colors
    val spacing = AppTheme.spacing
    GlassCard(
        borderOverride = BorderStroke(1.dp, AbsentAmber.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("join_request_card_${request.uid}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AdaptiveTitleText(
                        text = request.name.ifBlank { "Applicant" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2
                    )
                    Text(
                        text = request.email,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(spacing.sm))
                Surface(shape = RoundedCornerShape(8.dp), color = AbsentAmberContainer) {
                    Text(
                        text = request.roleEnum.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = AbsentAmber,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            if (request.message.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.solidSubtleSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "\"${request.message}\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            if (canApprove) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    GlassButton(
                        text = "Approve & Set Access",
                        onClick = onApproveClick,
                        variant = GlassButtonVariant.Primary,
                        leadingIcon = Icons.Default.Check,
                        modifier = Modifier.testTag("approve_request_${request.uid}")
                    )
                    GlassButton(
                        text = "Reject",
                        onClick = onRejectClick,
                        variant = GlassButtonVariant.Secondary,
                        isDestructive = true,
                        leadingIcon = Icons.Default.Close,
                        modifier = Modifier.testTag("reject_request_${request.uid}")
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InviteCodeCard(
    invite: CloudInviteCode,
    orgCode: String,
    canRevoke: Boolean,
    onCopy: () -> Unit,
    onRevoke: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colors
    val spacing = AppTheme.spacing
    val expired = invite.expiredNow()
    val statusText = when {
        invite.used -> "Used"
        expired -> "Expired"
        else -> "Active"
    }
    val (badgeBg, badgeFg) = when {
        invite.used || expired -> FailRedContainer to FailRed
        else -> PassGreenContainer to PassGreen
    }
    val expFormatted = invite.expiresAt?.toDate()?.let {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(it)
    } ?: "—"

    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AdaptiveTitleText(
                        text = invite.code,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.primaryAccent,
                        maxLines = 1
                    )
                    Text(
                        text = "Org: @$orgCode • Preset: ${invite.roleEnum.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeFg,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = "Expires: $expFormatted • Schools: ${if (invite.allSchools) "All" else "${invite.schools.size} selected"}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                if (!invite.used && !expired) {
                    GlassButton(
                        text = "Copy Invite",
                        onClick = onCopy,
                        variant = GlassButtonVariant.Secondary,
                        leadingIcon = Icons.Default.ContentCopy
                    )
                }
                if (canRevoke) {
                    GlassButton(
                        text = "Revoke",
                        onClick = onRevoke,
                        variant = GlassButtonVariant.Text,
                        isDestructive = true
                    )
                }
            }
        }
    }
}

@Composable
private fun AuditLogRowCard(
    log: CloudAuditLog,
    deletedUserUids: Set<String> = emptySet(),
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colors
    val timeText = log.createdAt?.toDate()?.let {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(it)
    } ?: "Just now"
    val resolvedAuthor = com.example.domain.AuthorDisplayHelper.resolveAuthorName(
        authorUid = log.actorUid,
        storedName = log.actorName,
        deletedUserUids = deletedUserUids
    )
    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AdaptiveTitleText(
                    text = log.action.replace('_', ' '),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.primaryAccent,
                    maxLines = 2,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1
                )
            }
            Text(log.summary, style = MaterialTheme.typography.bodySmall, color = colors.textPrimary)
            Text(
                text = "By $resolvedAuthor",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
        }
    }
}

// =============================================================================
// ACCESS EDITOR DIALOG (Preset Roles + Per-School List + 8-Module None/View/Edit)
// =============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemberAccessEditorDialog(
    title: String,
    subtitle: String,
    initialRole: OrgRole,
    initialAllSchools: Boolean,
    initialSelectedSchools: List<String>,
    initialPermissions: MemberPermissions,
    availableSchools: List<Pair<String, String>>,
    actorIsOwner: Boolean = false,
    confirmLabel: String,
    onConfirm: (OrgRole, Boolean, List<String>, MemberPermissions) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = AppTheme.colors
    var role by remember { mutableStateOf(if (initialRole == OrgRole.OWNER) OrgRole.ADMIN else initialRole) }
    var allSchools by remember { mutableStateOf(initialAllSchools || role == OrgRole.ADMIN) }
    val selectedSchools = remember { mutableStateListOf<String>().apply { addAll(initialSelectedSchools) } }
    var permissions by remember { mutableStateOf(initialPermissions) }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = title,
        subtitle = subtitle.ifBlank { null },
        confirmLabel = confirmLabel,
        onConfirm = {
            val basePerms = if (role == OrgRole.ADMIN) {
                MemberPermissions.presetFor(OrgRole.ADMIN)
                    .withModule(AppModule.SALARY, permissions.salary)
            } else {
                permissions
            }
            val effectivePerms = if (actorIsOwner) {
                basePerms
            } else {
                basePerms.withModule(AppModule.SALARY, initialPermissions.salary)
            }
            onConfirm(role, allSchools || role == OrgRole.ADMIN, selectedSchools.toList(), effectivePerms)
        },
        dismissLabel = "Cancel",
        onDismiss = onDismiss,
        confirmTestTag = "confirm_member_access_button"
    ) {
        Text(
            text = "Role Preset (fills defaults — customizable below)",
            style = MaterialTheme.typography.labelLarge,
            color = colors.primaryAccent
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OrgRole.assignablePresets.forEach { preset ->
                GlassChip(
                    label = preset.label,
                    selected = role == preset,
                    onClick = {
                        role = preset
                        permissions = MemberPermissions.presetFor(preset)
                        if (preset == OrgRole.ADMIN) allSchools = true
                    }
                )
            }
        }

        HorizontalDivider(color = colors.solidBorder)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Access to All Schools",
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = allSchools || role == OrgRole.ADMIN,
                enabled = role != OrgRole.ADMIN,
                onCheckedChange = { allSchools = it }
            )
        }

        if (!allSchools && role != OrgRole.ADMIN) {
            Text("Allowed Schools:", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            availableSchools.forEach { (docId, name) ->
                val checked = docId in selectedSchools
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable {
                            if (checked) selectedSchools.remove(docId) else selectedSchools.add(docId)
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { isChecked ->
                            if (isChecked) {
                                if (docId !in selectedSchools) selectedSchools.add(docId)
                            } else {
                                selectedSchools.remove(docId)
                            }
                        }
                    )
                    Text(name, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                }
            }
        }

        HorizontalDivider(color = colors.solidBorder)

        Text("Module Permissions", style = MaterialTheme.typography.labelLarge, color = colors.primaryAccent)
        AppModule.entries.forEach { module ->
            val isSalaryModule = module == AppModule.SALARY
            val isViewOnlyModule = module == AppModule.RESULT_ANALYSIS
            val currentLvl = if (role == OrgRole.ADMIN && !isSalaryModule) {
                if (isViewOnlyModule) AccessLevel.VIEW else AccessLevel.EDIT
            } else {
                permissions.levelFor(module)
            }
            val canChangeThisModule = if (isSalaryModule) {
                actorIsOwner
            } else {
                role != OrgRole.ADMIN
            }
            val allowedLevels = if (isViewOnlyModule) {
                listOf(AccessLevel.NONE, AccessLevel.VIEW)
            } else {
                AccessLevel.entries
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val headerText = when {
                    isSalaryModule -> "${module.label} (Owner-Only Grant)"
                    isViewOnlyModule -> "${module.label} (View-Only Module)"
                    else -> module.label
                }
                Text(
                    text = headerText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    allowedLevels.forEach { lvl ->
                        GlassChip(
                            label = when (lvl) {
                                AccessLevel.NONE -> "None"
                                AccessLevel.VIEW -> "View"
                                AccessLevel.EDIT -> "Edit"
                            },
                            selected = currentLvl == lvl || (isViewOnlyModule && lvl == AccessLevel.VIEW && currentLvl == AccessLevel.EDIT),
                            enabled = canChangeThisModule,
                            onClick = { permissions = permissions.withModule(module, lvl) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateInviteDialog(
    availableSchools: List<Pair<String, String>>,
    onCreate: (OrgRole, Boolean, List<String>, MemberPermissions, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = AppTheme.colors
    var role by remember { mutableStateOf(OrgRole.TEACHER) }
    var allSchools by remember { mutableStateOf(true) }
    val selectedSchools = remember {
        mutableStateListOf<String>().apply {
            availableSchools.firstOrNull()?.first?.let { add(it) }
        }
    }
    var hours by remember { mutableIntStateOf(48) }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = "New One-Time Invite Code",
        confirmLabel = "Generate Code",
        onConfirm = {
            onCreate(
                role,
                allSchools || role == OrgRole.ADMIN,
                selectedSchools.toList(),
                MemberPermissions.presetFor(role),
                hours
            )
        },
        dismissLabel = "Cancel",
        onDismiss = onDismiss,
        confirmTestTag = "confirm_create_invite_button"
    ) {
        Text("Preset Role", style = MaterialTheme.typography.labelLarge, color = colors.primaryAccent)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OrgRole.assignablePresets.forEach { preset ->
                GlassChip(
                    label = preset.shortLabel,
                    selected = role == preset,
                    onClick = {
                        role = preset
                        if (preset == OrgRole.ADMIN) allSchools = true
                    }
                )
            }
        }

        Text("Expires In", style = MaterialTheme.typography.labelLarge, color = colors.primaryAccent)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(24 to "24h", 48 to "48h", 168 to "7 days").forEach { (h, label) ->
                GlassChip(
                    label = label,
                    selected = hours == h,
                    onClick = { hours = h }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("All Schools", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Switch(
                checked = allSchools || role == OrgRole.ADMIN,
                enabled = role != OrgRole.ADMIN,
                onCheckedChange = { allSchools = it }
            )
        }

        if (!allSchools && role != OrgRole.ADMIN) {
            availableSchools.forEach { (docId, name) ->
                val checked = docId in selectedSchools
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable {
                            if (checked) selectedSchools.remove(docId) else selectedSchools.add(docId)
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { c ->
                            if (c) {
                                if (docId !in selectedSchools) selectedSchools.add(docId)
                            } else {
                                selectedSchools.remove(docId)
                            }
                        }
                    )
                    Text(name, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                }
            }
        }
    }
}
