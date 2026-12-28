package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.model.AttachmentKind
import com.example.model.FdtFilters
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.LabReportStatus
import com.example.model.OriginalVerificationStatus
import com.example.ui.CorrectiveActionAiUiState
import com.example.ui.LabScanUiState

enum class UnifiedRegisterTab(
    val label: String,
    val icon: ImageVector,
    val testTag: String
) {
    STANDARD("Register", Icons.AutoMirrored.Filled.Assignment, "unified_register_tab_standard"),
    FULL_MATRIX("Matrix", Icons.Default.TableChart, "unified_register_tab_matrix"),
    RETESTS("Retests", Icons.Default.Replay, "unified_register_tab_retests")
}

@Composable
fun UnifiedRegisterScreen(
    activeTab: UnifiedRegisterTab,
    onSelectTab: (UnifiedRegisterTab) -> Unit,
    project: FdtProject?,
    records: List<FdtRecord>,
    filters: FdtFilters,
    userId: String,
    currentUserName: String,
    availableEngineers: List<String> = emptyList(),
    labScanState: LabScanUiState,
    isBusy: Boolean,
    onUpdateFilters: ((FdtFilters) -> FdtFilters) -> Unit,
    onClearFilters: () -> Unit,
    onNewFdt: () -> Unit,
    onNewDeepTest: () -> Unit = onNewFdt,
    onOpenRecordDetail: (FdtRecord) -> Unit,
    onEditFdt: (FdtRecord) -> Unit,
    onRetestFdt: (FdtRecord) -> Unit,
    onSaveCorrectiveAction: (FdtRecord, String, String) -> Unit = { _, _, _ -> },
    correctiveActionAiState: CorrectiveActionAiUiState = CorrectiveActionAiUiState.Idle,
    onRequestCorrectiveActionAdvice: (FdtRecord) -> Unit = {},
    onClearCorrectiveActionAdvice: () -> Unit = {},
    onSoftDeleteFdt: (FdtRecord, String) -> Unit,
    onExportSinglePdf: (FdtRecord) -> Unit,
    onPrintSinglePdf: (FdtRecord) -> Unit,
    onScanWirEntry: () -> Unit,
    onScanLabReport: () -> Unit,
    onScanLabFile: (Uri, String, String?) -> Unit,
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
    onUploadSoftCopy: (FdtRecord, String, String, String, String?, String?, String?, String?) -> Unit,
    onReceiveOriginalReport: (FdtRecord, String, String, String, String, String?, String?, String?) -> Unit,
    onVerifyOriginalReport: (FdtRecord, OriginalVerificationStatus, String?) -> Unit,
    onExportFiltered: (String) -> Unit,
    onExport22ColRegister: (String, List<FdtRecord>) -> Unit,
    onAttachNoteSketch: (FdtRecord, String, String, AttachmentKind) -> Unit,
    onRemoveAttachment: (FdtRecord, String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        AdaptiveModeBar(
            items = UnifiedRegisterTab.entries,
            selected = activeTab,
            labelOf = { it.label },
            iconOf = { it.icon },
            tagOf = { it.testTag },
            onSelect = onSelectTab,
            containerTag = "unified_register_mode_bar"
        )

        when (activeTab) {
            UnifiedRegisterTab.STANDARD -> MasterRegisterScreen(
                project = project,
                records = records,
                filters = filters,
                userId = userId,
                currentUserName = currentUserName,
                availableEngineers = availableEngineers,
                labScanState = labScanState,
                isBusy = isBusy,
                onUpdateFilters = onUpdateFilters,
                onNewFdt = onNewFdt,
                onOpenRecordDetail = onOpenRecordDetail,
                onEditFdt = onEditFdt,
                onRetestFdt = onRetestFdt,
                onSoftDeleteFdt = onSoftDeleteFdt,
                onExportSinglePdf = onExportSinglePdf,
                onPrintSinglePdf = onPrintSinglePdf,
                onScanWirEntry = onScanWirEntry,
                onScanLabReport = onScanLabReport,
                onScanLabFile = onScanLabFile,
                onClearLabScan = onClearLabScan,
                onSaveScannedLabReport = onSaveScannedLabReport,
                onUploadSoftCopy = onUploadSoftCopy,
                onReceiveOriginalReport = onReceiveOriginalReport,
                onVerifyOriginalReport = onVerifyOriginalReport,
                onExportFiltered = onExportFiltered,
                onOpenTestRegister22 = { onSelectTab(UnifiedRegisterTab.FULL_MATRIX) },
                onExport22ColRegister = { format -> onExport22ColRegister(format, records) },
                onAttachNoteSketch = onAttachNoteSketch,
                onRemoveAttachment = onRemoveAttachment
            )

            UnifiedRegisterTab.FULL_MATRIX -> TestRegisterScreen(
                project = project,
                records = records,
                filters = filters,
                isBusy = isBusy,
                onUpdateFilters = onUpdateFilters,
                onClearFilters = onClearFilters,
                onOpenRecord = { id ->
                    records.firstOrNull { it.id == id }?.let(onOpenRecordDetail)
                },
                onExport22ColRegister = onExport22ColRegister
            )

            UnifiedRegisterTab.RETESTS -> FailedRetestScreen(
                project = project,
                records = records,
                userId = userId,
                onCreateRetest = onRetestFdt,
                onNewDeepTest = onNewDeepTest,
                onSaveCorrectiveAction = onSaveCorrectiveAction,
                correctiveActionAiState = correctiveActionAiState,
                onRequestCorrectiveActionAdvice = onRequestCorrectiveActionAdvice,
                onClearCorrectiveActionAdvice = onClearCorrectiveActionAdvice
            )
        }
    }
}
