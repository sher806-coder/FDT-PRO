package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ProctorPreset
import com.example.model.AttachmentKind
import com.example.model.DataSyncStatus
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.FdtResult
import com.example.model.FdtStatus
import com.example.model.FdtTestSpot
import com.example.model.FdtTestingStandard
import com.example.model.FieldDensityTest
import com.example.model.LabReportStatus
import com.example.model.MaterialTestingRequest
import com.example.ui.FdtEntryFormState
import com.example.ui.LabScanUiState
import com.example.ui.RequestScanUiState
import com.example.ui.theme.Navy800
import com.example.ui.theme.Navy900
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite

enum class UnifiedEntryMode(
    val label: String,
    val icon: ImageVector,
    val testTag: String
) {
    FULL_FORM("Full FDT", Icons.AutoMirrored.Filled.Assignment, "unified_entry_mode_full"),
    QUICK_FIELD("Quick", Icons.Default.PostAdd, "unified_entry_mode_quick"),
    SAND_CONE_NUCLEAR("Sand/Nuc", Icons.Default.Sensors, "unified_entry_mode_sensor"),
    WET_CALC("Calc", Icons.Default.Calculate, "unified_entry_mode_wet_calc")
}

@Composable
fun UnifiedFdtEntryScreen(
    activeMode: UnifiedEntryMode,
    onSelectMode: (UnifiedEntryMode) -> Unit,
    onLogNewFdtFromCalc: (
        wetDensity: Double,
        moisturePct: Double?,
        dryDensity: Double?,
        mdd: Double?,
        compactionPct: Double?,
        layer: String,
        result: FdtResult,
        threshold: Double?,
        testMethod: String
    ) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    project: FdtProject?,
    projects: List<FdtProject>,
    projectRecords: List<FdtRecord>,
    materialRequests: List<MaterialTestingRequest>,
    recentTests: List<FieldDensityTest>,
    syncStatus: DataSyncStatus,
    currentUserId: String,
    currentUserName: String,
    form: FdtEntryFormState,
    showRequestScanPrompt: Boolean,
    requestScanState: RequestScanUiState,
    labScanState: LabScanUiState,
    pendingLabUploadRecord: FdtRecord?,
    isBusy: Boolean,
    onSwitchProject: (String) -> Unit,
    onOpenProjectsScreen: () -> Unit,
    onOpenWetDensityCalc: () -> Unit,
    onOpenPreviousRecord: (FdtRecord) -> Unit,
    onApplyPreviousReference: (FdtRecord) -> Unit,
    onRaiseQualityReportRequest: (materialName: String, fdtRef: String, standard: FdtTestingStandard) -> Unit,
    onExportCurrentPdf: (Boolean, Boolean) -> Unit,
    onDismissRequestScanPrompt: () -> Unit,
    onClearRequestScanError: () -> Unit,
    onScanRequestFile: (Uri, String) -> Unit,
    onScanRequestCapturedPhoto: (String) -> Unit,
    onScanLabFile: (Uri, String, String?) -> Unit,
    onScanLabCapturedPhoto: (String, String?) -> Unit,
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
    ) -> Unit,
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
    ) -> Unit,
    onClearLabScan: () -> Unit,
    onDismissLabUploadPrompt: (Boolean) -> Unit,
    onUpdateForm: ((FdtEntryFormState) -> FdtEntryFormState) -> Unit,
    onSelectRetestParent: (FdtRecord) -> Unit,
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
    onAddSitePhoto: (String, String, AttachmentKind) -> Unit,
    onRemoveSitePhoto: (String) -> Unit,
    onUpdateSitePhotoCaption: (String, String) -> Unit,
    onSaveEntry: (FdtStatus, Boolean) -> Unit,
    onSaveFieldDensityTest: (FieldDensityTest) -> Unit,
    onSaveDataEntryTest: (FieldDensityTest) -> Unit,
    onSyncToCloud: () -> Unit,
    onExportCloudBackup: () -> Unit,
    onRestoreCloudBackup: (Uri) -> Unit,
    onOpenTestDetail: (String) -> Unit,
    onCancelToDashboard: () -> Unit,
    proctorPresets: List<ProctorPreset> = emptyList(),
    onSaveProctorPreset: (ProctorPreset) -> Unit = {},
    onDeleteProctorPreset: (String) -> Unit = {},
    onApplyProctorPreset: (ProctorPreset) -> Unit = {}
) {
    Column(modifier = Modifier.fillMaxSize()) {
        AdaptiveModeBar(
            items = UnifiedEntryMode.entries,
            selected = activeMode,
            labelOf = { it.label },
            iconOf = { it.icon },
            tagOf = { it.testTag },
            onSelect = onSelectMode,
            containerTag = "unified_entry_mode_bar"
        )

        when (activeMode) {
            UnifiedEntryMode.FULL_FORM -> FdtEntryScreen(
                project = project,
                projects = projects,
                projectRecords = projectRecords,
                materialRequests = materialRequests,
                form = form,
                showRequestScanPrompt = showRequestScanPrompt,
                requestScanState = requestScanState,
                labScanState = labScanState,
                pendingLabUploadRecord = pendingLabUploadRecord,
                isBusy = isBusy,
                onSwitchProject = onSwitchProject,
                onOpenProjectsScreen = onOpenProjectsScreen,
                onOpenWetDensityCalc = onOpenWetDensityCalc,
                onOpenPreviousRecord = onOpenPreviousRecord,
                onApplyPreviousReference = onApplyPreviousReference,
                onRaiseQualityReportRequest = onRaiseQualityReportRequest,
                onExportCurrentPdf = onExportCurrentPdf,
                onDismissRequestScanPrompt = onDismissRequestScanPrompt,
                onClearRequestScanError = onClearRequestScanError,
                onScanRequestFile = onScanRequestFile,
                onScanRequestCapturedPhoto = onScanRequestCapturedPhoto,
                onScanLabFile = onScanLabFile,
                onScanLabCapturedPhoto = onScanLabCapturedPhoto,
                onSaveScannedLabReportToRecord = onSaveScannedLabReportToRecord,
                onApplyLabReportToForm = onApplyLabReportToForm,
                onClearLabScan = onClearLabScan,
                onDismissLabUploadPrompt = onDismissLabUploadPrompt,
                onUpdateForm = onUpdateForm,
                onSelectRetestParent = onSelectRetestParent,
                onAddSpot = onAddSpot,
                onApplyBulkSpots = onApplyBulkSpots,
                onRemoveSpot = onRemoveSpot,
                onUpdateSpot = onUpdateSpot,
                onAddSitePhoto = onAddSitePhoto,
                onRemoveSitePhoto = onRemoveSitePhoto,
                onUpdateSitePhotoCaption = onUpdateSitePhotoCaption,
                proctorPresets = proctorPresets,
                onSaveProctorPreset = onSaveProctorPreset,
                onDeleteProctorPreset = onDeleteProctorPreset,
                onApplyProctorPreset = onApplyProctorPreset,
                onSave = onSaveEntry
            )

            UnifiedEntryMode.QUICK_FIELD -> FieldDensityFormScreen(
                project = project,
                existingRecords = projectRecords,
                materialRequests = materialRequests,
                isBusy = isBusy,
                onSaveFieldDensityTest = onSaveFieldDensityTest,
                onRaiseQualityReportRequest = onRaiseQualityReportRequest,
                onCancel = onCancelToDashboard
            )

            UnifiedEntryMode.SAND_CONE_NUCLEAR -> DataEntryScreen(
                project = project,
                recentTests = recentTests,
                syncStatus = syncStatus,
                currentUserId = currentUserId,
                currentUserName = currentUserName,
                isBusy = isBusy,
                onSaveDensityTest = onSaveDataEntryTest,
                onSyncToCloud = onSyncToCloud,
                onExportCloudBackup = onExportCloudBackup,
                onRestoreCloudBackup = onRestoreCloudBackup,
                onOpenTestDetail = onOpenTestDetail,
                onCancel = onCancelToDashboard
            )

            UnifiedEntryMode.WET_CALC -> WetDensityCalculatorScreen(
                project = project,
                canEditFdt = project?.roleFor(currentUserId)?.canEditFdt != false,
                onLogNewFdtFromCalc = onLogNewFdtFromCalc
            )
        }
    }
}

@Composable
internal fun <T> AdaptiveModeBar(
    items: List<T>,
    selected: T,
    labelOf: (T) -> String,
    iconOf: (T) -> ImageVector,
    tagOf: (T) -> String,
    onSelect: (T) -> Unit,
    containerTag: String
) {
    Surface(
        color = Navy900,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(containerTag)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isCompact = maxWidth < 520.dp
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (isCompact) 8.dp else 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 8.dp)
            ) {
                items.forEach { item ->
                    val isSelected = item == selected
                    Surface(
                        onClick = { onSelect(item) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) PrimaryBlue else Navy800,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) PureWhite.copy(alpha = 0.55f) else PureWhite.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = if (isCompact) 52.dp else 48.dp)
                            .testTag(tagOf(item))
                    ) {
                        if (isCompact) {
                            Column(
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = iconOf(item),
                                    contentDescription = labelOf(item),
                                    tint = if (isSelected) PureWhite else PureWhite.copy(alpha = 0.78f),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.size(2.dp))
                                Text(
                                    text = labelOf(item),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) PureWhite else PureWhite.copy(alpha = 0.84f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = iconOf(item),
                                    contentDescription = labelOf(item),
                                    tint = if (isSelected) PureWhite else PureWhite.copy(alpha = 0.78f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = labelOf(item),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) PureWhite else PureWhite.copy(alpha = 0.82f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
