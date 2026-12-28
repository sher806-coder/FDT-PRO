package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.border
import coil.compose.AsyncImage
import com.example.domain.FdtCalculations
import com.example.model.AttachmentKind
import com.example.model.FdtFilters
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.FdtResult
import com.example.model.LabReportStatus
import com.example.model.OriginalHardCopyStatus
import com.example.model.OriginalPhysicalVisibilityStatus
import com.example.model.OriginalVerificationStatus
import com.example.model.OverallDocumentStatus
import com.example.model.RegisterDocVisibilityFilter
import com.example.model.SitePhotoAttachment
import com.example.model.SoftCopyVisibilityStatus
import com.example.model.FdtTestCategory
import com.example.ui.LabScanUiState
import com.example.ui.components.AttachmentPreviewDialog
import com.example.ui.components.CameraCaptureDialog
import com.example.ui.components.CategoryBadge
import com.example.ui.components.ConsultantApprovalBadge
import com.example.ui.components.DocumentControlStatusBadge
import com.example.ui.components.OriginalPhysicalStatusBadge
import com.example.ui.components.OverallDocStatusBadge
import com.example.ui.components.PendingDaysBadge
import com.example.ui.components.ReceiveOriginalReportDialog
import com.example.ui.components.ResultBadge
import com.example.ui.components.SitePhotoUtils
import com.example.ui.components.SoftCopyStatusBadge
import com.example.ui.components.UploadSoftCopyDialog
import com.example.ui.theme.DeepTestContainer
import com.example.ui.theme.DeepTestIndigo
import com.example.ui.theme.FailRed
import com.example.ui.theme.FailRedContainer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ManualAmber
import com.example.ui.theme.ManualAmberContainer
import com.example.ui.theme.Navy800
import com.example.ui.theme.PassGreen
import com.example.ui.theme.PassGreenContainer
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite

enum class RegisterSortField(val label: String) {
    SERIAL_DESC("Sl. No (Newest)"),
    SERIAL_ASC("Sl. No (Oldest)"),
    DATE_DESC("Testing Date"),
    PENDING_DAYS_DESC("Pending Days (High)"),
    PENDING_DAYS_ASC("Pending Days (Low)"),
    RECEIVING_DATE_DESC("Receiving Date (Latest)"),
    REF_ASC("Sender's Ref"),
    RESULT("PASS / FAIL")
}

@Composable
fun MasterRegisterScreen(
    project: FdtProject?,
    records: List<FdtRecord>,
    filters: FdtFilters,
    userId: String,
    currentUserName: String = "Engineer",
    availableEngineers: List<String> = emptyList(),
    labScanState: LabScanUiState = LabScanUiState.Idle,
    isBusy: Boolean = false,
    onUpdateFilters: ((FdtFilters) -> FdtFilters) -> Unit,
    onNewFdt: () -> Unit,
    onOpenRecordDetail: (FdtRecord) -> Unit = {},
    onEditFdt: (FdtRecord) -> Unit,
    onRetestFdt: (FdtRecord) -> Unit,
    onSoftDeleteFdt: (FdtRecord, String) -> Unit,
    onExportSinglePdf: (FdtRecord) -> Unit = {},
    onPrintSinglePdf: (FdtRecord) -> Unit = {},
    onScanWirEntry: () -> Unit = {},
    onScanLabReport: () -> Unit = {},
    onScanLabFile: (Uri, String, String?) -> Unit = { _, _, _ -> },
    onClearLabScan: () -> Unit = {},
    onSaveScannedLabReport: (
        targetRecord: FdtRecord,
        reportNumber: String?,
        status: LabReportStatus,
        reportDate: String?,
        fieldDensity: Double?,
        compactionPct: Double?,
        notes: String?,
        attachedDataUri: String?,
        mdd: Double?,
        omc: Double?,
        wetDensity: Double?,
        moistureContentPct: Double?,
        applyToRegister: Boolean
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onUploadSoftCopy: (FdtRecord, String, String, String, String?, String?, String?, String?) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onReceiveOriginalReport: (FdtRecord, String, String, String, String, String?, String?, String?) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onVerifyOriginalReport: (FdtRecord, OriginalVerificationStatus, String?) -> Unit = { _, _, _ -> },
    onExportFiltered: (String) -> Unit = {},
    onOpenTestRegister22: () -> Unit = {},
    onExport22ColRegister: (String) -> Unit = {},
    onAttachNoteSketch: (FdtRecord, String, String, AttachmentKind) -> Unit = { _, _, _, _ -> },
    onRemoveAttachment: (FdtRecord, String) -> Unit = { _, _ -> }
) {
    if (project == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Select or create a project first to view its FDT Master Register.")
        }
        return
    }

    val context = LocalContext.current
    val role = project.roleFor(userId)
    var isTableMode by remember { mutableStateOf(false) }
    var sortField by remember { mutableStateOf(RegisterSortField.SERIAL_DESC) }
    var currentPage by remember { mutableIntStateOf(0) }
    val pageSize = 20
    val expandedMap = remember { mutableStateMapOf<String, Boolean>() }
    var pendingDeleteTarget by remember { mutableStateOf<FdtRecord?>(null) }
    var deleteReason by remember { mutableStateOf("") }
    var attachTargetRecord by remember { mutableStateOf<FdtRecord?>(null) }
    var galleryTargetRecord by remember { mutableStateOf<FdtRecord?>(null) }
    var labPdfTargetRecordId by remember { mutableStateOf<String?>(null) }
    var showInlineLabScanDialog by remember { mutableStateOf(false) }
    var previewAttachment by remember { mutableStateOf<Pair<FdtRecord, SitePhotoAttachment>?>(null) }
    var showExportMenu by remember { mutableStateOf(false) }
    var showActionsMenu by remember { mutableStateOf(false) }
    var showFiltersPanel by remember { mutableStateOf(false) }
    var softCopyTargetRecord by remember { mutableStateOf<FdtRecord?>(null) }
    var receiveOrigTargetRecord by remember { mutableStateOf<FdtRecord?>(null) }
    var verifyOrigTargetRecord by remember { mutableStateOf<FdtRecord?>(null) }

    val labPdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val targetId = labPdfTargetRecordId
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "application/pdf"
            showInlineLabScanDialog = true
            onScanLabFile(uri, mime, targetId)
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val rec = galleryTargetRecord
        galleryTargetRecord = null
        if (uri != null && rec != null) {
            val encoded = SitePhotoUtils.compressUriToDataUri(
                context = context,
                uri = uri,
                kind = AttachmentKind.HANDWRITTEN_NOTE,
                enhanceContrast = true
            )
            if (encoded != null) {
                onAttachNoteSketch(rec, encoded, AttachmentKind.HANDWRITTEN_NOTE.badgeLabel, AttachmentKind.HANDWRITTEN_NOTE)
            }
        }
    }

    val sorted = remember(records, sortField) {
        when (sortField) {
            RegisterSortField.SERIAL_DESC -> records.sortedByDescending { it.serialNumber }
            RegisterSortField.SERIAL_ASC -> records.sortedBy { it.serialNumber }
            RegisterSortField.DATE_DESC -> records.sortedByDescending { it.testingDate }
            RegisterSortField.PENDING_DAYS_DESC -> records.sortedByDescending { FdtCalculations.computePendingDays(it) }
            RegisterSortField.PENDING_DAYS_ASC -> records.sortedBy { FdtCalculations.computePendingDays(it) }
            RegisterSortField.RECEIVING_DATE_DESC -> records.sortedByDescending { FdtCalculations.latestReceivingDateMillis(it) }
            RegisterSortField.REF_ASC -> records.sortedBy { it.senderRefNumber }
            RegisterSortField.RESULT -> records.sortedBy { it.overallResult }
        }
    }
    val totalPages = ((sorted.size + pageSize - 1) / pageSize).coerceAtLeast(1)
    val safePage = currentPage.coerceIn(0, totalPages - 1)
    val pageRecords = sorted.drop(safePage * pageSize).take(pageSize)

    Column(modifier = Modifier.fillMaxSize()) {
        // 3-Logo Project Register Header Banner (Module 2 & Mockup Panel 2)
        Surface(
            color = Navy800.copy(alpha = 0.06f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                val empLogo = project.resolvedEmployerLogo()
                val consLogo = project.resolvedConsultantLogo()
                val contLogo = project.resolvedContractorLogo()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "Client" to empLogo,
                            "Consultant" to consLogo,
                            "Contractor" to contLogo
                        ).forEach { (roleLabel, uriStr) ->
                            if (!uriStr.isNullOrBlank()) {
                                AsyncImage(
                                    model = uriStr,
                                    contentDescription = "$roleLabel Logo",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(PureWhite)
                                )
                            }
                        }
                    }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp)
                        ) {
                            Text(
                                text = project.projectName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${project.contractNumber} • ${sorted.size} FDT ref(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showActionsMenu = true },
                                modifier = Modifier.testTag("register_actions_menu_btn")
                            ) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Register Actions")
                            }
                            DropdownMenu(
                                expanded = showActionsMenu,
                                onDismissRequest = { showActionsMenu = false }
                            ) {
                                if (role.canEditFdt) {
                                    DropdownMenuItem(
                                        text = { Text("New FDT Entry") },
                                        leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                                        onClick = {
                                            showActionsMenu = false
                                            onNewFdt()
                                        },
                                        modifier = Modifier.testTag("register_new_entry_action_btn")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Scan WIR Entry") },
                                        leadingIcon = { Icon(Icons.Default.DocumentScanner, contentDescription = null) },
                                        onClick = {
                                            showActionsMenu = false
                                            onScanWirEntry()
                                        },
                                        modifier = Modifier.testTag("register_scan_wir_action_btn")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Scan Lab Report") },
                                        leadingIcon = { Icon(Icons.Default.Science, contentDescription = null) },
                                        onClick = {
                                            showActionsMenu = false
                                            onScanLabReport()
                                        },
                                        modifier = Modifier.testTag("register_scan_report_action_btn")
                                    )
                                    HorizontalDivider()
                                }
                                DropdownMenuItem(
                                    text = { Text("Open 33-Col Matrix") },
                                    leadingIcon = { Icon(Icons.Default.TableChart, contentDescription = null) },
                                    onClick = {
                                        showActionsMenu = false
                                        onOpenTestRegister22()
                                    },
                                    modifier = Modifier.testTag("register_open_22col_btn")
                                )
                                DropdownMenuItem(
                                    text = { Text("Export Options…") },
                                    leadingIcon = { Icon(Icons.Default.FileDownload, contentDescription = null) },
                                    onClick = {
                                        showActionsMenu = false
                                        showExportMenu = true
                                    },
                                    modifier = Modifier.testTag("register_export_menu_btn")
                                )
                            }
                            DropdownMenu(expanded = showExportMenu, onDismissRequest = { showExportMenu = false }) {
                                listOf(
                                    "PDF" to "Export PDF (+ Doc Receiving Status)",
                                    "XLSX" to "Export Excel (.xlsx + Doc Status)",
                                    "DOCX" to "Export Word (.docx + Doc Status)",
                                    "CSV" to "Export CSV (19-Col Summary)"
                                )
                                    .forEach { (fmt, label) ->
                                        DropdownMenuItem(
                                            text = { Text(label) },
                                            onClick = {
                                                showExportMenu = false
                                                onExportFiltered(fmt)
                                            }
                                        )
                                    }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Full Doc Control Register (.xlsx)") },
                                    onClick = {
                                        showExportMenu = false
                                        onExport22ColRegister("XLSX")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Full Doc Control Register (.pdf)") },
                                    onClick = {
                                        showExportMenu = false
                                        onExport22ColRegister("PDF")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Full Doc Control Register (.csv)") },
                                    onClick = {
                                        showExportMenu = false
                                        onExport22ColRegister("CSV")
                                    }
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider()
            // Compact Search Bar, Filter Toggle & Card/Table View Toggle
            val activeFilterCount = listOf(
                filters.resultFilter != null,
                filters.docVisibilityFilter != RegisterDocVisibilityFilter.ALL_REPORTS,
                !filters.laboratoryFilter.isNullOrBlank(),
                !filters.testedByFilter.isNullOrBlank(),
                filters.categoryFilter != null
            ).count { it }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = filters.searchQuery,
                        onValueChange = { q ->
                            currentPage = 0
                            onUpdateFilters { it.copy(searchQuery = q) }
                        },
                        placeholder = { Text("Search FDT, WIR, lab, chainage…", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                        trailingIcon = {
                            if (filters.searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        currentPage = 0
                                        onUpdateFilters { it.copy(searchQuery = "") }
                                    }
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("register_search_input")
                    )
                    OutlinedButton(
                        onClick = { showFiltersPanel = !showFiltersPanel },
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("register_filters_toggle_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FilterList,
                            contentDescription = "Filters",
                            modifier = Modifier.size(18.dp)
                        )
                        if (activeFilterCount > 0) {
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = activeFilterCount.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    IconButton(
                        onClick = { isTableMode = !isTableMode },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("register_view_toggle_btn")
                    ) {
                        Icon(
                            imageVector = if (isTableMode) Icons.Default.ViewAgenda else Icons.Default.TableChart,
                            contentDescription = if (isTableMode) "Switch to Card View" else "Switch to Table View"
                        )
                    }
                }

                // Compact Live Document Receiving Status Summary Strip
                val totalRefsCount = sorted.size
                val softRecvCount = sorted.count { it.resolvedSoftCopyVisibility() == SoftCopyVisibilityStatus.RECEIVED }
                val origRecvCount = sorted.count {
                    it.resolvedOriginalVisibility() == OriginalPhysicalVisibilityStatus.ORIGINAL_RECEIVED
                }
                val origPendingCount = sorted.count {
                    it.resolvedOriginalVisibility() == OriginalPhysicalVisibilityStatus.ORIGINAL_PENDING ||
                        it.resolvedOriginalVisibility() == OriginalPhysicalVisibilityStatus.NOT_RECEIVED
                }
                val verifyPendCount = sorted.count {
                    it.resolvedOriginalVisibility() == OriginalPhysicalVisibilityStatus.RECEIVED_VERIFICATION_PENDING
                }
                val completeDocCount = sorted.count {
                    it.resolvedOverallDocumentStatus() == OverallDocumentStatus.COMPLETE
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("register_doc_status_summary_strip"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RegisterDocMiniPill("Refs: $totalRefsCount", Navy800, MaterialTheme.colorScheme.surfaceVariant)
                    RegisterDocMiniPill("Soft: $softRecvCount", PassGreen, PassGreenContainer)
                    RegisterDocMiniPill("Orig: $origRecvCount", PassGreen, PassGreenContainer)
                    RegisterDocMiniPill("Orig Pend: $origPendingCount", ManualAmber, ManualAmberContainer)
                    RegisterDocMiniPill("Verify: $verifyPendCount", PrimaryBlue, PrimaryBlueContainer)
                    RegisterDocMiniPill("Complete: $completeDocCount", PassGreen, PassGreenContainer)
                }

                // Collapsible Filter Panel (Status, Doc Status, Lab, Engineer, Category, Sort, Apply/Clear)
                AnimatedVisibility(visible = showFiltersPanel) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("register_filters_panel")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                "Result Status",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(null to "All", FdtResult.PASS to "PASS", FdtResult.FAIL to "FAIL", FdtResult.PENDING to "PENDING").forEach { (res, label) ->
                                    FilterChip(
                                        selected = filters.resultFilter == res,
                                        onClick = {
                                            currentPage = 0
                                            onUpdateFilters { it.copy(resultFilter = res) }
                                        },
                                        label = { Text(label) }
                                    )
                                }
                                FilterChip(
                                    selected = filters.categoryFilter == FdtTestCategory.RETEST,
                                    onClick = {
                                        currentPage = 0
                                        onUpdateFilters {
                                            it.copy(categoryFilter = if (it.categoryFilter == FdtTestCategory.RETEST) null else FdtTestCategory.RETEST)
                                        }
                                    },
                                    label = { Text("Retests") }
                                )
                                FilterChip(
                                    selected = filters.categoryFilter == FdtTestCategory.DEEP_TEST,
                                    onClick = {
                                        currentPage = 0
                                        onUpdateFilters {
                                            it.copy(categoryFilter = if (it.categoryFilter == FdtTestCategory.DEEP_TEST) null else FdtTestCategory.DEEP_TEST)
                                        }
                                    },
                                    label = { Text("Deep Tests") }
                                )
                            }

                            Text(
                                "Document Receiving Status",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                RegisterDocVisibilityFilter.entries.forEach { docFilter ->
                                    FilterChip(
                                        selected = filters.docVisibilityFilter == docFilter,
                                        onClick = {
                                            currentPage = 0
                                            onUpdateFilters { it.copy(docVisibilityFilter = docFilter) }
                                        },
                                        label = { Text(docFilter.label) },
                                        modifier = Modifier.testTag("register_doc_filter_${docFilter.name}")
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = filters.laboratoryFilter.orEmpty(),
                                onValueChange = { lab ->
                                    currentPage = 0
                                    onUpdateFilters { it.copy(laboratoryFilter = lab.ifBlank { null }) }
                                },
                                label = { Text("Laboratory Name") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("register_lab_filter_input")
                            )

                            if (availableEngineers.isNotEmpty() || !filters.testedByFilter.isNullOrBlank()) {
                                Text(
                                    "Tested By Engineer",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                @OptIn(ExperimentalLayoutApi::class)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilterChip(
                                        selected = filters.testedByFilter.isNullOrBlank(),
                                        onClick = {
                                            currentPage = 0
                                            onUpdateFilters { it.copy(testedByFilter = null) }
                                        },
                                        label = { Text("All Engineers") },
                                        modifier = Modifier.testTag("register_engineer_filter_all")
                                    )
                                    availableEngineers.forEach { engineer ->
                                        val isSel = filters.testedByFilter.equals(engineer, ignoreCase = true)
                                        FilterChip(
                                            selected = isSel,
                                            onClick = {
                                                currentPage = 0
                                                onUpdateFilters {
                                                    it.copy(testedByFilter = if (isSel) null else engineer)
                                                }
                                            },
                                            label = { Text(engineer, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            modifier = Modifier.testTag("register_engineer_filter_${engineer.lowercase().replace(" ", "_")}")
                                        )
                                    }
                                }
                            }

                            Text(
                                "Sort Order",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                RegisterSortField.entries.forEach { sf ->
                                    FilterChip(
                                        selected = sortField == sf,
                                        onClick = { sortField = sf },
                                        label = { Text(sf.label) },
                                        modifier = Modifier.testTag("register_sort_${sf.name}")
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        currentPage = 0
                                        onUpdateFilters {
                                            it.copy(
                                                resultFilter = null,
                                                docVisibilityFilter = RegisterDocVisibilityFilter.ALL_REPORTS,
                                                laboratoryFilter = null,
                                                testedByFilter = null,
                                                categoryFilter = null
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("register_clear_filters_btn")
                                ) {
                                    Text("Clear Filters")
                                }
                                Button(
                                    onClick = { showFiltersPanel = false },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("register_apply_filters_btn")
                                ) {
                                    Text("Apply Filters")
                                }
                            }
                        }
                    }
                }
            }
        HorizontalDivider()

        if (pageRecords.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    "No FDT register entries match your search.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else if (isTableMode) {
            // Faithful 19-Column Summary of FDT Test Location Register Table (exact parity with PDF export)
            val hScroll = rememberScrollState()
            val pageBaseSerials = remember(sorted, safePage) {
                val priorRowsCount = sorted.take(safePage * pageSize).sumOf { it.spots.size.coerceAtLeast(1) }
                var cursor = priorRowsCount + 1
                pageRecords.map { rec ->
                    val startNo = cursor
                    cursor += rec.spots.size.coerceAtLeast(1)
                    startNo
                }
            }
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(hScroll)
                    .testTag("register_table_list"),
                contentPadding = PaddingValues(12.dp)
            ) {
                item {
                    RegisterTableHeader()
                }
                items(pageRecords.indices.toList(), key = { idx -> pageRecords[idx].id }) { idx ->
                    val rec = pageRecords[idx]
                    val expanded = expandedMap[rec.id] ?: true
                    RegisterTableParentAndChildren(
                        record = rec,
                        baseSerialNo = pageBaseSerials.getOrElse(idx) { 1 },
                        expanded = expanded,
                        onToggleExpand = { expandedMap[rec.id] = !expanded },
                        canEdit = role.canEditFdt,
                        canUploadSoftCopy = role.canUploadSoftCopy,
                        canReceiveOriginal = role.canReceiveOriginalReport,
                        canVerifyOriginal = role.canVerifyOriginalReport,
                        onOpenDetail = { onOpenRecordDetail(rec) },
                        onEdit = { onEditFdt(rec) },
                        onRetest = { onRetestFdt(rec) },
                        onAttachNoteSketch = { attachTargetRecord = rec },
                        onUploadSoftCopy = { softCopyTargetRecord = rec },
                        onReceiveOriginal = { receiveOrigTargetRecord = rec },
                        onVerifyOriginal = { verifyOrigTargetRecord = rec }
                    )
                }
            }
        } else {
            // Mobile-first Expandable Parent-Child Register Cards with Inline Document Receiving Status
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .testTag("register_card_list"),
                contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(pageRecords, key = { it.id }) { rec ->
                    val expanded = expandedMap[rec.id] ?: false
                    RegisterExpandableCard(
                        record = rec,
                        expanded = expanded,
                        canEdit = role.canEditFdt,
                        canAdmin = role.canAdminProject,
                        canUploadSoftCopy = role.canUploadSoftCopy,
                        canReceiveOriginal = role.canReceiveOriginalReport,
                        canVerifyOriginal = role.canVerifyOriginalReport,
                        canDeleteProtectedDocs = role.canDeleteProtectedDocs,
                        onToggleExpand = { expandedMap[rec.id] = !expanded },
                        onOpenDetail = { onOpenRecordDetail(rec) },
                        onEdit = { onEditFdt(rec) },
                        onRetest = { onRetestFdt(rec) },
                        onExportPdf = { onExportSinglePdf(rec) },
                        onPrintPdf = { onPrintSinglePdf(rec) },
                        onUploadLabPdf = {
                            labPdfTargetRecordId = rec.id
                            labPdfPicker.launch(arrayOf("application/pdf", "image/*"))
                        },
                        onUploadSoftCopy = { softCopyTargetRecord = rec },
                        onReceiveOriginal = { receiveOrigTargetRecord = rec },
                        onVerifyOriginal = { verifyOrigTargetRecord = rec },
                        onAttachNoteSketch = { attachTargetRecord = rec },
                        onPreviewAttachment = { att -> previewAttachment = rec to att },
                        onRemoveAttachment = { photoId -> onRemoveAttachment(rec, photoId) },
                        onRequestDelete = {
                            deleteReason = ""
                            pendingDeleteTarget = rec
                        }
                    )
                }
            }
        }

        // Pagination Bar
        HorizontalDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Showing ${pageRecords.size} of ${sorted.size} refs • Page ${safePage + 1}/$totalPages",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { if (safePage > 0) currentPage = safePage - 1 },
                    enabled = safePage > 0
                ) { Text("Prev") }
                OutlinedButton(
                    onClick = { if (safePage + 1 < totalPages) currentPage = safePage + 1 },
                    enabled = safePage + 1 < totalPages
                ) { Text("Next") }
            }
        }
    }

    if (pendingDeleteTarget != null) {
        val target = pendingDeleteTarget!!
        AlertDialog(
            onDismissRequest = { pendingDeleteTarget = null },
            title = { Text("Archive ${target.senderRefNumber}?") },
            text = {
                Column {
                    Text("Soft deletion preserves the record in the audit trail while removing it from active registers.")
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = deleteReason,
                        onValueChange = { deleteReason = it },
                        label = { Text("Reason for archiving") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSoftDeleteFdt(target, deleteReason)
                        pendingDeleteTarget = null
                    }
                ) { Text("Archive Record") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTarget = null }) { Text("Cancel") }
            }
        )
    }

    val targetForCam = attachTargetRecord
    if (targetForCam != null) {
        CameraCaptureDialog(
            initialKind = AttachmentKind.HANDWRITTEN_NOTE,
            allowKindSelection = true,
            targetRecordLabel = "Attach to ${targetForCam.senderRefNumber}",
            onDismiss = { attachTargetRecord = null },
            onPhotoCaptured = { dataUri, caption, kind ->
                attachTargetRecord = null
                onAttachNoteSketch(targetForCam, dataUri, caption, kind)
            },
            onPickFromGallery = {
                attachTargetRecord = null
                galleryTargetRecord = targetForCam
                galleryPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        )
    }

    val previewPair = previewAttachment
    if (previewPair != null) {
        AttachmentPreviewDialog(
            attachment = previewPair.second,
            recordRef = previewPair.first.senderRefNumber,
            onDismiss = { previewAttachment = null }
        )
    }

    if (showInlineLabScanDialog && labScanState !is LabScanUiState.Idle) {
        AlertDialog(
            onDismissRequest = {
                showInlineLabScanDialog = false
                labPdfTargetRecordId = null
                onClearLabScan()
            },
            title = { Text("Lab Test Report PDF (OCR)") },
            text = {
                Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    when (labScanState) {
                        is LabScanUiState.Idle -> Unit
                        is LabScanUiState.Loading -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Scanning '${labScanState.sourceLabel}' with Gemini AI...")
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        is LabScanUiState.Error -> Text(
                            text = labScanState.message,
                            color = MaterialTheme.colorScheme.error
                        )
                        is LabScanUiState.Preview -> ScannedLabReportReviewCard(
                            preview = labScanState,
                            records = records,
                            preferredTargetRecordId = labPdfTargetRecordId,
                            isBusy = isBusy,
                            onSave = { target, rptNo, st, dt, fd, comp, notes, mddVal, omcVal, wetVal, moistVal, applyReg ->
                                showInlineLabScanDialog = false
                                labPdfTargetRecordId = null
                                onSaveScannedLabReport(
                                    target,
                                    rptNo,
                                    st,
                                    dt,
                                    fd,
                                    comp,
                                    notes,
                                    labScanState.previewDataUri,
                                    mddVal,
                                    omcVal,
                                    wetVal,
                                    moistVal,
                                    applyReg
                                )
                            },
                            onDismiss = {
                                showInlineLabScanDialog = false
                                labPdfTargetRecordId = null
                                onClearLabScan()
                            }
                        )
                    }
                }
            },
            confirmButton = {
                if (labScanState is LabScanUiState.Error) {
                    TextButton(
                        onClick = {
                            showInlineLabScanDialog = false
                            labPdfTargetRecordId = null
                            onClearLabScan()
                        }
                    ) { Text("Close") }
                }
            }
        )
    }

    val targetSoft = softCopyTargetRecord
    if (targetSoft != null) {
        UploadSoftCopyDialog(
            record = targetSoft,
            onDismiss = { softCopyTargetRecord = null },
            onConfirmUpload = { dataUri, fileName, mimeType, receivedDate, labReportNo, labName, remarks ->
                softCopyTargetRecord = null
                onUploadSoftCopy(
                    targetSoft,
                    dataUri,
                    fileName,
                    mimeType,
                    receivedDate,
                    labReportNo,
                    labName,
                    remarks
                )
            }
        )
    }

    val targetOrig = receiveOrigTargetRecord
    if (targetOrig != null) {
        ReceiveOriginalReportDialog(
            record = targetOrig,
            defaultReceiverName = currentUserName,
            onDismiss = { receiveOrigTargetRecord = null },
            onConfirmedReceive = { scanUri, scanFileName, scanMimeType, receivedByName, labReportNo, labName, remarks ->
                receiveOrigTargetRecord = null
                onReceiveOriginalReport(
                    targetOrig,
                    scanUri,
                    scanFileName,
                    scanMimeType,
                    receivedByName,
                    labReportNo,
                    labName,
                    remarks
                )
            }
        )
    }

    val targetVerify = verifyOrigTargetRecord
    if (targetVerify != null) {
        var verifyRemarks by remember(targetVerify.id) {
            mutableStateOf(targetVerify.docControllerRemarks.orEmpty())
        }
        AlertDialog(
            onDismissRequest = { verifyOrigTargetRecord = null },
            title = { Text("Verify Original Report (${targetVerify.senderRefNumber})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Original received by ${targetVerify.originalReceivedBy ?: "-"} on ${targetVerify.originalReceivedDate ?: "-"}. Verify signed original document to archive this record.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = verifyRemarks,
                        onValueChange = { verifyRemarks = it },
                        label = { Text("Document Controller Remarks") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val r = verifyRemarks.trim().ifBlank { null }
                        verifyOrigTargetRecord = null
                        onVerifyOriginalReport(targetVerify, OriginalVerificationStatus.VERIFIED, r)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PassGreen, contentColor = PureWhite),
                    modifier = Modifier.testTag("register_confirm_verify_btn")
                ) {
                    Text("Verify & Archive")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            val r = verifyRemarks.trim().ifBlank { null }
                            verifyOrigTargetRecord = null
                            onVerifyOriginalReport(targetVerify, OriginalVerificationStatus.REJECTED, r)
                        }
                    ) {
                        Text("Reject / Re-Scan", color = FailRed)
                    }
                    TextButton(onClick = { verifyOrigTargetRecord = null }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RegisterExpandableCard(
    record: FdtRecord,
    expanded: Boolean,
    canEdit: Boolean,
    canAdmin: Boolean,
    canUploadSoftCopy: Boolean = canEdit,
    canReceiveOriginal: Boolean = canEdit,
    canVerifyOriginal: Boolean = canAdmin,
    canDeleteProtectedDocs: Boolean = canAdmin,
    onToggleExpand: () -> Unit,
    onOpenDetail: () -> Unit = {},
    onEdit: () -> Unit,
    onRetest: () -> Unit,
    onExportPdf: () -> Unit,
    onPrintPdf: () -> Unit,
    onUploadLabPdf: () -> Unit,
    onUploadSoftCopy: () -> Unit = {},
    onReceiveOriginal: () -> Unit = {},
    onVerifyOriginal: () -> Unit = {},
    onAttachNoteSketch: () -> Unit,
    onPreviewAttachment: (SitePhotoAttachment) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onRequestDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "#${record.serialNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = record.senderRefNumber,
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(8.dp))
                        CategoryBadge(record.testCategoryEnum)
                        record.materialSerialLabel?.takeIf { it.isNotBlank() }?.let { matSerial ->
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                color = PrimaryBlueContainer,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.testTag("register_material_serial_${record.senderRefNumber}")
                            ) {
                                Text(
                                    text = matSerial,
                                    color = PrimaryBlue,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (record.pendingSync) {
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                color = com.example.ui.theme.PendingOrangeContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "Pending Sync",
                                    color = com.example.ui.theme.PendingOrange,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    val softVis = record.resolvedSoftCopyVisibility()
                    val origVis = record.resolvedOriginalVisibility()
                    val overallDoc = record.resolvedOverallDocumentStatus()
                    val pendingDays = FdtCalculations.computePendingDays(record)

                    val std = record.resolvedTestingStandard()
                    val methodLabel = record.resolvedTestMethodLabel()
                    Text(
                        text = "${record.testingDate} • IR/WIR: ${record.wirNumber ?: "-"} • Std: ${std.code} ($methodLabel)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val cardChainage = FdtCalculations.formatFullChainageOrTrench(
                        chainageFrom = record.chainageFrom,
                        chainageTo = record.chainageTo,
                        fallbackLocation = record.resolvedLocation(),
                        trenchNo = record.spots.firstOrNull()?.trenchNo
                    )
                    Text(
                        text = "${record.roadStructure ?: "-"} | $cardChainage (${record.side ?: "-"})",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val qualityRptText = record.qualityTestReportRef?.takeIf { it.isNotBlank() }
                        ?: "Pending Quality Rpt"
                    Text(
                        text = "Layer: ${record.layerReference ?: "-"} (${record.layerRefNo ?: "-"}) • Thk: ${record.layerThicknessMm?.toInt() ?: "-"}mm • MDD: ${FdtCalculations.formatNumber(record.mdd)} • OMC: ${FdtCalculations.formatNumber(record.omc, 1)} • Quality Rpt: $qualityRptText",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SoftCopyStatusBadge(softVis)
                        OriginalPhysicalStatusBadge(origVis)
                        OverallDocStatusBadge(overallDoc)
                        PendingDaysBadge(pendingDays)
                        ConsultantApprovalBadge(record.consultantApprovalStatusEnum)
                    }
                    Spacer(Modifier.height(6.dp))
                    val docStage = record.resolvedDocControlStatus()
                    val verifiedMeta = listOfNotNull(
                        record.originalVerifiedBy?.takeIf { it.isNotBlank() },
                        record.originalVerifiedDate?.takeIf { it.isNotBlank() }
                    ).joinToString(" • ").takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("register_doc_receiving_panel_${record.senderRefNumber}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Document Receiving Status",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Navy800
                                )
                                Text(
                                    text = docStage.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PrimaryBlue
                                )
                            }
                            Text(
                                text = "FDT Rpt: ${record.resolvedFdtReportNumber()} • Lab Rpt: ${record.labReportNumber ?: "Pending"} • Lab: ${record.laboratoryName ?: "-"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Tested by: ${record.createdByName?.takeIf { it.isNotBlank() } ?: record.createdBy.ifBlank { "QA/QC Engineer" }}${record.modifiedByName?.takeIf { it.isNotBlank() && it != record.createdByName }?.let { " • Updated by: $it" }.orEmpty()}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Navy800
                            )
                            Text(
                                text = "Tested by: ${record.createdByName?.takeIf { it.isNotBlank() } ?: record.createdBy.ifBlank { "QA/QC Engineer" }}${record.modifiedByName?.takeIf { it.isNotBlank() && it != record.createdByName }?.let { " • Updated by: $it" }.orEmpty()}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Navy800
                            )
                            Text(
                                text = "Soft Copy: ${softVis.label} • Date: ${record.softCopyReceivedDate ?: "Pending"} • File: ${record.softCopyFileName ?: "-"}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Original Report: ${origVis.label} • Date: ${record.originalReceivedDate ?: "Pending"} • Received By: ${record.originalReceivedBy ?: "-"} • Scan: ${record.originalScanFileName ?: "-"}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Verification: ${record.originalVerificationStatusEnum.label}$verifiedMeta • Overall: ${overallDoc.fullDescription} (${pendingDays}d pending)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Doc Remarks: ${record.docControllerRemarks?.takeIf { it.isNotBlank() } ?: "-"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (canUploadSoftCopy || canReceiveOriginal || canVerifyOriginal) {
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (canUploadSoftCopy) {
                                OutlinedButton(
                                    onClick = onUploadSoftCopy,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("card_upload_soft_copy_${record.senderRefNumber}")
                                ) {
                                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (record.softCopyReceived) "Update Soft Copy" else "Upload Soft Copy", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            val origYes = record.originalHardCopyStatusEnum == OriginalHardCopyStatus.YES
                            if (canReceiveOriginal && !origYes) {
                                Button(
                                    onClick = onReceiveOriginal,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue, contentColor = PureWhite),
                                    modifier = Modifier.testTag("card_receive_original_${record.senderRefNumber}")
                                ) {
                                    Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Receive Original", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            if (canVerifyOriginal && origYes && record.originalVerificationStatusEnum != OriginalVerificationStatus.VERIFIED) {
                                Button(
                                    onClick = onVerifyOriginal,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PassGreen, contentColor = PureWhite),
                                    modifier = Modifier.testTag("card_verify_original_${record.senderRefNumber}")
                                ) {
                                    Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Verify Original", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            TextButton(
                                onClick = onOpenDetail,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("card_open_detail_${record.senderRefNumber}")
                            ) {
                                Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Details", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    ResultBadge(record.overallResultEnum)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${record.totalTestsDone}/${record.requiredTests} spots",
                        style = MaterialTheme.typography.labelSmall
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Collapse spots" else "Expand spots"
                    )
                }
            }

            if (expanded) {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))
                if (record.spots.isEmpty()) {
                    Text(
                        "No test spots recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        record.spots.forEachIndexed { idx, spot ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Spot ${idx + 1}: Ch ${spot.spotChainage.ifBlank { "-" }} (${spot.spotPosition})",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Text(
                                            text = "MDD: ${FdtCalculations.formatNumber(spot.mddOverride ?: record.mdd)} | OMC: ${FdtCalculations.formatNumber(spot.omcOverride ?: record.omc, 1)} | Comp: ${FdtCalculations.formatPercent(spot.compactionPct)}" +
                                                if (record.acceptanceThreshold != null) " (Min ${record.acceptanceThreshold}%)" else " (Manual)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (spot.trenchNo.isNotBlank() || spot.zone.isNotBlank() || spot.sheetNo.isNotBlank()) {
                                            Text(
                                                text = "Trench: ${spot.trenchNo.ifBlank { "-" }} | Zone: ${spot.zone.ifBlank { "-" }} | Sheet: ${spot.sheetNo.ifBlank { "-" }}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (spot.wetDensity != null || spot.sandWeightGrams != null || spot.moistureContentPct != null || spot.fieldDryDensity != null) {
                                            val sandTxt = spot.sandWeightGrams?.let { String.format(java.util.Locale.US, "%.0f", it) } ?: "-"
                                            Text(
                                                text = "Wet: ${FdtCalculations.formatNumber(spot.wetDensity, 3)} g/cc | Sand Wt: $sandTxt g | Moist: ${FdtCalculations.formatNumber(spot.moistureContentPct, 1)}% | Dry: ${FdtCalculations.formatNumber(spot.fieldDryDensity, 3)} g/cc",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (spot.remarks.isNotBlank()) {
                                            Text(spot.remarks, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    ResultBadge(spot.resultEnum)
                                }
                            }
                        }
                    }
                }

                if (record.sitePhotos.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Attachments: Photos, WIR, Lab & Notes (${record.sitePhotos.size}/20)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(record.sitePhotos, key = { it.photoId }) { photo ->
                            val kind = photo.attachmentKindEnum
                            val (bBg, bFg) = when (kind) {
                                AttachmentKind.SITE_PHOTO -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                                AttachmentKind.HANDWRITTEN_NOTE -> ManualAmberContainer to ManualAmber
                                AttachmentKind.TECHNICAL_SKETCH -> DeepTestContainer to DeepTestIndigo
                                AttachmentKind.WIR_FORM -> PrimaryBlueContainer to PrimaryBlue
                                AttachmentKind.LAB_REPORT -> PassGreenContainer to PassGreen
                                AttachmentKind.ORIGINAL_LAB_SCAN -> PrimaryBlueContainer to PrimaryBlue
                            }
                            val isProtectedLabDoc = kind == AttachmentKind.LAB_REPORT || kind == AttachmentKind.ORIGINAL_LAB_SCAN
                            val canRemoveThis = if (isProtectedLabDoc) canDeleteProtectedDocs else canEdit
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .width(152.dp)
                                    .clickable { onPreviewAttachment(photo) }
                            ) {
                                Column(modifier = Modifier.padding(6.dp)) {
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        AsyncImage(
                                            model = photo.dataUri,
                                            contentDescription = photo.caption.ifBlank { kind.label },
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(88.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                        )
                                        Surface(
                                            color = bBg,
                                            shape = RoundedCornerShape(5.dp),
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(4.dp)
                                        ) {
                                            Text(
                                                text = kind.badgeLabel,
                                                color = bFg,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                        if (canRemoveThis) {
                                            IconButton(
                                                onClick = { onRemoveAttachment(photo.photoId) },
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(32.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.65f), RoundedCornerShape(11.dp)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = "Remove attachment",
                                                        tint = PureWhite,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (photo.caption.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = photo.caption,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (photo.capturedByName.isNotBlank() || photo.capturedAtDisplay.isNotBlank()) {
                                        Text(
                                            text = "${photo.capturedByName} • ${photo.capturedAtDisplay}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!record.remarks.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Remarks: ${record.remarks}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val updatedTimeDisplay = record.updatedAt?.toDate()?.let {
                    java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(it)
                } ?: "Pending sync"
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Logged by: ${record.createdByName ?: record.createdBy} • Updated: $updatedTimeDisplay • Status: ${record.statusEnum.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    if (canEdit && record.sitePhotos.size < 20) {
                        TextButton(
                            onClick = onAttachNoteSketch,
                            modifier = Modifier.testTag("attach_note_sketch_${record.senderRefNumber}")
                        ) {
                            Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Note / Sketch")
                        }
                    }
                    if (canEdit) {
                        TextButton(
                            onClick = onUploadLabPdf,
                            modifier = Modifier.testTag("register_upload_lab_pdf_${record.senderRefNumber}")
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Lab PDF (OCR)")
                        }
                    }
                    TextButton(
                        onClick = onExportPdf,
                        modifier = Modifier.testTag("export_single_pdf_${record.senderRefNumber}")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF Report")
                    }
                    TextButton(
                        onClick = onPrintPdf,
                        modifier = Modifier.testTag("print_single_pdf_${record.senderRefNumber}")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Print")
                    }
                    if (canEdit) {
                        TextButton(onClick = onEdit) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit")
                        }
                    }
                    if (canEdit && record.overallResultEnum == FdtResult.FAIL) {
                        TextButton(onClick = onRetest) {
                            Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Create Retest")
                        }
                    }
                    if (canAdmin) {
                        TextButton(onClick = onRequestDelete) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Archive")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RegisterTableHeader() {
    Row(
        modifier = Modifier
            .background(Navy800, RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TableHeaderCell("S. No.", 52.dp)
        TableHeaderCell("Test No", 58.dp)
        TableHeaderCell("Testing Date", 90.dp)
        TableHeaderCell("ITR No:", 112.dp)
        TableHeaderCell("Request No:", 128.dp)
        TableHeaderCell("Location /Road No:", 148.dp)
        TableHeaderCell("Total Chainage/ Trial Trench No", 156.dp)
        TableHeaderCell("Zone", 76.dp)
        TableHeaderCell("Sheet No:", 86.dp)
        TableHeaderCell("Test spot Chainage", 104.dp)
        TableHeaderCell("Offset", 64.dp)
        TableHeaderCell("Layer", 86.dp)
        TableHeaderCell("MDD", 60.dp)
        TableHeaderCell("OMC", 58.dp)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Test Results",
                color = PureWhite,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .width(158.dp)
                    .padding(bottom = 2.dp)
            )
            HorizontalDivider(
                color = PureWhite.copy(alpha = 0.45f),
                modifier = Modifier.width(158.dp)
            )
            Row(modifier = Modifier.padding(top = 2.dp)) {
                TableHeaderCell("Dry Density", 78.dp)
                TableHeaderCell("Compaction", 80.dp)
            }
        }
        TableHeaderCell("SPEC. REQ.", 74.dp)
        TableHeaderCell("PASSED / FAILED", 96.dp)
        TableHeaderCell("Test Std / Method", 142.dp)
        TableHeaderCell("FDT Report No.", 116.dp)
        TableHeaderCell("Lab Report No.", 116.dp)
        TableHeaderCell("Laboratory Name", 132.dp)
        TableHeaderCell("Soft Copy Status", 104.dp)
        TableHeaderCell("Soft Copy Date", 98.dp)
        TableHeaderCell("Soft Copy File", 132.dp)
        TableHeaderCell("Original Hard Copy Status", 162.dp)
        TableHeaderCell("Original Received Date", 108.dp)
        TableHeaderCell("Received By", 122.dp)
        TableHeaderCell("Original Scan File", 132.dp)
        TableHeaderCell("Doc Verification Status", 132.dp)
        TableHeaderCell("Verified By / Date", 142.dp)
        TableHeaderCell("Overall Doc Status", 140.dp)
        TableHeaderCell("Doc Control Stage", 156.dp)
        TableHeaderCell("Pending Days", 84.dp)
        TableHeaderCell("Doc Controller Remarks", 168.dp)
        TableHeaderCell("Remarks & Actions", 250.dp)
    }
}

@Composable
private fun RegisterTableParentAndChildren(
    record: FdtRecord,
    baseSerialNo: Int,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    canEdit: Boolean,
    canUploadSoftCopy: Boolean = canEdit,
    canReceiveOriginal: Boolean = canEdit,
    canVerifyOriginal: Boolean = false,
    onOpenDetail: () -> Unit = {},
    onEdit: () -> Unit,
    onRetest: () -> Unit,
    onAttachNoteSketch: () -> Unit,
    onUploadSoftCopy: () -> Unit = {},
    onReceiveOriginal: () -> Unit = {},
    onVerifyOriginal: () -> Unit = {}
) {
    val spots = if (record.spots.isEmpty()) listOf(com.example.model.FdtTestSpot()) else record.spots
    val visibleSpots = if (expanded) spots else listOf(spots.first())

    val specReqStr = record.acceptanceThreshold?.let { "${kotlin.math.round(it).toInt()}%" } ?: "95%"
    val testingDateDot = FdtCalculations.formatRegisterDateDot(record.testingDate)
    val itrNo = record.wirNumber?.takeIf { it.isNotBlank() } ?: "-"
    val reqNo = record.senderRefNumber.ifBlank { "-" }
    val roadLoc = record.roadStructure?.takeIf { it.isNotBlank() }
        ?: record.resolvedLocation().takeIf { it != "-" }
        ?: "-"
    val defaultZone = record.packageName?.takeIf { it.isNotBlank() } ?: "-"
    val defaultSheet = record.layerRefNo?.takeIf { it.isNotBlank() } ?: "-"
    val defaultLayer = record.layerReference?.takeIf { it.isNotBlank() } ?: "-"
    val testStdMethod = "${record.resolvedTestingStandard().code} • ${record.resolvedTestMethodLabel()}"
    val fdtRptNo = record.resolvedFdtReportNumber().ifBlank { "-" }
    val labRptNo = record.labReportNumber?.takeIf { it.isNotBlank() } ?: "-"
    val labName = record.laboratoryName?.takeIf { it.isNotBlank() } ?: "-"
    val softVisibility = record.resolvedSoftCopyVisibility()
    val softDate = record.softCopyReceivedDate?.takeIf { it.isNotBlank() } ?: "-"
    val softFile = record.softCopyFileName?.takeIf { it.isNotBlank() } ?: "-"
    val origVisibility = record.resolvedOriginalVisibility()
    val origDate = record.originalReceivedDate?.takeIf { it.isNotBlank() } ?: "-"
    val receivedBy = record.originalReceivedBy?.takeIf { it.isNotBlank() } ?: "-"
    val origScanFile = record.originalScanFileName?.takeIf { it.isNotBlank() } ?: "-"
    val verifLabel = record.originalVerificationStatusEnum.label
    val verifiedByDate = listOfNotNull(
        record.originalVerifiedBy?.takeIf { it.isNotBlank() },
        record.originalVerifiedDate?.takeIf { it.isNotBlank() }
    ).joinToString(" • ").ifBlank { "-" }
    val overallDoc = record.resolvedOverallDocumentStatus()
    val docStageLabel = record.resolvedDocControlStatus().label
    val docRemarks = record.docControllerRemarks?.takeIf { it.isNotBlank() } ?: "-"
    val pendingDays = FdtCalculations.computePendingDays(record)

    Column {
        visibleSpots.forEachIndexed { idx, spot ->
            val first = idx == 0
            val effDry = spot.fieldDryDensity
                ?: FdtCalculations.calculateDryDensity(spot.wetDensity, spot.moistureContentPct)
            val effMdd = spot.mddOverride ?: record.mdd
            val effOmc = spot.omcOverride ?: record.omc
            val effComp = FdtCalculations.validPositiveDoubleOrNull(spot.compactionPct)
                ?: FdtCalculations.calculateCompactionPct(effDry, effMdd)
            val compRounded = effComp?.let { kotlin.math.round(it).toInt() } ?: 0
            val resolvedSpotResult = if (effComp == null && !spot.manualAssessed && spot.resultEnum == FdtResult.FAIL) {
                FdtResult.PENDING
            } else {
                spot.resultEnum
            }
            val isZeroOrPending = effComp == null || effComp <= 0.0 ||
                resolvedSpotResult == FdtResult.PENDING || resolvedSpotResult == FdtResult.CANCELLED
            val isFail = resolvedSpotResult == FdtResult.FAIL
            val isCompactionRed = isFail || compRounded == 0
            val dryStr = if (effDry != null && effDry > 0.0 && !isZeroOrPending) {
                String.format(java.util.Locale.US, "%.2f", effDry)
            } else ""
            val passedFailedStr = when {
                isFail -> "FAIL"
                resolvedSpotResult == FdtResult.PASS && compRounded > 0 -> "Passed"
                else -> ""
            }
            val spotRemarks = listOfNotNull(
                spot.remarks.takeIf { it.isNotBlank() },
                record.remarks?.takeIf { it.isNotBlank() && it != spot.remarks },
                record.docControllerRemarks?.takeIf { it.isNotBlank() }?.let { "Doc: $it" }
            ).joinToString(" | ")

            Row(
                modifier = Modifier
                    .background(
                        if (idx % 2 == 0) MaterialTheme.colorScheme.surface
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    )
                    .clickable { onToggleExpand() }
                    .padding(vertical = 6.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TableBodyCell((baseSerialNo + idx).toString(), 52.dp)
                TableBodyCell((spot.testNo ?: (idx + 1)).toString(), 58.dp)
                TableBodyCell(testingDateDot, 90.dp)
                TableBodyCell(itrNo, 112.dp)
                TableBodyCell(reqNo, 128.dp, bold = first)
                TableBodyCell(roadLoc, 148.dp)
                val chainageOrTrenchText = FdtCalculations.formatFullChainageOrTrench(
                    chainageFrom = record.chainageFrom,
                    chainageTo = record.chainageTo,
                    fallbackLocation = record.resolvedLocation(),
                    trenchNo = spot.trenchNo
                )
                TableBodyCell(chainageOrTrenchText, 156.dp)
                TableBodyCell(spot.zone.ifBlank { defaultZone }, 76.dp)
                TableBodyCell(spot.sheetNo.ifBlank { defaultSheet }, 86.dp)
                TableBodyCell(spot.spotChainage.ifBlank { "Between" }, 104.dp)
                TableBodyCell(spot.spotPosition.ifBlank { record.side ?: "CL" }, 64.dp)
                TableBodyCell(defaultLayer, 86.dp)
                TableBodyCell(effMdd?.let { String.format(java.util.Locale.US, "%.2f", it) } ?: "-", 60.dp)
                TableBodyCell(effOmc?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "-", 58.dp)
                TableBodyCell(dryStr, 78.dp)
                Box(
                    modifier = Modifier
                        .width(80.dp)
                        .background(
                            if (isCompactionRed) Color(0xFFFF0000) else Color.Transparent,
                            RoundedCornerShape(4.dp)
                        )
                        .border(
                            width = if (isCompactionRed) 0.5.dp else 0.dp,
                            color = if (isCompactionRed) Color.Black else Color.Transparent,
                            shape = RoundedCornerShape(4.dp)
                        )
                        .padding(vertical = 3.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = compRounded.toString(),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isCompactionRed) Color.Black else MaterialTheme.colorScheme.onSurface
                    )
                }
                TableBodyCell(specReqStr, 74.dp)
                Box(modifier = Modifier.width(96.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = passedFailedStr,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = when (passedFailedStr) {
                            "FAIL" -> Color(0xFFD32F2F)
                            "Passed" -> Color(0xFF15803D)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                TableBodyCell(testStdMethod, 142.dp)
                TableBodyCell(fdtRptNo, 116.dp)
                TableBodyCell(labRptNo, 116.dp)
                TableBodyCell(labName, 132.dp)
                Box(modifier = Modifier.width(104.dp), contentAlignment = Alignment.Center) {
                    val (sBg, sFg) = if (softVisibility == SoftCopyVisibilityStatus.RECEIVED) {
                        PassGreenContainer to PassGreen
                    } else {
                        FailRedContainer to FailRed
                    }
                    Surface(color = sBg, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = softVisibility.label,
                            color = sFg,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                TableBodyCell(softDate, 98.dp)
                TableBodyCell(softFile, 132.dp)
                Box(modifier = Modifier.width(162.dp), contentAlignment = Alignment.Center) {
                    val (oBg, oFg) = when (origVisibility) {
                        OriginalPhysicalVisibilityStatus.ORIGINAL_RECEIVED -> PassGreenContainer to PassGreen
                        OriginalPhysicalVisibilityStatus.ORIGINAL_PENDING -> ManualAmberContainer to ManualAmber
                        OriginalPhysicalVisibilityStatus.NOT_RECEIVED -> FailRedContainer to FailRed
                        OriginalPhysicalVisibilityStatus.RECEIVED_VERIFICATION_PENDING -> PrimaryBlueContainer to PrimaryBlue
                    }
                    Surface(color = oBg, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = origVisibility.label,
                            color = oFg,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                TableBodyCell(origDate, 108.dp)
                TableBodyCell(receivedBy, 122.dp)
                TableBodyCell(origScanFile, 132.dp)
                TableBodyCell(verifLabel, 132.dp)
                TableBodyCell(verifiedByDate, 142.dp)
                Box(modifier = Modifier.width(140.dp), contentAlignment = Alignment.Center) {
                    val (dBg, dFg) = when (overallDoc) {
                        OverallDocumentStatus.COMPLETE -> PassGreenContainer to PassGreen
                        OverallDocumentStatus.VERIFICATION_PENDING -> PrimaryBlueContainer to PrimaryBlue
                        OverallDocumentStatus.INCOMPLETE -> FailRedContainer to FailRed
                    }
                    Surface(color = dBg, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = overallDoc.shortLabel,
                            color = dFg,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                TableBodyCell(docStageLabel, 156.dp)
                Box(modifier = Modifier.width(84.dp), contentAlignment = Alignment.Center) {
                    val (pBg, pFg) = when {
                        pendingDays <= 0 -> PassGreenContainer to PassGreen
                        pendingDays >= 7 -> FailRedContainer to FailRed
                        else -> ManualAmberContainer to ManualAmber
                    }
                    Surface(color = pBg, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = "${pendingDays}d",
                            color = pFg,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                TableBodyCell(docRemarks, 168.dp)
                Row(modifier = Modifier.width(250.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = spotRemarks.ifBlank { if (!expanded && spots.size > 1) "(+${spots.size - 1} spots)" else "" },
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (first) {
                        IconButton(onClick = onOpenDetail, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Visibility, contentDescription = "Open FDT Detail", modifier = Modifier.size(16.dp))
                        }
                        if (canUploadSoftCopy) {
                            IconButton(onClick = onUploadSoftCopy, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.CloudUpload, contentDescription = "Upload Soft Copy", modifier = Modifier.size(16.dp))
                            }
                        }
                        if (canReceiveOriginal && record.originalHardCopyStatusEnum != OriginalHardCopyStatus.YES) {
                            IconButton(onClick = onReceiveOriginal, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = "Receive Original Report", modifier = Modifier.size(16.dp))
                            }
                        }
                        if (canVerifyOriginal &&
                            record.originalHardCopyStatusEnum == OriginalHardCopyStatus.YES &&
                            record.originalVerificationStatusEnum != OriginalVerificationStatus.VERIFIED
                        ) {
                            IconButton(onClick = onVerifyOriginal, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Verified, contentDescription = "Verify Original Scan", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    if (first && canEdit) {
                        if (record.sitePhotos.size < 20) {
                            IconButton(onClick = onAttachNoteSketch, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Draw, contentDescription = "Attach Note or Sketch", modifier = Modifier.size(16.dp))
                            }
                        }
                        IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit FDT", modifier = Modifier.size(16.dp))
                        }
                        if (record.overallResultEnum == FdtResult.FAIL) {
                            IconButton(onClick = onRetest, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Replay, contentDescription = "Create Retest", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }
    }
}

@Composable
private fun TableHeaderCell(text: String, width: Dp) {
    Text(
        text = text,
        color = PureWhite,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 4.dp)
    )
}

@Composable
private fun RegisterDocMiniPill(
    text: String,
    textColor: Color,
    bgColor: Color
) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = text,
            color = textColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun TableBodyCell(text: String, width: Dp, bold: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 4.dp)
    )
}
