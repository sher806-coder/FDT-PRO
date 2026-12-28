package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.ProctorPreset
import com.example.ui.components.ProctorPresetsDialog
import com.example.domain.FdtCalculations
import com.example.domain.FieldWorkflowHelpers
import com.example.ui.components.MultiSpotBulkEntryDialog
import com.example.model.AttachmentKind
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.FdtResult
import com.example.model.FdtStatus
import com.example.model.FdtTestCategory
import com.example.model.FdtTestSpot
import com.example.model.FdtTestingStandard
import com.example.model.LabReportStatus
import com.example.model.MaterialTestingRequest
import com.example.model.MaterialTestingRequestStatus
import com.example.model.SitePhotoAttachment
import com.example.ui.FdtEntryFormState
import com.example.ui.LabScanUiState
import com.example.ui.RequestScanUiState
import com.example.ui.components.AttachmentPreviewDialog
import com.example.ui.components.CameraCaptureDialog
import com.example.ui.components.InsideWetDensityCalculatorPanel
import com.example.ui.components.ResultBadge
import com.example.ui.components.SectionCard
import com.example.ui.components.SitePhotoUtils
import com.example.ui.theme.DeepTestContainer
import com.example.ui.theme.DeepTestIndigo
import com.example.ui.theme.FailRed
import com.example.ui.theme.FailRedContainer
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

private enum class CameraMode {
    SITE_PHOTO,
    NOTE_SKETCH,
    REQUEST_SCAN,
    LAB_REPORT_SCAN
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FdtEntryScreen(
    project: FdtProject?,
    projects: List<FdtProject> = emptyList(),
    projectRecords: List<FdtRecord> = emptyList(),
    materialRequests: List<MaterialTestingRequest> = emptyList(),
    form: FdtEntryFormState,
    showRequestScanPrompt: Boolean = false,
    requestScanState: RequestScanUiState = RequestScanUiState.Idle,
    labScanState: LabScanUiState = LabScanUiState.Idle,
    pendingLabUploadRecord: FdtRecord? = null,
    isBusy: Boolean = false,
    onRaiseQualityReportRequest: (materialName: String, fdtRef: String, standard: FdtTestingStandard) -> Unit = { _, _, _ -> },
    onSwitchProject: (String) -> Unit = {},
    onOpenProjectsScreen: () -> Unit = {},
    onOpenWetDensityCalc: () -> Unit = {},
    onOpenPreviousRecord: (FdtRecord) -> Unit = {},
    onApplyPreviousReference: (FdtRecord) -> Unit = {},
    onExportCurrentPdf: (shareAfterSave: Boolean, printAfterSave: Boolean) -> Unit = { _, _ -> },
    onDismissRequestScanPrompt: () -> Unit = {},
    onClearRequestScanError: () -> Unit = {},
    onScanRequestFile: (Uri, String) -> Unit = { _, _ -> },
    onScanRequestCapturedPhoto: (String) -> Unit = {},
    onScanLabFile: (Uri, String, String?) -> Unit = { _, _, _ -> },
    onScanLabCapturedPhoto: (String, String?) -> Unit = { _, _ -> },
    onSaveScannedLabReportToRecord: (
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
        applyToRegister: Boolean,
        onSavedDone: (() -> Unit)?
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onApplyLabReportToForm: (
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
        moistureContentPct: Double?
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _ -> },
    onClearLabScan: () -> Unit = {},
    onDismissLabUploadPrompt: (navigateBack: Boolean) -> Unit = {},
    onSelectRetestParent: (FdtRecord) -> Unit = {},
    onUpdateForm: ((FdtEntryFormState) -> FdtEntryFormState) -> Unit,
    onAddSpot: () -> Unit,
    onApplyBulkSpots: (List<FdtTestSpot>) -> Unit = {},
    onRemoveSpot: (String) -> Unit,
    onUpdateSpot: (
        spotId: String,
        chainage: String?,
        position: String?,
        mddOverrideStr: String?,
        omcOverrideStr: String?,
        wetDensityStr: String?,
        moistureContentStr: String?,
        sandWeightStr: String?,
        fddStr: String?,
        compactionStr: String?,
        manualResult: FdtResult?,
        remarks: String?,
        zone: String?,
        sheetNo: String?,
        trenchNo: String?
    ) -> Unit,
    onAddSitePhoto: (dataUri: String, caption: String, kind: AttachmentKind) -> Unit,
    onRemoveSitePhoto: (photoId: String) -> Unit,
    onUpdateSitePhotoCaption: (photoId: String, caption: String) -> Unit,
    proctorPresets: List<ProctorPreset> = emptyList(),
    onSaveProctorPreset: (ProctorPreset) -> Unit = {},
    onDeleteProctorPreset: (String) -> Unit = {},
    onApplyProctorPreset: (ProctorPreset) -> Unit = {},
    onSave: (FdtStatus, Boolean) -> Unit
) {
    val activeProjectsList = remember(projects) {
        projects.filter { !it.archived }
    }
    val effectiveProject = project ?: FdtProject(
        projectName = form.projectName.ifBlank { "No Project Selected" },
        contractNumber = "CON-FDT-01",
        defaultAcceptanceCriteria = 95.0
    )
    var showBulkGridDialog by remember { mutableStateOf(false) }
    var showProctorPresetsDialog by remember { mutableStateOf(false) }
    var voiceFeedback by remember { mutableStateOf<String?>(null) }
    val voiceEntryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && form.spots.isNotEmpty()) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
            val parsed = FieldWorkflowHelpers.parseVoiceDensityReading(spoken)
            if (parsed.hasAnyValue) {
                val targetSpot = form.spots.last()
                onUpdateSpot(
                    targetSpot.spotId,
                    null,
                    null,
                    parsed.mdd?.toString(),
                    null,
                    parsed.wetDensity?.let { String.format(java.util.Locale.US, "%.3f", it) },
                    parsed.moistureContentPct?.let { String.format(java.util.Locale.US, "%.1f", it) },
                    null,
                    parsed.dryDensity?.let { String.format(java.util.Locale.US, "%.3f", it) },
                    null,
                    null,
                    null,
                    null,
                    null,
                    null
                )
                voiceFeedback = "Updated last spot from \"$spoken\""
            } else {
                voiceFeedback = "Heard \"$spoken\" — try: wet 2.28 moisture 7.5"
            }
        }
    }

    val context = LocalContext.current
    var activeCameraMode by remember { mutableStateOf<CameraMode?>(null) }
    var pendingGalleryKind by remember { mutableStateOf(AttachmentKind.SITE_PHOTO) }
    var previewAttachment by remember { mutableStateOf<SitePhotoAttachment?>(null) }
    var showProjectDropdown by remember { mutableStateOf(false) }
    var prevSearchQuery by remember { mutableStateOf("") }
    var showLabScanDialog by remember { mutableStateOf(false) }
    var labScanTargetRecordId by remember { mutableStateOf<String?>(null) }
    var finishAfterLabScan by remember { mutableStateOf(false) }
    var showInsideWetPanel by remember { mutableStateOf(false) }

    val previousProjectRecords = remember(projectRecords, form.editingRecordId, prevSearchQuery) {
        val q = prevSearchQuery.trim().lowercase()
        projectRecords
            .filter { !it.archived && it.id != form.editingRecordId }
            .filter { rec ->
                q.isBlank() || listOfNotNull(
                    rec.senderRefNumber,
                    rec.wirNumber,
                    rec.resolvedLocation(),
                    rec.resolvedSoilType(),
                    rec.testingDate,
                    rec.packageName
                ).any { it.lowercase().contains(q) }
            }
            .sortedWith(compareByDescending<FdtRecord> { it.testingDate }.thenByDescending { it.serialNumber })
    }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val kind = pendingGalleryKind
            val encoded = SitePhotoUtils.compressUriToDataUri(
                context = context,
                uri = uri,
                kind = kind,
                enhanceContrast = kind != AttachmentKind.SITE_PHOTO
            )
            if (encoded != null) {
                onAddSitePhoto(encoded, if (kind == AttachmentKind.SITE_PHOTO) "" else kind.badgeLabel, kind)
            }
        }
    }

    val requestFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "application/pdf"
            onScanRequestFile(uri, mime)
        }
    }

    val labPdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val targetId = labScanTargetRecordId ?: form.editingRecordId
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "application/pdf"
            showLabScanDialog = true
            onScanLabFile(uri, mime, targetId)
        }
    }

    val threshold = form.acceptanceThreshold.trim().toDoubleOrNull()
    val requiredCount = form.requiredTests.toIntOrNull() ?: 1
    val completedCount = form.spots.count {
        (it.compactionPct != null && it.compactionPct > 0.0) ||
            it.resultEnum == FdtResult.PASS ||
            it.resultEnum == FdtResult.FAIL
    }
    val incompleteWarning = completedCount < requiredCount
    val vErrors = form.validationErrors
    val projectNameErr = if (form.showValidationErrors || form.projectName.isNotEmpty()) vErrors.projectNameError else null
    val testLocationErr = if (form.showValidationErrors) vErrors.testLocationError else null
    val senderRefErr = if (form.showValidationErrors) vErrors.senderRefError else null
    val thresholdErr = if (form.showValidationErrors || form.acceptanceThreshold.isNotEmpty()) vErrors.acceptanceThresholdError else null
    val groupingOptions = remember(form.groupingType, effectiveProject.packageOptions) {
        when (form.groupingType) {
            "Zone" -> (listOf("Zone-1", "Zone-2", "Zone-3", "Zone-06(3B)") + effectiveProject.packageOptions).distinct()
            "Sheet" -> (listOf("Sheet-01", "Sheet-02", "Sheet-05", "Sheet-09") + effectiveProject.packageOptions).distinct()
            else -> effectiveProject.packageOptions
        }
    }
    val retestCandidateRecords = remember(projectRecords, form.editingRecordId) {
        projectRecords
            .filter { !it.archived && it.id != form.editingRecordId }
            .sortedWith(
                compareByDescending<FdtRecord> { it.overallResultEnum == FdtResult.FAIL }
                    .thenByDescending { it.testingDate }
                    .thenByDescending { it.serialNumber }
            )
    }
    var showRetestParentMenu by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 840.dp)
                .testTag("entry_screen_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // AI WIR / Request Scanner Card
            item {
                SectionCard(
                    title = "AI WIR / Request Scanner",
                    subtitle = "Capture or upload a WIR / FDT request sheet to auto-fill chainage, layer, MDD/OMC & spots.",
                    leadingIcon = Icons.Default.DocumentScanner,
                    modifier = Modifier.testTag("entry_scan_request_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { activeCameraMode = CameraMode.REQUEST_SCAN },
                            enabled = requestScanState !is RequestScanUiState.Loading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1.15f)
                                .height(48.dp)
                                .testTag("entry_scan_camera_btn")
                        ) {
                            Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("SCAN WIR / FORM", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                requestFilePicker.launch(arrayOf("application/pdf", "image/*"))
                            },
                            enabled = requestScanState !is RequestScanUiState.Loading,
                            modifier = Modifier
                                .weight(0.95f)
                                .height(48.dp)
                                .testTag("entry_scan_file_btn")
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Upload PDF/Img", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    when (requestScanState) {
                        is RequestScanUiState.Idle -> Unit
                        is RequestScanUiState.Loading -> {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Scanning WIR / FDT request sheet with Gemini AI...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        is RequestScanUiState.Error -> {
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
                                        text = requestScanState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = FailRed,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = onClearRequestScanError) {
                                        Text("Dismiss")
                                    }
                                }
                            }
                        }
                    }

                    if (form.scannedWirSourceUri != null ||
                        form.scannedConfidence != null ||
                        form.uncertainFields.isNotEmpty() ||
                        form.duplicateWirWarning != null
                    ) {
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            color = PassGreenContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, PassGreen.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("scanned_wir_review_card")
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = PassGreen, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Data Extracted — Review & Edit Below",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = PassGreen
                                        )
                                    }
                                    form.scannedConfidence?.let { conf ->
                                        Surface(color = PrimaryBlueContainer, shape = RoundedCornerShape(8.dp)) {
                                            Text(
                                                text = "Confidence ${(conf * 100).toInt()}%",
                                                color = PrimaryBlue,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    form.scannedWirSourceUri?.let { srcUri ->
                                        val wirAtt = form.sitePhotos.firstOrNull { it.attachmentKindEnum == AttachmentKind.WIR_FORM }
                                            ?: SitePhotoAttachment(
                                                photoId = "wir_preview",
                                                dataUri = srcUri,
                                                caption = "Scanned WIR ${form.wirNumber}",
                                                attachmentType = AttachmentKind.WIR_FORM.name
                                            )
                                        AsyncImage(
                                            model = srcUri,
                                            contentDescription = "Original scanned WIR form",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .width(86.dp)
                                                .height(108.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { previewAttachment = wirAtt }
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = "WIR: ${form.wirNumber.ifBlank { "-" }} • Ref: ${form.senderRefNumber.ifBlank { "-" }}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (!form.contractorRefNote.isNullOrBlank()) {
                                            Text(
                                                text = "Contractor Ref: ${form.contractorRefNote}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = "Loc: ${form.testLocation.ifBlank { "-" }} • Layer: ${form.layerReference}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "All fields remain editable below before saving.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                form.duplicateWirWarning?.let { dupWarn ->
                                    Surface(
                                        color = FailRedContainer,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.Warning, contentDescription = null, tint = FailRed, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = dupWarn,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = FailRed,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }

                                if (form.uncertainFields.isNotEmpty()) {
                                    Surface(
                                        color = ManualAmberContainer,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Check uncertain extracted fields: ${form.uncertainFields.joinToString(", ")}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ManualAmber,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Separate Inside (In-Situ) Wet Density Calculator Panel (Expandable Inline + Full Screen)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        color = PrimaryBlueContainer.copy(alpha = 0.35f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showInsideWetPanel = !showInsideWetPanel }
                            .testTag("entry_open_wet_calc_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    Icons.Default.Calculate,
                                    contentDescription = null,
                                    tint = PrimaryBlue,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Inside (In-Situ) Wet Density Calculation Panel",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Compute wet density from sand-in-hole / cutter weights",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(
                                    onClick = { showInsideWetPanel = !showInsideWetPanel },
                                    modifier = Modifier.testTag("entry_toggle_inside_wet_calc_btn")
                                ) {
                                    Text(if (showInsideWetPanel) "Hide" else "Panel", fontWeight = FontWeight.Bold)
                                }
                                TextButton(onClick = onOpenWetDensityCalc) {
                                    Text("Full Calc")
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = showInsideWetPanel) {
                        InsideWetDensityCalculatorPanel(
                            initialStandard = form.testingStandard,
                            onStandardChange = { std ->
                                onUpdateForm {
                                    it.copy(
                                        testingStandard = std,
                                        testMethod = std.defaultMethod
                                    )
                                }
                            },
                            onApplyWetDensity = { wetDensityGcc, sandInHoleGrams, _, methodLabel ->
                                val targetSpot = form.spots.firstOrNull()
                                if (targetSpot != null) {
                                    onUpdateSpot(
                                        targetSpot.spotId,
                                        null,
                                        null,
                                        null,
                                        null,
                                        String.format(java.util.Locale.US, "%.3f", wetDensityGcc),
                                        null,
                                        sandInHoleGrams?.let { String.format(java.util.Locale.US, "%.1f", it) },
                                        null,
                                        null,
                                        null,
                                        null,
                                        null,
                                        null,
                                        null
                                    )
                                }
                                val resolvedStd = FdtTestingStandard.fromRaw(methodLabel)
                                onUpdateForm {
                                    it.copy(
                                        testingStandard = resolvedStd,
                                        testMethod = resolvedStd.code
                                    )
                                }
                                showInsideWetPanel = false
                            },
                            modifier = Modifier
                        )
                    }
                }
            }

            // Section A: Field Test Data (Read-only Project Selector, Grouping Package/Zone/Sheet, Road/Structure, Ref, Date)
            item {
                SectionCard(
                    title = if (form.editingRecordId != null) "Edit FDT: ${form.senderRefNumber}" else "A. Field Test Data",
                    subtitle = "Contract: ${effectiveProject.contractNumber} • Project, grouping, road/structure & WIR metadata",
                    leadingIcon = Icons.Default.EditLocationAlt,
                    action = if (form.materialSerialLabel.isNotBlank()) {
                        {
                            Surface(
                                color = DeepTestContainer,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.testTag("entry_material_serial_badge")
                            ) {
                                Text(
                                    text = form.materialSerialLabel,
                                    color = DeepTestIndigo,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    } else null
                ) {
                    if (!effectiveProject.consultantRequestTemplateFileName.isNullOrBlank()) {
                        Surface(
                            color = PassGreenContainer.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, PassGreen.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "Consultant Sample Request Template: ${effectiveProject.consultantRequestTemplateFileName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PassGreen
                                )
                                if (!effectiveProject.consultantRequestTemplateNotes.isNullOrBlank()) {
                                    Text(
                                        text = effectiveProject.consultantRequestTemplateNotes,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    // 1. Read-Only Existing Project Selector (Cannot type/edit Project Name)
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = form.projectName.ifBlank { "Select an existing project" },
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Project Name (Switch Existing Only) *") },
                            isError = projectNameErr != null,
                            supportingText = {
                                Text(
                                    projectNameErr
                                        ?: if (activeProjectsList.size > 1) "Tap to switch to another existing project (read-only)"
                                        else "Locked to project record — manage projects in Projects & Settings"
                                )
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { if (activeProjectsList.isNotEmpty()) showProjectDropdown = true },
                                    modifier = Modifier.testTag("entry_project_dropdown_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = "Switch existing project"
                                    )
                                }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = activeProjectsList.isNotEmpty()) { showProjectDropdown = true }
                                .testTag("entry_project_name_input")
                        )
                        DropdownMenu(
                            expanded = showProjectDropdown,
                            onDismissRequest = { showProjectDropdown = false }
                        ) {
                            activeProjectsList.forEach { projOption ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(projOption.projectName, fontWeight = FontWeight.SemiBold)
                                            if (projOption.contractNumber.isNotBlank()) {
                                                Text(
                                                    projOption.contractNumber,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    },
                                    onClick = {
                                        showProjectDropdown = false
                                        onSwitchProject(projOption.id)
                                    }
                                )
                            }
                        }
                    }

                    if (activeProjectsList.isEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = onOpenProjectsScreen,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Create a Project in Projects & Settings")
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    // 2. Pure Manual Soil Type Entry (No Suggestions)
                    OutlinedTextField(
                        value = form.soilType,
                        onValueChange = { v -> onUpdateForm { it.copy(soilType = v) } },
                        label = { Text("Soil Type (Manual Entry) *") },
                        placeholder = { Text("Enter required soil classification manually") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Terrain,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("entry_soil_type_input")
                    )

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = form.testingDate,
                            onValueChange = { v -> onUpdateForm { it.copy(testingDate = v) } },
                            label = { Text("Testing Date") },
                            placeholder = { Text("YYYY-MM-DD") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = form.wirNumber,
                            onValueChange = { v -> onUpdateForm { it.copy(wirNumber = v) } },
                            label = { Text("ITR / WIR Number") },
                            placeholder = { Text("WIR-001") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = form.senderRefNumber,
                            onValueChange = { v ->
                                onUpdateForm { it.copy(senderRefNumber = v, isManualRefOverride = true) }
                            },
                            label = { Text("Request / Sender Ref No *") },
                            isError = senderRefErr != null,
                            supportingText = senderRefErr?.let { err -> { Text(err) } },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("entry_sender_ref_input")
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    "Manual Ref",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Switch(
                                    checked = form.isManualRefOverride,
                                    onCheckedChange = { manual ->
                                        onUpdateForm {
                                            it.copy(
                                                isManualRefOverride = manual,
                                                senderRefNumber = if (!manual) {
                                                    FdtCalculations.formatReferenceNumber(
                                                        effectiveProject.refPrefix,
                                                        effectiveProject.nextRefSequence
                                                    )
                                                } else it.senderRefNumber
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    // 3. Editable Grouping Type (Package / Zone / Sheet) + Manual Road / Structure
                    Text(
                        text = "Project Grouping Type (Editable: Package / Zone / Sheet)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("Package", "Zone", "Sheet").forEach { mode ->
                            FilterChip(
                                selected = form.groupingType.equals(mode, ignoreCase = true),
                                onClick = { onUpdateForm { it.copy(groupingType = mode) } },
                                label = { Text(mode) },
                                modifier = Modifier.testTag("entry_grouping_mode_${mode.lowercase()}")
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OptionPickerField(
                            label = form.groupingType.ifBlank { "Package" },
                            selected = form.packageName,
                            options = groupingOptions,
                            placeholder = "Type or pick ${form.groupingType}",
                            onSelect = { v ->
                                onUpdateForm {
                                    when (it.groupingType) {
                                        "Zone" -> it.copy(packageName = v, zone = v)
                                        "Sheet" -> it.copy(packageName = v, sheetNo = v)
                                        else -> it.copy(packageName = v)
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            fieldModifier = Modifier.testTag("entry_grouping_value_input")
                        )
                        OutlinedTextField(
                            value = form.roadStructure,
                            onValueChange = { v -> onUpdateForm { it.copy(roadStructure = v) } },
                            label = { Text("Road / Structure") },
                            placeholder = { Text("Enter road / structure manually") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("entry_road_structure_input")
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showProctorPresetsDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("entry_proctor_presets_btn")
                    ) {
                        Icon(Icons.Default.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (proctorPresets.isEmpty()) "Save / Apply Proctor MDD/OMC Preset"
                            else "Apply Proctor Preset (${proctorPresets.size} saved)"
                        )
                    }
                    if (showProctorPresetsDialog) {
                        ProctorPresetsDialog(
                            presets = proctorPresets,
                            layerSuggestions = effectiveProject.layerOptions,
                            onDismiss = { showProctorPresetsDialog = false },
                            onSavePreset = onSaveProctorPreset,
                            onDeletePreset = onDeleteProctorPreset,
                            onApplyPreset = onApplyProctorPreset
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = form.fdtReportNumber,
                            onValueChange = { v -> onUpdateForm { it.copy(fdtReportNumber = v) } },
                            label = { Text("FDT Report Number") },
                            placeholder = { Text("e.g., FDT-RPT-001") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("entry_fdt_report_number_input")
                        )
                        OutlinedTextField(
                            value = form.laboratoryName,
                            onValueChange = { v -> onUpdateForm { it.copy(laboratoryName = v) } },
                            label = { Text("Laboratory Name") },
                            placeholder = { Text("e.g., Central GeoLab") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("entry_laboratory_name_input")
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Test Method (ASTM / BSEN Only) *",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FdtTestingStandard.entries.forEach { std ->
                            FilterChip(
                                selected = form.testingStandard == std,
                                onClick = {
                                    onUpdateForm {
                                        it.copy(
                                            testingStandard = std,
                                            testMethod = std.code
                                        )
                                    }
                                },
                                label = { Text("${std.code} Standard") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("entry_standard_${if (std == FdtTestingStandard.ASTM) "astm" else "bsen"}")
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Test Category",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FdtTestCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = form.testCategory == cat,
                                onClick = { onUpdateForm { it.copy(testCategory = cat) } },
                                label = { Text(cat.label) },
                                modifier = Modifier.testTag("entry_category_${cat.name.lowercase()}")
                            )
                        }
                    }
                    if (form.testCategory == FdtTestCategory.RETEST && form.editingRecordId == null) {
                        Spacer(Modifier.height(8.dp))
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { showRetestParentMenu = true },
                                enabled = retestCandidateRecords.isNotEmpty(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("entry_link_parent_fdt_btn")
                            ) {
                                Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (!form.parentFdtRef.isNullOrBlank()) {
                                        "Parent FDT: ${form.parentFdtRef} (${form.senderRefNumber})"
                                    } else if (retestCandidateRecords.isEmpty()) {
                                        "No Prior FDTs Available to Link"
                                    } else {
                                        "Connect Old FDT for Retest (Auto Rev 01/02)"
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            DropdownMenu(
                                expanded = showRetestParentMenu,
                                onDismissRequest = { showRetestParentMenu = false }
                            ) {
                                retestCandidateRecords.take(30).forEach { candidate ->
                                    val (previewRev, _) = FdtCalculations.formatRetestRevisionRef(
                                        parentRef = candidate.senderRefNumber,
                                        existingRecords = projectRecords,
                                        parentId = candidate.id
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(
                                                    text = "${candidate.senderRefNumber} -> $previewRev",
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "${candidate.overallResultEnum.label} • ${candidate.resolvedLocation()} • ${candidate.testingDate}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        },
                                        onClick = {
                                            showRetestParentMenu = false
                                            onSelectRetestParent(candidate)
                                        }
                                    )
                                }
                            }
                        }
                    }
                    if (!form.parentFdtRef.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            color = PendingOrangeContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Connected Retest -> Parent FDT: ${form.parentFdtRef} (${form.senderRefNumber})",
                                style = MaterialTheme.typography.labelLarge,
                                color = PendingOrange,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // 4. Separate Chainage Panel inside Field Test Data
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("entry_chainage_panel")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.EditLocationAlt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Chainage & Site Location Panel",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            OutlinedTextField(
                                value = form.testLocation,
                                onValueChange = { v -> onUpdateForm { it.copy(testLocation = v) } },
                                label = { Text("Test Location / Chainage Summary *") },
                                placeholder = { Text("e.g., Ch. 10+150 Main Carriageway Lift-3") },
                                isError = testLocationErr != null,
                                supportingText = {
                                    Text(testLocationErr ?: "Exact field location, chainage, or structure reference")
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("entry_test_location_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = form.chainageFrom,
                                    onValueChange = { v -> onUpdateForm { it.copy(chainageFrom = v) } },
                                    label = { Text("Chainage From") },
                                    placeholder = { Text("e.g., 10+100") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("entry_chainage_from_input")
                                )
                                OutlinedTextField(
                                    value = form.chainageTo,
                                    onValueChange = { v -> onUpdateForm { it.copy(chainageTo = v) } },
                                    label = { Text("Chainage To") },
                                    placeholder = { Text("e.g., 10+250") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("entry_chainage_to_input")
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OptionPickerField(
                                    label = "Offset / Side",
                                    selected = form.side,
                                    options = effectiveProject.sideOptions,
                                    onSelect = { v -> onUpdateForm { it.copy(side = v) } },
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = form.trenchNo,
                                    onValueChange = { v -> onUpdateForm { it.copy(trenchNo = v) } },
                                    label = { Text("Trench / Ch No") },
                                    placeholder = { Text("TT-3B1-175A") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("entry_trench_no_input")
                                )
                            }
                        }
                    }
                }
            }

            // Section B: Layer (Soil Types Only), Editable Acceptance Criteria & Lab Proctor Reference
            item {
                SectionCard(
                    title = "B. Layer (Soil Type), Acceptance Criteria & Proctor",
                    subtitle = if (threshold != null) {
                        "Configured Acceptance Criterion: >= $threshold% (Editable below)"
                    } else {
                        "Manual QA/QC Assessment active — enter % threshold or choose preset"
                    },
                    leadingIcon = Icons.Default.Layers
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = form.layerReference,
                            onValueChange = { v -> onUpdateForm { it.copy(layerReference = v) } },
                            label = { Text("Layer Reference (Soil Type)") },
                            placeholder = { Text("Enter layer / soil type manually") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1.25f)
                                .testTag("entry_layer_reference_input")
                        )
                        OutlinedTextField(
                            value = form.layerRefNo,
                            onValueChange = { v -> onUpdateForm { it.copy(layerRefNo = v) } },
                            label = { Text("Layer No.") },
                            singleLine = true,
                            modifier = Modifier.weight(0.75f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = form.acceptanceThreshold,
                        onValueChange = { v ->
                            onUpdateForm {
                                it.copy(
                                    acceptanceThreshold = v,
                                    isAcceptanceThresholdCustom = true
                                )
                            }
                        },
                        label = { Text("Configured Acceptance Criteria (%)") },
                        placeholder = { Text("e.g., 95.0 (leave blank for Manual)") },
                        isError = thresholdErr != null,
                        supportingText = {
                            Text(thresholdErr ?: "Editable minimum compaction % required for PASS")
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("entry_acceptance_threshold_input")
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("95.0" to "95%", "98.0" to "98%", "100.0" to "100%", "" to "Manual").forEach { (valStr, chipLabel) ->
                            val isSelected = if (valStr.isBlank()) {
                                form.acceptanceThreshold.isBlank()
                            } else {
                                form.acceptanceThreshold.toDoubleOrNull() == valStr.toDoubleOrNull()
                            }
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    onUpdateForm {
                                        it.copy(
                                            acceptanceThreshold = valStr,
                                            isAcceptanceThresholdCustom = true
                                        )
                                    }
                                },
                                label = { Text(chipLabel) }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showProctorPresetsDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("entry_proctor_presets_btn")
                    ) {
                        Icon(Icons.Default.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (proctorPresets.isEmpty()) "Save / Apply Proctor MDD/OMC Preset"
                            else "Apply Proctor Preset (${proctorPresets.size} saved)"
                        )
                    }
                    if (showProctorPresetsDialog) {
                        ProctorPresetsDialog(
                            presets = proctorPresets,
                            layerSuggestions = effectiveProject.layerOptions,
                            onDismiss = { showProctorPresetsDialog = false },
                            onSavePreset = onSaveProctorPreset,
                            onDeletePreset = onDeleteProctorPreset,
                            onApplyPreset = onApplyProctorPreset
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = form.mdd,
                            onValueChange = { v -> onUpdateForm { it.copy(mdd = v) } },
                            label = { Text("Lab MDD (g/cc)") },
                            placeholder = { Text("e.g., 2.18") },
                            isError = vErrors.mddError != null,
                            supportingText = {
                                Text(vErrors.mddError ?: "Max Dry Density (1.20–2.65)")
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("entry_mdd_input")
                        )
                        OutlinedTextField(
                            value = form.omc,
                            onValueChange = { v -> onUpdateForm { it.copy(omc = v) } },
                            label = { Text("Lab OMC (%)") },
                            placeholder = { Text("e.g., 7.2") },
                            isError = vErrors.omcError != null,
                            supportingText = {
                                Text(vErrors.omcError ?: "Optimum Moisture (0.5–40%)")
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("entry_omc_input")
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = form.layerThicknessMm,
                            onValueChange = { v -> onUpdateForm { it.copy(layerThicknessMm = v) } },
                            label = { Text("Thickness (mm)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = form.requiredTests,
                            onValueChange = { v -> onUpdateForm { it.copy(requiredTests = v) } },
                            label = { Text("Required Tests") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    val fdtQualityMtrs = remember(materialRequests) {
                        materialRequests.filter { !it.archived && it.relatedToFdt }
                    }
                    var showQualityRefDropdown by remember { mutableStateOf(false) }
                    val targetMat = form.soilType.ifBlank { form.layerReference }.trim()
                    val hasMatchingMtr = remember(fdtQualityMtrs, targetMat, form.qualityTestReportRef) {
                        form.qualityTestReportRef.isNotBlank() || (targetMat.isNotBlank() && fdtQualityMtrs.any { m ->
                            (m.materialName.contains(targetMat, ignoreCase = true) ||
                                targetMat.contains(m.materialName, ignoreCase = true) ||
                                m.layerOrStructure.equals(targetMat, ignoreCase = true)) &&
                                m.statusEnum != MaterialTestingRequestStatus.COMPLETED_FAIL
                        })
                    }
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = form.qualityTestReportRef,
                            onValueChange = { v -> onUpdateForm { it.copy(qualityTestReportRef = v) } },
                            label = { Text("Quality Test Report Ref") },
                            placeholder = { Text("e.g., QTR-001 or Lab Approval Report #") },
                            singleLine = true,
                            trailingIcon = {
                                if (fdtQualityMtrs.isNotEmpty()) {
                                    TextButton(onClick = { showQualityRefDropdown = true }) {
                                        Text("Pick", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("entry_quality_report_ref_input")
                        )
                        DropdownMenu(
                            expanded = showQualityRefDropdown,
                            onDismissRequest = { showQualityRefDropdown = false }
                        ) {
                            fdtQualityMtrs.forEach { mtr ->
                                val refVal = mtr.labReportNumber?.takeIf { it.isNotBlank() } ?: mtr.requestNumber
                                DropdownMenuItem(
                                    text = { Text("$refVal • ${mtr.materialName} (${mtr.statusEnum.label})") },
                                    onClick = {
                                        showQualityRefDropdown = false
                                        onUpdateForm {
                                            it.copy(
                                                qualityTestReportRef = refVal,
                                                mdd = if (it.mdd.isBlank() && mtr.mddValue != null) mtr.mddValue.toString() else it.mdd,
                                                omc = if (it.omc.isBlank() && mtr.omcValue != null) mtr.omcValue.toString() else it.omc
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                    if (targetMat.isNotBlank() && !hasMatchingMtr) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            color = ManualAmberContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ManualAmber.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = ManualAmber, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "No Quality Test Report logged for '$targetMat'. Raise a Lab Quality Report Request now?",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Navy800,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = {
                                        onRaiseQualityReportRequest(
                                            targetMat,
                                            form.senderRefNumber.ifBlank { "FDT-NEW" },
                                            form.testingStandard
                                        )
                                    },
                                    modifier = Modifier.testTag("entry_raise_quality_report_btn")
                                ) {
                                    Text("Raise Request", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            // Section C Header: Test Locations / Spots
            item {
                SectionCard(
                    title = "C. Test Spots & Compaction ($completedCount/$requiredCount)",
                    subtitle = "Spot locations, offsets & compaction status (use Wet Density Calc for site weights)",
                    leadingIcon = Icons.Default.Science,
                    action = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    runCatching {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Say wet density & moisture % (e.g. wet 2.28 moisture 7.5)")
                                        }
                                        voiceEntryLauncher.launch(intent)
                                    }.onFailure {
                                        voiceFeedback = "Voice input not available on this device."
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("entry_voice_reading_btn")
                            ) {
                                Icon(Icons.Default.Mic, contentDescription = "Dictate wet density and moisture")
                            }
                            OutlinedButton(
                                onClick = { showBulkGridDialog = true },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("entry_bulk_grid_btn")
                            ) {
                                Icon(Icons.Default.GridOn, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Bulk", maxLines = 1)
                            }
                            Button(
                                onClick = onAddSpot,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("add_test_spot_btn")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("ADD", maxLines = 1)
                            }
                        }
                    }
                ) {
                    voiceFeedback?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    if (showBulkGridDialog) {
                        MultiSpotBulkEntryDialog(
                            initialSpots = form.spots,
                            mdd = form.mdd.toDoubleOrNull(),
                            threshold = threshold,
                            positionOptions = effectiveProject.spotPositionOptions,
                            onDismiss = { showBulkGridDialog = false },
                            onApplySpots = { updated ->
                                onApplyBulkSpots(updated)
                                showBulkGridDialog = false
                            }
                        )
                    }
                    if (incompleteWarning) {
                        Surface(
                            color = PendingOrangeContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = PendingOrange)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Completed tests ($completedCount) fewer than required ($requiredCount). Incomplete tests are never marked PASS.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PendingOrange
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    if (threshold == null) {
                        Surface(
                            color = ManualAmberContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Manual Assessment mode — enter an Acceptance Criteria (%) above or choose PASS/FAIL per spot.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ManualAmber,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }

            itemsIndexed(form.spots, key = { _, s -> s.spotId }) { idx, spot ->
                SpotEditorCard(
                    index = idx,
                    spot = spot,
                    groupingType = form.groupingType,
                    positionOptions = effectiveProject.spotPositionOptions,
                    threshold = threshold,
                    canDelete = form.spots.size > 1,
                    onUpdateSpot = onUpdateSpot,
                    onRemove = { onRemoveSpot(spot.spotId) }
                )
            }

            // Section D: Test Location Photos (CameraX), WIR/Lab Attachments, Handwritten Notes & Sketches
            item {
                SectionCard(
                    title = "D. Site Photos, Notes & WIR (${form.sitePhotos.size}/20)",
                    subtitle = "Capture location photo or handwritten sketch via CameraX — stored with URI in Firestore",
                    leadingIcon = Icons.Default.PhotoCamera
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { activeCameraMode = CameraMode.SITE_PHOTO },
                            enabled = form.sitePhotos.size < 20,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1.1f)
                                .height(48.dp)
                                .testTag("open_camerax_btn")
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = "Capture Photo of test location", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Capture Photo", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        OutlinedButton(
                            onClick = { activeCameraMode = CameraMode.NOTE_SKETCH },
                            enabled = form.sitePhotos.size < 20,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_camerax_note_sketch_btn")
                        ) {
                            Icon(Icons.Default.Draw, contentDescription = "Capture Note or Sketch", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Note / Sketch", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        OutlinedButton(
                            onClick = {
                                pendingGalleryKind = AttachmentKind.SITE_PHOTO
                                galleryPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = form.sitePhotos.size < 20,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("pick_gallery_photo_btn")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = "Pick Location Image", modifier = Modifier.size(18.dp))
                        }
                    }

                    if (form.sitePhotos.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(form.sitePhotos, key = { it.photoId }) { photo ->
                                SitePhotoCard(
                                    photo = photo,
                                    onPreview = { previewAttachment = photo },
                                    onCaptionChange = { onUpdateSitePhotoCaption(photo.photoId, it) },
                                    onRemove = { onRemoveSitePhoto(photo.photoId) }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(10.dp))
                    // Lab Test Report PDF Upload & OCR Auto-Collect Card
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("entry_lab_report_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Laboratory Test Report (PDF Copy OCR)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    color = if (form.labReportNumber.isNullOrBlank()) PendingOrangeContainer else PassGreenContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = form.labReportNumber ?: LabReportStatus.fromRaw(form.labReportStatus).label,
                                        color = if (form.labReportNumber.isNullOrBlank()) PendingOrange else PassGreen,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (form.labFieldDensity != null || form.labCompactionPct != null) {
                                Text(
                                    text = "Collected Lab Result — Dry Density: ${FdtCalculations.formatNumber(form.labFieldDensity, 3)} g/cc • Compaction: ${FdtCalculations.formatPercent(form.labCompactionPct)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PassGreen
                                )
                            } else {
                                Text(
                                    text = "Upload the Lab Test Report PDF to scan OCR and automatically fill Lab MDD, OMC, Dry Density & Compaction into the register.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        labScanTargetRecordId = form.editingRecordId
                                        finishAfterLabScan = false
                                        labPdfPicker.launch(arrayOf("application/pdf", "image/*"))
                                    },
                                    enabled = labScanState !is LabScanUiState.Loading,
                                    colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = PureWhite),
                                    modifier = Modifier
                                        .weight(1.25f)
                                        .height(48.dp)
                                        .testTag("entry_upload_lab_pdf_btn")
                                ) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Upload Lab PDF (OCR)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = {
                                        labScanTargetRecordId = form.editingRecordId
                                        finishAfterLabScan = false
                                        activeCameraMode = CameraMode.LAB_REPORT_SCAN
                                    },
                                    enabled = labScanState !is LabScanUiState.Loading,
                                    modifier = Modifier
                                        .weight(0.85f)
                                        .height(48.dp)
                                        .testTag("entry_scan_lab_cam_btn")
                                ) {
                                    Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Scan Cam", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            // Section E: Remarks & Save Options
            item {
                SectionCard(
                    title = "E. Remarks & Save FDT Record",
                    leadingIcon = Icons.Default.NoteAdd
                ) {
                    OutlinedTextField(
                        value = form.remarks,
                        onValueChange = { v -> onUpdateForm { it.copy(remarks = v) } },
                        label = { Text("Remarks / Field Notes") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )
                    if (form.spots.any { it.resultEnum == FdtResult.FAIL } || form.testCategory == FdtTestCategory.RETEST) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = form.correctiveAction,
                            onValueChange = { v -> onUpdateForm { it.copy(correctiveAction = v) } },
                            label = { Text("Corrective Action Taken / Planned") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2
                        )
                    }

                    val previewSpot = form.spots.firstOrNull()
                    if (form.testLocation.isNotBlank() || form.projectName.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("entry_record_preview_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Ready to Save to Firestore",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Project Ref: ${form.projectName.ifBlank { "-" }} (${form.senderRefNumber.ifBlank { "-" }})",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "Location: ${form.testLocation.ifBlank { "-" }} • ${form.groupingType}: ${form.packageName.ifBlank { "-" }}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "Soil / Layer: ${form.soilType.ifBlank { form.layerReference }} • Criteria: ${threshold?.let { ">=${FdtCalculations.formatNumber(it, 1)}%" } ?: "Manual"} • Compaction: ${FdtCalculations.formatPercent(previewSpot?.compactionPct)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onSave(FdtStatus.DRAFT, false) },
                            enabled = !form.isSaving,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_draft_btn")
                        ) {
                            Text("Save Draft", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        Button(
                            onClick = { onSave(FdtStatus.SAVED, false) },
                            enabled = !form.isSaving,
                            modifier = Modifier
                                .weight(1.2f)
                                .height(48.dp)
                                .testTag("save_fdt_btn"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save FDT", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onSave(FdtStatus.SAVED, true) },
                            enabled = !form.isSaving,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Save & Add Another", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        Button(
                            onClick = { onSave(FdtStatus.SUBMITTED, false) },
                            enabled = !form.isSaving,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("submit_review_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = PassGreen, contentColor = PureWhite)
                        ) {
                            Text("Submit Review", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Export Formatted FDT Report PDF",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onExportCurrentPdf(true, false) },
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("entry_share_pdf_btn")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Share formatted FDT PDF", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { onExportCurrentPdf(false, true) },
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("entry_print_pdf_btn")
                        ) {
                            Icon(Icons.Default.Print, contentDescription = "Print formatted FDT PDF", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Print PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            // Section F: Previous FDT Records in the Same Project (Review & Reference)
            item {
                SectionCard(
                    title = "F. Previous FDT Records — ${effectiveProject.projectName} (${previousProjectRecords.size})",
                    subtitle = "Quickly review past tests in the same project or copy their Soil Type / MDD / OMC reference",
                    leadingIcon = Icons.Default.History,
                    modifier = Modifier.testTag("entry_previous_fdt_list")
                ) {
                    OutlinedTextField(
                        value = prevSearchQuery,
                        onValueChange = { prevSearchQuery = it },
                        placeholder = { Text("Search past Ref, WIR, Chainage or Soil Type") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("entry_previous_fdt_search")
                    )
                    Spacer(Modifier.height(10.dp))
                    if (previousProjectRecords.isEmpty()) {
                        Text(
                            text = if (projectRecords.isEmpty()) {
                                "No previous FDT records in this project yet."
                            } else {
                                "No previous FDT records match '$prevSearchQuery'."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            previousProjectRecords.take(12).forEach { prev ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("prev_fdt_card_${prev.senderRefNumber}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${prev.senderRefNumber} • ${prev.testingDate}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "WIR: ${prev.wirNumber ?: "-"} • Loc: ${prev.resolvedLocation()}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val soilLabel = prev.resolvedSoilType().ifBlank { prev.layerReference ?: "-" }
                                                Text(
                                                    text = "Soil: $soilLabel • MDD: ${FdtCalculations.formatNumber(prev.mdd, 3)} • OMC: ${FdtCalculations.formatNumber(prev.omc, 1)}% • Lab: ${prev.labReportStatusEnum.label}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            ResultBadge(prev.overallResultEnum)
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { onApplyPreviousReference(prev) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(44.dp)
                                                    .testTag("use_prev_ref_${prev.senderRefNumber}")
                                            ) {
                                                Text("Use Soil/MDD Ref", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            TextButton(
                                                onClick = { onOpenPreviousRecord(prev) },
                                                modifier = Modifier
                                                    .height(44.dp)
                                                    .testTag("open_prev_fdt_${prev.senderRefNumber}")
                                            ) {
                                                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Open")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showRequestScanPrompt && form.editingRecordId == null) {
        AlertDialog(
            onDismissRequest = onDismissRequestScanPrompt,
            modifier = Modifier.testTag("fdt_request_scan_prompt_dialog"),
            icon = {
                Icon(
                    imageVector = Icons.Default.DocumentScanner,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Scan FDT Request Page?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Scan your FDT Request Sheet to automatically collect WIR number, location/chainage, layer details, MDD/OMC, and test spots.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                        onClick = {
                            onDismissRequestScanPrompt()
                            activeCameraMode = CameraMode.REQUEST_SCAN
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("prompt_scan_camera_btn")
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Take Photo of Request Page")
                    }
                    OutlinedButton(
                        onClick = {
                            onDismissRequestScanPrompt()
                            requestFilePicker.launch(arrayOf("application/pdf", "image/*"))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("prompt_scan_file_btn")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Upload Request PDF / Image")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = onDismissRequestScanPrompt,
                    modifier = Modifier.testTag("prompt_enter_manually_btn")
                ) {
                    Text("Enter Manually")
                }
            }
        )
    }

    if (pendingLabUploadRecord != null && !showLabScanDialog) {
        AlertDialog(
            onDismissRequest = { onDismissLabUploadPrompt(false) },
            modifier = Modifier.testTag("lab_pdf_upload_prompt_dialog"),
            icon = {
                Icon(
                    imageVector = Icons.Default.PictureAsPdf,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Upload Lab Test Report (PDF)?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "FDT '${pendingLabUploadRecord.senderRefNumber}' is saved. Upload its Laboratory Test Report PDF copy now so OCR can automatically collect Lab MDD, OMC, Dry Density, Compaction %, and PASS/FAIL into the FDT Register.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                        onClick = {
                            labScanTargetRecordId = pendingLabUploadRecord.id
                            finishAfterLabScan = true
                            onDismissLabUploadPrompt(false)
                            labPdfPicker.launch(arrayOf("application/pdf", "image/*"))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = PureWhite),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("prompt_upload_lab_pdf_btn")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Upload Lab PDF (OCR)")
                    }
                    OutlinedButton(
                        onClick = {
                            labScanTargetRecordId = pendingLabUploadRecord.id
                            finishAfterLabScan = true
                            onDismissLabUploadPrompt(false)
                            activeCameraMode = CameraMode.LAB_REPORT_SCAN
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("prompt_scan_lab_cam_btn")
                    ) {
                        Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Scan Lab Report with Camera")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onExportCurrentPdf(true, false) },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share PDF", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onExportCurrentPdf(false, true) },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Print PDF", maxLines = 1)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { onDismissLabUploadPrompt(true) },
                    modifier = Modifier.testTag("prompt_skip_lab_pdf_btn")
                ) {
                    Text("Skip & Finish")
                }
            }
        )
    }

    if (showLabScanDialog && labScanState !is LabScanUiState.Idle) {
        AlertDialog(
            onDismissRequest = {
                showLabScanDialog = false
                finishAfterLabScan = false
                onClearLabScan()
            },
            title = { Text("Lab Report OCR — Auto-Collect") },
            text = {
                Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    when (labScanState) {
                        is LabScanUiState.Idle -> Unit
                        is LabScanUiState.Loading -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Scanning '${labScanState.sourceLabel}' with Gemini AI OCR...")
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        is LabScanUiState.Error -> Text(
                            text = labScanState.message,
                            color = FailRed
                        )
                        is LabScanUiState.Preview -> ScannedLabReportReviewCard(
                            preview = labScanState,
                            records = projectRecords,
                            preferredTargetRecordId = labScanTargetRecordId ?: form.editingRecordId,
                            isBusy = isBusy,
                            allowUnsavedTarget = form.editingRecordId == null && labScanTargetRecordId == null,
                            unsavedTargetLabel = "Current FDT (${form.senderRefNumber.ifBlank { "New" }})",
                            onApplyToUnsavedForm = { rptNo, st, dt, fd, comp, notes, mddVal, omcVal, wetVal, moistVal ->
                                showLabScanDialog = false
                                finishAfterLabScan = false
                                onApplyLabReportToForm(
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
                                    moistVal
                                )
                            },
                            onSave = { target, rptNo, st, dt, fd, comp, notes, mddVal, omcVal, wetVal, moistVal, applyReg ->
                                val shouldFinish = finishAfterLabScan
                                showLabScanDialog = false
                                finishAfterLabScan = false
                                labScanTargetRecordId = null
                                onSaveScannedLabReportToRecord(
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
                                    applyReg,
                                    if (shouldFinish) {
                                        { onDismissLabUploadPrompt(true) }
                                    } else null
                                )
                            },
                            onDismiss = {
                                showLabScanDialog = false
                                finishAfterLabScan = false
                                labScanTargetRecordId = null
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
                            showLabScanDialog = false
                            finishAfterLabScan = false
                            onClearLabScan()
                        }
                    ) { Text("Close") }
                }
            }
        )
    }

    val camMode = activeCameraMode
    if (camMode != null) {
        CameraCaptureDialog(
            initialKind = when (camMode) {
                CameraMode.NOTE_SKETCH -> AttachmentKind.HANDWRITTEN_NOTE
                CameraMode.SITE_PHOTO -> AttachmentKind.SITE_PHOTO
                CameraMode.REQUEST_SCAN -> AttachmentKind.WIR_FORM
                CameraMode.LAB_REPORT_SCAN -> AttachmentKind.LAB_REPORT
            },
            allowKindSelection = camMode != CameraMode.REQUEST_SCAN && camMode != CameraMode.LAB_REPORT_SCAN,
            targetRecordLabel = when (camMode) {
                CameraMode.REQUEST_SCAN -> "FDT Request Sheet Scan"
                CameraMode.LAB_REPORT_SCAN -> "Laboratory Test Report Scan"
                else -> form.senderRefNumber.takeIf { it.isNotBlank() }?.let { "Attach to $it" }
            },
            onDismiss = { activeCameraMode = null },
            onPhotoCaptured = { dataUri, caption, kind ->
                activeCameraMode = null
                when (camMode) {
                    CameraMode.SITE_PHOTO, CameraMode.NOTE_SKETCH -> onAddSitePhoto(dataUri, caption, kind)
                    CameraMode.REQUEST_SCAN -> onScanRequestCapturedPhoto(dataUri)
                    CameraMode.LAB_REPORT_SCAN -> {
                        showLabScanDialog = true
                        onScanLabCapturedPhoto(dataUri, labScanTargetRecordId ?: form.editingRecordId)
                    }
                }
            },
            onPickFromGallery = {
                activeCameraMode = null
                when (camMode) {
                    CameraMode.SITE_PHOTO -> {
                        pendingGalleryKind = AttachmentKind.SITE_PHOTO
                        galleryPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    CameraMode.NOTE_SKETCH -> {
                        pendingGalleryKind = AttachmentKind.HANDWRITTEN_NOTE
                        galleryPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    CameraMode.REQUEST_SCAN -> requestFilePicker.launch(
                        arrayOf("application/pdf", "image/*")
                    )
                    CameraMode.LAB_REPORT_SCAN -> labPdfPicker.launch(
                        arrayOf("application/pdf", "image/*")
                    )
                }
            }
        )
    }

    val previewItem = previewAttachment
    if (previewItem != null) {
        AttachmentPreviewDialog(
            attachment = previewItem,
            recordRef = form.senderRefNumber.takeIf { it.isNotBlank() },
            onDismiss = { previewAttachment = null }
        )
    }
}

@Composable
private fun SitePhotoCard(
    photo: SitePhotoAttachment,
    onPreview: () -> Unit,
    onCaptionChange: (String) -> Unit,
    onRemove: () -> Unit
) {
    val kind = photo.attachmentKindEnum
    val (badgeBg, badgeFg) = when (kind) {
        AttachmentKind.SITE_PHOTO -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        AttachmentKind.HANDWRITTEN_NOTE -> ManualAmberContainer to ManualAmber
        AttachmentKind.TECHNICAL_SKETCH -> DeepTestContainer to DeepTestIndigo
        AttachmentKind.WIR_FORM -> PrimaryBlueContainer to PrimaryBlue
        AttachmentKind.LAB_REPORT -> PassGreenContainer to PassGreen
        AttachmentKind.ORIGINAL_LAB_SCAN -> PrimaryBlueContainer to PrimaryBlue
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.width(205.dp)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Box(modifier = Modifier.fillMaxWidth()) {
                AsyncImage(
                    model = photo.dataUri,
                    contentDescription = photo.caption.ifBlank { kind.label },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onPreview() }
                )
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                ) {
                    Text(
                        text = kind.badgeLabel,
                        color = badgeFg,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(48.dp)
                        .testTag("remove_site_photo_${photo.photoId}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.65f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove attachment",
                            tint = PureWhite,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${photo.capturedByName.ifBlank { "Engineer" }} • ${photo.capturedAtDisplay}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            OutlinedTextField(
                value = photo.caption,
                onValueChange = onCaptionChange,
                placeholder = { Text("Add caption") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SpotEditorCard(
    index: Int,
    spot: FdtTestSpot,
    groupingType: String,
    positionOptions: List<String>,
    threshold: Double?,
    canDelete: Boolean,
    onUpdateSpot: (
        spotId: String,
        chainage: String?,
        position: String?,
        mddOverrideStr: String?,
        omcOverrideStr: String?,
        wetDensityStr: String?,
        moistureContentStr: String?,
        sandWeightStr: String?,
        fddStr: String?,
        compactionStr: String?,
        manualResult: FdtResult?,
        remarks: String?,
        zone: String?,
        sheetNo: String?,
        trenchNo: String?
    ) -> Unit,
    onRemove: () -> Unit
) {
    var compText by remember(spot.spotId) {
        mutableStateOf(spot.compactionPct?.takeIf { !it.isNaN() && !it.isInfinite() && it > 0.0 }?.toString().orEmpty())
    }
    LaunchedEffect(spot.spotId, spot.compactionPct) {
        val targetComp = FdtCalculations.validPositiveDoubleOrNull(spot.compactionPct)
        val currentParsed = FdtCalculations.validPositiveDoubleOrNull(compText.toDoubleOrNull())
        if (targetComp != currentParsed) {
            compText = targetComp?.toString().orEmpty()
        }
    }
    var mddText by remember(spot.spotId) {
        mutableStateOf(spot.mddOverride?.takeIf { !it.isNaN() && !it.isInfinite() && it > 0.0 }?.toString().orEmpty())
    }
    LaunchedEffect(spot.spotId, spot.mddOverride) {
        val targetMdd = FdtCalculations.validPositiveDoubleOrNull(spot.mddOverride)
        val currentParsed = FdtCalculations.validPositiveDoubleOrNull(mddText.toDoubleOrNull())
        if (targetMdd != currentParsed) {
            mddText = targetMdd?.toString().orEmpty()
        }
    }
    var omcText by remember(spot.spotId) {
        mutableStateOf(spot.omcOverride?.toString().orEmpty())
    }
    LaunchedEffect(spot.spotId, spot.omcOverride) {
        if (spot.omcOverride != omcText.toDoubleOrNull()) {
            omcText = spot.omcOverride?.toString().orEmpty()
        }
    }

    val liveCompaction = FdtCalculations.validPositiveDoubleOrNull(compText.toDoubleOrNull())

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Test #${spot.testNo ?: (index + 1)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    ResultBadge(spot.resultEnum)
                    if (threshold != null) {
                        Text(
                            text = "Min ${FdtCalculations.formatNumber(threshold, 1)}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (spot.manualAssessed) {
                        Text(
                            text = "Manual",
                            style = MaterialTheme.typography.labelSmall,
                            color = ManualAmber
                        )
                    }
                }
                if (canDelete) {
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete test spot ${index + 1}",
                            tint = FailRed
                        )
                    }
                }
            }

            if (liveCompaction != null) {
                val isPass = threshold != null && liveCompaction >= threshold
                val isFail = threshold != null && liveCompaction < threshold
                val bannerBg = when {
                    isPass -> PassGreenContainer.copy(alpha = 0.7f)
                    isFail -> FailRedContainer.copy(alpha = 0.7f)
                    else -> PrimaryBlueContainer.copy(alpha = 0.55f)
                }
                val bannerFg = when {
                    isPass -> PassGreen
                    isFail -> FailRed
                    else -> PrimaryBlue
                }
                Surface(
                    color = bannerBg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, bannerFg.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Spot Compaction",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${FdtCalculations.formatNumber(liveCompaction, 1)}%",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = bannerFg
                        )
                    }
                }
            }

            // Row 1: Test Spot Chainage & Offset
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = spot.spotChainage,
                    onValueChange = { v ->
                        onUpdateSpot(spot.spotId, v, null, null, null, null, null, null, null, null, null, null, null, null, null)
                    },
                    label = { Text("Test Spot Chainage") },
                    supportingText = { Text("Spot stationing") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("spot_chainage_input_$index")
                )
                OptionPickerField(
                    label = "Spot Offset",
                    selected = spot.spotPosition,
                    options = positionOptions,
                    onSelect = { v ->
                        onUpdateSpot(spot.spotId, null, v, null, null, null, null, null, null, null, null, null, null, null, null)
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            // Row 2: Compaction % (optional / from Lab or Calc) & Trial Trench No
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = compText,
                    onValueChange = { v ->
                        compText = v
                        onUpdateSpot(spot.spotId, null, null, null, null, null, null, null, null, v, null, null, null, null, null)
                    },
                    label = { Text("Compaction (%)") },
                    supportingText = { Text("Optional at raise") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("spot_compaction_input_$index")
                )
                OutlinedTextField(
                    value = spot.trenchNo,
                    onValueChange = { v ->
                        onUpdateSpot(spot.spotId, null, null, null, null, null, null, null, null, null, null, null, null, null, v)
                    },
                    label = { Text("Trial Trench No") },
                    supportingText = { Text("Trench ref") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            // Row 3: MDD Override & OMC Override
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = mddText,
                    onValueChange = { v ->
                        mddText = v
                        onUpdateSpot(spot.spotId, null, null, v, null, null, null, null, null, null, null, null, null, null, null)
                    },
                    label = { Text("MDD Override") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = omcText,
                    onValueChange = { v ->
                        omcText = v
                        onUpdateSpot(spot.spotId, null, null, null, v, null, null, null, null, null, null, null, null, null, null)
                    },
                    label = { Text("OMC Override") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            // Row 4: Zone / Sheet reference (matching project requirements)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = spot.zone,
                    onValueChange = { v ->
                        onUpdateSpot(spot.spotId, null, null, null, null, null, null, null, null, null, null, null, v, null, null)
                    },
                    label = { Text(if (groupingType == "Zone") "Zone *" else "Zone") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = spot.sheetNo,
                    onValueChange = { v ->
                        onUpdateSpot(spot.spotId, null, null, null, null, null, null, null, null, null, null, null, null, v, null)
                    },
                    label = { Text(if (groupingType == "Sheet") "Sheet No *" else "Sheet No") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            if (threshold == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Manual Result:",
                        style = MaterialTheme.typography.labelMedium
                    )
                    FilterChip(
                        selected = spot.resultEnum == FdtResult.PASS,
                        onClick = {
                            onUpdateSpot(spot.spotId, null, null, null, null, null, null, null, null, null, FdtResult.PASS, null, null, null, null)
                        },
                        label = { Text("PASS") }
                    )
                    FilterChip(
                        selected = spot.resultEnum == FdtResult.FAIL,
                        onClick = {
                            onUpdateSpot(spot.spotId, null, null, null, null, null, null, null, null, null, FdtResult.FAIL, null, null, null, null)
                        },
                        label = { Text("FAIL") }
                    )
                }
            }

            OutlinedTextField(
                value = spot.remarks,
                onValueChange = { v ->
                    onUpdateSpot(spot.spotId, null, null, null, null, null, null, null, null, null, null, v, null, null, null)
                },
                label = { Text("Spot Remarks") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun OptionPickerField(
    label: String,
    selected: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    fieldModifier: Modifier = Modifier,
    placeholder: String? = null,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedTextField(
            value = selected,
            onValueChange = onSelect,
            label = { Text(label) },
            placeholder = placeholder?.let { p -> { Text(p, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
            leadingIcon = leadingIcon,
            singleLine = true,
            trailingIcon = {
                IconButton(onClick = { expanded = true }) {
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Choose $label"
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .then(fieldModifier)
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { opt ->
                DropdownMenuItem(
                    text = { Text(opt) },
                    onClick = {
                        onSelect(opt)
                        expanded = false
                    }
                )
            }
        }
    }
}
