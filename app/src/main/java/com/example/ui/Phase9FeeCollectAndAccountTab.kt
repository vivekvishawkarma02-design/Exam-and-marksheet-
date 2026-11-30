package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.StudentEntity
import com.example.domain.ConcessionMode
import com.example.domain.ConcessionScope
import com.example.domain.CustomFeeChargeDraft
import com.example.domain.FeeCellState
import com.example.domain.FeeCollectionEngine
import com.example.domain.FeeHeadType
import com.example.domain.FeeMessageType
import com.example.domain.FeeReceiptRecord
import com.example.domain.FeeReceiptStatus
import com.example.domain.FeeReportsAndQueueEngine
import com.example.domain.PaymentMode
import com.example.domain.Phase6DateUtils
import com.example.domain.Phase9AccessEvaluator
import com.example.domain.PhoneNormalizer
import com.example.domain.PhoneValidationResult
import com.example.domain.SelectedOptionalSaleDraft
import com.example.domain.SessionMonthCode
import com.example.domain.StockEngine
import com.example.domain.StudentFeeGridCell
import com.example.domain.StudentRegisterEngine
import com.example.domain.TransportEngine
import com.example.ui.designsystem.AdaptiveActionItem
import com.example.ui.designsystem.AdaptiveActionRow
import com.example.ui.designsystem.AdaptiveLayoutRules
import com.example.ui.designsystem.AdaptiveTitleText
import com.example.ui.designsystem.CollapsibleGlassSection
import com.example.ui.designsystem.EmptyState
import com.example.ui.designsystem.GlassButton
import com.example.ui.designsystem.GlassButtonVariant
import com.example.ui.designsystem.GlassCard
import com.example.ui.designsystem.GlassChip
import com.example.ui.designsystem.GlassDialog
import com.example.ui.designsystem.GlassIntensity
import com.example.ui.designsystem.GlassSurface
import com.example.ui.designsystem.GlassTextField
import com.example.ui.designsystem.KeyNumberSummaryCard
import com.example.ui.designsystem.StickyGlassActionBar
import com.example.ui.designsystem.SummaryDetailMetric
import com.example.ui.theme.AppTheme
import java.util.UUID

@Composable
fun Phase9FeeCollectAndAccountTab(
    viewModel: SchoolViewModel,
    preselectedStudent: StudentEntity? = null,
    onOpenStudentRegister: () -> Unit = {},
    onOpenTransport: () -> Unit = {},
    onOpenStudentProfile: (StudentEntity) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    Phase9FeeCollectAndAccountContent(
        uiState = uiState,
        currentUserId = viewModel.currentUserId,
        preselectedStudent = preselectedStudent,
        onOpenStudentRegister = onOpenStudentRegister,
        onOpenTransport = onOpenTransport,
        onOpenStudentProfile = onOpenStudentProfile,
        onGenerateStudentDuesSlipPdf = viewModel::generateStudentDuesSlipPdfPreview,
        onGenerateFeeReceiptPdf = viewModel::generateFeeReceiptPdfPreview,
        onEmitMessage = viewModel::emitMessage,
        onIssueFeeReceipt = { st, draft, cMode, cScope, cLineId, cVal, cRem, cBy, cAdmUid, cAdmName, pMode, note, customList, cb ->
            viewModel.issueFeeReceipt(
                student = st,
                draft = draft,
                concessionMode = cMode,
                concessionScope = cScope,
                concessionTargetLineId = cLineId,
                concessionInputValue = cVal,
                concessionRemark = cRem,
                concessionGivenByName = cBy,
                concessionApprovedByAdminUid = cAdmUid,
                concessionApprovedByAdminName = cAdmName,
                paymentMode = pMode,
                note = note,
                customChargesToCatalogue = customList,
                onResult = cb
            )
        },
        onCancelFeeReceipt = viewModel::cancelFeeReceipt,
        onMarkFeeQueueMessageSent = { sId, stDocId, stName, cls, sec, gName, e164, mType, cKey, msg ->
            viewModel.markFeeQueueMessageSent(
                schoolDocId = sId,
                studentDocId = stDocId,
                studentName = stName,
                className = cls,
                section = sec,
                guardianName = gName,
                guardianMobileE164 = e164,
                messageType = mType,
                contextKey = cKey,
                messageText = msg
            )
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Phase9FeeCollectAndAccountContent(
    uiState: SchoolUiState,
    currentUserId: String = "",
    preselectedStudent: StudentEntity? = null,
    onOpenStudentRegister: () -> Unit = {},
    onOpenTransport: () -> Unit = {},
    onOpenStudentProfile: (StudentEntity) -> Unit = {},
    onGenerateStudentDuesSlipPdf: (StudentEntity) -> Unit = {},
    onGenerateFeeReceiptPdf: (FeeReceiptRecord) -> Unit = {},
    onEmitMessage: (String) -> Unit = {},
    onIssueFeeReceipt: (
        student: StudentEntity,
        draft: com.example.domain.FeePaymentDraftComputation,
        concessionMode: ConcessionMode,
        concessionScope: ConcessionScope,
        concessionTargetLineId: String,
        concessionInputValue: Double,
        concessionRemark: String,
        concessionGivenByName: String,
        concessionApprovedByAdminUid: String,
        concessionApprovedByAdminName: String,
        paymentMode: PaymentMode,
        note: String,
        customChargesToCatalogue: List<CustomFeeChargeDraft>,
        onResult: (Boolean, String?, FeeReceiptRecord?) -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onCancelFeeReceipt: (FeeReceiptRecord, String, (Boolean, String?) -> Unit) -> Unit = { _, _, _ -> },
    onMarkFeeQueueMessageSent: (
        schoolDocId: String,
        studentDocId: String,
        studentName: String,
        className: String,
        section: String,
        guardianName: String,
        guardianMobileE164: String,
        messageType: FeeMessageType,
        contextKey: String,
        messageText: String
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> }
) {
    val context = LocalContext.current
    val colors = AppTheme.colors
    val spacing = AppTheme.spacing
    val radii = AppTheme.radii

    val schoolDocId = uiState.activeSchoolDocId
    val session = uiState.filter.session
    val canEditFees = Phase9AccessEvaluator.canEditFees(uiState.accessProfile, schoolDocId) || uiState.canEditFees

    val structure = remember(uiState.feeStructures, schoolDocId, session, uiState.activeSchoolClassNames) {
        uiState.feeStructureForSchool(schoolDocId, session)
    }

    val schoolStudents = remember(uiState.allStudents, uiState.activeSchool.id, session, preselectedStudent?.id) {
        uiState.allStudents.filter {
            it.schoolId == uiState.activeSchool.id &&
                it.session.equals(session, ignoreCase = true) &&
                (!it.isArchived || it.id == preselectedStudent?.id)
        }
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedClassChip by remember { mutableStateOf<String?>(null) }
    var selectedStudentId by remember(preselectedStudent?.id, schoolStudents) {
        mutableStateOf(
            preselectedStudent?.id
                ?: uiState.selectedStudent?.id
                ?: schoolStudents.firstOrNull { it.isActiveStatus }?.id
                ?: schoolStudents.firstOrNull()?.id
        )
    }

    LaunchedEffect(preselectedStudent?.id) {
        if (preselectedStudent != null) {
            selectedStudentId = preselectedStudent.id
        }
    }

    val filteredPickerStudents = remember(schoolStudents, searchQuery, selectedClassChip) {
        val q = searchQuery.trim().lowercase()
        schoolStudents.filter { st ->
            val clsMatch = selectedClassChip == null || st.className.equals(selectedClassChip, ignoreCase = true)
            val qMatch = q.isBlank() ||
                st.name.lowercase().contains(q) ||
                st.admNo.lowercase().contains(q) ||
                st.mobile.lowercase().contains(q) ||
                st.secondMobile.lowercase().contains(q) ||
                st.fatherName.lowercase().contains(q)
            clsMatch && qMatch
        }.take(30)
    }

    val currentStudent = remember(schoolStudents, selectedStudentId) {
        schoolStudents.firstOrNull { it.id == selectedStudentId }
            ?: filteredPickerStudents.firstOrNull()
    }

    val account = remember(
        currentStudent,
        structure,
        uiState.studentFeeOverrides,
        uiState.feeReceipts,
        uiState.transportRoutes
    ) {
        currentStudent?.let { uiState.computeStudentFeeAccount(it) }
    }

    // Selection states for Collect Fees
    val tickedCellKeys = remember(currentStudent?.id) { mutableStateListOf<String>() }
    val selectedOptionalItems = remember(currentStudent?.id) { mutableStateListOf<SelectedOptionalSaleDraft>() }
    val customCharges = remember(currentStudent?.id) { mutableStateListOf<CustomFeeChargeDraft>() }

    var customChargeName by remember(currentStudent?.id) { mutableStateOf("") }
    var customChargeAmountText by remember(currentStudent?.id) { mutableStateOf("") }
    var customChargeMonth by remember(currentStudent?.id, structure.monthOrder) {
        mutableStateOf(structure.monthOrder.firstOrNull() ?: "APR")
    }
    var customChargeAddToCatalogue by remember(currentStudent?.id) { mutableStateOf(false) }

    var concessionMode by remember(currentStudent?.id) { mutableStateOf(ConcessionMode.NONE) }
    var concessionInputText by remember(currentStudent?.id) { mutableStateOf("") }
    var concessionTargetLineId by remember(currentStudent?.id) { mutableStateOf("") }
    var concessionRemark by remember(currentStudent?.id) { mutableStateOf("") }
    var concessionGivenByName by remember(currentStudent?.id) {
        mutableStateOf(uiState.currentMember?.name?.ifBlank { uiState.currentMember?.email.orEmpty() }.orEmpty())
    }
    var concessionApprovedByAdminName by remember(currentStudent?.id) {
        mutableStateOf(if (uiState.isAdmin) uiState.currentMember?.name.orEmpty() else "")
    }
    var adminApprovalConfirmed by remember(currentStudent?.id) { mutableStateOf(uiState.isAdmin) }

    var partialPaymentCustomEnabled by remember(currentStudent?.id) { mutableStateOf(false) }
    var customAmountPaidText by remember(currentStudent?.id) { mutableStateOf("") }
    var paymentMode by remember(currentStudent?.id) { mutableStateOf(PaymentMode.CASH) }
    var paymentModeRef by remember(currentStudent?.id) { mutableStateOf("") }
    var receiptNote by remember(currentStudent?.id) { mutableStateOf("") }

    var cancelingReceiptTarget by remember { mutableStateOf<FeeReceiptRecord?>(null) }
    var pendingWhatsAppSentPrompt by remember { mutableStateOf<Triple<String, FeeMessageType, String>?>(null) }

    val draftResult = remember(
        account,
        tickedCellKeys.toList(),
        selectedOptionalItems.toList(),
        customCharges.toList(),
        concessionMode,
        concessionInputText,
        concessionTargetLineId,
        concessionRemark,
        partialPaymentCustomEnabled,
        customAmountPaidText,
        structure.maxConcessionPercentWithoutAdminApproval,
        uiState.accessProfile,
        uiState.isAdmin,
        adminApprovalConfirmed
    ) {
        if (account == null) null
        else {
            val selectedCells = account.allCells.filter { it.cellKey in tickedCellKeys }
            val customAmt = if (partialPaymentCustomEnabled) {
                customAmountPaidText.toIntOrNull()
            } else {
                null
            }
            val scope = if (concessionTargetLineId.isBlank()) ConcessionScope.WHOLE_RECEIPT else ConcessionScope.SINGLE_LINE
            FeeCollectionEngine.computePaymentDraft(
                selectedGridCells = selectedCells,
                selectedOptionalItems = selectedOptionalItems.toList(),
                customCharges = customCharges.toList(),
                concessionMode = concessionMode,
                concessionScope = scope,
                concessionTargetLineId = concessionTargetLineId,
                concessionInputValue = concessionInputText.toDoubleOrNull() ?: 0.0,
                concessionRemark = concessionRemark,
                amountPaidInput = customAmt,
                maxConcessionPercentWithoutAdmin = structure.maxConcessionPercentWithoutAdminApproval,
                actorMember = uiState.accessProfile,
                hasExplicitAdminApproval = uiState.isAdmin && adminApprovalConfirmed
            )
        }
    }

    val subtotal = draftResult?.totalBeforeConcession ?: 0
    val concAmt = draftResult?.concessionAmount ?: 0
    val netPayable = draftResult?.netPayableAmount ?: 0
    val paidAmt = draftResult?.amountPaid ?: 0
    val balAfter = draftResult?.balanceDueAfterPayment ?: 0

    val stockSummariesForSale = remember(
        uiState.stockTransactions,
        uiState.effectivePhase11FeeReceipts,
        structure.optionalCatalogue,
        uiState.activeSchoolDocId,
        uiState.filter.session
    ) {
        StockEngine.computeStockSummary(
            schoolId = uiState.activeSchoolDocId,
            session = uiState.filter.session,
            catalogue = structure.optionalCatalogue,
            transactions = uiState.stockTransactions,
            feeReceipts = uiState.effectivePhase11FeeReceipts
        )
    }
    val belowZeroWarnings = remember(selectedOptionalItems.toList(), stockSummariesForSale) {
        if (selectedOptionalItems.isEmpty()) emptyList()
        else {
            val qtyMap = selectedOptionalItems
                .groupBy { it.catalogueItem.id }
                .mapValues { (_, list) -> list.sumOf { it.quantity.coerceAtLeast(1) } }
            StockEngine.checkBelowZeroSaleWarnings(qtyMap, stockSummariesForSale)
        }
    }
    var allowBelowZeroStockOverride by remember(belowZeroWarnings) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("phase9_fee_collect_tab")
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            // 1. Student Picker Card
            item {
                GlassCard(intensity = GlassIntensity.Regular) {
                    AdaptiveTitleText(
                        text = "Select Student to Collect Fees",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2
                    )
                    GlassTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = "Search Student",
                        placeholder = "Name, admission no., or mobile…",
                        leadingIcon = Icons.Default.Search,
                        trailingIcon = if (searchQuery.isNotBlank()) {
                            {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        } else null,
                        modifier = Modifier.testTag("fee_collect_student_search")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        GlassChip(
                            label = "All Classes",
                            selected = selectedClassChip == null,
                            onClick = { selectedClassChip = null }
                        )
                        uiState.activeSchoolClassNames.forEach { cls ->
                            GlassChip(
                                label = cls,
                                selected = selectedClassChip.equals(cls, ignoreCase = true),
                                onClick = {
                                    selectedClassChip = if (selectedClassChip.equals(cls, ignoreCase = true)) null else cls
                                }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                    ) {
                        filteredPickerStudents.forEach { st ->
                            val isSelected = currentStudent?.id == st.id
                            GlassChip(
                                label = "${st.name} (${st.className}-${st.section} • ${st.admNo})",
                                selected = isSelected,
                                onClick = { selectedStudentId = st.id },
                                modifier = Modifier.testTag("fee_student_chip_${st.admNo}")
                            )
                        }
                    }
                }
            }

            if (currentStudent == null || account == null) {
                item {
                    EmptyState(
                        title = "No Student Selected",
                        message = "Add or pick a student above to view dues and collect fees.",
                        icon = Icons.Default.Person
                    )
                }
            } else {
                val siblings = StudentRegisterEngine.findSiblingsForStudent(currentStudent, schoolStudents)

                // 2. Student Key Number Summary Card
                item {
                    val transportHeaderLine = remember(currentStudent, uiState.transportRoutes) {
                        if (!currentStudent.usesTransport) {
                            "No Transport"
                        } else {
                            val disp = TransportEngine.resolveDisplay(currentStudent, uiState.transportRoutes)
                            val stopTxt = if (disp.stopName.isNotBlank()) " / ${disp.stopName}" else ""
                            val startTxt = if (disp.effectiveStartMonth.isNotBlank()) " • From ${disp.effectiveStartMonth}" else ""
                            val endTxt = if (disp.effectiveEndMonth.isNotBlank()) "–${disp.effectiveEndMonth}" else ""
                            val ovTxt = if (currentStudent.transportFeeOverridden) " [Overridden]" else ""
                            "Transport: ${disp.routeName}$stopTxt • ${disp.tripType.labelEn}$startTxt$endTxt • Rs. ${currentStudent.transportMonthlyAmount}/mo$ovTxt"
                        }
                    }

                    val smsMessage = remember(account, uiState.activeSchool.name, structure.messageTemplates) {
                        FeeReportsAndQueueEngine.fillMessageTemplate(
                            template = structure.messageTemplates.feeDueTemplate,
                            guardianName = currentStudent.fatherName.ifBlank { currentStudent.motherName },
                            studentName = currentStudent.name,
                            classSection = "${currentStudent.className}-${currentStudent.section}",
                            amountRs = account.totalRemainingDue,
                            monthsText = account.dueMonthsList.joinToString(", ").ifBlank { "Current Session" },
                            schoolName = uiState.activeSchool.name
                        )
                    }

                    KeyNumberSummaryCard(
                        title = "${currentStudent.name} • Class ${currentStudent.className}-${currentStudent.section}",
                        subtitle = "Adm ${currentStudent.admNo} • Father: ${currentStudent.fatherName.ifBlank { "—" }} • Mob: ${currentStudent.mobile.ifBlank { "—" }}",
                        leadingIcon = Icons.Default.AccountBalanceWallet,
                        keyLabel = "Total Remaining Due",
                        keyValue = "Rs. ${account.totalRemainingDue}",
                        badgeText = if (account.totalRemainingDue > 0) "Due" else "Settled",
                        isWarning = account.totalRemainingDue > 0,
                        keyColor = if (account.totalRemainingDue > 0) colors.negativeAmount else colors.positiveAmount,
                        details = listOf(
                            SummaryDetailMetric(
                                label = "Paid on Grid",
                                value = "Rs. ${account.totalPaidOnGrid}",
                                accentColor = colors.positiveAmount
                            ),
                            SummaryDetailMetric(
                                label = "Scheduled Fee",
                                value = "Rs. ${account.totalScheduledFee}"
                            )
                        ),
                        extraContent = {
                            Text(
                                text = transportHeaderLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                modifier = Modifier.testTag("fee_student_transport_header_line")
                            )
                            if (siblings.isNotEmpty()) {
                                Text(
                                    text = "Siblings in School: ${siblings.joinToString(", ") { "${it.name} (${it.className})" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.secondaryAccent,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            if (currentStudent.usesTransport && account.transportWarnings.isNotEmpty()) {
                                GlassSurface(
                                    shape = RoundedCornerShape(radii.md),
                                    intensity = GlassIntensity.Regular,
                                    tintOverride = colors.warningMoneyDueContainer,
                                    borderOverride = BorderStroke(1.dp, colors.warningMoneyDue.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("fee_transport_warning_banner")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(spacing.sm),
                                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                                        ) {
                                            Icon(
                                                Icons.Default.Warning,
                                                contentDescription = "Transport warning",
                                                tint = colors.negativeAmount,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Transport setup needs attention: ${account.transportWarnings.joinToString(" • ") { it.labelEn }}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.warningMoneyDue
                                            )
                                        }
                                        AdaptiveActionRow(
                                            actions = buildList {
                                                if (uiState.canViewStudentRegister) {
                                                    add(
                                                        AdaptiveActionItem(
                                                            id = "fix_register",
                                                            label = "Fix in Register",
                                                            onClick = onOpenStudentRegister,
                                                            variant = GlassButtonVariant.Secondary,
                                                            testTag = "fee_fix_transport_register_btn"
                                                        )
                                                    )
                                                }
                                                if (uiState.canViewTransport) {
                                                    add(
                                                        AdaptiveActionItem(
                                                            id = "fix_transport",
                                                            label = "Open Transport",
                                                            onClick = onOpenTransport,
                                                            variant = GlassButtonVariant.Secondary,
                                                            testTag = "fee_fix_transport_module_btn"
                                                        )
                                                    )
                                                }
                                            }
                                        )
                                    }
                                }
                            }

                            AdaptiveActionRow(
                                actions = listOf(
                                    AdaptiveActionItem(
                                        id = "open_profile",
                                        label = "View Profile",
                                        icon = Icons.Default.Person,
                                        onClick = { onOpenStudentProfile(currentStudent) },
                                        variant = GlassButtonVariant.Secondary,
                                        testTag = "fee_student_open_profile_button"
                                    ),
                                    AdaptiveActionItem(
                                        id = "dues_pdf",
                                        label = "Dues Slip (A5 PDF)",
                                        icon = Icons.Default.PictureAsPdf,
                                        onClick = { onGenerateStudentDuesSlipPdf(currentStudent) },
                                        variant = GlassButtonVariant.Secondary,
                                        testTag = "fee_student_dues_slip_pdf_button"
                                    ),
                                    AdaptiveActionItem(
                                        id = "dues_sms",
                                        label = "SMS Dues",
                                        icon = Icons.Default.Sms,
                                        onClick = {
                                            val norm = PhoneNormalizer.normalizeIndianMobile(
                                                currentStudent.mobile.ifBlank { currentStudent.secondMobile }
                                            )
                                            val phoneTarget = (norm as? PhoneValidationResult.Valid)?.e164WithPlus ?: currentStudent.mobile
                                            val smsIntent = Intent(Intent.ACTION_SENDTO).apply {
                                                data = Uri.parse("smsto:${Uri.encode(phoneTarget)}")
                                                putExtra("sms_body", smsMessage)
                                            }
                                            runCatching { context.startActivity(smsIntent) }
                                        },
                                        variant = GlassButtonVariant.Secondary,
                                        testTag = "fee_student_dues_sms_button"
                                    ),
                                    AdaptiveActionItem(
                                        id = "dues_whatsapp",
                                        label = "WhatsApp Dues",
                                        icon = Icons.AutoMirrored.Filled.Send,
                                        onClick = {
                                            when (val norm = PhoneNormalizer.normalizeIndianMobile(
                                                currentStudent.mobile.ifBlank { currentStudent.secondMobile }
                                            )) {
                                                is PhoneValidationResult.Invalid -> {
                                                    onEmitMessage(norm.reason)
                                                }
                                                is PhoneValidationResult.Valid -> {
                                                    val url = PhoneNormalizer.buildWaMeLink(norm.waMeDigits, smsMessage)
                                                    val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                                    runCatching { context.startActivity(waIntent) }
                                                    pendingWhatsAppSentPrompt = Triple(norm.e164WithPlus, FeeMessageType.FEE_DUE_REMINDER, smsMessage)
                                                }
                                            }
                                        },
                                        variant = GlassButtonVariant.Secondary,
                                        testTag = "fee_student_dues_whatsapp_button"
                                    )
                                )
                            )
                        }
                    )
                }

                // 3. Monthly Fee Grid (Responsive stacked cards on narrow widths, multi-column on wide widths)
                item {
                    GlassCard(intensity = GlassIntensity.Regular) {
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val fontScale = LocalDensity.current.fontScale
                            val useStackedCards = maxWidth < 520.dp || fontScale > 1.15f

                            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        AdaptiveTitleText(
                                            text = "Monthly Fee Grid",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Tick any Due / Partly Paid item to collect. Paid items are locked.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary
                                        )
                                    }
                                    if (tickedCellKeys.isNotEmpty()) {
                                        TextButton(
                                            onClick = { tickedCellKeys.clear() },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Clear (${tickedCellKeys.size})")
                                        }
                                    }
                                }

                                account.previousSessionDueCell?.let { prevCell ->
                                    GlassSurface(
                                        shape = RoundedCornerShape(radii.md),
                                        intensity = GlassIntensity.Subtle,
                                        tintOverride = if (prevCell.remainingDue > 0) colors.warningMoneyDueContainer else colors.positiveAmountContainer,
                                        borderOverride = BorderStroke(
                                            1.dp,
                                            if (prevCell.remainingDue > 0) colors.warningMoneyDue.copy(alpha = 0.45f)
                                            else colors.positiveAmount.copy(alpha = 0.45f)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("previous_session_dues_row")
                                    ) {
                                        if (useStackedCards) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(spacing.sm),
                                                verticalArrangement = Arrangement.spacedBy(spacing.xs)
                                            ) {
                                                Text(
                                                    text = prevCell.label,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (prevCell.remainingDue > 0) colors.warningMoneyDue else colors.positiveAmount
                                                )
                                                Text(
                                                    text = if (prevCell.remainingDue > 0) {
                                                        "Carried forward unpaid balance • Scheduled ₹${prevCell.scheduledAmount} • Paid ₹${prevCell.paidAmount + prevCell.concessionAllocated}"
                                                    } else {
                                                        "Previous session dues fully cleared (₹${prevCell.scheduledAmount})"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.textSecondary
                                                )
                                                FeeGridTickableCell(
                                                    cell = prevCell,
                                                    isTicked = prevCell.cellKey in tickedCellKeys,
                                                    enabled = canEditFees,
                                                    showLabelPrefix = "Prev. Session Balance",
                                                    onToggle = { c ->
                                                        if (c.cellKey in tickedCellKeys) tickedCellKeys.remove(c.cellKey)
                                                        else tickedCellKeys.add(c.cellKey)
                                                    }
                                                )
                                            }
                                        } else {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(spacing.sm),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = prevCell.label,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (prevCell.remainingDue > 0) colors.warningMoneyDue else colors.positiveAmount
                                                    )
                                                    Text(
                                                        text = if (prevCell.remainingDue > 0) {
                                                            "Carried forward unpaid balance • Scheduled ₹${prevCell.scheduledAmount} • Paid ₹${prevCell.paidAmount + prevCell.concessionAllocated}"
                                                        } else {
                                                            "Previous session dues fully cleared (₹${prevCell.scheduledAmount})"
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = colors.textSecondary
                                                    )
                                                }
                                                Box(modifier = Modifier.width(136.dp)) {
                                                    FeeGridTickableCell(
                                                        cell = prevCell,
                                                        isTicked = prevCell.cellKey in tickedCellKeys,
                                                        enabled = canEditFees,
                                                        onToggle = { c ->
                                                            if (c.cellKey in tickedCellKeys) tickedCellKeys.remove(c.cellKey)
                                                            else tickedCellKeys.add(c.cellKey)
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                val cellsByMonth = remember(account.allCells) {
                                    account.allCells.groupBy { it.monthCode }
                                }

                                if (useStackedCards) {
                                    // Stacked readable cards for narrow widths / large fonts
                                    structure.monthOrder.forEach { mCode ->
                                        val monthCells = cellsByMonth[mCode].orEmpty()
                                        val tuitionCell = monthCells.firstOrNull { it.headType == FeeHeadType.TUITION }
                                        val transportCell = monthCells.firstOrNull { it.headType == FeeHeadType.TRANSPORT }
                                        val examCells = monthCells.filter { it.headType.isExamHead }

                                        if (tuitionCell != null || transportCell != null || examCells.isNotEmpty()) {
                                            GlassSurface(
                                                shape = RoundedCornerShape(radii.md),
                                                intensity = GlassIntensity.Subtle,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(spacing.sm),
                                                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                                                ) {
                                                    Text(
                                                        text = "${SessionMonthCode.fullLabelFor(mCode)} ($mCode)",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = colors.textPrimary
                                                    )
                                                    if (tuitionCell != null) {
                                                        FeeGridTickableCell(
                                                            cell = tuitionCell,
                                                            isTicked = tuitionCell.cellKey in tickedCellKeys,
                                                            enabled = canEditFees,
                                                            showLabelPrefix = "Tuition Fee",
                                                            onToggle = { c ->
                                                                if (c.cellKey in tickedCellKeys) tickedCellKeys.remove(c.cellKey)
                                                                else tickedCellKeys.add(c.cellKey)
                                                            }
                                                        )
                                                    }
                                                    if (currentStudent.usesTransport && transportCell != null) {
                                                        FeeGridTickableCell(
                                                            cell = transportCell,
                                                            isTicked = transportCell.cellKey in tickedCellKeys,
                                                            enabled = canEditFees,
                                                            showLabelPrefix = "Transport Fee",
                                                            onToggle = { c ->
                                                                if (c.cellKey in tickedCellKeys) tickedCellKeys.remove(c.cellKey)
                                                                else tickedCellKeys.add(c.cellKey)
                                                            }
                                                        )
                                                    }
                                                    examCells.forEach { exCell ->
                                                        FeeGridTickableCell(
                                                            cell = exCell,
                                                            isTicked = exCell.cellKey in tickedCellKeys,
                                                            enabled = canEditFees,
                                                            showLabelPrefix = exCell.headType.shortLabel,
                                                            onToggle = { c ->
                                                                if (c.cellKey in tickedCellKeys) tickedCellKeys.remove(c.cellKey)
                                                                else tickedCellKeys.add(c.cellKey)
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    // Wide multi-column table
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(radii.sm))
                                            .padding(horizontal = spacing.sm, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Month",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.width(68.dp)
                                        )
                                        Text(
                                            text = "Tuition Fee",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (currentStudent.usesTransport) {
                                            Text(
                                                text = "Transport",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        Text(
                                            text = "Exam Fee",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    structure.monthOrder.forEach { mCode ->
                                        val monthCells = cellsByMonth[mCode].orEmpty()
                                        val tuitionCell = monthCells.firstOrNull { it.headType == FeeHeadType.TUITION }
                                        val transportCell = monthCells.firstOrNull { it.headType == FeeHeadType.TRANSPORT }
                                        val examCells = monthCells.filter { it.headType.isExamHead }

                                        if (tuitionCell != null || transportCell != null || examCells.isNotEmpty()) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Column(modifier = Modifier.width(68.dp)) {
                                                    Text(
                                                        text = mCode,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = SessionMonthCode.fullLabelFor(mCode),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = colors.textSecondary
                                                    )
                                                }

                                                Box(modifier = Modifier.weight(1f)) {
                                                    FeeGridTickableCell(
                                                        cell = tuitionCell,
                                                        isTicked = tuitionCell?.cellKey in tickedCellKeys,
                                                        enabled = canEditFees,
                                                        onToggle = { c ->
                                                            if (c.cellKey in tickedCellKeys) tickedCellKeys.remove(c.cellKey)
                                                            else tickedCellKeys.add(c.cellKey)
                                                        }
                                                    )
                                                }

                                                if (currentStudent.usesTransport) {
                                                    Box(modifier = Modifier.weight(1f)) {
                                                        FeeGridTickableCell(
                                                            cell = transportCell,
                                                            isTicked = transportCell?.cellKey in tickedCellKeys,
                                                            enabled = canEditFees,
                                                            onToggle = { c ->
                                                                if (c.cellKey in tickedCellKeys) tickedCellKeys.remove(c.cellKey)
                                                                else tickedCellKeys.add(c.cellKey)
                                                            }
                                                        )
                                                    }
                                                }

                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    if (examCells.isEmpty()) {
                                                        Surface(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .heightIn(min = 48.dp),
                                                            shape = RoundedCornerShape(radii.sm),
                                                            color = colors.solidSubtleSurface.copy(alpha = 0.45f)
                                                        ) {
                                                            Box(contentAlignment = Alignment.Center) {
                                                                Text("—", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                                            }
                                                        }
                                                    } else {
                                                        examCells.forEach { exCell ->
                                                            FeeGridTickableCell(
                                                                cell = exCell,
                                                                isTicked = exCell.cellKey in tickedCellKeys,
                                                                enabled = canEditFees,
                                                                showLabelPrefix = exCell.headType.shortLabel,
                                                                onToggle = { c ->
                                                                    if (c.cellKey in tickedCellKeys) tickedCellKeys.remove(c.cellKey)
                                                                    else tickedCellKeys.add(c.cellKey)
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            HorizontalDivider(color = colors.solidBorder.copy(alpha = 0.4f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Optional Items Catalogue & Custom "Other Charges" (Collapsible)
                if (canEditFees) {
                    item {
                        val visibleCatalogue = remember(structure.optionalCatalogue, currentStudent.className) {
                            structure.optionalCatalogue.filter { item ->
                                !item.hidden && (item.classFilter.isEmpty() || item.classFilter.any {
                                    it.equals(currentStudent.className, ignoreCase = true)
                                })
                            }
                        }
                        val optCount = selectedOptionalItems.size + customCharges.size
                        CollapsibleGlassSection(
                            title = "Optional Items & Custom Charges",
                            subtitle = "Catalogue add-ons and one-off charges",
                            leadingIcon = Icons.Default.ShoppingBag,
                            badgeText = if (optCount > 0) "$optCount Added" else null,
                            initiallyExpanded = optCount > 0 || visibleCatalogue.isNotEmpty()
                        ) {
                            if (visibleCatalogue.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                                ) {
                                    visibleCatalogue.forEach { catItem ->
                                        val selectedEntry = selectedOptionalItems.firstOrNull { it.catalogueItem.id == catItem.id }
                                        GlassChip(
                                            label = "${catItem.name} (Rs. ${catItem.price})",
                                            selected = selectedEntry != null,
                                            onClick = {
                                                if (selectedEntry != null) {
                                                    selectedOptionalItems.remove(selectedEntry)
                                                } else {
                                                    selectedOptionalItems.add(
                                                        SelectedOptionalSaleDraft(
                                                            catalogueItem = catItem,
                                                            monthCode = structure.monthOrder.firstOrNull() ?: "APR",
                                                            quantity = 1,
                                                            unitPrice = catItem.price
                                                        )
                                                    )
                                                }
                                            },
                                            modifier = Modifier.testTag("fee_tick_optional_${catItem.name.lowercase()}")
                                        )
                                    }
                                }
                            }

                            selectedOptionalItems.forEachIndexed { idx, sel ->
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
                                        val fontScale = LocalDensity.current.fontScale
                                        val tight = AdaptiveLayoutRules.isTightLayout(maxWidth, fontScale)
                                        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = sel.catalogueItem.name,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                AssistChip(
                                                    onClick = {
                                                        val curIdx = structure.monthOrder.indexOf(sel.monthCode)
                                                        val nextMonth = structure.monthOrder.getOrElse((curIdx + 1) % structure.monthOrder.size) { "APR" }
                                                        selectedOptionalItems[idx] = sel.copy(monthCode = nextMonth)
                                                    },
                                                    label = { Text(sel.monthCode) },
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                )
                                                IconButton(onClick = { selectedOptionalItems.removeAt(idx) }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Remove item", tint = colors.negativeAmount)
                                                }
                                            }
                                            if (tight) {
                                                GlassTextField(
                                                    value = sel.quantity.toString(),
                                                    onValueChange = { txt ->
                                                        val q = txt.filter { it.isDigit() }.toIntOrNull()?.coerceAtLeast(1) ?: 1
                                                        selectedOptionalItems[idx] = sel.copy(quantity = q)
                                                    },
                                                    label = "Qty",
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                                )
                                                GlassTextField(
                                                    value = sel.unitPrice.toString(),
                                                    onValueChange = { txt ->
                                                        val p = txt.filter { it.isDigit() }.toIntOrNull() ?: 0
                                                        selectedOptionalItems[idx] = sel.copy(unitPrice = p)
                                                    },
                                                    label = "Price (Rs.)",
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                                )
                                            } else {
                                                Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                                                    Box(modifier = Modifier.weight(1f)) {
                                                        GlassTextField(
                                                            value = sel.quantity.toString(),
                                                            onValueChange = { txt ->
                                                                val q = txt.filter { it.isDigit() }.toIntOrNull()?.coerceAtLeast(1) ?: 1
                                                                selectedOptionalItems[idx] = sel.copy(quantity = q)
                                                            },
                                                            label = "Qty",
                                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                                        )
                                                    }
                                                    Box(modifier = Modifier.weight(1.3f)) {
                                                        GlassTextField(
                                                            value = sel.unitPrice.toString(),
                                                            onValueChange = { txt ->
                                                                val p = txt.filter { it.isDigit() }.toIntOrNull() ?: 0
                                                                selectedOptionalItems[idx] = sel.copy(unitPrice = p)
                                                            },
                                                            label = "Price (Rs.)",
                                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = colors.solidBorder.copy(alpha = 0.5f))

                            Text(
                                text = "Other Charges (custom item not in catalogue)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary
                            )
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                val tight = AdaptiveLayoutRules.isTightLayout(maxWidth, LocalDensity.current.fontScale)
                                if (tight) {
                                    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                                        GlassTextField(
                                            value = customChargeName,
                                            onValueChange = { customChargeName = it },
                                            label = "Charge Name",
                                            placeholder = "e.g., Sports Kit, ID Badge",
                                            modifier = Modifier.testTag("fee_custom_charge_name_input")
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                                        ) {
                                            Box(modifier = Modifier.weight(1f)) {
                                                GlassTextField(
                                                    value = customChargeAmountText,
                                                    onValueChange = { customChargeAmountText = it.filter { ch -> ch.isDigit() } },
                                                    label = "Rs.",
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                    modifier = Modifier.testTag("fee_custom_charge_amount_input")
                                                )
                                            }
                                            AssistChip(
                                                onClick = {
                                                    val curIdx = structure.monthOrder.indexOf(customChargeMonth)
                                                    customChargeMonth = structure.monthOrder.getOrElse((curIdx + 1) % structure.monthOrder.size) { "APR" }
                                                },
                                                label = { Text(customChargeMonth) },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            )
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                                    ) {
                                        Box(modifier = Modifier.weight(1.3f)) {
                                            GlassTextField(
                                                value = customChargeName,
                                                onValueChange = { customChargeName = it },
                                                label = "Charge Name",
                                                placeholder = "e.g., Sports Kit, ID Badge",
                                                modifier = Modifier.testTag("fee_custom_charge_name_input")
                                            )
                                        }
                                        Box(modifier = Modifier.weight(0.9f)) {
                                            GlassTextField(
                                                value = customChargeAmountText,
                                                onValueChange = { customChargeAmountText = it.filter { ch -> ch.isDigit() } },
                                                label = "Rs.",
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                modifier = Modifier.testTag("fee_custom_charge_amount_input")
                                            )
                                        }
                                        AssistChip(
                                            onClick = {
                                                val curIdx = structure.monthOrder.indexOf(customChargeMonth)
                                                customChargeMonth = structure.monthOrder.getOrElse((curIdx + 1) % structure.monthOrder.size) { "APR" }
                                            },
                                            label = { Text(customChargeMonth) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }
                            }

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(spacing.xs)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = customChargeAddToCatalogue,
                                        onCheckedChange = { customChargeAddToCatalogue = it },
                                        modifier = Modifier.testTag("fee_custom_charge_add_to_catalogue_checkbox")
                                    )
                                    Text(
                                        "Add this to the catalogue",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                GlassButton(
                                    text = "Add Line",
                                    leadingIcon = Icons.Default.Add,
                                    onClick = {
                                        val cleanName = customChargeName.trim()
                                        val amt = customChargeAmountText.toIntOrNull()
                                        if (cleanName.isNotBlank() && amt != null && amt > 0) {
                                            customCharges.add(
                                                CustomFeeChargeDraft(
                                                    id = UUID.randomUUID().toString().take(8),
                                                    name = cleanName,
                                                    amount = amt,
                                                    monthCode = customChargeMonth,
                                                    addToCatalogue = customChargeAddToCatalogue
                                                )
                                            )
                                            customChargeName = ""
                                            customChargeAmountText = ""
                                            customChargeAddToCatalogue = false
                                        }
                                    },
                                    variant = GlassButtonVariant.Secondary,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("fee_custom_charge_add_button")
                                )
                            }

                            customCharges.forEachIndexed { idx, cc ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${cc.name} (${cc.monthCode}) • Rs. ${cc.amount}" +
                                            if (cc.addToCatalogue) " [+Catalogue]" else "",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { customCharges.removeAt(idx) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove custom charge", tint = colors.negativeAmount)
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Concession & Payment Checkout Card
                item {
                    GlassCard(intensity = GlassIntensity.Regular) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                        ) {
                            Icon(
                                Icons.Default.LocalOffer,
                                contentDescription = null,
                                tint = colors.primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            AdaptiveTitleText(
                                text = "Concession & Payment Checkout",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs)
                        ) {
                            GlassChip(
                                label = "No Concession",
                                selected = concessionMode == ConcessionMode.NONE,
                                onClick = {
                                    concessionMode = ConcessionMode.NONE
                                    concessionInputText = ""
                                }
                            )
                            GlassChip(
                                label = "In Rupees (Rs.)",
                                selected = concessionMode == ConcessionMode.RUPEES,
                                onClick = { concessionMode = ConcessionMode.RUPEES },
                                modifier = Modifier.testTag("fee_concession_mode_rs")
                            )
                            GlassChip(
                                label = "Percentage (%)",
                                selected = concessionMode == ConcessionMode.PERCENTAGE,
                                onClick = { concessionMode = ConcessionMode.PERCENTAGE },
                                modifier = Modifier.testTag("fee_concession_mode_pct")
                            )
                        }

                        if (concessionMode != ConcessionMode.NONE) {
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                val tight = AdaptiveLayoutRules.isTightLayout(maxWidth, LocalDensity.current.fontScale)
                                if (tight) {
                                    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                                        GlassTextField(
                                            value = concessionInputText,
                                            onValueChange = { concessionInputText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                            label = if (concessionMode == ConcessionMode.PERCENTAGE) "Concession %" else "Concession Rs.",
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier.testTag("fee_concession_value_input")
                                        )
                                        GlassTextField(
                                            value = concessionRemark,
                                            onValueChange = { concessionRemark = it },
                                            label = "Mandatory Remark *",
                                            placeholder = "sibling / teacher's child",
                                            modifier = Modifier.testTag("fee_concession_remark_input")
                                        )
                                    }
                                } else {
                                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                                        Box(modifier = Modifier.weight(1f)) {
                                            GlassTextField(
                                                value = concessionInputText,
                                                onValueChange = { concessionInputText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                                label = if (concessionMode == ConcessionMode.PERCENTAGE) "Concession %" else "Concession Rs.",
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier.testTag("fee_concession_value_input")
                                            )
                                        }
                                        Box(modifier = Modifier.weight(1.4f)) {
                                            GlassTextField(
                                                value = concessionRemark,
                                                onValueChange = { concessionRemark = it },
                                                label = "Mandatory Remark *",
                                                placeholder = "sibling / teacher's child",
                                                modifier = Modifier.testTag("fee_concession_remark_input")
                                            )
                                        }
                                    }
                                }
                            }

                            val currentLines = draftResult?.draftLines.orEmpty()
                            if (currentLines.size > 1) {
                                Text("Apply Concession On:", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                                ) {
                                    GlassChip(
                                        label = "Whole Receipt",
                                        selected = concessionTargetLineId.isBlank(),
                                        onClick = { concessionTargetLineId = "" }
                                    )
                                    currentLines.forEach { li ->
                                        GlassChip(
                                            label = li.title,
                                            selected = concessionTargetLineId == li.lineId,
                                            onClick = { concessionTargetLineId = li.lineId }
                                        )
                                    }
                                }
                            }

                            if (draftResult?.requiresAdminApprovalForConcession == true) {
                                GlassSurface(
                                    shape = RoundedCornerShape(radii.md),
                                    intensity = GlassIntensity.Subtle,
                                    tintOverride = colors.warningMoneyDueContainer,
                                    borderOverride = BorderStroke(1.dp, colors.warningMoneyDue.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(spacing.sm),
                                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                                    ) {
                                        Text(
                                            text = "Admin Approval Required: Concession (${String.format("%.1f", draftResult.effectiveConcessionPercent)}%) exceeds the ${structure.maxConcessionPercentWithoutAdminApproval}% limit.",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.warningMoneyDue
                                        )
                                        if (uiState.isAdmin) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Checkbox(
                                                    checked = adminApprovalConfirmed,
                                                    onCheckedChange = { adminApprovalConfirmed = it }
                                                )
                                                Text(
                                                    "Approve as Admin (${uiState.currentMember?.name ?: "Admin"})",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = "Only an Owner or Admin can approve concessions above ${structure.maxConcessionPercentWithoutAdminApproval}%.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.negativeAmount
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = colors.solidBorder.copy(alpha = 0.5f))

                        // Totals Breakdown Box
                        GlassSurface(
                            shape = RoundedCornerShape(radii.md),
                            intensity = GlassIntensity.Subtle,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(spacing.md),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Total Before Concession:", style = MaterialTheme.typography.bodyMedium)
                                    Text("Rs. $subtotal", fontWeight = FontWeight.SemiBold)
                                }
                                if (concAmt > 0) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            "Less Concession (${concessionRemark.ifBlank { "No remark" }}):",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.positiveAmount
                                        )
                                        Text(
                                            "- Rs. $concAmt",
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.positiveAmount
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "Net Payable Amount:",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "Rs. $netPayable",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.primaryAccent
                                    )
                                }
                                if (balAfter > 0) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            "Remaining Balance on Selected Cells (Stays Due):",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.negativeAmount,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            "Rs. $balAfter",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.negativeAmount,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        // Partial Payment toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                        ) {
                            Checkbox(
                                checked = partialPaymentCustomEnabled,
                                onCheckedChange = {
                                    partialPaymentCustomEnabled = it
                                    if (it && customAmountPaidText.isBlank()) {
                                        customAmountPaidText = netPayable.toString()
                                    }
                                },
                                modifier = Modifier.testTag("fee_partial_payment_checkbox")
                            )
                            Text(
                                text = "Partial Payment (enter less than payable; balance stays due on cells)",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (partialPaymentCustomEnabled) {
                            GlassTextField(
                                value = customAmountPaidText,
                                onValueChange = { customAmountPaidText = it.filter { ch -> ch.isDigit() } },
                                label = "Actual Amount Paid Now (Rs.) *",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.testTag("fee_partial_payment_amount_input")
                            )
                        }

                        Text("Payment Mode:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                        ) {
                            PaymentMode.entries.forEach { mode ->
                                GlassChip(
                                    label = mode.label,
                                    selected = paymentMode == mode,
                                    onClick = { paymentMode = mode },
                                    modifier = Modifier.testTag("fee_payment_mode_${mode.wireValue.lowercase()}")
                                )
                            }
                        }

                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val tight = AdaptiveLayoutRules.isTightLayout(maxWidth, LocalDensity.current.fontScale)
                            if (tight) {
                                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                                    if (paymentMode != PaymentMode.CASH) {
                                        GlassTextField(
                                            value = paymentModeRef,
                                            onValueChange = { paymentModeRef = it },
                                            label = "${paymentMode.label} Ref / Cheque No."
                                        )
                                    }
                                    GlassTextField(
                                        value = receiptNote,
                                        onValueChange = { receiptNote = it },
                                        label = "Receipt Note (optional)"
                                    )
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                                    if (paymentMode != PaymentMode.CASH) {
                                        Box(modifier = Modifier.weight(1f)) {
                                            GlassTextField(
                                                value = paymentModeRef,
                                                onValueChange = { paymentModeRef = it },
                                                label = "${paymentMode.label} Ref / Cheque No."
                                            )
                                        }
                                    }
                                    Box(modifier = Modifier.weight(1.2f)) {
                                        GlassTextField(
                                            value = receiptNote,
                                            onValueChange = { receiptNote = it },
                                            label = "Receipt Note (optional)"
                                        )
                                    }
                                }
                            }
                        }

                        if (draftResult?.validationError != null && (tickedCellKeys.isNotEmpty() || selectedOptionalItems.isNotEmpty() || customCharges.isNotEmpty())) {
                            Text(
                                text = draftResult.validationError,
                                color = colors.negativeAmount,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (belowZeroWarnings.isNotEmpty()) {
                            GlassSurface(
                                tintOverride = colors.negativeAmountContainer,
                                borderOverride = BorderStroke(1.dp, colors.negativeAmount.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(radii.md),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("fee_below_zero_stock_warning")
                            ) {
                                Column(
                                    modifier = Modifier.padding(spacing.sm),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                                    ) {
                                        Icon(
                                            Icons.Default.Warning,
                                            contentDescription = "Low stock warning",
                                            tint = colors.negativeAmount,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Low Stock Warning (Below Zero)",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.negativeAmount
                                        )
                                    }
                                    belowZeroWarnings.forEach { w ->
                                        Text(
                                            text = "• ${w.itemName}: Available ${w.availableStock}, Selling ${w.requestedQty} (Projected: ${w.projectedStock})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textPrimary
                                        )
                                    }
                                    if (uiState.isAdmin) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.clickable { allowBelowZeroStockOverride = !allowBelowZeroStockOverride }
                                        ) {
                                            Checkbox(
                                                checked = allowBelowZeroStockOverride,
                                                onCheckedChange = { allowBelowZeroStockOverride = it },
                                                modifier = Modifier.testTag("fee_stock_override_checkbox")
                                            )
                                            Text(
                                                text = "Admin Override: Allow selling below zero stock",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = "Reduce quantity, add Stock In, or ask an Admin to override.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.negativeAmount
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 6. Student Account Receipts History (Issued & Cancelled)
                item {
                    val issuedReceipts = remember(account.receipts) {
                        account.receipts.filter { !it.isCancelled }
                    }
                    val cancelledReceipts = remember(account.receipts) {
                        account.receipts.filter { it.isCancelled }
                    }
                    val allStudentReceipts = remember(account.receipts) {
                        account.receipts.sortedByDescending { it.issuedAtMs }
                    }

                    GlassCard(intensity = GlassIntensity.Regular) {
                        AdaptiveTitleText(
                            text = "Student Receipts History (${issuedReceipts.size} Issued, ${cancelledReceipts.size} Cancelled)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2
                        )
                        Text(
                            text = "Receipts are never deleted or edited. If a correction is needed, cancel with a mandatory reason and issue a new receipt.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )

                        if (allStudentReceipts.isEmpty()) {
                            EmptyState(
                                title = "No Receipts Yet",
                                message = "No receipts issued for ${currentStudent.name} in session $session.",
                                icon = Icons.Default.ReceiptLong
                            )
                        } else {
                            allStudentReceipts.forEach { rcp ->
                                val isCancelled = rcp.status == FeeReceiptStatus.CANCELLED
                                GlassSurface(
                                    shape = RoundedCornerShape(radii.md),
                                    intensity = GlassIntensity.Subtle,
                                    tintOverride = if (isCancelled) colors.negativeAmountContainer else null,
                                    borderOverride = if (isCancelled) BorderStroke(1.dp, colors.negativeAmount.copy(alpha = 0.4f)) else null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("fee_receipt_card_${rcp.receiptNumber}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(spacing.md),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${rcp.receiptNumber} • ${rcp.receiptDateIso}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                textDecoration = if (isCancelled) TextDecoration.LineThrough else null,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(radii.pill),
                                                color = if (isCancelled) colors.negativeAmount else colors.positiveAmount
                                            ) {
                                                Text(
                                                    text = if (isCancelled) {
                                                        "CANCELLED"
                                                    } else {
                                                        "Rs. ${rcp.amountPaid} (${rcp.paymentMode.label})"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = spacing.sm, vertical = 3.dp)
                                                )
                                            }
                                        }

                                        Text(
                                            text = rcp.lineItems.joinToString(", ") {
                                                "${it.title}: Rs.${it.paidAllocated}"
                                            },
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        if (rcp.concessionAmount > 0) {
                                            Text(
                                                text = "Concession: Rs. ${rcp.concessionAmount} (${rcp.concessionRemark}) by ${rcp.concessionGivenByName}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.positiveAmount
                                            )
                                        }
                                        Text(
                                            text = "Received by: ${rcp.receivedByName}" +
                                                if (rcp.balanceDueOnReceipt > 0) {
                                                    " • Balance remaining on items: Rs. ${rcp.balanceDueOnReceipt}"
                                                } else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary
                                        )
                                        if (isCancelled) {
                                            Text(
                                                text = "Cancelled by ${rcp.cancelledByName} • Reason: ${rcp.cancelReason}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.negativeAmount
                                            )
                                        }

                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                            verticalArrangement = Arrangement.spacedBy(spacing.xs)
                                        ) {
                                            AssistChip(
                                                onClick = { onGenerateFeeReceiptPdf(rcp) },
                                                label = { Text("A5 Receipt PDF") },
                                                leadingIcon = {
                                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                                },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("fee_receipt_pdf_${rcp.receiptNumber}")
                                            )
                                            if (!isCancelled) {
                                                AssistChip(
                                                    onClick = {
                                                        val msg = FeeReportsAndQueueEngine.fillMessageTemplate(
                                                            template = structure.messageTemplates.feeReceiptTemplate,
                                                            guardianName = rcp.fatherName.ifBlank { currentStudent.fatherName.ifBlank { currentStudent.motherName } },
                                                            studentName = rcp.studentName,
                                                            classSection = "${rcp.className}-${rcp.section}",
                                                            amountRs = rcp.amountPaid,
                                                            monthsText = rcp.paidMonthsSummary(),
                                                            schoolName = uiState.activeSchool.name
                                                        )
                                                        when (val norm = PhoneNormalizer.normalizeIndianMobile(
                                                            currentStudent.mobile.ifBlank { currentStudent.secondMobile }
                                                        )) {
                                                            is PhoneValidationResult.Invalid -> onEmitMessage(norm.reason)
                                                            is PhoneValidationResult.Valid -> {
                                                                val url = PhoneNormalizer.buildWaMeLink(norm.waMeDigits, msg)
                                                                runCatching {
                                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                                                }
                                                                pendingWhatsAppSentPrompt = Triple(norm.e164WithPlus, FeeMessageType.FEE_RECEIPT, msg)
                                                            }
                                                        }
                                                    },
                                                    label = { Text("WhatsApp Receipt") },
                                                    leadingIcon = {
                                                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    },
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                )
                                            }
                                            if (!isCancelled && canEditFees) {
                                                AssistChip(
                                                    onClick = { cancelingReceiptTarget = rcp },
                                                    label = { Text("Cancel Receipt") },
                                                    leadingIcon = {
                                                        Icon(
                                                            Icons.Default.Cancel,
                                                            contentDescription = null,
                                                            tint = colors.negativeAmount,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    },
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("fee_cancel_receipt_${rcp.receiptNumber}")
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

        // Sticky Glass Action Bar for Collect Fees checkout
        if (currentStudent != null && account != null && canEditFees) {
            val isDraftValid = draftResult != null &&
                draftResult.validationError == null &&
                draftResult.draftLines.isNotEmpty()
            val stockGatePassed = belowZeroWarnings.isEmpty() || (uiState.isAdmin && allowBelowZeroStockOverride)
            val approvalOk = !((draftResult?.requiresAdminApprovalForConcession == true) && !(uiState.isAdmin && adminApprovalConfirmed))

            StickyGlassActionBar(
                summaryText = if (isDraftValid) {
                    if (concAmt > 0) "Net Payable (Conc. Rs. $concAmt)" else "Net Payable (${draftResult!!.draftLines.size} items)"
                } else {
                    "Tick fee items above to collect"
                },
                summaryValue = "Rs. $netPayable"
            ) {
                GlassButton(
                    text = "Save & Issue Receipt (Rs. $paidAmt)",
                    leadingIcon = Icons.Default.ReceiptLong,
                    enabled = isDraftValid && stockGatePassed && approvalOk,
                    onClick = {
                        val draft = draftResult ?: return@GlassButton
                        val adminUid = if (draft.requiresAdminApprovalForConcession && uiState.isAdmin && adminApprovalConfirmed) {
                            uiState.currentMember?.uid ?: currentUserId
                        } else ""
                        val combinedNote = listOfNotNull(
                            paymentModeRef.trim().takeIf { it.isNotBlank() }?.let { "Ref: $it" },
                            receiptNote.trim().takeIf { it.isNotBlank() }
                        ).joinToString(" | ")
                        val concScope = if (concessionTargetLineId.isBlank()) {
                            ConcessionScope.WHOLE_RECEIPT
                        } else {
                            ConcessionScope.SINGLE_LINE
                        }
                        onIssueFeeReceipt(
                            currentStudent,
                            draft,
                            concessionMode,
                            concScope,
                            concessionTargetLineId,
                            concessionInputText.toDoubleOrNull() ?: 0.0,
                            concessionRemark,
                            concessionGivenByName,
                            adminUid,
                            concessionApprovedByAdminName,
                            paymentMode,
                            combinedNote,
                            customCharges.toList()
                        ) { ok, err, issuedReceipt ->
                            if (ok && issuedReceipt != null) {
                                tickedCellKeys.clear()
                                selectedOptionalItems.clear()
                                customCharges.clear()
                                concessionMode = ConcessionMode.NONE
                                concessionInputText = ""
                                concessionRemark = ""
                                partialPaymentCustomEnabled = false
                                customAmountPaidText = ""
                                paymentModeRef = ""
                                receiptNote = ""
                                onGenerateFeeReceiptPdf(issuedReceipt)
                            } else if (!err.isNullOrBlank()) {
                                onEmitMessage(err)
                            }
                        }
                    },
                    variant = GlassButtonVariant.Primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("fee_issue_receipt_button")
                )
            }
        }
    }

    // Cancel Receipt Mandatory Reason Dialog
    if (cancelingReceiptTarget != null) {
        val target = cancelingReceiptTarget!!
        var reason by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }

        GlassDialog(
            onDismissRequest = { cancelingReceiptTarget = null },
            title = "Cancel Receipt ${target.receiptNumber}",
            confirmLabel = "Confirm Cancel",
            dismissLabel = "Keep Receipt",
            isDestructiveConfirm = true,
            confirmTestTag = "fee_cancel_confirm_button",
            onConfirm = {
                onCancelFeeReceipt(target, reason) { ok, e ->
                    if (ok) cancelingReceiptTarget = null else err = e
                }
            }
        ) {
            if (!err.isNullOrBlank()) {
                Text(err!!, color = colors.negativeAmount, style = MaterialTheme.typography.bodySmall)
            }
            Text(
                text = "Receipt ${target.receiptNumber} (Rs. ${target.amountPaid}) will stay visible as CANCELLED in the register and audit log, and its fee cells will become DUE again so you can issue a corrected receipt.",
                style = MaterialTheme.typography.bodySmall
            )
            GlassTextField(
                value = reason,
                onValueChange = { reason = it },
                label = "Mandatory Reason for Cancellation *",
                placeholder = "e.g., Wrong month ticked / Cheque bounced",
                modifier = Modifier.testTag("fee_cancel_reason_input")
            )
        }
    }

    // Post-WhatsApp "Sent?" Confirmation Dialog
    if (pendingWhatsAppSentPrompt != null && currentStudent != null) {
        val (e164, msgType, msgBody) = pendingWhatsAppSentPrompt!!
        val stuDocId = uiState.studentDocIdFor(currentStudent.id)
        val guardian = currentStudent.fatherName.ifBlank { currentStudent.motherName }.ifBlank { "Guardian" }
        GlassDialog(
            onDismissRequest = { pendingWhatsAppSentPrompt = null },
            title = "Sent on WhatsApp?",
            confirmLabel = "Yes, Mark Sent",
            dismissLabel = "Not Sent",
            onConfirm = {
                if (stuDocId.isNotBlank()) {
                    onMarkFeeQueueMessageSent(
                        schoolDocId,
                        stuDocId,
                        currentStudent.name,
                        currentStudent.className,
                        currentStudent.section,
                        guardian,
                        e164,
                        msgType,
                        "${msgType.wireValue}_${Phase6DateUtils.todayIso()}",
                        msgBody
                    )
                }
                pendingWhatsAppSentPrompt = null
            }
        ) {
            Text(
                "Did you send the ${msgType.label} message to ${currentStudent.name}'s guardian ($e164)? Tap 'Yes, Mark Sent' to record the date and time.",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun FeeGridTickableCell(
    cell: StudentFeeGridCell?,
    isTicked: Boolean,
    enabled: Boolean,
    showLabelPrefix: String? = null,
    onToggle: (StudentFeeGridCell) -> Unit
) {
    val colors = AppTheme.colors
    val radii = AppTheme.radii
    if (cell == null) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            shape = RoundedCornerShape(radii.sm),
            color = colors.solidSubtleSurface.copy(alpha = 0.4f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("—", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
            }
        }
        return
    }

    val isPaid = cell.state == FeeCellState.PAID
    val isPartlyPaid = cell.state == FeeCellState.PARTLY_PAID
    val canTick = enabled && cell.isTickable && !isPaid

    val bgColor = when {
        isPaid -> colors.positiveAmountContainer
        isTicked -> MaterialTheme.colorScheme.primaryContainer
        isPartlyPaid -> colors.warningMoneyDueContainer
        else -> colors.solidSurface
    }
    val borderColor = when {
        isPaid -> colors.positiveAmount.copy(alpha = 0.65f)
        isTicked -> colors.primaryAccent
        isPartlyPaid -> colors.warningMoneyDue.copy(alpha = 0.65f)
        else -> colors.solidBorder
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(radii.sm))
            .background(bgColor)
            .border(if (isTicked) 2.dp else 1.dp, borderColor, RoundedCornerShape(radii.sm))
            .clickable(enabled = canTick) { onToggle(cell) }
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("fee_grid_cell_${cell.cellKey}"),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (!showLabelPrefix.isNullOrBlank()) {
                    Text(
                        text = showLabelPrefix,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = if (isPaid) {
                        "Rs. ${cell.scheduledAmount}"
                    } else {
                        "Rs. ${cell.remainingDue}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        isPaid -> colors.positiveAmount
                        isPartlyPaid -> colors.warningMoneyDue
                        else -> colors.textPrimary
                    }
                )
                Text(
                    text = when (cell.state) {
                        FeeCellState.PAID -> "Paid"
                        FeeCellState.PARTLY_PAID -> "Partly (Paid ${cell.paidAmount})"
                        FeeCellState.DUE -> if (cell.overrideRemark.isNotBlank()) "Due*" else "Due"
                        FeeCellState.NOT_APPLICABLE -> "N/A"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = when (cell.state) {
                        FeeCellState.PAID -> colors.positiveAmount
                        FeeCellState.PARTLY_PAID -> colors.warningMoneyDue
                        else -> colors.textSecondary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isPaid) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = "Paid",
                    tint = colors.positiveAmount,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Checkbox(
                    checked = isTicked,
                    enabled = canTick,
                    onCheckedChange = null,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
