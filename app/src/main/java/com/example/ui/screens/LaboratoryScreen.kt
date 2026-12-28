package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableRows
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.FdtCalculations
import com.example.model.AttachmentKind
import com.example.model.DashboardMetrics
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.LabReportStatus
import com.example.model.SitePhotoAttachment
import com.example.ui.LabScanUiState
import com.example.ui.components.AttachmentPreviewDialog
import com.example.ui.components.CameraCaptureDialog
import com.example.ui.components.DocumentControlStatusBadge
import com.example.ui.components.ImageCropEnhanceDialog
import com.example.ui.components.KpiTile
import com.example.ui.components.ReceiveOriginalReportDialog
import com.example.ui.components.ResultBadge
import com.example.ui.components.SectionCard
import com.example.ui.components.SitePhotoUtils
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
import com.example.ui.theme.PendingOrange
import com.example.ui.theme.PendingOrangeContainer
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LaboratoryScreen(
    project: FdtProject?,
    records: List<FdtRecord>,
    metrics: DashboardMetrics,
    userId: String,
    currentUserName: String = "Engineer",
    labScanState: LabScanUiState,
    isBusy: Boolean,
    onScanLabFile: (Uri, String, String?) -> Unit,
    onScanLabCapturedPhoto: (String, String?) -> Unit,
    onClearLabScan: () -> Unit,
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
    ) -> Unit,
    onUpdateLabQuickStatus: (FdtRecord, LabReportStatus, String?) -> Unit,
    onUploadSoftCopy: (FdtRecord, String, String, String, String?, String?, String?, String?) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onReceiveOriginalReport: (FdtRecord, String, String, String, String, String?, String?, String?) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onDownloadAttachment: (FdtRecord, SitePhotoAttachment) -> Unit = { _, _ -> },
    onOpenRecord: (FdtRecord) -> Unit
) {
    if (project == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "Select or create a project to manage Laboratory Reports.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val context = LocalContext.current
    val role = project.roleFor(userId)
    val canEdit = role.canEditFdt

    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<LabReportStatus?>(null) }
    var showRegisterTable by remember { mutableStateOf(true) }
    var showLabCamera by remember { mutableStateOf(false) }
    var pickedCropBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var statusEditTarget by remember { mutableStateOf<FdtRecord?>(null) }
    var softCopyTarget by remember { mutableStateOf<FdtRecord?>(null) }
    var receiveOriginalTarget by remember { mutableStateOf<FdtRecord?>(null) }
    var previewLabAttachment by remember { mutableStateOf<Pair<FdtRecord, SitePhotoAttachment>?>(null) }
    var preferredTargetRecordId by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedCropBitmap = SitePhotoUtils.decodeUriToBitmap(context, uri)
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val targetId = preferredTargetRecordId
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "application/pdf"
            onScanLabFile(uri, mime, targetId)
        }
    }

    val filteredLabRecords = remember(records, searchQuery, statusFilter) {
        val q = searchQuery.trim().lowercase(Locale.US)
        records.filter { rec ->
            val matchesStatus = statusFilter == null || rec.labReportStatusEnum == statusFilter
            val matchesQuery = q.isBlank() || listOfNotNull(
                rec.wirNumber,
                rec.senderRefNumber,
                rec.fdtReportNumber,
                rec.laboratoryName,
                rec.resolvedLocation(),
                rec.labReportNumber,
                rec.testingDate,
                rec.layerReference
            ).any { it.lowercase(Locale.US).contains(q) }
            matchesStatus && matchesQuery
        }.sortedByDescending { it.testingDate }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("laboratory_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // KPI Summary Header + Engineering Lab KPIs
        item {
            val approvalRatePct = if (records.isNotEmpty()) (metrics.approvedLabReports * 100 / records.size) else 0
            val chainageSpansMeters = remember(records) {
                records.mapNotNull { FdtCalculations.computeChainageLengthMeters(it.chainageFrom, it.chainageTo) }
            }
            val totalChainageMeters = chainageSpansMeters.sum()
            val chainageKpiStr = when {
                chainageSpansMeters.isEmpty() -> "0 m"
                totalChainageMeters >= 1000.0 -> String.format(Locale.US, "%.2f km", totalChainageMeters / 1000.0)
                else -> String.format(Locale.US, "%.0f m", totalChainageMeters)
            }
            val compValues = remember(records) {
                records.mapNotNull { rec ->
                    rec.labCompactionPct ?: rec.spots.mapNotNull { it.compactionPct }.takeIf { it.isNotEmpty() }?.average()
                }
            }
            val avgLabCompStr = compValues.takeIf { it.isNotEmpty() }?.let {
                String.format(Locale.US, "%.1f%%", it.average())
            } ?: "-"

            Column(
                modifier = Modifier.testTag("lab_kpi_section"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KpiTile(
                        label = "Total FDT",
                        value = records.size.toString(),
                        accentColor = Navy800,
                        subtitle = project.contractNumber,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "Reports Received",
                        value = (metrics.receivedLabReports + metrics.approvedLabReports).toString(),
                        accentColor = PassGreen,
                        subtitle = "${metrics.approvedLabReports} approved",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KpiTile(
                        label = "Approval Rate",
                        value = "$approvalRatePct%",
                        accentColor = if (approvalRatePct >= 80) PassGreen else PrimaryBlue,
                        subtitle = "${metrics.approvedLabReports}/${records.size} approved",
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "Total Chainage",
                        value = chainageKpiStr,
                        accentColor = DeepTestIndigo,
                        subtitle = "${chainageSpansMeters.size} spans",
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "Avg Lab Comp.",
                        value = avgLabCompStr,
                        accentColor = Navy800,
                        subtitle = "${compValues.size} tested",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KpiTile(
                        label = "Pending",
                        value = metrics.pendingLabReports.toString(),
                        accentColor = PendingOrange,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "Under Review",
                        value = metrics.underReviewLabReports.toString(),
                        accentColor = DeepTestIndigo,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "Rejected",
                        value = metrics.rejectedLabReports.toString(),
                        accentColor = FailRed,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // AI Laboratory Report Scanner (Mockup Panel 4)
        item {
            SectionCard(
                title = "Laboratory Report Scanner (AI)",
                subtitle = "Scan a laboratory test certificate via CameraX, image, or PDF to auto-extract results and link to pending FDTs.",
                modifier = Modifier.testTag("lab_scanner_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            preferredTargetRecordId = null
                            showLabCamera = true
                        },
                        enabled = canEdit && labScanState !is LabScanUiState.Loading,
                        colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = PureWhite),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("lab_scan_camera_btn")
                    ) {
                        Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Scan Report", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            preferredTargetRecordId = null
                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        enabled = canEdit && labScanState !is LabScanUiState.Loading,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("lab_upload_image_btn")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Image", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            preferredTargetRecordId = null
                            pdfPicker.launch(arrayOf("application/pdf", "image/*"))
                        },
                        enabled = canEdit && labScanState !is LabScanUiState.Loading,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("lab_upload_pdf_btn")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                when (labScanState) {
                    is LabScanUiState.Idle -> Unit
                    is LabScanUiState.Loading -> {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Analyzing '${labScanState.sourceLabel}' with Gemini AI...",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    is LabScanUiState.Error -> {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            color = FailRedContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = labScanState.message,
                                    color = FailRed,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onClearLabScan) { Text("Dismiss") }
                            }
                        }
                    }
                    is LabScanUiState.Preview -> {
                        Spacer(Modifier.height(12.dp))
                        ScannedLabReportReviewCard(
                            preview = labScanState,
                            records = records,
                            preferredTargetRecordId = preferredTargetRecordId,
                            isBusy = isBusy,
                            onSave = { target, rptNo, st, dt, fd, comp, notes, mddVal, omcVal, wetVal, moistVal, applyReg ->
                                preferredTargetRecordId = null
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
                                preferredTargetRecordId = null
                                onClearLabScan()
                            }
                        )
                    }
                }
            }
        }

        // Pending Laboratory Reports Tracking Filter & Header
        item {
            SectionCard(
                title = "Laboratory Reports Register (${filteredLabRecords.size})",
                subtitle = "Tracks every FDT request with start/end chainage, total length & laboratory verification"
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search WIR No, Sender Ref, Report No, Location") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lab_search_input")
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = showRegisterTable,
                        onClick = { showRegisterTable = true },
                        leadingIcon = { Icon(Icons.Default.TableRows, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Register Table") },
                        modifier = Modifier.testTag("lab_view_table_chip")
                    )
                    FilterChip(
                        selected = !showRegisterTable,
                        onClick = { showRegisterTable = false },
                        leadingIcon = { Icon(Icons.Default.ViewAgenda, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Cards") },
                        modifier = Modifier.testTag("lab_view_cards_chip")
                    )
                    FilterChip(
                        selected = statusFilter == null,
                        onClick = { statusFilter = null },
                        label = { Text("All (${records.size})") }
                    )
                    LabReportStatus.entries.forEach { st ->
                        val count = records.count { it.labReportStatusEnum == st }
                        FilterChip(
                            selected = statusFilter == st,
                            onClick = { statusFilter = if (statusFilter == st) null else st },
                            label = { Text("${st.label} ($count)") }
                        )
                    }
                }
            }
        }

        if (filteredLabRecords.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.Science,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (records.isEmpty()) {
                                "No FDT requests logged yet. When an FDT is created, its pending laboratory report appears here automatically."
                            } else {
                                "No laboratory report tracking items match the current filter."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (showRegisterTable) {
            item {
                LabRegisterTable(
                    records = filteredLabRecords,
                    canEdit = canEdit,
                    canUploadSoftCopy = role.canUploadSoftCopy,
                    canReceiveOriginal = role.canReceiveOriginalReport,
                    onUploadPdfForRecord = { rec ->
                        preferredTargetRecordId = rec.id
                        pdfPicker.launch(arrayOf("application/pdf", "image/*"))
                    },
                    onUploadSoftCopy = { rec -> softCopyTarget = rec },
                    onReceiveOriginal = { rec -> receiveOriginalTarget = rec },
                    onUpdateStatus = { rec -> statusEditTarget = rec },
                    onOpenRecord = onOpenRecord
                )
            }
        } else {
            items(filteredLabRecords, key = { it.id }) { rec ->
                val labAtt = rec.sitePhotos.lastOrNull { it.attachmentKindEnum == AttachmentKind.LAB_REPORT }
                LabTrackingCard(
                    projectName = project.projectName,
                    record = rec,
                    labAttachment = labAtt,
                    canEdit = canEdit,
                    canUploadSoftCopy = role.canUploadSoftCopy,
                    canReceiveOriginal = role.canReceiveOriginalReport,
                    onUploadPdfForRecord = {
                        preferredTargetRecordId = rec.id
                        pdfPicker.launch(arrayOf("application/pdf", "image/*"))
                    },
                    onScanForRecord = {
                        preferredTargetRecordId = rec.id
                        showLabCamera = true
                    },
                    onUploadSoftCopy = { softCopyTarget = rec },
                    onReceiveOriginal = { receiveOriginalTarget = rec },
                    onUpdateStatus = { statusEditTarget = rec },
                    onPreviewLabPhoto = { att -> previewLabAttachment = rec to att },
                    onViewRecord = { onOpenRecord(rec) }
                )
            }
        }
    }

    if (showLabCamera) {
        CameraCaptureDialog(
            initialKind = AttachmentKind.LAB_REPORT,
            allowKindSelection = false,
            targetRecordLabel = "Laboratory Test Report",
            onDismiss = { showLabCamera = false },
            onPhotoCaptured = { dataUri, _, _ ->
                showLabCamera = false
                onScanLabCapturedPhoto(dataUri, preferredTargetRecordId)
            },
            onPickFromGallery = {
                showLabCamera = false
                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        )
    }

    pickedCropBitmap?.let { bmp ->
        ImageCropEnhanceDialog(
            sourceBitmap = bmp,
            title = "Prepare Lab Report Scan",
            isLogo = false,
            defaultEnhanceContrast = true,
            onDismiss = { pickedCropBitmap = null },
            onConfirmDataUri = { dataUri ->
                pickedCropBitmap = null
                onScanLabCapturedPhoto(dataUri, preferredTargetRecordId)
            }
        )
    }

    statusEditTarget?.let { target ->
        LabStatusEditDialog(
            record = target,
            onDismiss = { statusEditTarget = null },
            onConfirm = { newStatus, notes ->
                statusEditTarget = null
                onUpdateLabQuickStatus(target, newStatus, notes)
            }
        )
    }

    softCopyTarget?.let { target ->
        UploadSoftCopyDialog(
            record = target,
            onDismiss = { softCopyTarget = null },
            onConfirmUpload = { dataUri, fileName, mimeType, recDate, labNo, labName, remarks ->
                softCopyTarget = null
                onUploadSoftCopy(target, dataUri, fileName, mimeType, recDate, labNo, labName, remarks)
            }
        )
    }

    receiveOriginalTarget?.let { target ->
        ReceiveOriginalReportDialog(
            record = target,
            defaultReceiverName = currentUserName,
            onDismiss = { receiveOriginalTarget = null },
            onConfirmedReceive = { scanUri, scanName, scanMime, recvBy, labNo, labName, remarks ->
                receiveOriginalTarget = null
                onReceiveOriginalReport(target, scanUri, scanName, scanMime, recvBy, labNo, labName, remarks)
            }
        )
    }

    previewLabAttachment?.let { (rec, att) ->
        AttachmentPreviewDialog(
            attachment = att,
            recordRef = rec.senderRefNumber,
            onDownloadCopy = { onDownloadAttachment(rec, att) },
            onDismiss = { previewLabAttachment = null }
        )
    }
}

@Composable
internal fun ScannedLabReportReviewCard(
    preview: LabScanUiState.Preview,
    records: List<FdtRecord>,
    preferredTargetRecordId: String?,
    isBusy: Boolean,
    allowUnsavedTarget: Boolean = false,
    unsavedTargetLabel: String = "Current Unsaved FDT Form",
    onApplyToUnsavedForm: (
        reportNumber: String?,
        status: LabReportStatus,
        reportDate: String?,
        fieldDensity: Double?,
        compactionPct: Double?,
        notes: String?,
        mdd: Double?,
        omc: Double?,
        wetDensity: Double?,
        moistureContentPct: Double?
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    onSave: (
        targetRecord: FdtRecord,
        reportNumber: String?,
        status: LabReportStatus,
        reportDate: String?,
        fieldDensity: Double?,
        compactionPct: Double?,
        notes: String?,
        mdd: Double?,
        omc: Double?,
        wetDensity: Double?,
        moistureContentPct: Double?,
        applyToRegister: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val report = preview.report
    val initialTargetId = when {
        preferredTargetRecordId != null -> preferredTargetRecordId
        allowUnsavedTarget -> null
        else -> preview.matchedRecordId ?: records.firstOrNull {
            it.labReportStatusEnum == LabReportStatus.PENDING
        }?.id ?: records.firstOrNull()?.id
    }

    var selectedRecordId by remember(preview) { mutableStateOf(initialTargetId) }
    var reportNumber by remember(preview) { mutableStateOf(report.reportNumber.orEmpty()) }
    var reportDate by remember(preview) {
        mutableStateOf(report.reportDate ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()))
    }
    var mddStr by remember(preview) { mutableStateOf(report.mdd?.toString().orEmpty()) }
    var omcStr by remember(preview) { mutableStateOf(report.omc?.toString().orEmpty()) }
    var wetDensityStr by remember(preview) { mutableStateOf(report.wetDensity?.toString().orEmpty()) }
    var moistureStr by remember(preview) { mutableStateOf(report.moistureContentPct?.toString().orEmpty()) }
    var fieldDensity by remember(preview) { mutableStateOf(report.fieldDensity?.toString().orEmpty()) }
    var compaction by remember(preview) { mutableStateOf(report.compactionPct?.toString().orEmpty()) }
    var notes by remember(preview) { mutableStateOf(report.notes.orEmpty()) }
    var status by remember(preview) {
        mutableStateOf(LabReportStatus.fromRaw(report.recommendedStatus))
    }
    var applyToRegister by remember(preview) { mutableStateOf(true) }
    var showTargetMenu by remember { mutableStateOf(false) }
    var showStatusMenu by remember { mutableStateOf(false) }

    val selectedRecord = records.firstOrNull { it.id == selectedRecordId }

    Surface(
        color = PassGreenContainer.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, PassGreen.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("lab_scan_preview_card")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = PassGreen, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = preview.sourceFileName?.let { "OCR Ready: $it" } ?: "Report Processed!",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = PassGreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                report.confidenceScore?.let { conf ->
                    Surface(color = PrimaryBlueContainer, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = "AI ${(conf * 100).toInt()}%",
                            color = PrimaryBlue,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (report.uncertainFields.isNotEmpty()) {
                Surface(color = ManualAmberContainer, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Verify uncertain fields: ${report.uncertainFields.joinToString(", ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ManualAmber,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!preview.previewDataUri.isNullOrBlank()) {
                    AsyncImage(
                        model = preview.previewDataUri,
                        contentDescription = "Scanned laboratory report",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(96.dp)
                            .height(132.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(PureWhite)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "WIR: ${report.wirNumber ?: "-"} | Loc: ${report.location ?: "-"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = reportNumber,
                        onValueChange = { reportNumber = it },
                        label = { Text("Lab Report No.") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reportDate,
                        onValueChange = { reportDate = it },
                        label = { Text("Report Date") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = mddStr,
                    onValueChange = { mddStr = it },
                    label = { Text("MDD (g/cc)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = omcStr,
                    onValueChange = { omcStr = it },
                    label = { Text("OMC (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = wetDensityStr,
                    onValueChange = { wetDensityStr = it },
                    label = { Text("Wet Density") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = moistureStr,
                    onValueChange = { moistureStr = it },
                    label = { Text("Moisture (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = fieldDensity,
                    onValueChange = { fieldDensity = it },
                    label = { Text("Field Dry Density") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = compaction,
                    onValueChange = { compaction = it },
                    label = { Text("Compaction (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(1.3f)) {
                    OutlinedButton(
                        onClick = { showTargetMenu = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(
                            text = selectedRecord?.let { "${it.senderRefNumber} (${it.wirNumber ?: "-"})" }
                                ?: if (allowUnsavedTarget) unsavedTargetLabel else "Select Target FDT *",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DropdownMenu(expanded = showTargetMenu, onDismissRequest = { showTargetMenu = false }) {
                        if (allowUnsavedTarget) {
                            DropdownMenuItem(
                                text = { Text(unsavedTargetLabel) },
                                onClick = {
                                    selectedRecordId = null
                                    showTargetMenu = false
                                }
                            )
                        }
                        records.forEach { cand ->
                            DropdownMenuItem(
                                text = {
                                    Text("${cand.senderRefNumber} • WIR ${cand.wirNumber ?: "-"} (${cand.labReportStatusEnum.label})")
                                },
                                onClick = {
                                    selectedRecordId = cand.id
                                    showTargetMenu = false
                                }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(0.9f)) {
                    OutlinedButton(
                        onClick = { showStatusMenu = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(status.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    DropdownMenu(expanded = showStatusMenu, onDismissRequest = { showStatusMenu = false }) {
                        LabReportStatus.entries.forEach { candidate ->
                            DropdownMenuItem(
                                text = { Text(candidate.label) },
                                onClick = {
                                    status = candidate
                                    showStatusMenu = false
                                }
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Auto-collect values into FDT Register (MDD, Dry Density, Compaction & PASS/FAIL)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Switch(
                    checked = applyToRegister,
                    onCheckedChange = { applyToRegister = it }
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Lab Verification Notes") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(0.8f).height(48.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Discard")
                }
                Button(
                    onClick = {
                        val mddVal = mddStr.toDoubleOrNull()
                        val omcVal = omcStr.toDoubleOrNull()
                        val wetVal = wetDensityStr.toDoubleOrNull()
                        val moistVal = moistureStr.toDoubleOrNull()
                        val fdVal = fieldDensity.toDoubleOrNull()
                        val compVal = compaction.toDoubleOrNull()
                        if (selectedRecord != null) {
                            onSave(
                                selectedRecord,
                                reportNumber,
                                status,
                                reportDate,
                                fdVal,
                                compVal,
                                notes,
                                mddVal,
                                omcVal,
                                wetVal,
                                moistVal,
                                applyToRegister
                            )
                        } else if (allowUnsavedTarget) {
                            onApplyToUnsavedForm(
                                reportNumber,
                                status,
                                reportDate,
                                fdVal,
                                compVal,
                                notes,
                                mddVal,
                                omcVal,
                                wetVal,
                                moistVal
                            )
                        }
                    },
                    enabled = (selectedRecord != null || allowUnsavedTarget) && !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = PureWhite),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .testTag("save_scanned_lab_report_btn")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (selectedRecord != null) "Save & Collect" else "Apply to Form")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LabTrackingCard(
    projectName: String,
    record: FdtRecord,
    labAttachment: SitePhotoAttachment?,
    canEdit: Boolean,
    canUploadSoftCopy: Boolean = canEdit,
    canReceiveOriginal: Boolean = canEdit,
    onUploadPdfForRecord: () -> Unit,
    onScanForRecord: () -> Unit,
    onUploadSoftCopy: () -> Unit = {},
    onReceiveOriginal: () -> Unit = {},
    onUpdateStatus: () -> Unit,
    onPreviewLabPhoto: (SitePhotoAttachment) -> Unit,
    onViewRecord: () -> Unit
) {
    val labStatus = record.labReportStatusEnum
    val (stBg, stFg) = when (labStatus) {
        LabReportStatus.PENDING -> PendingOrangeContainer to PendingOrange
        LabReportStatus.RECEIVED -> PrimaryBlueContainer to PrimaryBlue
        LabReportStatus.UNDER_REVIEW -> DeepTestContainer to DeepTestIndigo
        LabReportStatus.APPROVED -> PassGreenContainer to PassGreen
        LabReportStatus.REJECTED -> FailRedContainer to FailRed
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("lab_record_card_${record.senderRefNumber}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = record.wirNumber?.takeIf { it.isNotBlank() } ?: "No WIR",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(8.dp))
                        Surface(color = stBg, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = labStatus.label,
                                color = stFg,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = "Ref: ${record.senderRefNumber} • $projectName",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ResultBadge(record.overallResultEnum)
            }

            val firstTrench = record.spots.firstOrNull()?.trenchNo
            val chainageDisplay = FdtCalculations.formatChainageSpanAndLength(
                start = record.chainageFrom,
                end = record.chainageTo,
                fallbackLocation = record.resolvedLocation(),
                trenchNo = firstTrench
            )
            Text(
                text = "Total Chainage / Trench No: $chainageDisplay",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "Testing Date: ${record.testingDate} • Tests: ${record.totalTestsDone}/${record.requiredTests}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!record.laboratoryName.isNullOrBlank() || !record.testMethod.isNullOrBlank()) {
                Text(
                    text = "Lab: ${record.laboratoryName?.ifBlank { "-" } ?: "-"} • Method: ${record.testMethod?.ifBlank { "-" } ?: "-"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            DocumentControlStatusBadge(status = record.resolvedDocControlStatus())

            if (!record.labReportNumber.isNullOrBlank() || !record.labReportDate.isNullOrBlank() || record.labCompactionPct != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Lab Report No: ${record.labReportNumber ?: "-"} • Received: ${record.labReportDate ?: "-"}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (record.labFieldDensity != null || record.labCompactionPct != null) {
                            Text(
                                text = "Lab Density: ${FdtCalculations.formatNumber(record.labFieldDensity, 3)} g/cc • Compaction: ${FdtCalculations.formatPercent(record.labCompactionPct)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (!record.labReportNotes.isNullOrBlank()) {
                            Text(
                                text = record.labReportNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (canEdit) {
                    Button(
                        onClick = onUploadPdfForRecord,
                        colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = PureWhite),
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("lab_card_upload_pdf_${record.senderRefNumber}")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (labStatus == LabReportStatus.PENDING) "Upload PDF" else "Update PDF")
                    }
                    OutlinedButton(
                        onClick = onScanForRecord,
                        modifier = Modifier.height(44.dp)
                    ) {
                        Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Scan Cam")
                    }
                    OutlinedButton(
                        onClick = onUpdateStatus,
                        modifier = Modifier.height(44.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Status")
                    }
                }
                if (canUploadSoftCopy) {
                    OutlinedButton(
                        onClick = onUploadSoftCopy,
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("lab_card_soft_copy_${record.senderRefNumber}")
                    ) {
                        Text("Soft Copy")
                    }
                }
                if (canReceiveOriginal) {
                    OutlinedButton(
                        onClick = onReceiveOriginal,
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("lab_card_receive_orig_${record.senderRefNumber}")
                    ) {
                        Text("Receive Orig.")
                    }
                }
                if (labAttachment != null) {
                    OutlinedButton(
                        onClick = { onPreviewLabPhoto(labAttachment) },
                        modifier = Modifier.height(44.dp)
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Report Image")
                    }
                }
                TextButton(
                    onClick = onViewRecord,
                    modifier = Modifier.height(44.dp)
                ) {
                    Text("Open FDT")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LabStatusEditDialog(
    record: FdtRecord,
    onDismiss: () -> Unit,
    onConfirm: (LabReportStatus, String?) -> Unit
) {
    var selected by remember { mutableStateOf(record.labReportStatusEnum) }
    var notes by remember { mutableStateOf(record.labReportNotes.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Lab Status: ${record.senderRefNumber}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("WIR: ${record.wirNumber ?: "-"}", style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LabReportStatus.entries.forEach { st ->
                        FilterChip(
                            selected = selected == st,
                            onClick = { selected = st },
                            label = { Text(st.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Laboratory Review Notes") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(selected, notes.ifBlank { null }) }) {
                Text("Update Status")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun LabRegisterTable(
    records: List<FdtRecord>,
    canEdit: Boolean,
    canUploadSoftCopy: Boolean = canEdit,
    canReceiveOriginal: Boolean = canEdit,
    onUploadPdfForRecord: (FdtRecord) -> Unit,
    onUploadSoftCopy: (FdtRecord) -> Unit = {},
    onReceiveOriginal: (FdtRecord) -> Unit = {},
    onUpdateStatus: (FdtRecord) -> Unit,
    onOpenRecord: (FdtRecord) -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("lab_register_table")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            // Table Header Row
            Row(
                modifier = Modifier
                    .background(Navy800)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LabTableHeaderCell("WIR No.", 96)
                LabTableHeaderCell("Sender Ref", 145)
                LabTableHeaderCell("Date", 94)
                LabTableHeaderCell("Total Chainage / Trench No.", 220)
                LabTableHeaderCell("Tests", 58)
                LabTableHeaderCell("Lab Report No.", 116)
                LabTableHeaderCell("Doc Control", 185)
                LabTableHeaderCell("Status", 104)
                LabTableHeaderCell("Comp. %", 74)
                LabTableHeaderCell("Action", 240)
            }

            records.forEachIndexed { idx, rec ->
                if (idx > 0) HorizontalDivider()
                val firstTrench = rec.spots.firstOrNull()?.trenchNo
                val chainageSpan = FdtCalculations.formatChainageSpanAndLength(
                    start = rec.chainageFrom,
                    end = rec.chainageTo,
                    fallbackLocation = rec.resolvedLocation(),
                    trenchNo = firstTrench
                )
                val compVal = rec.labCompactionPct
                    ?: rec.spots.mapNotNull { it.compactionPct }.takeIf { it.isNotEmpty() }?.average()
                val labStatus = rec.labReportStatusEnum
                val (stBg, stFg) = when (labStatus) {
                    LabReportStatus.PENDING -> PendingOrangeContainer to PendingOrange
                    LabReportStatus.RECEIVED -> PrimaryBlueContainer to PrimaryBlue
                    LabReportStatus.UNDER_REVIEW -> DeepTestContainer to DeepTestIndigo
                    LabReportStatus.APPROVED -> PassGreenContainer to PassGreen
                    LabReportStatus.REJECTED -> FailRedContainer to FailRed
                }

                Row(
                    modifier = Modifier
                        .clickable { onOpenRecord(rec) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = rec.wirNumber?.takeIf { it.isNotBlank() } ?: "-",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(96.dp).padding(end = 6.dp)
                    )
                    Text(
                        text = rec.senderRefNumber,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(145.dp).padding(end = 6.dp)
                    )
                    Text(
                        text = rec.testingDate,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        modifier = Modifier.width(94.dp).padding(end = 6.dp)
                    )
                    Text(
                        text = chainageSpan,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(220.dp).padding(end = 6.dp)
                    )
                    Text(
                        text = "${rec.totalTestsDone}/${rec.requiredTests}",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        modifier = Modifier.width(58.dp).padding(end = 6.dp)
                    )
                    Text(
                        text = rec.labReportNumber?.takeIf { it.isNotBlank() } ?: "-",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(116.dp).padding(end = 6.dp)
                    )
                    Box(modifier = Modifier.width(185.dp).padding(end = 6.dp)) {
                        DocumentControlStatusBadge(status = rec.resolvedDocControlStatus())
                    }
                    Box(modifier = Modifier.width(104.dp).padding(end = 6.dp)) {
                        Surface(
                            color = stBg,
                            shape = RoundedCornerShape(8.dp),
                            onClick = { if (canEdit) onUpdateStatus(rec) }
                        ) {
                            Text(
                                text = labStatus.label,
                                color = stFg,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = FdtCalculations.formatPercent(compVal),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.width(74.dp).padding(end = 6.dp)
                    )
                    Row(
                        modifier = Modifier.width(240.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (canEdit) {
                            OutlinedButton(
                                onClick = { onUploadPdfForRecord(rec) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text("OCR", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (canUploadSoftCopy) {
                            OutlinedButton(
                                onClick = { onUploadSoftCopy(rec) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text("Soft", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (canReceiveOriginal) {
                            OutlinedButton(
                                onClick = { onReceiveOriginal(rec) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text("Orig", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        TextButton(
                            onClick = { onOpenRecord(rec) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text("View", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LabTableHeaderCell(text: String, widthDp: Int) {
    Text(
        text = text,
        color = PureWhite,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.width(widthDp.dp).padding(end = 6.dp)
    )
}

