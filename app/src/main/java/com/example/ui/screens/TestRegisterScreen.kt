package com.example.ui.screens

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.ImportExportManager
import com.example.domain.DensityCalculator
import com.example.model.ConsultantApprovalStatus
import com.example.model.FdtFilters
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.FdtResult
import com.example.model.RegisterDocVisibilityFilter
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

private val REGISTER_FULL_COL_WIDTHS: List<Dp> = listOf(
    58.dp,  // 1. Serial Number
    136.dp, // 2. Project Name
    120.dp, // 3. Test Request Number
    120.dp, // 4. Inspection Request (IR) Number
    126.dp, // 5. FDT Report Number
    144.dp, // 6. Laboratory Name
    154.dp, // 7. Road / Structure / Location
    148.dp, // 8. Chainage
    132.dp, // 9. Layer Description
    78.dp,  // 10. Test Point Number
    84.dp,  // 11. Offset / Distance
    96.dp,  // 12. Test Date
    150.dp, // 13. Test Method
    92.dp,  // 14. Required Compaction %
    82.dp,  // 15. Maximum Dry Density (MDD)
    82.dp,  // 16. Optimum Moisture Content (OMC)
    84.dp,  // 17. Field Moisture Content
    84.dp,  // 18. Field Dry Density
    94.dp,  // 19. Achieved Compaction %
    102.dp, // 20. Test Result (PASS / FAIL)
    132.dp, // 21. Consultant Approval Status
    186.dp, // 22. Remarks
    126.dp, // 23. Laboratory Report Number
    110.dp, // 24. Soft Copy Status
    112.dp, // 25. Soft Copy Received Date
    168.dp, // 26. Original Hard Copy Status
    112.dp, // 27. Original Received Date
    134.dp, // 28. Received By
    140.dp, // 29. Document Verification Status
    144.dp, // 30. Overall Document Status
    92.dp,  // 31. Pending Days
    120.dp, // 32. Material Serial No.
    138.dp  // 33. Quality Test Report Ref
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TestRegisterScreen(
    project: FdtProject?,
    records: List<FdtRecord>,
    filters: FdtFilters,
    isBusy: Boolean,
    onUpdateFilters: ((FdtFilters) -> FdtFilters) -> Unit,
    onClearFilters: () -> Unit,
    onOpenRecord: (String) -> Unit,
    onExport22ColRegister: (String, List<FdtRecord>) -> Unit
) {
    if (project == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "Select or create a project to view the 22-Column FDT Test Register.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val rows = remember(project, records) {
        ImportExportManager.buildDocControlRegisterRows(project, records)
    }

    val passSpots = remember(rows) { rows.count { it.testResult.equals(FdtResult.PASS.name, true) } }
    val failSpots = remember(rows) { rows.count { it.testResult.equals(FdtResult.FAIL.name, true) } }
    val pendingSpots = remember(rows) {
        rows.count {
            !it.testResult.equals(FdtResult.PASS.name, true) &&
                !it.testResult.equals(FdtResult.FAIL.name, true)
        }
    }
    val evaluatedRecordsCount = remember(records, project) {
        records.count { rec ->
            DensityCalculator.evaluateAndApplyToRecord(project, rec).overallResultEnum != FdtResult.PENDING
        }
    }

    val hScroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("test_register_screen")
    ) {
        // Header & Export Controls
        Surface(
            color = Navy800.copy(alpha = 0.06f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Complete FDT & Document Control Register",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${project.projectName} • ${rows.size} spot row(s) • $evaluatedRecordsCount/${records.size} refs calculated",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = { onExport22ColRegister("XLSX", records) },
                            enabled = !isBusy && rows.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = PassGreen, contentColor = PureWhite),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("export_22col_xlsx_btn")
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = "Export 22-Column Excel", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("XLSX", style = MaterialTheme.typography.labelMedium)
                        }
                        Button(
                            onClick = { onExport22ColRegister("PDF", records) },
                            enabled = !isBusy && rows.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = PureWhite),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("export_22col_pdf_btn")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = "Export 22-Column PDF", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { onExport22ColRegister("CSV", records) },
                            enabled = !isBusy && rows.isNotEmpty(),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("export_22col_csv_btn")
                        ) {
                            Text("CSV", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                // DensityCalculator Status Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RegisterSummaryPill("Total Spots", rows.size.toString(), PrimaryBlue, Modifier.weight(1f))
                    RegisterSummaryPill("PASS", passSpots.toString(), PassGreen, Modifier.weight(1f))
                    RegisterSummaryPill("FAIL", failSpots.toString(), FailRed, Modifier.weight(1f))
                    RegisterSummaryPill("PENDING", pendingSpots.toString(), PendingOrange, Modifier.weight(1f))
                }

                // Search & Filters
                OutlinedTextField(
                    value = filters.searchQuery,
                    onValueChange = { q -> onUpdateFilters { it.copy(searchQuery = q) } },
                    label = { Text("Search FDT/Lab Report No, IR, Lab, Chainage, Layer") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search Register") },
                    trailingIcon = {
                        if (filters.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onUpdateFilters { it.copy(searchQuery = "") } }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("test_register_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(null to "All", FdtResult.PASS to "PASS", FdtResult.FAIL to "FAIL", FdtResult.PENDING to "PENDING")
                        .forEach { (res, lbl) ->
                            FilterChip(
                                selected = filters.resultFilter == res,
                                onClick = { onUpdateFilters { it.copy(resultFilter = res) } },
                                label = { Text(lbl) },
                                modifier = Modifier.testTag("test_register_result_${res?.name ?: "ALL"}")
                            )
                        }
                    RegisterDocVisibilityFilter.entries.forEach { vis ->
                        FilterChip(
                            selected = filters.docVisibilityFilter == vis,
                            onClick = {
                                onUpdateFilters { it.copy(docVisibilityFilter = vis) }
                            },
                            label = { Text(vis.label) },
                            modifier = Modifier.testTag("test_register_doc_vis_${vis.name}")
                        )
                    }
                    ConsultantApprovalStatus.entries.forEach { consSt ->
                        FilterChip(
                            selected = filters.consultantApprovalFilter == consSt,
                            onClick = {
                                onUpdateFilters {
                                    it.copy(consultantApprovalFilter = if (it.consultantApprovalFilter == consSt) null else consSt)
                                }
                            },
                            label = { Text("Cons: ${consSt.label}") }
                        )
                    }
                    if (filters.hasActiveFilters()) {
                        TextButton(onClick = onClearFilters) {
                            Text("Reset")
                        }
                    }
                }
            }
        }

        HorizontalDivider()

        if (rows.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No FDT test records match the active register filters.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .horizontalScroll(hScroll)
                    .testTag("test_register_22_table"),
                contentPadding = PaddingValues(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier
                            .background(Navy800, RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ImportExportManager.DOC_CONTROL_REGISTER_FULL_COLUMNS.forEachIndexed { colIdx, title ->
                            Text(
                                text = title,
                                color = PureWhite,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .width(REGISTER_FULL_COL_WIDTHS.getOrElse(colIdx) { 110.dp })
                                    .padding(horizontal = 4.dp)
                            )
                        }
                    }
                }

                itemsIndexed(
                    items = rows,
                    key = { index, row -> "${row.recordId}_${row.serialNumber}_$index" }
                ) { idx, row ->
                    val cells = row.toFullCellList()
                    Row(
                        modifier = Modifier
                            .background(
                                if (idx % 2 == 0) MaterialTheme.colorScheme.surface
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            )
                            .clickable { onOpenRecord(row.recordId) }
                            .padding(vertical = 8.dp, horizontal = 6.dp)
                            .testTag("test_register_row_${row.serialNumber}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        cells.forEachIndexed { colIdx, cellVal ->
                            val w = REGISTER_FULL_COL_WIDTHS.getOrElse(colIdx) { 110.dp }
                            val badgeColors = when (colIdx) {
                                19 -> when (cellVal.uppercase()) {
                                    "PASS" -> PassGreenContainer to PassGreen
                                    "FAIL" -> FailRedContainer to FailRed
                                    else -> PendingOrangeContainer to PendingOrange
                                }
                                23 -> if (cellVal.equals("Received", true)) PassGreenContainer to PassGreen else FailRedContainer to FailRed
                                25 -> when (cellVal) {
                                    "Original Received" -> PassGreenContainer to PassGreen
                                    "Original Pending" -> ManualAmberContainer to ManualAmber
                                    "Received – Verification Pending" -> PrimaryBlueContainer to PrimaryBlue
                                    else -> FailRedContainer to FailRed
                                }
                                29 -> when (cellVal) {
                                    "COMPLETE" -> PassGreenContainer to PassGreen
                                    "VERIFICATION PENDING" -> PrimaryBlueContainer to PrimaryBlue
                                    else -> FailRedContainer to FailRed
                                }
                                else -> null
                            }
                            if (badgeColors != null) {
                                Box(modifier = Modifier.width(w), contentAlignment = Alignment.Center) {
                                    Surface(color = badgeColors.first, shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = cellVal,
                                            color = badgeColors.second,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = cellVal,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = if (colIdx in setOf(2, 3, 4, 22)) JetBrainsMonoFamily else null,
                                    fontWeight = if (colIdx == 4 || colIdx == 18 || colIdx == 30) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .width(w)
                                        .padding(horizontal = 4.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                }
            }
        }
    }
}

@Composable
private fun RegisterSummaryPill(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f)),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
