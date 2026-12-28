package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.FdtCalculations
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.FdtResult
import com.example.model.MoistureDensityOutlier
import com.example.model.SpotTrendPoint
import com.example.ui.components.KpiTile
import com.example.ui.components.ResultBadge
import com.example.ui.components.SectionCard
import com.example.ui.theme.DeepTestIndigo
import com.example.ui.theme.FailRed
import com.example.ui.theme.FailRedContainer
import com.example.ui.theme.ManualAmber
import com.example.ui.theme.ManualAmberContainer
import com.example.ui.theme.Navy600
import com.example.ui.theme.Navy800
import com.example.ui.theme.PassGreen
import com.example.ui.theme.PassGreenContainer
import com.example.ui.theme.PendingOrange
import java.util.Locale
import kotlin.math.abs

@Composable
fun SummaryTrendsScreen(
    project: FdtProject?,
    records: List<FdtRecord>,
    onNewFdt: () -> Unit
) {
    if (project == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "Select or create a project to view soil density and moisture trends.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    var selectedLayer by remember(project.id) { mutableStateOf<String?>(null) }
    var recentOnly by remember(project.id) { mutableStateOf(true) }
    val availableLayers = remember(project, records) {
        (records.mapNotNull { it.layerReference?.takeIf { s -> s.isNotBlank() } } + project.layerOptions)
            .distinct()
    }

    val allTrendPoints = remember(records, selectedLayer) {
        FdtCalculations.extractDensityMoistureTrends(records, selectedLayer)
    }
    val trendPoints = remember(allTrendPoints, recentOnly) {
        if (recentOnly && allTrendPoints.size > 15) allTrendPoints.takeLast(15) else allTrendPoints
    }

    var selectedSpotIdx by remember(trendPoints) {
        mutableIntStateOf((trendPoints.lastIndex).coerceAtLeast(0))
    }

    val dryVals = remember(trendPoints) { trendPoints.mapNotNull { it.fieldDryDensity } }
    val wetVals = remember(trendPoints) { trendPoints.mapNotNull { it.wetDensity } }
    val moistVals = remember(trendPoints) { trendPoints.mapNotNull { it.moistureContentPct } }
    val mddVals = remember(trendPoints) { trendPoints.mapNotNull { it.mdd } }
    val omcVals = remember(trendPoints) { trendPoints.mapNotNull { it.omc } }
    val compVals = remember(trendPoints) { trendPoints.mapNotNull { it.compactionPct } }

    val avgDry = dryVals.takeIf { it.isNotEmpty() }?.average()
    val avgWet = wetVals.takeIf { it.isNotEmpty() }?.average()
    val avgMoist = moistVals.takeIf { it.isNotEmpty() }?.average()
    val avgMdd = mddVals.takeIf { it.isNotEmpty() }?.average()
    val avgOmc = omcVals.takeIf { it.isNotEmpty() }?.average()
    val avgComp = compVals.takeIf { it.isNotEmpty() }?.average()

    val moistDelta = if (avgMoist != null && avgOmc != null) avgMoist - avgOmc else null
    val outliers = remember(trendPoints, project) {
        FdtCalculations.detectMoistureDensityOutliers(trendPoints, project.defaultAcceptanceCriteria ?: 95.0)
    }
    val outlierKeys = remember(outliers) {
        outliers.map {
            "${it.senderRefNumber}|${it.spotChainage}|${it.spotPosition}|${it.moistureContentPct}|${it.fieldDryDensity}"
        }.toSet()
    }
    val perMaterialTrends = remember(records) {
        FdtCalculations.extractPerMaterialTrends(records)
    }
    val refMdd = avgMdd ?: 2.18
    val refOmc = avgOmc ?: 9.0
    val requiredCompactionPct = selectedLayer?.let { project.layerAcceptanceCriteria[it] }
        ?: project.defaultAcceptanceCriteria
        ?: 95.0
    val proctorCurvePoints = remember(refMdd, refOmc) {
        FdtCalculations.generateProctorCurvePoints(mdd = refMdd, omc = refOmc, pointsCount = 25)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("summary_trends_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Insights,
                        contentDescription = null,
                        tint = Navy800
                    )
                    Column {
                        Text(
                            text = "Soil Density & Moisture Trends",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${project.projectName} • ${trendPoints.size} of ${allTrendPoints.size} measured spots",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Scope & Layer Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = recentOnly,
                        onClick = { recentOnly = true },
                        label = { Text("Recent 15") },
                        modifier = Modifier.testTag("trends_scope_recent")
                    )
                    FilterChip(
                        selected = !recentOnly,
                        onClick = { recentOnly = false },
                        label = { Text("All Spots (${allTrendPoints.size})") },
                        modifier = Modifier.testTag("trends_scope_all")
                    )
                    FilterChip(
                        selected = selectedLayer == null,
                        onClick = { selectedLayer = null },
                        label = { Text("All Layers") },
                        modifier = Modifier.testTag("trends_layer_all")
                    )
                    availableLayers.forEach { layer ->
                        FilterChip(
                            selected = selectedLayer == layer,
                            onClick = { selectedLayer = if (selectedLayer == layer) null else layer },
                            label = { Text(layer) },
                            modifier = Modifier.testTag("trends_layer_$layer")
                        )
                    }
                }
            }
        }

        if (trendPoints.isEmpty()) {
            item {
                SectionCard(
                    title = "No Soil Density / Moisture Measurements Yet",
                    subtitle = "Record wet density, moisture content %, or field dry density on FDT spots to visualize compaction trends."
                ) {
                    Button(
                        onClick = onNewFdt,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("trends_empty_new_fdt_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Log FDT With Density & Moisture")
                    }
                }
            }
            return@LazyColumn
        }

        // KPI Summary Tiles
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiTile(
                        label = "Avg Dry Density",
                        value = avgDry?.let { String.format(Locale.US, "%.3f", it) } ?: "-",
                        accentColor = Navy800,
                        subtitle = avgMdd?.let { "g/cc (MDD ${String.format(Locale.US, "%.2f", it)})" } ?: "g/cc",
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "Avg Wet Density",
                        value = avgWet?.let { String.format(Locale.US, "%.3f", it) } ?: "-",
                        accentColor = DeepTestIndigo,
                        subtitle = "${wetVals.size} wet measurements",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiTile(
                        label = "Avg Moisture %",
                        value = avgMoist?.let { String.format(Locale.US, "%.1f%%", it) } ?: "-",
                        accentColor = Navy600,
                        subtitle = moistDelta?.let {
                            val sign = if (it >= 0) "+" else ""
                            "OMC Δ $sign${String.format(Locale.US, "%.1f%%", it)}"
                        } ?: avgOmc?.let { "OMC ${String.format(Locale.US, "%.1f%%", it)}" },
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "Avg Compaction",
                        value = avgComp?.let { String.format(Locale.US, "%.1f%%", it) } ?: "-",
                        accentColor = if ((avgComp ?: 0.0) >= (project.defaultAcceptanceCriteria ?: 95.0)) PassGreen else PendingOrange,
                        subtitle = "${trendPoints.count { it.result == FdtResult.PASS }} PASS / ${trendPoints.count { it.result == FdtResult.FAIL }} FAIL",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Interactive Spot Inspector Card
        val inspected = trendPoints.getOrNull(selectedSpotIdx)
        if (inspected != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Selected Spot #${selectedSpotIdx + 1}: ${inspected.senderRefNumber}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            ResultBadge(inspected.result)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${inspected.testingDate} • ${inspected.layerReference} • Ch ${inspected.spotChainage} (${inspected.spotPosition})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Wet: ${FdtCalculations.formatNumber(inspected.wetDensity, 3)}",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                text = "Moist: ${FdtCalculations.formatNumber(inspected.moistureContentPct, 1)}%",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                text = "Dry: ${FdtCalculations.formatNumber(inspected.fieldDryDensity, 3)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Comp: ${FdtCalculations.formatPercent(inspected.compactionPct)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Proctor Compaction Curve Visualization (MDD & OMC vs Field Test Results)
        item {
            SectionCard(
                title = "Proctor Compaction Curve (MDD & OMC vs. Field Tests)",
                subtitle = "Bell curve centered at Lab OMC (${FdtCalculations.formatNumber(refOmc, 1)}%) & MDD (${FdtCalculations.formatNumber(refMdd, 3)} g/cc) with ${FdtCalculations.formatNumber(requiredCompactionPct, 1)}% spec envelope",
                modifier = Modifier.testTag("proctor_compaction_curve_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChartLegendDot(color = Navy800, label = "Lab Proctor Curve")
                    ChartLegendDot(color = PassGreen, label = "${FdtCalculations.formatNumber(requiredCompactionPct, 0)}% MDD Limit", dashed = true)
                    ChartLegendDot(color = ManualAmber, label = "OMC (${FdtCalculations.formatNumber(refOmc, 1)}%)", dashed = true)
                    ChartLegendDot(color = PassGreen, label = "Field PASS")
                    ChartLegendDot(color = FailRed, label = "Field FAIL")
                }
                Spacer(Modifier.height(10.dp))
                ProctorCompactionCurveCanvas(
                    curvePoints = proctorCurvePoints,
                    fieldPoints = trendPoints.filter { it.moistureContentPct != null && it.fieldDryDensity != null },
                    selectedPoint = inspected,
                    refOmc = refOmc,
                    refMdd = refMdd,
                    specFactor = (requiredCompactionPct / 100.0).coerceIn(0.80, 1.0),
                    onSelectPoint = { tapped ->
                        val idx = trendPoints.indexOf(tapped)
                        if (idx >= 0) selectedSpotIdx = idx
                    }
                )
            }
        }

        // Promoted Chart: Moisture-Density Scatter Plot (Proctor Compaction Envelope)
        val scatterPoints = trendPoints.filter { it.moistureContentPct != null && it.fieldDryDensity != null }
        if (scatterPoints.isNotEmpty()) {
            item {
                SectionCard(
                    title = "Moisture–Density Scatter (Proctor Envelope)",
                    subtitle = "Tap any plotted point to inspect • Shaded band = 95%–100% MDD • Crosshair = mean (OMC, MDD)",
                    modifier = Modifier.testTag("proctor_scatter_chart_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ChartLegendDot(color = PassGreen, label = "PASS")
                        ChartLegendDot(color = FailRed, label = "FAIL")
                        ChartLegendDot(color = PendingOrange, label = "PENDING")
                        ChartLegendDot(color = ManualAmber, label = "OMC", dashed = true)
                        if (outliers.isNotEmpty()) {
                            ChartLegendDot(color = ManualAmber, label = "Outlier (${outliers.size})")
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    ProctorScatterCanvas(
                        points = scatterPoints,
                        outlierKeys = outlierKeys,
                        selectedPoint = inspected,
                        avgOmc = avgOmc,
                        avgMdd = avgMdd,
                        onSelectPoint = { tapped ->
                            val idx = trendPoints.indexOf(tapped)
                            if (idx >= 0) selectedSpotIdx = idx
                        }
                    )
                }
            }
        }

        // Moisture-Density Outliers & Compaction Diagnostics
        item {
            SectionCard(
                title = "Outliers & Compaction Diagnostics (${outliers.size})",
                subtitle = "Automatic statistical (|z| >= 2.0) and specification tolerance check across Proctor & moisture readings",
                modifier = Modifier.testTag("moisture_density_outliers_card")
            ) {
                if (outliers.isEmpty()) {
                    Surface(
                        color = PassGreenContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = PassGreen, modifier = Modifier.size(18.dp))
                            Text(
                                text = "All measured spots are within expected Proctor compaction and OMC moisture tolerances.",
                                style = MaterialTheme.typography.bodySmall,
                                color = PassGreen,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        outliers.forEach { out ->
                            OutlierDiagnosticRow(outlier = out)
                        }
                    }
                }
            }
        }

        // Combined Moisture & Density Trends Over Time Line Chart (Selected Project)
        item {
            var showDry by remember { mutableStateOf(true) }
            var showWet by remember { mutableStateOf(true) }
            var showMoisture by remember { mutableStateOf(true) }

            SectionCard(
                title = "Moisture & Density Trends Over Time",
                subtitle = "Combined project timeline • ${project.projectName} • Tap any point to inspect",
                modifier = Modifier.testTag("combined_moisture_density_chart_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = showMoisture,
                        onClick = { showMoisture = !showMoisture },
                        label = { Text("Moisture (%)") }
                    )
                    FilterChip(
                        selected = showDry,
                        onClick = { showDry = !showDry },
                        label = { Text("Dry Density (g/cc)") }
                    )
                    FilterChip(
                        selected = showWet,
                        onClick = { showWet = !showWet },
                        label = { Text("Wet Density (g/cc)") }
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showMoisture) ChartLegendDot(color = PendingOrange, label = "Moisture % (Right)")
                    if (showDry) ChartLegendDot(color = Navy800, label = "Dry Density (Left)")
                    if (showWet) ChartLegendDot(color = DeepTestIndigo, label = "Wet Density (Left)")
                }
                Spacer(Modifier.height(10.dp))
                CombinedMoistureDensityLineChart(
                    points = trendPoints,
                    selectedIndex = selectedSpotIdx,
                    showMoisture = showMoisture,
                    showDryDensity = showDry,
                    showWetDensity = showWet,
                    onSelectIndex = { selectedSpotIdx = it }
                )
            }
        }

        // Chart 1: Soil Density Trend (Wet Density vs Field Dry Density vs MDD)
        item {
            SectionCard(
                title = "Soil Density Trend (g/cc)",
                subtitle = "Tap any point along the timeline to inspect Wet Density, Field Dry Density & Lab MDD"
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChartLegendDot(color = DeepTestIndigo, label = "Wet Density")
                    ChartLegendDot(color = Navy800, label = "Field Dry Density")
                    ChartLegendDot(color = PassGreen, label = "Lab MDD Target", dashed = true)
                }
                Spacer(Modifier.height(10.dp))
                DensityTrendCanvas(
                    points = trendPoints,
                    selectedIndex = selectedSpotIdx,
                    onSelectIndex = { selectedSpotIdx = it }
                )
            }
        }

        // Chart 2: Moisture Content vs OMC Trend
        item {
            SectionCard(
                title = "Moisture Content vs. Lab OMC (%)",
                subtitle = "Shaded band indicates ±2.0% moisture tolerance around Optimum Moisture Content"
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChartLegendDot(color = Navy600, label = "Field Moisture %")
                    ChartLegendDot(color = ManualAmber, label = "Lab OMC", dashed = true)
                }
                Spacer(Modifier.height(10.dp))
                MoistureTrendCanvas(
                    points = trendPoints,
                    selectedIndex = selectedSpotIdx,
                    onSelectIndex = { selectedSpotIdx = it }
                )
            }
        }

        // Section 4: Layer-Wise Soil Density & Moisture Summary
        item {
            val groupedByLayer = remember(trendPoints) {
                trendPoints.groupBy { it.layerReference }
            }
            SectionCard(
                title = "Layer-Wise Density & Moisture Summary",
                subtitle = "Averages grouped by road/embankment layer"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    groupedByLayer.entries.forEachIndexed { idx, (layer, pts) ->
                        if (idx > 0) HorizontalDivider()
                        val lWet = pts.mapNotNull { it.wetDensity }.takeIf { it.isNotEmpty() }?.average()
                        val lDry = pts.mapNotNull { it.fieldDryDensity }.takeIf { it.isNotEmpty() }?.average()
                        val lMoist = pts.mapNotNull { it.moistureContentPct }.takeIf { it.isNotEmpty() }?.average()
                        val lComp = pts.mapNotNull { it.compactionPct }.takeIf { it.isNotEmpty() }?.average()
                        val lPass = pts.count { it.result == FdtResult.PASS }
                        val lEval = pts.count { it.result == FdtResult.PASS || it.result == FdtResult.FAIL }
                        val passStr = if (lEval > 0) "${(lPass * 100 / lEval)}%" else "-"

                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = layer,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${pts.size} spots • Pass $passStr",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PassGreen
                                )
                            }
                            Text(
                                text = "Avg Wet: ${FdtCalculations.formatNumber(lWet, 3)} g/cc  |  Avg Moist: ${FdtCalculations.formatNumber(lMoist, 1)}%  |  Avg Dry: ${FdtCalculations.formatNumber(lDry, 3)} g/cc  |  Avg Comp: ${FdtCalculations.formatPercent(lComp)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Section 5: Separate Graphs Per Material (Embankment, Backfilling, Subbase, Road Base, Wet Mix, etc.)
        if (perMaterialTrends.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("per_material_graphs_header"),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Separate Material Graphs (${perMaterialTrends.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Dedicated dry density vs. lab MDD & moisture graphs per soil/granular material.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            perMaterialTrends.forEach { (materialLabel, matPoints) ->
                val safeKey = materialLabel.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
                item(key = "mat_graph_$safeKey") {
                    val mDry = matPoints.mapNotNull { it.fieldDryDensity }.takeIf { it.isNotEmpty() }?.average()
                    val mWet = matPoints.mapNotNull { it.wetDensity }.takeIf { it.isNotEmpty() }?.average()
                    val mMoist = matPoints.mapNotNull { it.moistureContentPct }.takeIf { it.isNotEmpty() }?.average()
                    val mComp = matPoints.mapNotNull { it.compactionPct }.takeIf { it.isNotEmpty() }?.average()
                    val mPass = matPoints.count { it.result == FdtResult.PASS }
                    val mEval = matPoints.count { it.result == FdtResult.PASS || it.result == FdtResult.FAIL }
                    val passText = if (mEval > 0) "${(mPass * 100 / mEval)}% Pass" else "${matPoints.size} spots"

                    SectionCard(
                        title = "$materialLabel (${matPoints.size} spots)",
                        subtitle = "Dry: ${FdtCalculations.formatNumber(mDry, 3)} | Wet: ${FdtCalculations.formatNumber(mWet, 3)} | Moist: ${FdtCalculations.formatNumber(mMoist, 1)}% | Comp: ${FdtCalculations.formatPercent(mComp)} • $passText",
                        modifier = Modifier.testTag("material_trend_card_$safeKey")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ChartLegendDot(color = Navy800, label = "Dry Density")
                            ChartLegendDot(color = DeepTestIndigo, label = "Wet Density")
                            ChartLegendDot(color = PassGreen, label = "Lab MDD", dashed = true)
                        }
                        Spacer(Modifier.height(8.dp))
                        MaterialDensityMiniCanvas(
                            points = matPoints,
                            safeKey = safeKey
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProctorCompactionCurveCanvas(
    curvePoints: List<Pair<Double, Double>>,
    fieldPoints: List<SpotTrendPoint>,
    selectedPoint: SpotTrendPoint?,
    refOmc: Double,
    refMdd: Double,
    specFactor: Double,
    onSelectPoint: (SpotTrendPoint) -> Unit
) {
    val allX = curvePoints.map { it.first } + fieldPoints.mapNotNull { it.moistureContentPct } + listOf(refOmc)
    val allY = curvePoints.map { it.second } +
        curvePoints.map { it.second * specFactor } +
        fieldPoints.mapNotNull { it.fieldDryDensity } +
        listOf(refMdd)
    val minX = ((allX.minOrNull() ?: 3.0) - 0.8).coerceAtLeast(0.0)
    val maxX = ((allX.maxOrNull() ?: 15.0) + 0.8).coerceAtLeast(minX + 2.0)
    val minY = ((allY.minOrNull() ?: 1.7) - 0.05).coerceAtLeast(0.5)
    val maxY = ((allY.maxOrNull() ?: 2.3) + 0.05).coerceAtLeast(minY + 0.15)
    val spanX = (maxX - minX).coerceAtLeast(1.0)
    val spanY = (maxY - minY).coerceAtLeast(0.1)

    Column {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .testTag("compaction_curve_canvas")
                .pointerInput(fieldPoints, minX, maxX, minY, maxY) {
                    detectTapGestures { tap ->
                        if (fieldPoints.isEmpty()) return@detectTapGestures
                        val pad = 22f
                        val usableW = (size.width - pad * 2).coerceAtLeast(1f)
                        val usableH = (size.height - pad * 2).coerceAtLeast(1f)
                        val best = fieldPoints.minByOrNull { pt ->
                            val mx = pt.moistureContentPct ?: return@minByOrNull Float.MAX_VALUE
                            val dy = pt.fieldDryDensity ?: return@minByOrNull Float.MAX_VALUE
                            val px = (pad + ((mx - minX) / spanX).toFloat() * usableW).coerceIn(pad, size.width - pad)
                            val py = (size.height - pad - ((dy - minY) / spanY).toFloat() * usableH).coerceIn(pad, size.height - pad)
                            val dx = tap.x - px
                            val dyPx = tap.y - py
                            dx * dx + dyPx * dyPx
                        }
                        if (best != null) onSelectPoint(best)
                    }
                }
        ) {
            val pad = 22f
            val usableW = (size.width - pad * 2).coerceAtLeast(1f)
            val usableH = (size.height - pad * 2).coerceAtLeast(1f)

            fun xFor(x: Double): Float = (pad + ((x - minX) / spanX).toFloat() * usableW).coerceIn(pad, size.width - pad)
            fun yFor(y: Double): Float = (size.height - pad - ((y - minY) / spanY).toFloat() * usableH).coerceIn(pad, size.height - pad)

            // Grid
            for (g in 1..3) {
                val gy = pad + usableH * (g / 4f)
                val gx = pad + usableW * (g / 4f)
                drawLine(Color(0xFFE2E8F0), Offset(pad, gy), Offset(size.width - pad, gy), strokeWidth = 1.2f)
                drawLine(Color(0xFFE2E8F0), Offset(gx, pad), Offset(gx, size.height - pad), strokeWidth = 1.2f)
            }
            drawRect(
                color = Color(0xFFCBD5E1),
                topLeft = Offset(pad, pad),
                size = Size(usableW, usableH),
                style = Stroke(width = 2f)
            )

            // Vertical OMC & Horizontal MDD target lines
            val omcX = xFor(refOmc)
            val mddY = yFor(refMdd)
            drawLine(
                color = ManualAmber.copy(alpha = 0.75f),
                start = Offset(omcX, pad),
                end = Offset(omcX, size.height - pad),
                strokeWidth = 2.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
            )
            drawLine(
                color = Navy800.copy(alpha = 0.35f),
                start = Offset(pad, mddY),
                end = Offset(size.width - pad, mddY),
                strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
            )

            // Spec Threshold Proctor Curve (e.g. 95% MDD curve)
            if (curvePoints.size >= 2) {
                val specPath = Path()
                curvePoints.forEachIndexed { idx, (w, d) ->
                    val px = xFor(w)
                    val py = yFor(d * specFactor)
                    if (idx == 0) specPath.moveTo(px, py) else specPath.lineTo(px, py)
                }
                drawPath(
                    path = specPath,
                    color = PassGreen.copy(alpha = 0.85f),
                    style = Stroke(
                        width = 3.5f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
                    )
                )

                // Lab 100% Proctor Bell Curve
                val curvePath = Path()
                curvePoints.forEachIndexed { idx, (w, d) ->
                    val px = xFor(w)
                    val py = yFor(d)
                    if (idx == 0) curvePath.moveTo(px, py) else curvePath.lineTo(px, py)
                }
                drawPath(
                    path = curvePath,
                    color = Navy800,
                    style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // Highlight (OMC, MDD) peak
            drawCircle(color = ManualAmber, radius = 9f, center = Offset(omcX, mddY), style = Stroke(width = 3f))
            drawCircle(color = Navy800, radius = 5f, center = Offset(omcX, mddY))

            // Overlay Field FDT Spots
            fieldPoints.forEach { pt ->
                val mx = pt.moistureContentPct ?: return@forEach
                val dy = pt.fieldDryDensity ?: return@forEach
                val c = when (pt.result) {
                    FdtResult.PASS -> PassGreen
                    FdtResult.FAIL -> FailRed
                    else -> PendingOrange
                }
                val center = Offset(xFor(mx), yFor(dy))
                val isSelected = pt == selectedPoint
                if (isSelected) {
                    drawCircle(color = Navy800, radius = 14f, center = center, style = Stroke(width = 3f))
                }
                drawCircle(color = c.copy(alpha = 0.25f), radius = 11f, center = center)
                drawCircle(color = c, radius = if (isSelected) 8.5f else 6.5f, center = center)
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Moisture (X): ${String.format(Locale.US, "%.1f%%", minX)} – ${String.format(Locale.US, "%.1f%%", maxX)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Peak: OMC ${String.format(Locale.US, "%.1f%%", refOmc)} / MDD ${String.format(Locale.US, "%.3f g/cc", refMdd)}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = Navy800
            )
        }
    }
}

@Composable
private fun MaterialDensityMiniCanvas(
    points: List<SpotTrendPoint>,
    safeKey: String
) {
    val vals = points.flatMap { listOfNotNull(it.wetDensity, it.fieldDryDensity, it.mdd) }
    val rawMin = vals.minOrNull() ?: 1.8
    val rawMax = vals.maxOrNull() ?: 2.4
    val minY = (rawMin - 0.08).coerceAtLeast(0.5)
    val maxY = (rawMax + 0.08).coerceAtLeast(minY + 0.2)
    val spanY = (maxY - minY).coerceAtLeast(0.1)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
            .testTag("material_chart_canvas_$safeKey")
    ) {
        val pad = 16f
        val usableW = (size.width - pad * 2).coerceAtLeast(1f)
        val usableH = (size.height - pad * 2).coerceAtLeast(1f)

        fun xFor(idx: Int): Float =
            if (points.size <= 1) size.width / 2f else pad + (idx.toFloat() / (points.size - 1)) * usableW

        fun yFor(v: Double): Float =
            (size.height - pad - ((v - minY) / spanY).toFloat() * usableH).coerceIn(pad, size.height - pad)

        for (g in 0..2) {
            val gy = pad + usableH * (g / 2f)
            drawLine(Color(0xFFE2E8F0), Offset(pad, gy), Offset(size.width - pad, gy), strokeWidth = 1.2f)
        }

        // Lab MDD dashed line
        val mddPath = Path()
        var mddStarted = false
        points.forEachIndexed { idx, pt ->
            val m = pt.mdd ?: return@forEachIndexed
            val x = xFor(idx)
            val y = yFor(m)
            if (!mddStarted) { mddPath.moveTo(x, y); mddStarted = true } else mddPath.lineTo(x, y)
        }
        if (mddStarted) {
            drawPath(
                path = mddPath,
                color = PassGreen,
                style = Stroke(width = 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f)))
            )
        }

        // Wet Density line
        val wetPath = Path()
        var wetStarted = false
        points.forEachIndexed { idx, pt ->
            val w = pt.wetDensity ?: return@forEachIndexed
            val x = xFor(idx)
            val y = yFor(w)
            if (!wetStarted) { wetPath.moveTo(x, y); wetStarted = true } else wetPath.lineTo(x, y)
        }
        if (wetStarted) {
            drawPath(
                path = wetPath,
                color = DeepTestIndigo,
                style = Stroke(width = 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        // Field Dry Density line + pass/fail dots
        val dryPath = Path()
        var dryStarted = false
        points.forEachIndexed { idx, pt ->
            val d = pt.fieldDryDensity ?: return@forEachIndexed
            val x = xFor(idx)
            val y = yFor(d)
            if (!dryStarted) { dryPath.moveTo(x, y); dryStarted = true } else dryPath.lineTo(x, y)
        }
        if (dryStarted) {
            drawPath(
                path = dryPath,
                color = Navy800,
                style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        points.forEachIndexed { idx, pt ->
            val x = xFor(idx)
            pt.fieldDryDensity?.let { d ->
                val dotColor = when (pt.result) {
                    FdtResult.PASS -> PassGreen
                    FdtResult.FAIL -> FailRed
                    else -> PendingOrange
                }
                drawCircle(color = dotColor, radius = 6.5f, center = Offset(x, yFor(d)))
            }
        }
    }
}

@Composable
private fun ChartLegendDot(
    color: Color,
    label: String,
    dashed: Boolean = false
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            modifier = Modifier
                .size(if (dashed) 12.dp else 9.dp, if (dashed) 3.dp else 9.dp)
                .background(color, if (dashed) RoundedCornerShape(2.dp) else CircleShape)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun DensityTrendCanvas(
    points: List<SpotTrendPoint>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit
) {
    val densityValues = points.flatMap { listOfNotNull(it.wetDensity, it.fieldDryDensity, it.mdd) }
    val rawMin = densityValues.minOrNull() ?: 1.8
    val rawMax = densityValues.maxOrNull() ?: 2.4
    val minY = (rawMin - 0.08).coerceAtLeast(0.5)
    val maxY = (rawMax + 0.08).coerceAtLeast(minY + 0.2)
    val spanY = (maxY - minY).coerceAtLeast(0.1)

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(String.format(Locale.US, "Max %.2f g/cc", maxY), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(String.format(Locale.US, "Min %.2f g/cc", minY), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(4.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(185.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (points.isEmpty()) return@detectTapGestures
                        val pad = 18f
                        val usableW = (size.width - pad * 2).coerceAtLeast(1f)
                        val count = points.size
                        val best = (0 until count).minByOrNull { idx ->
                            val px = if (count == 1) size.width / 2f else pad + (idx.toFloat() / (count - 1)) * usableW
                            abs(offset.x - px)
                        }
                        if (best != null) onSelectIndex(best)
                    }
                }
        ) {
            val pad = 18f
            val usableW = (size.width - pad * 2).coerceAtLeast(1f)
            val usableH = (size.height - pad * 2).coerceAtLeast(1f)

            fun xFor(idx: Int): Float =
                if (points.size <= 1) size.width / 2f else pad + (idx.toFloat() / (points.size - 1)) * usableW

            fun yFor(v: Double): Float =
                (size.height - pad - ((v - minY) / spanY).toFloat() * usableH).coerceIn(pad, size.height - pad)

            // Horizontal reference gridlines
            for (g in 0..3) {
                val gy = pad + usableH * (g / 3f)
                drawLine(
                    color = Color(0xFFE2E8F0),
                    start = Offset(pad, gy),
                    end = Offset(size.width - pad, gy),
                    strokeWidth = 1.5f
                )
            }

            // Selected vertical guide
            if (selectedIndex in points.indices) {
                val sx = xFor(selectedIndex)
                drawLine(
                    color = Navy800.copy(alpha = 0.25f),
                    start = Offset(sx, pad),
                    end = Offset(sx, size.height - pad),
                    strokeWidth = 3f
                )
            }

            // Lab MDD dashed reference line
            val mddPath = Path()
            var mddStarted = false
            points.forEachIndexed { idx, pt ->
                val mdd = pt.mdd ?: return@forEachIndexed
                val x = xFor(idx)
                val y = yFor(mdd)
                if (!mddStarted) {
                    mddPath.moveTo(x, y)
                    mddStarted = true
                } else {
                    mddPath.lineTo(x, y)
                }
            }
            if (mddStarted) {
                drawPath(
                    path = mddPath,
                    color = PassGreen,
                    style = Stroke(
                        width = 3.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
                    )
                )
            }

            // Wet Density line
            val wetPath = Path()
            var wetStarted = false
            points.forEachIndexed { idx, pt ->
                val w = pt.wetDensity ?: return@forEachIndexed
                val x = xFor(idx)
                val y = yFor(w)
                if (!wetStarted) {
                    wetPath.moveTo(x, y)
                    wetStarted = true
                } else {
                    wetPath.lineTo(x, y)
                }
            }
            if (wetStarted) {
                drawPath(
                    path = wetPath,
                    color = DeepTestIndigo,
                    style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // Field Dry Density line
            val dryPath = Path()
            var dryStarted = false
            points.forEachIndexed { idx, pt ->
                val d = pt.fieldDryDensity ?: return@forEachIndexed
                val x = xFor(idx)
                val y = yFor(d)
                if (!dryStarted) {
                    dryPath.moveTo(x, y)
                    dryStarted = true
                } else {
                    dryPath.lineTo(x, y)
                }
            }
            if (dryStarted) {
                drawPath(
                    path = dryPath,
                    color = Navy800,
                    style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // Data point markers
            points.forEachIndexed { idx, pt ->
                val x = xFor(idx)
                pt.wetDensity?.let { w ->
                    drawCircle(color = DeepTestIndigo, radius = if (idx == selectedIndex) 8f else 5.5f, center = Offset(x, yFor(w)))
                }
                pt.fieldDryDensity?.let { d ->
                    val dotColor = when (pt.result) {
                        FdtResult.PASS -> PassGreen
                        FdtResult.FAIL -> FailRed
                        else -> PendingOrange
                    }
                    val y = yFor(d)
                    if (idx == selectedIndex) {
                        drawCircle(color = Navy800, radius = 11f, center = Offset(x, y))
                    }
                    drawCircle(color = dotColor, radius = 7f, center = Offset(x, y))
                }
            }
        }
    }
}

@Composable
private fun MoistureTrendCanvas(
    points: List<SpotTrendPoint>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit
) {
    val vals = points.flatMap { listOfNotNull(it.moistureContentPct, it.omc?.plus(2.0), it.omc?.minus(2.0)) }
    val rawMin = vals.minOrNull() ?: 4.0
    val rawMax = vals.maxOrNull() ?: 12.0
    val minY = (rawMin - 1.0).coerceAtLeast(0.0)
    val maxY = (rawMax + 1.0).coerceAtLeast(minY + 3.0)
    val spanY = (maxY - minY).coerceAtLeast(1.0)

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(String.format(Locale.US, "Max %.1f%%", maxY), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(String.format(Locale.US, "Min %.1f%%", minY), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(4.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(165.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (points.isEmpty()) return@detectTapGestures
                        val pad = 18f
                        val usableW = (size.width - pad * 2).coerceAtLeast(1f)
                        val best = points.indices.minByOrNull { idx ->
                            val px = if (points.size == 1) size.width / 2f else pad + (idx.toFloat() / (points.size - 1)) * usableW
                            abs(offset.x - px)
                        }
                        if (best != null) onSelectIndex(best)
                    }
                }
        ) {
            val pad = 18f
            val usableW = (size.width - pad * 2).coerceAtLeast(1f)
            val usableH = (size.height - pad * 2).coerceAtLeast(1f)

            fun xFor(idx: Int): Float =
                if (points.size <= 1) size.width / 2f else pad + (idx.toFloat() / (points.size - 1)) * usableW

            fun yFor(v: Double): Float =
                (size.height - pad - ((v - minY) / spanY).toFloat() * usableH).coerceIn(pad, size.height - pad)

            // Shaded ±2% OMC tolerance band based on avg OMC
            val avgOmc = points.mapNotNull { it.omc }.takeIf { it.isNotEmpty() }?.average()
            if (avgOmc != null) {
                val bandTop = yFor(avgOmc + 2.0)
                val bandBot = yFor(avgOmc - 2.0)
                drawRect(
                    color = ManualAmber.copy(alpha = 0.14f),
                    topLeft = Offset(pad, bandTop),
                    size = Size(usableW, (bandBot - bandTop).coerceAtLeast(2f))
                )
            }

            for (g in 0..3) {
                val gy = pad + usableH * (g / 3f)
                drawLine(color = Color(0xFFE2E8F0), start = Offset(pad, gy), end = Offset(size.width - pad, gy), strokeWidth = 1.5f)
            }

            if (selectedIndex in points.indices) {
                val sx = xFor(selectedIndex)
                drawLine(color = Navy600.copy(alpha = 0.25f), start = Offset(sx, pad), end = Offset(sx, size.height - pad), strokeWidth = 3f)
            }

            // OMC dashed baseline
            val omcPath = Path()
            var omcStarted = false
            points.forEachIndexed { idx, pt ->
                val o = pt.omc ?: return@forEachIndexed
                val x = xFor(idx)
                val y = yFor(o)
                if (!omcStarted) {
                    omcPath.moveTo(x, y)
                    omcStarted = true
                } else {
                    omcPath.lineTo(x, y)
                }
            }
            if (omcStarted) {
                drawPath(
                    path = omcPath,
                    color = ManualAmber,
                    style = Stroke(width = 3.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
                )
            }

            // Field moisture line
            val moistPath = Path()
            var mStarted = false
            points.forEachIndexed { idx, pt ->
                val m = pt.moistureContentPct ?: return@forEachIndexed
                val x = xFor(idx)
                val y = yFor(m)
                if (!mStarted) {
                    moistPath.moveTo(x, y)
                    mStarted = true
                } else {
                    moistPath.lineTo(x, y)
                }
            }
            if (mStarted) {
                drawPath(
                    path = moistPath,
                    color = Navy600,
                    style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            points.forEachIndexed { idx, pt ->
                val m = pt.moistureContentPct ?: return@forEachIndexed
                val x = xFor(idx)
                val y = yFor(m)
                if (idx == selectedIndex) {
                    drawCircle(color = Navy800, radius = 10f, center = Offset(x, y))
                }
                drawCircle(color = Navy600, radius = 6.5f, center = Offset(x, y))
            }
        }
    }
}

@Composable
private fun ProctorScatterCanvas(
    points: List<SpotTrendPoint>,
    outlierKeys: Set<String> = emptySet(),
    selectedPoint: SpotTrendPoint?,
    avgOmc: Double?,
    avgMdd: Double?,
    onSelectPoint: (SpotTrendPoint) -> Unit
) {
    val xVals = points.mapNotNull { it.moistureContentPct } + listOfNotNull(avgOmc)
    val yVals = points.mapNotNull { it.fieldDryDensity } + listOfNotNull(avgMdd, avgMdd?.times(0.95))
    val minX = ((xVals.minOrNull() ?: 4.0) - 1.0).coerceAtLeast(0.0)
    val maxX = ((xVals.maxOrNull() ?: 12.0) + 1.0).coerceAtLeast(minX + 2.0)
    val minY = ((yVals.minOrNull() ?: 1.8) - 0.06).coerceAtLeast(0.5)
    val maxY = ((yVals.maxOrNull() ?: 2.4) + 0.06).coerceAtLeast(minY + 0.15)
    val spanX = (maxX - minX).coerceAtLeast(1.0)
    val spanY = (maxY - minY).coerceAtLeast(0.1)

    Column {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .testTag("proctor_scatter_canvas")
                .pointerInput(points, minX, maxX, minY, maxY) {
                    detectTapGestures { tap ->
                        if (points.isEmpty()) return@detectTapGestures
                        val pad = 20f
                        val usableW = (size.width - pad * 2).coerceAtLeast(1f)
                        val usableH = (size.height - pad * 2).coerceAtLeast(1f)
                        val best = points.minByOrNull { pt ->
                            val mx = pt.moistureContentPct ?: return@minByOrNull Float.MAX_VALUE
                            val dy = pt.fieldDryDensity ?: return@minByOrNull Float.MAX_VALUE
                            val px = (pad + ((mx - minX) / spanX).toFloat() * usableW).coerceIn(pad, size.width - pad)
                            val py = (size.height - pad - ((dy - minY) / spanY).toFloat() * usableH).coerceIn(pad, size.height - pad)
                            val dx = tap.x - px
                            val dyPx = tap.y - py
                            dx * dx + dyPx * dyPx
                        }
                        if (best != null) onSelectPoint(best)
                    }
                }
        ) {
            val pad = 20f
            val usableW = (size.width - pad * 2).coerceAtLeast(1f)
            val usableH = (size.height - pad * 2).coerceAtLeast(1f)

            fun xFor(x: Double): Float = (pad + ((x - minX) / spanX).toFloat() * usableW).coerceIn(pad, size.width - pad)
            fun yFor(y: Double): Float = (size.height - pad - ((y - minY) / spanY).toFloat() * usableH).coerceIn(pad, size.height - pad)

            // Shaded 95% - 100% MDD target compaction zone
            if (avgMdd != null) {
                val topY = yFor(avgMdd)
                val botY = yFor(avgMdd * 0.95)
                drawRect(
                    color = PassGreen.copy(alpha = 0.09f),
                    topLeft = Offset(pad, topY),
                    size = Size(usableW, (botY - topY).coerceAtLeast(2f))
                )
            }

            // Internal grid lines
            for (g in 1..3) {
                val gy = pad + usableH * (g / 4f)
                val gx = pad + usableW * (g / 4f)
                drawLine(Color(0xFFE2E8F0), Offset(pad, gy), Offset(size.width - pad, gy), strokeWidth = 1.2f)
                drawLine(Color(0xFFE2E8F0), Offset(gx, pad), Offset(gx, size.height - pad), strokeWidth = 1.2f)
            }

            // Box axes
            drawRect(
                color = Color(0xFFCBD5E1),
                topLeft = Offset(pad, pad),
                size = Size(usableW, usableH),
                style = Stroke(width = 2f)
            )

            // Crosshair for avg (OMC, MDD)
            if (avgOmc != null && avgMdd != null) {
                val ox = xFor(avgOmc)
                val oy = yFor(avgMdd)
                drawLine(
                    color = ManualAmber.copy(alpha = 0.8f),
                    start = Offset(ox, pad),
                    end = Offset(ox, size.height - pad),
                    strokeWidth = 2.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                )
                drawLine(
                    color = PassGreen.copy(alpha = 0.8f),
                    start = Offset(pad, oy),
                    end = Offset(size.width - pad, oy),
                    strokeWidth = 2.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                )
                drawCircle(
                    color = Navy800.copy(alpha = 0.25f),
                    radius = 12f,
                    center = Offset(ox, oy),
                    style = Stroke(width = 2.5f)
                )
            }

            points.forEach { pt ->
                val mx = pt.moistureContentPct ?: return@forEach
                val dy = pt.fieldDryDensity ?: return@forEach
                val c = when (pt.result) {
                    FdtResult.PASS -> PassGreen
                    FdtResult.FAIL -> FailRed
                    else -> PendingOrange
                }
                val center = Offset(xFor(mx), yFor(dy))
                val key = "${pt.senderRefNumber}|${pt.spotChainage}|${pt.spotPosition}|$mx|$dy"
                val isOutlier = key in outlierKeys
                val isSelected = pt == selectedPoint
                if (isOutlier) {
                    drawCircle(
                        color = ManualAmber,
                        radius = 18f,
                        center = center,
                        style = Stroke(
                            width = 3f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
                        )
                    )
                }
                if (isSelected) {
                    drawCircle(color = Navy800, radius = 15f, center = center, style = Stroke(width = 3.5f))
                }
                drawCircle(color = c.copy(alpha = 0.25f), radius = 13f, center = center)
                drawCircle(color = c, radius = if (isSelected) 9f else 7.5f, center = center)
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Moisture (X): ${String.format(Locale.US, "%.1f%%", minX)} – ${String.format(Locale.US, "%.1f%%", maxX)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Dry Density (Y): ${String.format(Locale.US, "%.2f", minY)} – ${String.format(Locale.US, "%.2f g/cc", maxY)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CombinedMoistureDensityLineChart(
    points: List<SpotTrendPoint>,
    selectedIndex: Int,
    showMoisture: Boolean,
    showDryDensity: Boolean,
    showWetDensity: Boolean,
    onSelectIndex: (Int) -> Unit
) {
    val densityVals = buildList {
        if (showDryDensity) addAll(points.mapNotNull { it.fieldDryDensity })
        if (showWetDensity) addAll(points.mapNotNull { it.wetDensity })
    }
    val minD = ((densityVals.minOrNull() ?: 1.8) - 0.08).coerceAtLeast(0.5)
    val maxD = ((densityVals.maxOrNull() ?: 2.4) + 0.08).coerceAtLeast(minD + 0.2)
    val spanD = (maxD - minD).coerceAtLeast(0.1)

    val moistVals = points.mapNotNull { it.moistureContentPct }
    val minM = ((moistVals.minOrNull() ?: 4.0) - 1.0).coerceAtLeast(0.0)
    val maxM = ((moistVals.maxOrNull() ?: 14.0) + 1.0).coerceAtLeast(minM + 2.0)
    val spanM = (maxM - minM).coerceAtLeast(1.0)

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Left: ${String.format(Locale.US, "%.2f", minD)}–${String.format(Locale.US, "%.2f g/cc", maxD)}",
                style = MaterialTheme.typography.labelSmall,
                color = Navy800
            )
            Text(
                text = "Right: ${String.format(Locale.US, "%.1f%%", minM)}–${String.format(Locale.US, "%.1f%%", maxM)}",
                style = MaterialTheme.typography.labelSmall,
                color = PendingOrange
            )
        }
        Spacer(Modifier.height(4.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .testTag("combined_moisture_density_canvas")
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (points.isEmpty()) return@detectTapGestures
                        val pad = 18f
                        val usableW = (size.width - pad * 2).coerceAtLeast(1f)
                        val count = points.size
                        val best = (0 until count).minByOrNull { idx ->
                            val px = if (count == 1) size.width / 2f else pad + (idx.toFloat() / (count - 1)) * usableW
                            abs(offset.x - px)
                        }
                        if (best != null) onSelectIndex(best)
                    }
                }
        ) {
            val pad = 18f
            val usableW = (size.width - pad * 2).coerceAtLeast(1f)
            val usableH = (size.height - pad * 2).coerceAtLeast(1f)

            fun xFor(idx: Int): Float =
                if (points.size <= 1) size.width / 2f else pad + (idx.toFloat() / (points.size - 1)) * usableW

            fun yDensity(v: Double): Float =
                (size.height - pad - ((v - minD) / spanD).toFloat() * usableH).coerceIn(pad, size.height - pad)

            fun yMoisture(v: Double): Float =
                (size.height - pad - ((v - minM) / spanM).toFloat() * usableH).coerceIn(pad, size.height - pad)

            for (g in 0..4) {
                val gy = pad + usableH * (g / 4f)
                drawLine(
                    color = Color(0xFFE2E8F0),
                    start = Offset(pad, gy),
                    end = Offset(size.width - pad, gy),
                    strokeWidth = 1.5f
                )
            }

            if (selectedIndex in points.indices) {
                val sx = xFor(selectedIndex)
                drawLine(
                    color = Navy800.copy(alpha = 0.25f),
                    start = Offset(sx, pad),
                    end = Offset(sx, size.height - pad),
                    strokeWidth = 3f
                )
            }

            fun drawSeries(
                color: Color,
                strokeW: Float,
                dashed: Boolean = false,
                valueSelector: (SpotTrendPoint) -> Double?,
                yMapper: (Double) -> Float
            ) {
                val path = Path()
                var started = false
                points.forEachIndexed { idx, pt ->
                    val v = valueSelector(pt) ?: return@forEachIndexed
                    val x = xFor(idx)
                    val y = yMapper(v)
                    if (!started) {
                        path.moveTo(x, y)
                        started = true
                    } else {
                        path.lineTo(x, y)
                    }
                }
                if (started) {
                    drawPath(
                        path = path,
                        color = color,
                        style = Stroke(
                            width = strokeW,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                            pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(12f, 8f)) else null
                        )
                    )
                }
                points.forEachIndexed { idx, pt ->
                    val v = valueSelector(pt) ?: return@forEachIndexed
                    val x = xFor(idx)
                    val y = yMapper(v)
                    if (idx == selectedIndex) {
                        drawCircle(color = color.copy(alpha = 0.28f), radius = 12f, center = Offset(x, y))
                    }
                    drawCircle(color = color, radius = if (idx == selectedIndex) 7f else 5f, center = Offset(x, y))
                }
            }

            if (showWetDensity) {
                drawSeries(DeepTestIndigo, 4f, false, { it.wetDensity }, ::yDensity)
            }
            if (showDryDensity) {
                drawSeries(Navy800, 5f, false, { it.fieldDryDensity }, ::yDensity)
            }
            if (showMoisture) {
                drawSeries(PendingOrange, 4.2f, true, { it.moistureContentPct }, ::yMoisture)
            }
        }
        Spacer(Modifier.height(4.dp))
        val firstDate = points.firstOrNull()?.testingDate ?: "-"
        val midDate = points.getOrNull(points.size / 2)?.testingDate ?: "-"
        val lastDate = points.lastOrNull()?.testingDate ?: "-"
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(firstDate, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (points.size >= 3) {
                Text(midDate, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(lastDate, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun OutlierDiagnosticRow(outlier: MoistureDensityOutlier) {
    val isHighSeverity = outlier.severityScore >= 3.0
    val bg = if (isHighSeverity) FailRedContainer.copy(alpha = 0.45f) else ManualAmberContainer.copy(alpha = 0.55f)
    val fg = if (isHighSeverity) FailRed else ManualAmber
    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
                    Text(
                        text = "${outlier.senderRefNumber} • ${outlier.spotChainage} (${outlier.spotPosition})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(color = fg.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = "Severity ${String.format(Locale.US, "%.1f", outlier.severityScore)}",
                        color = fg,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = "Moist: ${FdtCalculations.formatNumber(outlier.moistureContentPct, 1)}% • Dry: ${FdtCalculations.formatNumber(outlier.fieldDryDensity, 3)} g/cc • Comp: ${FdtCalculations.formatPercent(outlier.compactionPct)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = outlier.reasons.joinToString(" | "),
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}


