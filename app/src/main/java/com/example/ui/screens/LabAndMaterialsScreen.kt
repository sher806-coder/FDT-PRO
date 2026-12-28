package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Verified
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.model.DashboardMetrics
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.FdtTestingStandard
import com.example.model.LabReportStatus
import com.example.model.MaterialGroupScope
import com.example.model.MaterialTestingRequest
import com.example.model.MaterialTestingRequestStatus
import com.example.model.SitePhotoAttachment
import com.example.ui.LabScanUiState

enum class LabHubTab(
    val label: String,
    val icon: ImageVector,
    val testTag: String
) {
    FDT_LAB_REPORTS("FDT Lab Reports", Icons.Default.Science, "lab_hub_tab_reports"),
    MATERIAL_TESTING("Materials & Quality", Icons.Default.Verified, "lab_hub_tab_materials")
}

@Composable
fun LabAndMaterialsScreen(
    activeTab: LabHubTab,
    onSelectTab: (LabHubTab) -> Unit,
    project: FdtProject?,
    records: List<FdtRecord>,
    metrics: DashboardMetrics,
    allMaterialRequests: List<MaterialTestingRequest>,
    fdtQualityRegister: List<MaterialTestingRequest>,
    userId: String,
    currentUserName: String,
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
    onUploadSoftCopy: (FdtRecord, String, String, String, String?, String?, String?, String?) -> Unit,
    onReceiveOriginalReport: (FdtRecord, String, String, String, String, String?, String?, String?) -> Unit,
    onDownloadAttachment: (FdtRecord, SitePhotoAttachment) -> Unit,
    onOpenRecord: (FdtRecord) -> Unit,
    onSubmitMaterialRequest: (
        requestNumber: String,
        requestDate: String,
        materialName: String,
        materialSource: String,
        layerOrStructure: String,
        requestScope: MaterialGroupScope,
        relatedToFdt: Boolean,
        standard: FdtTestingStandard,
        requiredTests: List<String>,
        requirementNotes: String,
        laboratoryName: String,
        linkedFdtRef: String,
        remarks: String
    ) -> Unit,
    onUpdateMaterialLabResult: (
        request: MaterialTestingRequest,
        status: MaterialTestingRequestStatus,
        labReportNumber: String?,
        laboratoryName: String?,
        mddValue: Double?,
        omcValue: Double?,
        cbrValue: Double?,
        softCopyReceived: Boolean,
        originalReceived: Boolean,
        linkedFdtRef: String?,
        remarks: String?
    ) -> Unit,
    onArchiveMaterialRequest: (MaterialTestingRequest) -> Unit,
    onUseMaterialInNewFdt: (MaterialTestingRequest) -> Unit,
    onExportFdtMaterialRegister: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        AdaptiveModeBar(
            items = LabHubTab.entries,
            selected = activeTab,
            labelOf = { it.label },
            iconOf = { it.icon },
            tagOf = { it.testTag },
            onSelect = onSelectTab,
            containerTag = "lab_hub_mode_bar"
        )

        when (activeTab) {
            LabHubTab.FDT_LAB_REPORTS -> LaboratoryScreen(
                project = project,
                records = records,
                metrics = metrics,
                userId = userId,
                currentUserName = currentUserName,
                labScanState = labScanState,
                isBusy = isBusy,
                onScanLabFile = onScanLabFile,
                onScanLabCapturedPhoto = onScanLabCapturedPhoto,
                onClearLabScan = onClearLabScan,
                onSaveScannedLabReport = onSaveScannedLabReport,
                onUpdateLabQuickStatus = onUpdateLabQuickStatus,
                onUploadSoftCopy = onUploadSoftCopy,
                onReceiveOriginalReport = onReceiveOriginalReport,
                onDownloadAttachment = onDownloadAttachment,
                onOpenRecord = onOpenRecord
            )

            LabHubTab.MATERIAL_TESTING -> MaterialTestingScreen(
                project = project,
                allRequests = allMaterialRequests,
                fdtQualityRegister = fdtQualityRegister,
                fdtRecords = records,
                userId = userId,
                isBusy = isBusy,
                onSubmitRequest = onSubmitMaterialRequest,
                onUpdateLabResult = onUpdateMaterialLabResult,
                onArchiveRequest = onArchiveMaterialRequest,
                onUseInNewFdt = onUseMaterialInNewFdt,
                onExportFdtMaterialRegister = onExportFdtMaterialRegister
            )
        }
    }
}
