package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.FdtCalculations
import com.example.model.AuditLogEntry
import com.example.model.ConsultantApprovalStatus
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.FdtResult
import com.example.model.FdtTestSpot
import com.example.model.LabReportStatus
import com.example.model.OriginalVerificationStatus
import com.example.model.ProjectRole
import com.example.model.SitePhotoAttachment
import com.example.ui.components.AttachmentPreviewDialog
import com.example.ui.components.CategoryBadge
import com.example.ui.components.ConsultantApprovalBadge
import com.example.ui.components.ConsultantApprovalCard
import com.example.ui.components.DocumentControlSectionCard
import com.example.ui.components.DocumentControlStatusBadge
import com.example.ui.components.ResultBadge
import com.example.ui.components.SectionCard
import com.example.ui.theme.DeepTestContainer
import com.example.ui.theme.DeepTestIndigo
import com.example.ui.theme.FailRed
import com.example.ui.theme.FailRedContainer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.Navy800
import com.example.ui.theme.Navy900
import com.example.ui.theme.PassGreen
import com.example.ui.theme.PassGreenContainer
import com.example.ui.theme.PendingOrange
import com.example.ui.theme.PendingOrangeContainer
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FdtDetailScreen(
    record: FdtRecord?,
    project: FdtProject?,
    allRecords: List<FdtRecord>,
    canEdit: Boolean,
    isBusy: Boolean,
    role: ProjectRole = ProjectRole.Viewer,
    currentUserName: String = "Engineer",
    auditLogs: List<AuditLogEntry> = emptyList(),
    onEdit: (FdtRecord) -> Unit,
    onDuplicate: (FdtRecord) -> Unit = {},
    onCreateRetest: (FdtRecord) -> Unit,
    onOpenLinkedRecord: (FdtRecord) -> Unit,
    onExportPdf: (FdtRecord) -> Unit,
    onPrintPdf: (FdtRecord) -> Unit,
    onExportHistoryPdf: (FdtRecord) -> Unit = {},
    onUploadSoftCopy: (FdtRecord, String, String, String, String?, String?, String?, String?) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onReceiveOriginalReport: (FdtRecord, String, String, String, String, String?, String?, String?) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onVerifyOriginalReport: (FdtRecord, OriginalVerificationStatus, String?) -> Unit = { _, _, _ -> },
    onUpdateConsultantApproval: (FdtRecord, ConsultantApprovalStatus, String?) -> Unit = { _, _, _ -> },
    onDownloadAttachment: (FdtRecord, SitePhotoAttachment) -> Unit = { _, _ -> }
) {
    if (record == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "Select an FDT test record from the Dashboard to inspect full details.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    var previewAttachment by remember { mutableStateOf<SitePhotoAttachment?>(null) }

    val linkedParent = remember(record, allRecords) {
        allRecords.firstOrNull {
            (!record.parentFdtId.isNullOrBlank() && it.id == record.parentFdtId) ||
                (!record.parentFdtRef.isNullOrBlank() && it.senderRefNumber.equals(record.parentFdtRef, ignoreCase = true))
        }
    }
    val childRetests = remember(record, allRecords) {
        allRecords.filter {
            !it.archived && it.id != record.id &&
                (it.parentFdtId == record.id ||
                    (!it.parentFdtRef.isNullOrBlank() && it.parentFdtRef.equals(record.senderRefNumber, ignoreCase = true)))
        }.sortedBy { it.senderRefNumber }
    }

    val firstTrench = record.spots.firstOrNull { it.trenchNo.isNotBlank() }?.trenchNo
    val chainageSpanSummary = FdtCalculations.formatChainageSpanAndLength(
        start = record.chainageFrom,
        end = record.chainageTo,
        fallbackLocation = record.resolvedLocation(),
        trenchNo = firstTrench
    )
    val avgWetVal = record.spots.mapNotNull { FdtCalculations.validPositiveDoubleOrNull(it.wetDensity) }
        .takeIf { it.isNotEmpty() }?.average()
    val avgMoistVal = record.spots.mapNotNull { it.moistureContentPct?.takeIf { m -> !m.isNaN() && !m.isInfinite() && m >= 0.0 } }
        .takeIf { it.isNotEmpty() }?.average()
    val avgDryVal = record.spots.mapNotNull {
        FdtCalculations.validPositiveDoubleOrNull(it.fieldDryDensity)
            ?: FdtCalculations.calculateDryDensity(it.wetDensity, it.moistureContentPct)
    }.takeIf { it.isNotEmpty() }?.average() ?: FdtCalculations.validPositiveDoubleOrNull(record.labFieldDensity)
    val avgCompVal = record.spots.mapNotNull { spot ->
        FdtCalculations.validPositiveDoubleOrNull(spot.compactionPct)
            ?: FdtCalculations.calculateCompactionPct(
                FdtCalculations.validPositiveDoubleOrNull(spot.fieldDryDensity)
                    ?: FdtCalculations.calculateDryDensity(spot.wetDensity, spot.moistureContentPct),
                FdtCalculations.validPositiveDoubleOrNull(spot.mddOverride)
                    ?: FdtCalculations.validPositiveDoubleOrNull(record.mdd)
            )
    }.takeIf { it.isNotEmpty() }?.average() ?: FdtCalculations.validPositiveDoubleOrNull(record.labCompactionPct)
    val tsFmt = remember { java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US) }
    val createdAtLabel = record.createdAt?.let { tsFmt.format(it.toDate()) }
    val updatedAtLabel = record.updatedAt?.let { tsFmt.format(it.toDate()) }

    val labSt = record.labReportStatusEnum
    val (labBg, labFg) = when (labSt) {
        LabReportStatus.APPROVED -> PassGreenContainer to PassGreen
        LabReportStatus.REJECTED -> FailRedContainer to FailRed
        LabReportStatus.RECEIVED -> PrimaryBlueContainer to PrimaryBlue
        LabReportStatus.UNDER_REVIEW -> DeepTestContainer to DeepTestIndigo
        LabReportStatus.PENDING -> PendingOrangeContainer to PendingOrange
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 900.dp)
                .testTag("fdt_detail_screen"),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Header & Status Badge Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Navy800,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = record.senderRefNumber,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = PureWhite,
                                    modifier = Modifier.testTag("detail_sender_ref")
                                )
                                Text(
                                    text = "WIR: ${record.wirNumber?.takeIf { it.isNotBlank() } ?: "-"} • Date: ${record.testingDate}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PureWhite.copy(alpha = 0.85f)
                                )
                            }
                            ResultBadge(record.overallResultEnum)
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CategoryBadge(record.testCategoryEnum)
                            DocumentControlStatusBadge(record.resolvedDocControlStatus())
                            ConsultantApprovalBadge(record.consultantApprovalStatusEnum)
                            Surface(color = labBg, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = "Lab: ${labSt.label}",
                                    color = labFg,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Surface(color = PureWhite.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = "Serial #${record.serialNumber}",
                                    color = PureWhite,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (canEdit) {
                                Button(
                                    onClick = { onEdit(record) },
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue, contentColor = PureWhite),
                                    modifier = Modifier
                                        .height(44.dp)
                                        .testTag("detail_edit_btn")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Edit FDT")
                                }
                                OutlinedButton(
                                    onClick = { onDuplicate(record) },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                                    border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("detail_duplicate_btn")
                                ) {
                                    Text("Duplicate (+25m)")
                                }
                                OutlinedButton(
                                    onClick = { onCreateRetest(record) },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                                    border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("detail_retest_btn")
                                ) {
                                    Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Create Retest (Rev)")
                                }
                            }
                            OutlinedButton(
                                onClick = { onExportPdf(record) },
                                enabled = !isBusy,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                                border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("detail_share_pdf_btn")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Share PDF")
                            }
                            OutlinedButton(
                                onClick = { onPrintPdf(record) },
                                enabled = !isBusy,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                                border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.45f)),
                                modifier = Modifier.height(44.dp)
                            ) {
                                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Print")
                            }
                            OutlinedButton(
                                onClick = { onExportHistoryPdf(record) },
                                enabled = !isBusy,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                                border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("detail_history_pdf_btn")
                            ) {
                                Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("History PDF")
                            }
                        }
                    }
                }
            }

            // 2. Retest Revision Lineage
            if (!record.parentFdtRef.isNullOrBlank() || childRetests.isNotEmpty()) {
                item {
                    SectionCard(
                        title = "Retest Revision History",
                        subtitle = "Linked FDT reference revisions",
                        leadingIcon = Icons.Default.History
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!record.parentFdtRef.isNullOrBlank()) {
                                Surface(
                                    color = PendingOrangeContainer.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = linkedParent != null) {
                                            linkedParent?.let(onOpenLinkedRecord)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Original Parent FDT: ${record.parentFdtRef}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = PendingOrange
                                        )
                                        if (linkedParent != null) {
                                            TextButton(onClick = { onOpenLinkedRecord(linkedParent) }) {
                                                Text("View Parent")
                                            }
                                        }
                                    }
                                }
                            }
                            childRetests.forEach { rev ->
                                Surface(
                                    color = PrimaryBlueContainer.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenLinkedRecord(rev) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = rev.senderRefNumber,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${rev.testingDate} • ${rev.resolvedLocation()}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        ResultBadge(rev.overallResultEnum)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Project Metadata Card
            item {
                SectionCard(
                    title = "Project Metadata",
                    subtitle = project?.contractNumber ?: "Contract Reference",
                    leadingIcon = Icons.Default.Business
                ) {
                    val logos = listOfNotNull(
                        project?.resolvedEmployerLogo()?.let { "Client" to it },
                        project?.resolvedConsultantLogo()?.let { "Consultant" to it },
                        project?.resolvedContractorLogo()?.let { "Contractor" to it }
                    )
                    if (logos.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            logos.forEach { (roleLabel, uri) ->
                                Surface(
                                    color = PureWhite,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        AsyncImage(
                                            model = uri,
                                            contentDescription = "$roleLabel Logo",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.height(34.dp)
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = roleLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Navy900
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    DetailMetadataRow("Project Name", project?.projectName ?: "-")
                    DetailMetadataRow("Contract No.", project?.contractNumber ?: "-")
                    DetailMetadataRow("Project Location", project?.location?.ifBlank { "-" } ?: "-")
                    DetailMetadataRow("Client / Employer", project?.employer?.ifBlank { "-" } ?: "-")
                    DetailMetadataRow("Consultant", project?.consultant?.ifBlank { "-" } ?: "-")
                    DetailMetadataRow("Main Contractor", project?.contractor?.ifBlank { "-" } ?: "-")
                }
            }

            // 4. Moisture Content & Density Metrics Summary
            item {
                SectionCard(
                    title = "Moisture & Density Metrics",
                    subtitle = "Measured field moisture, densities & compaction percentage",
                    leadingIcon = Icons.Default.Science,
                    modifier = Modifier.testTag("detail_density_metrics_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DensityMetricTile(
                            label = "Moisture",
                            value = avgMoistVal?.let { "${FdtCalculations.formatNumber(it, 1)}%" } ?: "-",
                            accent = PrimaryBlue,
                            modifier = Modifier.weight(1f)
                        )
                        DensityMetricTile(
                            label = "Dry Density",
                            value = avgDryVal?.let { "${FdtCalculations.formatNumber(it, 3)} g/cc" } ?: "-",
                            accent = Navy800,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DensityMetricTile(
                            label = "Wet Density",
                            value = avgWetVal?.let { "${FdtCalculations.formatNumber(it, 3)} g/cc" } ?: "-",
                            accent = Navy800,
                            modifier = Modifier.weight(1f)
                        )
                        DensityMetricTile(
                            label = "Compaction",
                            value = FdtCalculations.formatPercent(avgCompVal),
                            accent = when (record.overallResultEnum) {
                                FdtResult.PASS -> PassGreen
                                FdtResult.FAIL -> FailRed
                                else -> PendingOrange
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    DetailMetadataRow("Lab Max Dry Density (MDD)", record.mdd?.let { "${FdtCalculations.formatNumber(it, 3)} g/cc" } ?: "-")
                    DetailMetadataRow("Lab Optimum Moisture (OMC)", record.omc?.let { "${FdtCalculations.formatNumber(it, 1)}%" } ?: "-")
                    DetailMetadataRow(
                        "Acceptance Criteria",
                        record.acceptanceThreshold?.let { ">= ${FdtCalculations.formatNumber(it, 1)}%" } ?: "Manual Assessment"
                    )
                }
            }

            // 5. Comprehensive Test Data & Chainage
            item {
                SectionCard(
                    title = "Comprehensive Field Test Data",
                    subtitle = "Site location, chainage, soil classification & audit fields",
                    leadingIcon = Icons.Default.EditLocationAlt
                ) {
                    DetailMetadataRow("FDT Report Number", record.resolvedFdtReportNumber().ifBlank { "-" })
                    DetailMetadataRow("Laboratory Name", record.laboratoryName?.ifBlank { "-" } ?: "-")
                    DetailMetadataRow("Test Method", record.testMethod?.ifBlank { "-" } ?: "-")
                    DetailMetadataRow("Site Location", record.resolvedLocation())
                    DetailMetadataRow("Total Chainage / Trench", chainageSpanSummary)
                    DetailMetadataRow("Start Chainage", record.chainageFrom?.ifBlank { "-" } ?: "-")
                    DetailMetadataRow("End Chainage", record.chainageTo?.ifBlank { "-" } ?: "-")
                    DetailMetadataRow("Offset / Side", record.side?.ifBlank { "-" } ?: "-")
                    DetailMetadataRow("Testing Date", record.testingDate.ifBlank { "-" })
                    DetailMetadataRow("Package / Zone / Sheet", record.packageName?.ifBlank { "-" } ?: "-")
                    DetailMetadataRow("Road / Structure", record.roadStructure?.ifBlank { "-" } ?: "-")
                    DetailMetadataRow("Soil Type / Layer Ref", record.resolvedSoilType())
                    DetailMetadataRow("Layer Number", record.layerRefNo?.ifBlank { "-" } ?: "-")
                    DetailMetadataRow(
                        "Depth / Thickness",
                        record.layerThicknessMm?.let { "${FdtCalculations.formatNumber(it, 0)} mm" } ?: "-"
                    )
                    DetailMetadataRow("Tests Done / Required", "${record.totalTestsDone} / ${record.requiredTests}")
                    DetailMetadataRow("Workflow Status", record.statusEnum.label)
                    if (!record.createdByName.isNullOrBlank() || createdAtLabel != null) {
                        DetailMetadataRow(
                            "Recorded By / Timestamp",
                            listOfNotNull(record.createdByName?.takeIf { it.isNotBlank() }, createdAtLabel)
                                .joinToString(" • ").ifBlank { "-" }
                        )
                    }
                    if (!record.modifiedByName.isNullOrBlank() || updatedAtLabel != null) {
                        DetailMetadataRow(
                            "Last Updated",
                            listOfNotNull(record.modifiedByName?.takeIf { it.isNotBlank() }, updatedAtLabel)
                                .joinToString(" • ").ifBlank { "-" }
                        )
                    }
                    if (!record.sourceFileName.isNullOrBlank()) {
                        DetailMetadataRow("Source Import File", record.sourceFileName)
                    }
                    if (!record.correctiveAction.isNullOrBlank()) {
                        DetailMetadataRow("Corrective Action", record.correctiveAction)
                    }
                    if (!record.remarks.isNullOrBlank()) {
                        DetailMetadataRow("Remarks", record.remarks)
                    }
                }
            }

            // 6. Individual Test Spot Measurements
            item {
                SectionCard(
                    title = "Spot Test Measurements (${record.spots.size})",
                    subtitle = "Field moisture, wet/dry density & compaction compliance per spot",
                    leadingIcon = Icons.Default.Science
                ) {
                    if (record.spots.isEmpty()) {
                        Text(
                            text = "No individual test spots recorded yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            record.spots.forEachIndexed { idx, spot ->
                                SpotDetailCard(index = idx, spot = spot, parentMdd = record.mdd)
                            }
                        }
                    }
                }
            }

            // 7. Laboratory Report Verification
            item {
                SectionCard(
                    title = "Laboratory Report Status",
                    subtitle = "Report reference, received date & lab density verification"
                ) {
                    DetailMetadataRow("Lab Status", labSt.label)
                    DetailMetadataRow("Lab Report No.", record.labReportNumber?.ifBlank { "-" } ?: "-")
                    DetailMetadataRow("Received Date", record.labReportDate?.ifBlank { "-" } ?: "-")
                    DetailMetadataRow(
                        "Lab Field Dry Density",
                        record.labFieldDensity?.let { "${FdtCalculations.formatNumber(it, 3)} g/cc" } ?: "-"
                    )
                    DetailMetadataRow(
                        "Lab Compaction %",
                        FdtCalculations.formatPercent(FdtCalculations.validPositiveDoubleOrNull(record.labCompactionPct))
                    )
                    if (!record.labReportNotes.isNullOrBlank()) {
                        DetailMetadataRow("Lab Review Notes", record.labReportNotes)
                    }
                }
            }

            // 8. Soft Copy & Original Hard Copy Document Control + Consultant Approval + Audit Trail
            item {
                DocumentControlSectionCard(
                    record = record,
                    role = role,
                    currentUserName = currentUserName,
                    isBusy = isBusy,
                    onUploadSoftCopy = { uri, name, mime, recDate, labNo, labName, rem ->
                        onUploadSoftCopy(record, uri, name, mime, recDate, labNo, labName, rem)
                    },
                    onReceiveOriginalReport = { scanUri, scanName, scanMime, recvBy, labNo, labName, rem ->
                        onReceiveOriginalReport(record, scanUri, scanName, scanMime, recvBy, labNo, labName, rem)
                    },
                    onVerifyOriginalReport = { verifStatus, rem ->
                        onVerifyOriginalReport(record, verifStatus, rem)
                    },
                    onPreviewAttachment = { att -> previewAttachment = att },
                    onDownloadAttachment = { att -> onDownloadAttachment(record, att) }
                )
            }

            item {
                ConsultantApprovalCard(
                    record = record,
                    role = role,
                    isBusy = isBusy,
                    onUpdateApproval = { status, rem ->
                        onUpdateConsultantApproval(record, status, rem)
                    }
                )
            }

            // 9. Site Photos & Attachments
            if (record.sitePhotos.isNotEmpty()) {
                item {
                    SectionCard(
                        title = "Attachments & Site Photos (${record.sitePhotos.size})",
                        subtitle = "Tap any photo, WIR scan, soft copy, or original scan to view & download"
                    ) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(record.sitePhotos, key = { it.photoId }) { att ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .width(160.dp)
                                        .clickable { previewAttachment = att }
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        AsyncImage(
                                            model = att.dataUri,
                                            contentDescription = att.caption.ifBlank { att.attachmentKindEnum.label },
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(105.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(PureWhite)
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = att.attachmentKindEnum.badgeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PrimaryBlue
                                        )
                                        Text(
                                            text = att.caption.ifBlank { att.capturedAtDisplay },
                                            style = MaterialTheme.typography.bodySmall,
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

            // 10. Record Audit Trail
            item {
                val recordLogs = remember(auditLogs, record.id) {
                    auditLogs.filter { it.entityId == record.id }
                }
                SectionCard(
                    title = "Record Audit Trail (${recordLogs.size})",
                    subtitle = "Uploads, edits, approvals, verifications & original physical receipts",
                    leadingIcon = Icons.Default.History,
                    modifier = Modifier.testTag("detail_audit_trail_card")
                ) {
                    if (recordLogs.isEmpty()) {
                        Text(
                            text = "No audit events recorded for this FDT yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            recordLogs.take(15).forEach { log ->
                                val tsStr = log.createdAt?.toDate()?.let { tsFmt.format(it) } ?: "Pending sync"
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = log.action,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = tsStr,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = "${log.actorName ?: log.actorUid} (${log.actorRole ?: "User"})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (!log.newSummary.isNullOrBlank()) {
                                            Text(
                                                text = log.newSummary,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                        if (!log.notes.isNullOrBlank()) {
                                            Text(
                                                text = "Notes: ${log.notes}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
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

    previewAttachment?.let { att ->
        AttachmentPreviewDialog(
            attachment = att,
            recordRef = record.senderRefNumber,
            onDownloadCopy = { onDownloadAttachment(record, att) },
            onDismiss = { previewAttachment = null }
        )
    }
}

@Composable
private fun DetailMetadataRow(label: String, value: String) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(0.95f)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1.35f)
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    }
}

@Composable
private fun DensityMetricTile(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = accent.copy(alpha = 0.08f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.24f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SpotDetailCard(
    index: Int,
    spot: FdtTestSpot,
    parentMdd: Double?
) {
    val effWet = FdtCalculations.validPositiveDoubleOrNull(spot.wetDensity)
    val effDry = FdtCalculations.validPositiveDoubleOrNull(spot.fieldDryDensity)
        ?: FdtCalculations.calculateDryDensity(effWet, spot.moistureContentPct)
    val effMdd = FdtCalculations.validPositiveDoubleOrNull(spot.mddOverride)
        ?: FdtCalculations.validPositiveDoubleOrNull(parentMdd)
    val effComp = FdtCalculations.validPositiveDoubleOrNull(spot.compactionPct)
        ?: FdtCalculations.calculateCompactionPct(effDry, effMdd)
    val displayResult = if (effComp == null && !spot.manualAssessed && spot.resultEnum == FdtResult.FAIL) {
        FdtResult.PENDING
    } else {
        spot.resultEnum
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Spot #${spot.testNo ?: (index + 1)} • ${spot.spotChainage.ifBlank { "-" }} (${spot.spotPosition})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                ResultBadge(displayResult)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Wet: ${FdtCalculations.formatNumber(effWet, 3)}", style = MaterialTheme.typography.bodySmall)
                Text("Moist: ${FdtCalculations.formatNumber(spot.moistureContentPct, 1)}%", style = MaterialTheme.typography.bodySmall)
                Text(
                    text = "Dry: ${FdtCalculations.formatNumber(effDry, 3)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Comp: ${FdtCalculations.formatPercent(effComp)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = when (displayResult) {
                        FdtResult.PASS -> PassGreen
                        FdtResult.FAIL -> FailRed
                        else -> MaterialTheme.colorScheme.primary
                    }
                )
            }
            if (spot.sandWeightGrams != null || spot.mddOverride != null || spot.omcOverride != null) {
                Text(
                    text = listOfNotNull(
                        FdtCalculations.validPositiveDoubleOrNull(spot.sandWeightGrams)?.let { "Sand: ${FdtCalculations.formatNumber(it, 1)} g" },
                        FdtCalculations.validPositiveDoubleOrNull(spot.mddOverride)?.let { "MDD Override: ${FdtCalculations.formatNumber(it, 3)}" },
                        spot.omcOverride?.let { "OMC Override: ${FdtCalculations.formatNumber(it, 1)}%" }
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (spot.trenchNo.isNotBlank() || spot.zone.isNotBlank() || spot.sheetNo.isNotBlank()) {
                Text(
                    text = listOfNotNull(
                        spot.trenchNo.takeIf { it.isNotBlank() }?.let { "Trench: $it" },
                        spot.zone.takeIf { it.isNotBlank() }?.let { "Zone: $it" },
                        spot.sheetNo.takeIf { it.isNotBlank() }?.let { "Sheet: $it" }
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (spot.remarks.isNotBlank()) {
                Text(
                    text = spot.remarks,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
