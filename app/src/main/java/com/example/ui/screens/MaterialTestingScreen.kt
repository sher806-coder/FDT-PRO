package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.FdtCalculations
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.FdtTestingStandard
import com.example.model.MaterialCatalogDefaults
import com.example.model.MaterialGroupScope
import com.example.model.MaterialTestingRequest
import com.example.model.MaterialTestingRequestStatus
import com.example.ui.theme.DeepTestContainer
import com.example.ui.theme.DeepTestIndigo
import com.example.ui.theme.FailRed
import com.example.ui.theme.FailRedContainer
import com.example.ui.theme.Navy100
import com.example.ui.theme.Navy50
import com.example.ui.theme.Navy800
import com.example.ui.theme.Navy900
import com.example.ui.theme.PassGreen
import com.example.ui.theme.PassGreenContainer
import com.example.ui.theme.PendingOrange
import com.example.ui.theme.PendingOrangeContainer
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate700
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MaterialTestingScreen(
    project: FdtProject?,
    allRequests: List<MaterialTestingRequest>,
    fdtQualityRegister: List<MaterialTestingRequest>,
    fdtRecords: List<FdtRecord> = emptyList(),
    userId: String,
    isBusy: Boolean,
    onSubmitRequest: (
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
    onUpdateLabResult: (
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
    onArchiveRequest: (MaterialTestingRequest) -> Unit,
    onUseInNewFdt: (MaterialTestingRequest) -> Unit,
    onExportFdtMaterialRegister: (String) -> Unit
) {
    val canEdit = project?.roleFor(userId)?.canEditFdt != false
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val nextSeq = (allRequests.maxOfOrNull { it.serialNumber } ?: 0L) + 1L

    // --- Material Testing Request Panel State ---
    var showRequestForm by remember { mutableStateOf(true) }
    var requestScope by remember { mutableStateOf(MaterialGroupScope.ALL_MATERIALS) }
    var requestNumber by remember(nextSeq) {
        mutableStateOf("MTR-${nextSeq.toString().padStart(3, '0')}")
    }
    var requestDate by remember { mutableStateOf(today) }
    var materialName by remember { mutableStateOf(MaterialCatalogDefaults.ALL_MATERIALS.first().name) }
    var relatedToFdt by remember { mutableStateOf(MaterialCatalogDefaults.ALL_MATERIALS.first().relatedToFdt) }
    var selectedStandard by remember { mutableStateOf(FdtTestingStandard.ASTM) }
    var selectedTests by remember {
        mutableStateOf(MaterialCatalogDefaults.ALL_MATERIALS.first().defaultTests.toSet())
    }
    var customTestInput by remember { mutableStateOf("") }
    var materialSource by remember { mutableStateOf("") }
    var layerOrStructure by remember { mutableStateOf("") }
    var requirementNotes by remember { mutableStateOf("") }
    var laboratoryName by remember { mutableStateOf("") }
    var linkedFdtRef by remember { mutableStateOf("") }
    var remarks by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    // --- Register Tabs & Filters ---
    var selectedTabIndex by remember { mutableIntStateOf(0) } // 0 = FDT Material Quality Register ONLY, 1 = All Material Requests
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<MaterialTestingRequestStatus?>(null) }
    var standardFilter by remember { mutableStateOf<FdtTestingStandard?>(null) }
    var pendingOnlyFilter by remember { mutableStateOf(false) }
    var isTableView by remember { mutableStateOf(false) }
    var showExportMenu by remember { mutableStateOf(false) }
    var editingResultTarget by remember { mutableStateOf<MaterialTestingRequest?>(null) }
    var archiveConfirmTarget by remember { mutableStateOf<MaterialTestingRequest?>(null) }

    val nonFdtRequestsCount = remember(allRequests) {
        allRequests.count { !it.archived && !it.relatedToFdt }
    }
    val fdtPassCount = remember(fdtQualityRegister) {
        fdtQualityRegister.count { it.statusEnum == MaterialTestingRequestStatus.COMPLETED_PASS }
    }
    val pendingLabReportsCount = remember(allRequests) {
        allRequests.count {
            !it.archived && (
                it.statusEnum == MaterialTestingRequestStatus.REQUESTED ||
                    it.statusEnum == MaterialTestingRequestStatus.SAMPLE_COLLECTED ||
                    it.statusEnum == MaterialTestingRequestStatus.IN_LAB
                )
        }
    }

    val activeSourceList = remember(selectedTabIndex, fdtQualityRegister, allRequests) {
        if (selectedTabIndex == 0) {
            fdtQualityRegister.filter { !it.archived && it.relatedToFdt }
        } else {
            allRequests.filter { !it.archived }
        }
    }

    val filteredList = remember(activeSourceList, searchQuery, statusFilter, standardFilter, pendingOnlyFilter) {
        val q = searchQuery.trim().lowercase()
        activeSourceList.filter { item ->
            val matchesQuery = q.isBlank() ||
                item.requestNumber.lowercase().contains(q) ||
                item.materialName.lowercase().contains(q) ||
                item.materialSource.orEmpty().lowercase().contains(q) ||
                item.layerOrStructure.orEmpty().lowercase().contains(q) ||
                item.laboratoryName.orEmpty().lowercase().contains(q) ||
                item.labReportNumber.orEmpty().lowercase().contains(q) ||
                item.projectRequirementNotes.orEmpty().lowercase().contains(q) ||
                item.linkedFdtRef.orEmpty().lowercase().contains(q)
            val matchesStatus = statusFilter == null || item.statusEnum == statusFilter
            val matchesStandard = standardFilter == null || item.standardEnum == standardFilter
            val matchesPending = !pendingOnlyFilter || (
                item.statusEnum == MaterialTestingRequestStatus.REQUESTED ||
                    item.statusEnum == MaterialTestingRequestStatus.SAMPLE_COLLECTED ||
                    item.statusEnum == MaterialTestingRequestStatus.IN_LAB
                )
            matchesQuery && matchesStatus && matchesStandard && matchesPending
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1120.dp)
                .testTag("material_testing_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Header & KPI Strip
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Navy900),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "MATERIAL TESTING & FDT QUALITY REGISTER",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PureWhite
                                )
                                Text(
                                    text = project?.let { "${it.projectName} • ${it.contractNumber}" }
                                        ?: "Request testing for all materials or per project requirements (ASTM / BSEN)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Navy100
                                )
                            }
                            Surface(
                                color = PrimaryBlue,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "ASTM / BSEN",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PureWhite,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MaterialKpiChip(
                                title = "FDT Materials Reg.",
                                value = fdtQualityRegister.size.toString(),
                                containerColor = PassGreenContainer,
                                contentColor = PassGreen,
                                modifier = Modifier.weight(1f)
                            )
                            MaterialKpiChip(
                                title = "FDT Approved",
                                value = fdtPassCount.toString(),
                                containerColor = PrimaryBlueContainer,
                                contentColor = PrimaryBlue,
                                modifier = Modifier.weight(1f)
                            )
                            MaterialKpiChip(
                                title = "All Requests",
                                value = allRequests.size.toString(),
                                containerColor = Slate100,
                                contentColor = Navy900,
                                modifier = Modifier.weight(1f)
                            )
                            MaterialKpiChip(
                                title = "Pending Lab",
                                value = pendingLabReportsCount.toString(),
                                containerColor = PendingOrangeContainer,
                                contentColor = PendingOrange,
                                modifier = Modifier.weight(1f)
                            )
                            MaterialKpiChip(
                                title = "Non-FDT Excl.",
                                value = nonFdtRequestsCount.toString(),
                                containerColor = Slate100,
                                contentColor = Navy900,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 2. Material Testing Request Panel (All Materials or As Per Requirements)
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("material_testing_request_panel")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Material Testing Request Panel",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Navy900
                                )
                                Text(
                                    text = "Submit lab testing requests for all construction materials or as per project requirements.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Slate700
                                )
                            }
                            IconButton(
                                onClick = { showRequestForm = !showRequestForm },
                                modifier = Modifier.testTag("mtr_toggle_request_panel_btn")
                            ) {
                                Icon(
                                    imageVector = if (showRequestForm) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (showRequestForm) "Collapse Request Panel" else "Expand Request Panel"
                                )
                            }
                        }

                        if (showRequestForm) {
                            HorizontalDivider()

                            // Request Scope: All Materials vs As Per Requirements
                            Text(
                                text = "Request Scope",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Navy900
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = requestScope == MaterialGroupScope.ALL_MATERIALS,
                                    onClick = { requestScope = MaterialGroupScope.ALL_MATERIALS },
                                    label = { Text("All Materials") },
                                    modifier = Modifier.testTag("mtr_scope_all")
                                )
                                FilterChip(
                                    selected = requestScope == MaterialGroupScope.AS_PER_REQUIREMENTS,
                                    onClick = { requestScope = MaterialGroupScope.AS_PER_REQUIREMENTS },
                                    label = { Text("As Per Requirements") },
                                    modifier = Modifier.testTag("mtr_scope_req")
                                )
                            }

                            // Material Selection Chips
                            Text(
                                text = "Select Material (or enter custom below)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Navy900
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MaterialCatalogDefaults.ALL_MATERIALS.forEachIndexed { idx, item ->
                                    val selected = materialName.equals(item.name, ignoreCase = true)
                                    val chipTag = if (item.relatedToFdt) {
                                        "mtr_catalog_fdt_$idx"
                                    } else {
                                        "mtr_catalog_nonfdt_$idx"
                                    }
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            materialName = item.name
                                            relatedToFdt = item.relatedToFdt
                                            selectedTests = item.defaultTests.toSet()
                                            formError = null
                                        },
                                        label = {
                                            val suffix = if (item.relatedToFdt) "FDT" else "Non-FDT"
                                            Text("${item.name} ($suffix)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        },
                                        modifier = Modifier.testTag(chipTag)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = requestNumber,
                                    onValueChange = { requestNumber = it },
                                    label = { Text("Request No. *") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("mtr_request_no_input")
                                )
                                OutlinedTextField(
                                    value = requestDate,
                                    onValueChange = { requestDate = it },
                                    label = { Text("Request Date") },
                                    placeholder = { Text("YYYY-MM-DD") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("mtr_request_date_input")
                                )
                            }

                            OutlinedTextField(
                                value = materialName,
                                onValueChange = { nextName ->
                                    materialName = nextName
                                    if (nextName.isNotBlank()) {
                                        relatedToFdt = MaterialCatalogDefaults.isFdtRelatedMaterial(nextName)
                                    }
                                    formError = null
                                },
                                label = { Text("Material Name *") },
                                placeholder = { Text("e.g. Subgrade, Subbase, Structural Concrete, Custom Material") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mtr_material_name_input")
                            )

                            // Related to FDT Switch (governs Material Quality Testing Register inclusion)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (relatedToFdt) PassGreenContainer.copy(alpha = 0.55f) else PendingOrangeContainer.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, if (relatedToFdt) PassGreen.copy(alpha = 0.4f) else PendingOrange.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = "Related to FDT Compaction Tests",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Navy900
                                        )
                                        Text(
                                            text = if (relatedToFdt) {
                                                "Included in Material Quality Testing Register (FDT-Related Materials Only)."
                                            } else {
                                                "Non-FDT material — tracked in All Material Requests only, excluded from FDT Quality Register."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Slate700
                                        )
                                    }
                                    Switch(
                                        checked = relatedToFdt,
                                        onCheckedChange = { relatedToFdt = it },
                                        modifier = Modifier.testTag("mtr_related_fdt_switch")
                                    )
                                }
                            }

                            // Test Standard: Strictly ASTM or BSEN
                            Text(
                                text = "Testing Standard (ASTM / BSEN Only) *",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Navy900
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = selectedStandard == FdtTestingStandard.ASTM,
                                    onClick = { selectedStandard = FdtTestingStandard.ASTM },
                                    label = { Text("ASTM") },
                                    modifier = Modifier.testTag("mtr_std_astm")
                                )
                                FilterChip(
                                    selected = selectedStandard == FdtTestingStandard.BS_EN,
                                    onClick = { selectedStandard = FdtTestingStandard.BS_EN },
                                    label = { Text("BSEN") },
                                    modifier = Modifier.testTag("mtr_std_bsen")
                                )
                            }

                            // Required Lab Tests
                            Text(
                                text = "Required Laboratory Tests",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Navy900
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val allOptions = (MaterialCatalogDefaults.ALL_LAB_TEST_OPTIONS + selectedTests).distinct()
                                allOptions.forEach { testOpt ->
                                    val isChosen = selectedTests.contains(testOpt)
                                    FilterChip(
                                        selected = isChosen,
                                        onClick = {
                                            selectedTests = if (isChosen) selectedTests - testOpt else selectedTests + testOpt
                                        },
                                        label = { Text(testOpt, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = customTestInput,
                                    onValueChange = { customTestInput = it },
                                    label = { Text("Add Custom Lab Test") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("mtr_custom_test_input")
                                )
                                OutlinedButton(
                                    onClick = {
                                        val clean = customTestInput.trim()
                                        if (clean.isNotBlank()) {
                                            selectedTests = selectedTests + clean
                                            customTestInput = ""
                                        }
                                    },
                                    modifier = Modifier.testTag("mtr_add_custom_test_btn")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Add Custom Test")
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = materialSource,
                                    onValueChange = { materialSource = it },
                                    label = { Text("Source / Quarry / Plant") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("mtr_source_input")
                                )
                                OutlinedTextField(
                                    value = layerOrStructure,
                                    onValueChange = { layerOrStructure = it },
                                    label = { Text("Layer / Structure") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("mtr_layer_input")
                                )
                            }

                            OutlinedTextField(
                                value = requirementNotes,
                                onValueChange = { requirementNotes = it },
                                label = {
                                    Text(
                                        if (requestScope == MaterialGroupScope.AS_PER_REQUIREMENTS) {
                                            "Project Requirement / Spec Clause *"
                                        } else {
                                            "Project Requirement Notes"
                                        }
                                    )
                                },
                                placeholder = { Text("e.g. Min 98% MDD compaction, soaked CBR >= 15%, PI <= 6%") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mtr_requirement_notes_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = laboratoryName,
                                    onValueChange = { laboratoryName = it },
                                    label = { Text("Assigned Laboratory") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("mtr_lab_input")
                                )
                                OutlinedTextField(
                                    value = linkedFdtRef,
                                    onValueChange = { linkedFdtRef = it },
                                    label = { Text("Linked FDT Ref (Optional)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("mtr_linked_fdt_input")
                                )
                            }

                            OutlinedTextField(
                                value = remarks,
                                onValueChange = { remarks = it },
                                label = { Text("Remarks") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mtr_remarks_input")
                            )

                            if (!formError.isNullOrBlank()) {
                                Surface(
                                    color = FailRedContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("mtr_form_error_banner")
                                ) {
                                    Text(
                                        text = formError!!,
                                        color = FailRed,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    if (materialName.isBlank()) {
                                        formError = "Please select or enter a material name."
                                        return@Button
                                    }
                                    if (requestScope == MaterialGroupScope.AS_PER_REQUIREMENTS && requirementNotes.isBlank()) {
                                        formError = "Please specify project requirement notes for 'As Per Requirements' scope."
                                        return@Button
                                    }
                                    formError = null
                                    onSubmitRequest(
                                        requestNumber,
                                        requestDate,
                                        materialName,
                                        materialSource,
                                        layerOrStructure,
                                        requestScope,
                                        relatedToFdt,
                                        selectedStandard,
                                        selectedTests.toList(),
                                        requirementNotes,
                                        laboratoryName,
                                        linkedFdtRef,
                                        remarks
                                    )
                                    materialSource = ""
                                    layerOrStructure = ""
                                    requirementNotes = ""
                                    linkedFdtRef = ""
                                    remarks = ""
                                },
                                enabled = canEdit && !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = PureWhite),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("mtr_submit_btn")
                            ) {
                                Icon(Icons.Default.Science, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (relatedToFdt) {
                                        "Submit Request (Add to FDT Material Quality Register)"
                                    } else {
                                        "Submit Request (All Materials Only — Non-FDT)"
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // 3. Material Quality Testing Register Header, Tabs & Filters
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("material_quality_register_panel")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Material Quality Testing Register",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Navy900
                                )
                                Text(
                                    text = if (selectedTabIndex == 0) {
                                        "Showing FDT-related soil & granular aggregate materials only (${fdtQualityRegister.size})."
                                    } else {
                                        "Showing all submitted material testing requests including non-FDT items (${allRequests.size})."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Slate700
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { isTableView = !isTableView },
                                    modifier = Modifier.testTag("mtr_view_toggle_btn")
                                ) {
                                    Icon(
                                        imageVector = if (isTableView) Icons.Default.ViewAgenda else Icons.Default.TableChart,
                                        contentDescription = if (isTableView) "Switch to Card View" else "Switch to Table View"
                                    )
                                }
                                Box {
                                    OutlinedButton(
                                        onClick = { showExportMenu = true },
                                        enabled = !isBusy && fdtQualityRegister.isNotEmpty(),
                                        modifier = Modifier.testTag("mtr_export_btn")
                                    ) {
                                        Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Export")
                                    }
                                    DropdownMenu(
                                        expanded = showExportMenu,
                                        onDismissRequest = { showExportMenu = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Export FDT Material Register (Excel .xlsx)") },
                                            onClick = {
                                                showExportMenu = false
                                                onExportFdtMaterialRegister("XLSX")
                                            },
                                            modifier = Modifier.testTag("mtr_export_xlsx")
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Export FDT Material Register (PDF)") },
                                            onClick = {
                                                showExportMenu = false
                                                onExportFdtMaterialRegister("PDF")
                                            },
                                            modifier = Modifier.testTag("mtr_export_pdf")
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Export FDT Material Register (CSV)") },
                                            onClick = {
                                                showExportMenu = false
                                                onExportFdtMaterialRegister("CSV")
                                            },
                                            modifier = Modifier.testTag("mtr_export_csv")
                                        )
                                    }
                                }
                            }
                        }

                        TabRow(selectedTabIndex = selectedTabIndex) {
                            Tab(
                                selected = selectedTabIndex == 0,
                                onClick = { selectedTabIndex = 0 },
                                text = {
                                    Text(
                                        "FDT Material Register (${fdtQualityRegister.size})",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("mtr_tab_fdt_register")
                            )
                            Tab(
                                selected = selectedTabIndex == 1,
                                onClick = { selectedTabIndex = 1 },
                                text = {
                                    Text(
                                        "All Requests (${allRequests.size})",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("mtr_tab_all_requests")
                            )
                        }

                        if (selectedTabIndex == 0 && nonFdtRequestsCount > 0) {
                            Surface(
                                color = Navy50,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, Navy100),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mtr_non_fdt_excluded_notice")
                            ) {
                                Text(
                                    text = "$nonFdtRequestsCount non-FDT material request(s) (e.g. Concrete / Steel / Asphalt) are excluded from this FDT-only quality register. Switch to 'All Requests' tab to view them.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Navy800,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search request no, material, quarry, lab report, requirement...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mtr_search_input")
                        )

                        // Standard + Status Filters
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = standardFilter == null,
                                onClick = { standardFilter = null },
                                label = { Text("All Standards") }
                            )
                            FilterChip(
                                selected = standardFilter == FdtTestingStandard.ASTM,
                                onClick = {
                                    standardFilter = if (standardFilter == FdtTestingStandard.ASTM) null else FdtTestingStandard.ASTM
                                },
                                label = { Text("ASTM") }
                            )
                            FilterChip(
                                selected = standardFilter == FdtTestingStandard.BS_EN,
                                onClick = {
                                    standardFilter = if (standardFilter == FdtTestingStandard.BS_EN) null else FdtTestingStandard.BS_EN
                                },
                                label = { Text("BSEN") }
                            )
                            FilterChip(
                                selected = pendingOnlyFilter,
                                onClick = { pendingOnlyFilter = !pendingOnlyFilter },
                                label = { Text("Pending Reports ($pendingLabReportsCount)") },
                                modifier = Modifier.testTag("mtr_filter_pending_reports")
                            )
                            MaterialTestingRequestStatus.entries.forEach { st ->
                                FilterChip(
                                    selected = statusFilter == st,
                                    onClick = {
                                        statusFilter = if (statusFilter == st) null else st
                                    },
                                    label = { Text(st.label) }
                                )
                            }
                        }
                    }
                }
            }

            // 4. Register Items (Empty, Table View, or Card View)
            if (filteredList.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Slate100),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mtr_empty_state")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (selectedTabIndex == 0) {
                                    "No FDT-Related Material Testing Records Match"
                                } else {
                                    "No Material Testing Requests Match"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Navy900
                            )
                            Text(
                                text = "Use the Material Testing Request Panel above to submit a new ASTM or BSEN material test request.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate700
                            )
                        }
                    }
                }
            } else if (isTableView) {
                item {
                    MaterialQualityRegisterTable(
                        items = filteredList,
                        canEdit = canEdit,
                        onEditResult = { editingResultTarget = it },
                        onUseInNewFdt = onUseInNewFdt
                    )
                }
            } else {
                items(filteredList, key = { it.id.ifBlank { "${it.serialNumber}_${it.requestNumber}" } }) { req ->
                    val linkedFdtCount = remember(fdtRecords, req) {
                        val rpt = req.labReportNumber?.trim()?.lowercase()
                        val reqNo = req.requestNumber.trim().lowercase()
                        val linkedSingle = req.linkedFdtRef?.trim()?.lowercase()
                        fdtRecords.count { rec ->
                            !rec.archived && (
                                (!rpt.isNullOrBlank() && rec.qualityTestReportRef?.trim()?.lowercase() == rpt) ||
                                    (reqNo.isNotBlank() && rec.qualityTestReportRef?.trim()?.lowercase() == reqNo) ||
                                    (!linkedSingle.isNullOrBlank() && rec.senderRefNumber.trim().lowercase() == linkedSingle)
                                )
                        }
                    }
                    MaterialQualityRegisterCard(
                        item = req,
                        linkedFdtCount = linkedFdtCount,
                        canEdit = canEdit,
                        onEditResult = { editingResultTarget = req },
                        onUseInNewFdt = { onUseInNewFdt(req) },
                        onArchive = { archiveConfirmTarget = req }
                    )
                }
            }
        }
    }

    editingResultTarget?.let { target ->
        UpdateMaterialLabResultDialog(
            request = target,
            onDismiss = { editingResultTarget = null },
            onSave = { status, labReportNo, labName, mddVal, omcVal, cbrVal, softCopy, originalCopy, linkedRef, rem ->
                onUpdateLabResult(
                    target,
                    status,
                    labReportNo,
                    labName,
                    mddVal,
                    omcVal,
                    cbrVal,
                    softCopy,
                    originalCopy,
                    linkedRef,
                    rem
                )
                editingResultTarget = null
            }
        )
    }

    archiveConfirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { archiveConfirmTarget = null },
            title = { Text("Archive Material Request?") },
            text = {
                Text("Archive ${target.requestNumber} (${target.materialName})? Historical audit logs will remain preserved.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onArchiveRequest(target)
                        archiveConfirmTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = FailRed, contentColor = PureWhite)
                ) {
                    Text("Archive")
                }
            },
            dismissButton = {
                TextButton(onClick = { archiveConfirmTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun MaterialKpiChip(
    title: String,
    value: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MaterialQualityRegisterCard(
    item: MaterialTestingRequest,
    linkedFdtCount: Int = 0,
    canEdit: Boolean,
    onEditResult: () -> Unit,
    onUseInNewFdt: () -> Unit,
    onArchive: () -> Unit
) {
    val (statusBg, statusFg) = when (item.statusEnum) {
        MaterialTestingRequestStatus.COMPLETED_PASS -> PassGreenContainer to PassGreen
        MaterialTestingRequestStatus.COMPLETED_FAIL -> FailRedContainer to FailRed
        MaterialTestingRequestStatus.IN_LAB -> PrimaryBlueContainer to PrimaryBlue
        MaterialTestingRequestStatus.SAMPLE_COLLECTED -> DeepTestContainer to DeepTestIndigo
        MaterialTestingRequestStatus.REQUESTED -> PendingOrangeContainer to PendingOrange
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mtr_card_${item.requestNumber}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "#${item.serialNumber}  •  ${item.requestNumber}  •  ${item.requestDate}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Slate700
                    )
                    Text(
                        text = item.materialName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Navy900
                    )
                }
                Surface(
                    color = statusBg,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = item.statusEnum.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(color = Navy800, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = item.standardEnum.code,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    color = if (item.relatedToFdt) PassGreenContainer else PendingOrangeContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (item.relatedToFdt) "FDT-Related Material" else "Non-FDT Material",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (item.relatedToFdt) PassGreen else PendingOrange,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(color = Slate100, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = item.scopeEnum.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = Navy900,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                if (item.softCopyReceived) {
                    Surface(color = PassGreenContainer, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = "Soft Copy ✓",
                            style = MaterialTheme.typography.labelSmall,
                            color = PassGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (item.originalReceived) {
                    Surface(color = PrimaryBlueContainer, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = "Original ✓",
                            style = MaterialTheme.typography.labelSmall,
                            color = PrimaryBlue,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (linkedFdtCount > 0) {
                    Surface(color = DeepTestContainer, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = "Linked FDTs: $linkedFdtCount",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = DeepTestIndigo,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (!item.labReportNumber.isNullOrBlank()) {
                    Surface(color = PassGreenContainer, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = "Quality Rpt: ${item.labReportNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = PassGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            val metaParts = listOfNotNull(
                item.materialSource?.let { "Source: $it" },
                item.layerOrStructure?.let { "Layer/Struct: $it" },
                item.laboratoryName?.let { "Lab: $it" },
                item.labReportNumber?.let { "Report No: $it" },
                item.linkedFdtRef?.let { "Linked FDT: $it" }
            )
            if (metaParts.isNotEmpty()) {
                Text(
                    text = metaParts.joinToString("  •  "),
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate700
                )
            }

            if (item.requiredTests.isNotEmpty()) {
                Text(
                    text = "Tests: ${item.requiredTests.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = Navy900
                )
            }
            if (!item.projectRequirementNotes.isNullOrBlank()) {
                Text(
                    text = "Requirements: ${item.projectRequirementNotes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate700
                )
            }

            if (item.mddValue != null || item.omcValue != null || item.cbrValue != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item.mddValue?.let { mdd ->
                        Surface(color = Navy50, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = "MDD: ${FdtCalculations.formatNumber(mdd, 3)} g/cc",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Navy900,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    item.omcValue?.let { omc ->
                        Surface(color = Navy50, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = "OMC: ${FdtCalculations.formatNumber(omc, 1)}%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Navy900,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    item.cbrValue?.let { cbr ->
                        Surface(color = Navy50, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = "CBR: ${FdtCalculations.formatNumber(cbr, 1)}%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Navy900,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (!item.remarks.isNullOrBlank()) {
                Text(
                    text = "Remarks: ${item.remarks}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate700
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canEdit) {
                    OutlinedButton(
                        onClick = onEditResult,
                        modifier = Modifier.testTag("mtr_edit_result_btn_${item.serialNumber}")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Update Lab Result")
                    }
                }
                if (item.relatedToFdt && canEdit) {
                    Button(
                        onClick = onUseInNewFdt,
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue, contentColor = PureWhite),
                        modifier = Modifier.testTag("mtr_use_in_fdt_btn_${item.serialNumber}")
                    ) {
                        Icon(Icons.Default.PostAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Use MDD/OMC in FDT")
                    }
                }
                Spacer(Modifier.weight(1f))
                if (canEdit) {
                    IconButton(
                        onClick = onArchive,
                        modifier = Modifier.testTag("mtr_archive_btn_${item.serialNumber}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Archive Request",
                            tint = FailRed
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MaterialQualityRegisterTable(
    items: List<MaterialTestingRequest>,
    canEdit: Boolean,
    onEditResult: (MaterialTestingRequest) -> Unit,
    onUseInNewFdt: (MaterialTestingRequest) -> Unit
) {
    val hScroll = rememberScrollState()
    Card(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mtr_table_view")
    ) {
        Column(modifier = Modifier.horizontalScroll(hScroll)) {
            Row(
                modifier = Modifier
                    .background(Navy900)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TableHeaderCell("Sr.", 44.dp)
                TableHeaderCell("Req No.", 110.dp)
                TableHeaderCell("Date", 92.dp)
                TableHeaderCell("Material", 150.dp)
                TableHeaderCell("Std", 68.dp)
                TableHeaderCell("Scope", 125.dp)
                TableHeaderCell("FDT?", 64.dp)
                TableHeaderCell("Layer / Struct.", 130.dp)
                TableHeaderCell("Lab Report", 110.dp)
                TableHeaderCell("MDD", 70.dp)
                TableHeaderCell("OMC%", 68.dp)
                TableHeaderCell("CBR%", 68.dp)
                TableHeaderCell("Status", 125.dp)
                TableHeaderCell("Docs (S/O)", 90.dp)
                if (canEdit) TableHeaderCell("Actions", 170.dp)
            }
            items.forEachIndexed { idx, m ->
                Row(
                    modifier = Modifier
                        .background(if (idx % 2 == 0) PureWhite else Slate100.copy(alpha = 0.6f))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TableBodyCell("#${m.serialNumber}", 44.dp)
                    TableBodyCell(m.requestNumber, 110.dp)
                    TableBodyCell(m.requestDate, 92.dp)
                    TableBodyCell(m.materialName, 150.dp)
                    TableBodyCell(m.standardEnum.code, 68.dp)
                    TableBodyCell(m.scopeEnum.label, 125.dp)
                    TableBodyCell(if (m.relatedToFdt) "YES" else "NO", 64.dp)
                    TableBodyCell(m.layerOrStructure ?: "-", 130.dp)
                    TableBodyCell(m.labReportNumber ?: "-", 110.dp)
                    TableBodyCell(m.mddValue?.let { FdtCalculations.formatNumber(it, 3) } ?: "-", 70.dp)
                    TableBodyCell(m.omcValue?.let { FdtCalculations.formatNumber(it, 1) } ?: "-", 68.dp)
                    TableBodyCell(m.cbrValue?.let { FdtCalculations.formatNumber(it, 1) } ?: "-", 68.dp)
                    TableBodyCell(m.statusEnum.label, 125.dp)
                    TableBodyCell("${if (m.softCopyReceived) "Y" else "N"} / ${if (m.originalReceived) "Y" else "N"}", 90.dp)
                    if (canEdit) {
                        Row(modifier = Modifier.width(170.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { onEditResult(m) }) {
                                Text("Lab", style = MaterialTheme.typography.labelSmall)
                            }
                            if (m.relatedToFdt) {
                                TextButton(onClick = { onUseInNewFdt(m) }) {
                                    Text("Use FDT", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun TableHeaderCell(text: String, width: androidx.compose.ui.unit.Dp) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = PureWhite,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 4.dp)
    )
}

@Composable
private fun TableBodyCell(text: String, width: androidx.compose.ui.unit.Dp) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = Navy900,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 4.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UpdateMaterialLabResultDialog(
    request: MaterialTestingRequest,
    onDismiss: () -> Unit,
    onSave: (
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
    ) -> Unit
) {
    var selectedStatus by remember { mutableStateOf(request.statusEnum) }
    var labReportNo by remember { mutableStateOf(request.labReportNumber.orEmpty()) }
    var labName by remember { mutableStateOf(request.laboratoryName.orEmpty()) }
    var mddStr by remember { mutableStateOf(request.mddValue?.toString().orEmpty()) }
    var omcStr by remember { mutableStateOf(request.omcValue?.toString().orEmpty()) }
    var cbrStr by remember { mutableStateOf(request.cbrValue?.toString().orEmpty()) }
    var softCopy by remember { mutableStateOf(request.softCopyReceived) }
    var originalCopy by remember { mutableStateOf(request.originalReceived) }
    var linkedRef by remember { mutableStateOf(request.linkedFdtRef.orEmpty()) }
    var remarks by remember { mutableStateOf(request.remarks.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Lab Result • ${request.requestNumber}", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${request.materialName} (${request.standardEnum.code})",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Slate700
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MaterialTestingRequestStatus.entries.forEach { st ->
                        FilterChip(
                            selected = selectedStatus == st,
                            onClick = { selectedStatus = st },
                            label = { Text(st.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = labReportNo,
                    onValueChange = { labReportNo = it },
                    label = { Text("Lab Report No.") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("mtr_dialog_lab_report_input")
                )
                OutlinedTextField(
                    value = labName,
                    onValueChange = { labName = it },
                    label = { Text("Laboratory Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = mddStr,
                        onValueChange = { mddStr = it },
                        label = { Text("MDD (g/cc)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("mtr_dialog_mdd_input")
                    )
                    OutlinedTextField(
                        value = omcStr,
                        onValueChange = { omcStr = it },
                        label = { Text("OMC (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("mtr_dialog_omc_input")
                    )
                    OutlinedTextField(
                        value = cbrStr,
                        onValueChange = { cbrStr = it },
                        label = { Text("CBR (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = softCopy, onCheckedChange = { softCopy = it })
                        Text("Soft Copy", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = originalCopy, onCheckedChange = { originalCopy = it })
                        Text("Original", style = MaterialTheme.typography.bodySmall)
                    }
                }
                OutlinedTextField(
                    value = linkedRef,
                    onValueChange = { linkedRef = it },
                    label = { Text("Linked FDT Ref") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Remarks") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        selectedStatus,
                        labReportNo.ifBlank { null },
                        labName.ifBlank { null },
                        mddStr.toDoubleOrNull()?.takeIf { it in 0.0..10.0 },
                        omcStr.toDoubleOrNull()?.takeIf { it in 0.0..100.0 },
                        cbrStr.toDoubleOrNull()?.takeIf { it in 0.0..500.0 },
                        softCopy,
                        originalCopy,
                        linkedRef.ifBlank { null },
                        remarks.ifBlank { null }
                    )
                },
                modifier = Modifier.testTag("mtr_dialog_save_btn")
            ) {
                Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save Result")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
