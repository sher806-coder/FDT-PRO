package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.FdtCalculations
import com.example.model.ConsultantApprovalStatus
import com.example.model.DashboardMetrics
import com.example.model.DocumentControlStatus
import com.example.model.FdtAlertItem
import com.example.model.FdtAlertSeverity
import com.example.model.FdtAlertType
import com.example.model.FdtFilters
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.FdtResult
import com.example.model.FieldDensityTest
import com.example.model.FieldDensityTestSummary
import com.example.model.LabReportStatus
import com.example.model.LocationStat
import com.example.model.MonthlyTrendPoint
import com.example.model.PackageStat
import com.example.model.ProjectRole
import com.example.model.RegisterDocVisibilityFilter
import com.example.ui.components.CategoryBadge
import com.example.ui.components.KpiTile
import com.example.ui.components.ResultBadge
import com.example.ui.components.SectionCard
import com.example.ui.theme.DeepTestIndigo
import com.example.ui.theme.FailRed
import com.example.ui.theme.FailRedContainer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ManualAmber
import com.example.ui.theme.ManualAmberContainer
import com.example.ui.theme.Navy600
import com.example.ui.theme.Navy700
import com.example.ui.theme.Navy800
import com.example.ui.theme.Navy900
import com.example.ui.theme.PassGreen
import com.example.ui.theme.PassGreenContainer
import com.example.ui.theme.PendingOrange
import com.example.ui.theme.PendingOrangeContainer
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Slate300
import java.util.Locale

@Composable
internal fun DashboardWelcomeEmptyHero(
    isGuestMode: Boolean,
    isBusy: Boolean,
    onNewFdt: () -> Unit,
    onCreateProject: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Navy800),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("welcome_empty_dashboard")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(Navy900, Navy700, Navy600)))
                .blueprintGridBackground()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = PureWhite.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Business,
                            contentDescription = null,
                            tint = PureWhite,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Field Density QA/QC Hub",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite
                    )
                    Text(
                        text = if (isGuestMode) "Local Field Storage" else "Cloud Firestore Sync Ready",
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite.copy(alpha = 0.8f)
                    )
                }
            }
            Text(
                text = "Log field compaction tests (Location, Soil Type, Wet Density, Moisture) directly to Firestore, or configure a Project with client/consultant/contractor logos.",
                style = MaterialTheme.typography.bodyMedium,
                color = PureWhite.copy(alpha = 0.9f)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onNewFdt,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = PassGreen, contentColor = PureWhite),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("dashboard_new_fdt_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Log FDT", fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Surface(
                    onClick = onCreateProject,
                    enabled = !isBusy,
                    color = PureWhite.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("empty_create_project_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Icon(Icons.Default.Business, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "New Project",
                            color = PureWhite,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun DashboardActiveProjectHero(
    projects: List<FdtProject>,
    activeProject: FdtProject?,
    role: ProjectRole?,
    canEditFdt: Boolean,
    filters: FdtFilters,
    showFiltersPanel: Boolean,
    isOnline: Boolean,
    isGuestMode: Boolean,
    pendingSyncCount: Int,
    onSelectProject: (String) -> Unit,
    onToggleFiltersPanel: () -> Unit,
    onNewFdt: () -> Unit,
    onOpenAi: () -> Unit
) {
    var showProjectMenu by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Navy800),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(Navy900, Navy700, Navy600)))
                .blueprintGridBackground()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Project Selector + Date Filter Chip (stacks cleanly on narrow mobile widths)
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackHeader = maxWidth < 460.dp
                val projectSelectorBlock: @Composable (Modifier) -> Unit = { mod ->
                    Box(modifier = mod) {
                        Surface(
                            color = PureWhite.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(14.dp),
                            onClick = { showProjectMenu = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.FolderOpen,
                                    contentDescription = "Switch Project",
                                    tint = PureWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = activeProject?.projectName ?: "Select Project",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = PureWhite,
                                        maxLines = if (stackHeader) 2 else 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${activeProject?.contractNumber ?: "-"}  •  ${role?.displayName ?: "Viewer"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PureWhite.copy(alpha = 0.8f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    tint = PureWhite.copy(alpha = 0.85f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = showProjectMenu,
                            onDismissRequest = { showProjectMenu = false }
                        ) {
                            projects.forEach { proj ->
                                DropdownMenuItem(
                                    text = { Text("${proj.projectName} (${proj.contractNumber})") },
                                    onClick = {
                                        onSelectProject(proj.id)
                                        showProjectMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
                val dateChipBlock: @Composable () -> Unit = {
                    Surface(
                        color = PureWhite.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        onClick = onToggleFiltersPanel,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.DateRange,
                                contentDescription = "Date Filter",
                                tint = PureWhite,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (filters.dateFrom.isNotBlank() || filters.dateTo.isNotBlank()) {
                                    "${filters.dateFrom.ifBlank { "..." }}–${filters.dateTo.ifBlank { "..." }}"
                                } else "All Dates",
                                color = PureWhite,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (stackHeader) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        projectSelectorBlock(Modifier.fillMaxWidth())
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            dateChipBlock()
                            Surface(
                                color = PureWhite.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp),
                                onClick = onToggleFiltersPanel,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.FilterList,
                                        contentDescription = "Filters",
                                        tint = PureWhite,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (showFiltersPanel) "Hide Filters" else "Filters",
                                        color = PureWhite,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        projectSelectorBlock(Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        dateChipBlock()
                    }
                }
            }

            // Live Firestore Sync Indicator + Party Logos Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val (syncIcon, syncText) = when {
                    isGuestMode -> Icons.Default.CloudOff to "Local Storage"
                    isOnline && pendingSyncCount == 0 -> Icons.Default.CloudDone to "Firestore Live Sync"
                    isOnline -> Icons.Default.Sync to "Syncing $pendingSyncCount"
                    else -> Icons.Default.CloudOff to "Offline Cache ($pendingSyncCount queued)"
                }
                Surface(
                    color = PureWhite.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(syncIcon, contentDescription = null, tint = PureWhite, modifier = Modifier.size(14.dp))
                        Text(
                            text = syncText,
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                val logos = listOfNotNull(
                    activeProject?.resolvedEmployerLogo()?.let { "Client" to it },
                    activeProject?.resolvedConsultantLogo()?.let { "Consultant" to it },
                    activeProject?.resolvedContractorLogo()?.let { "Contractor" to it }
                )
                logos.forEach { (label, uri) ->
                    Surface(
                        color = PureWhite,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(26.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AsyncImage(
                                model = uri,
                                contentDescription = "$label Logo",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = Navy900
                            )
                        }
                    }
                }
            }

            // Primary Hero Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canEditFdt) {
                    Button(
                        onClick = onNewFdt,
                        modifier = Modifier
                            .weight(1.25f)
                            .height(48.dp)
                            .testTag("dashboard_new_fdt_btn"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PassGreen,
                            contentColor = PureWhite
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New FDT Entry", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                Surface(
                    onClick = onOpenAi,
                    color = PureWhite.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("dashboard_ai_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "FDT AI",
                            color = PureWhite,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    }
                }
                Surface(
                    onClick = onToggleFiltersPanel,
                    color = if (showFiltersPanel) PrimaryBlue else PureWhite.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("dashboard_filter_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.FilterList,
                            contentDescription = "Toggle Filters",
                            tint = PureWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun Modifier.blueprintGridBackground(): Modifier = drawBehind {
    val step = 36.dp.toPx()
    val gridColor = PureWhite.copy(alpha = 0.05f)
    var x = 0f
    while (x < size.width) {
        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        x += step
    }
    var y = 0f
    while (y < size.height) {
        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        y += step
    }
}

@Composable
internal fun DashboardQuickToolsStrip(
    isBusy: Boolean,
    hasRecentTests: Boolean,
    hasActiveProject: Boolean,
    filteredRecordsCount: Int,
    onOpenQuickFieldForm: () -> Unit = {},
    onOpenDataEntry: () -> Unit = {},
    onOpenWetDensityCalc: () -> Unit,
    onShareRecentPdf: () -> Unit,
    onOpenExportSheet: () -> Unit,
    onOpenSpecScanner: () -> Unit,
    onOpenTrends: () -> Unit,
    onOpenTestRegister22: () -> Unit = {},
    onOpenMaterialTesting: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        QuickToolPill(
            icon = Icons.Default.Sensors,
            label = "Data Entry",
            onClick = onOpenDataEntry,
            modifier = Modifier.testTag("dashboard_data_entry_btn")
        )
        QuickToolPill(
            icon = Icons.Default.TableChart,
            label = "22-Col Register",
            onClick = onOpenTestRegister22,
            modifier = Modifier.testTag("dashboard_test_register_22_btn")
        )
        QuickToolPill(
            icon = Icons.Default.PostAdd,
            label = "Quick Field Test",
            onClick = onOpenQuickFieldForm,
            modifier = Modifier.testTag("dashboard_quick_field_form_btn")
        )
        QuickToolPill(
            icon = Icons.Default.Insights,
            label = "Scatter & Trends",
            onClick = onOpenTrends,
            modifier = Modifier.testTag("dashboard_trends_btn")
        )
        QuickToolPill(
            icon = Icons.Default.Calculate,
            label = "Wet Density Calc",
            onClick = onOpenWetDensityCalc,
            modifier = Modifier.testTag("dashboard_wet_calc_btn")
        )
        QuickToolPill(
            icon = Icons.Default.Science,
            label = "Material Testing",
            onClick = onOpenMaterialTesting,
            modifier = Modifier.testTag("dashboard_material_testing_btn")
        )
        QuickToolPill(
            icon = Icons.Default.Share,
            label = "Share Recent PDF",
            enabled = !isBusy && hasRecentTests,
            onClick = onShareRecentPdf,
            modifier = Modifier.testTag("dashboard_quick_share_pdf_btn")
        )
        QuickToolPill(
            icon = Icons.Default.FileDownload,
            label = "Export ($filteredRecordsCount)",
            enabled = !isBusy && hasActiveProject,
            onClick = onOpenExportSheet,
            modifier = Modifier.testTag("dashboard_export_btn")
        )
        QuickToolPill(
            icon = Icons.Default.Description,
            label = "Project Specs",
            onClick = onOpenSpecScanner,
            modifier = Modifier.testTag("dashboard_specs_btn")
        )
    }
}

@Composable
internal fun QuickToolPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp,
        modifier = modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun DashboardOfflineSyncBanner(
    pendingSyncCount: Int,
    onManualSync: () -> Unit
) {
    Surface(
        color = PendingOrangeContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, PendingOrange.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_offline_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    Icons.Default.CloudOff,
                    contentDescription = "Offline Mode",
                    tint = PendingOrange,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Offline Persistence Active",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = PendingOrange
                    )
                    Text(
                        text = "Create & view FDT records anytime ($pendingSyncCount queued for auto-sync)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            TextButton(
                onClick = onManualSync,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("dashboard_check_sync_btn")
            ) {
                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Sync")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DashboardAdvancedFiltersCard(
    activeProject: FdtProject?,
    filters: FdtFilters,
    onUpdateFilters: ((FdtFilters) -> FdtFilters) -> Unit,
    onClearFilters: () -> Unit
) {
    SectionCard(
        title = "Advanced Register Filters",
        leadingIcon = Icons.Default.FilterList,
        action = {
            TextButton(onClick = onClearFilters) {
                Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Reset")
            }
        }
    ) {
        if (!activeProject?.packageOptions.isNullOrEmpty()) {
            Text("Package", style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                activeProject.packageOptions.forEach { pkg ->
                    FilterChip(
                        selected = filters.packageFilter == pkg,
                        onClick = {
                            onUpdateFilters {
                                it.copy(packageFilter = if (it.packageFilter == pkg) null else pkg)
                            }
                        },
                        label = { Text(pkg) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        if (!activeProject?.layerOptions.isNullOrEmpty()) {
            Text("Layer", style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                activeProject.layerOptions.take(6).forEach { layer ->
                    FilterChip(
                        selected = filters.layerFilter == layer,
                        onClick = {
                            onUpdateFilters {
                                it.copy(layerFilter = if (it.layerFilter == layer) null else layer)
                            }
                        },
                        label = { Text(layer) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        OutlinedTextField(
            value = filters.laboratoryFilter.orEmpty(),
            onValueChange = { lab ->
                onUpdateFilters { it.copy(laboratoryFilter = lab.ifBlank { null }) }
            },
            label = { Text("Laboratory Name") },
            placeholder = { Text("e.g., Central GeoLab") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("filter_laboratory_input")
        )
        Spacer(Modifier.height(8.dp))
        Text("Original & Soft Copy Document Status", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DocumentControlStatus.entries.forEach { st ->
                FilterChip(
                    selected = filters.docControlStatusFilter == st,
                    onClick = {
                        onUpdateFilters {
                            it.copy(docControlStatusFilter = if (it.docControlStatusFilter == st) null else st)
                        }
                    },
                    label = { Text(st.label) },
                    modifier = Modifier.testTag("filter_doc_status_${st.name}")
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Consultant Approval Status", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ConsultantApprovalStatus.entries.forEach { st ->
                FilterChip(
                    selected = filters.consultantApprovalFilter == st,
                    onClick = {
                        onUpdateFilters {
                            it.copy(consultantApprovalFilter = if (it.consultantApprovalFilter == st) null else st)
                        }
                    },
                    label = { Text(st.label) },
                    modifier = Modifier.testTag("filter_consultant_status_${st.name}")
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = filters.dateFrom,
                onValueChange = { d -> onUpdateFilters { it.copy(dateFrom = d) } },
                label = { Text("From (YYYY-MM-DD)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = filters.dateTo,
                onValueChange = { d -> onUpdateFilters { it.copy(dateTo = d) } },
                label = { Text("To (YYYY-MM-DD)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
internal fun DashboardKpiOverviewGrid(
    metrics: DashboardMetrics,
    onOpenLaboratory: () -> Unit,
    onFilterByResult: (FdtResult?) -> Unit = {},
    onFilterByDocVisibility: (RegisterDocVisibilityFilter) -> Unit = {}
) {
    Column(
        modifier = Modifier.testTag("dashboard_kpi_9_grid"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Row 1: Total FDT & PASS
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onFilterByResult(null) }
                    .testTag("kpi_total_fdt")
            ) {
                KpiTile(
                    label = "Total FDT",
                    value = metrics.totalFdtReferences.toString(),
                    accentColor = PrimaryBlue,
                    icon = Icons.AutoMirrored.Filled.Assignment,
                    subtitle = "${metrics.totalIndividualTests} spots",
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onFilterByResult(FdtResult.PASS) }
                    .testTag("kpi_tests_passed")
            ) {
                KpiTile(
                    label = "PASS",
                    value = metrics.totalPassTests.toString(),
                    accentColor = PassGreen,
                    icon = Icons.Default.CheckCircle,
                    subtitle = "${metrics.passPercentage}% pass rate",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        // Row 2: FAIL & PENDING
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val failPct = if (metrics.totalIndividualTests > 0) {
                (metrics.totalFailTests * 100.0) / metrics.totalIndividualTests
            } else 0.0
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onFilterByResult(FdtResult.FAIL) }
                    .testTag("kpi_tests_failed")
            ) {
                KpiTile(
                    label = "FAIL",
                    value = metrics.totalFailTests.toString(),
                    accentColor = FailRed,
                    icon = Icons.Default.Warning,
                    subtitle = "${String.format(Locale.US, "%.1f", failPct)}% failed",
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onFilterByResult(FdtResult.PENDING) }
                    .testTag("kpi_tests_pending")
            ) {
                KpiTile(
                    label = "PENDING",
                    value = metrics.pendingTests.toString(),
                    accentColor = PendingOrange,
                    icon = Icons.Default.PendingActions,
                    subtitle = "Data / lab due",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        // Row 3: Soft Copy Received & Original Received
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onOpenLaboratory() }
                    .testTag("kpi_soft_copies_received")
            ) {
                KpiTile(
                    label = "Soft Copy Recv.",
                    value = metrics.softCopiesReceivedCount.toString(),
                    accentColor = PrimaryBlue,
                    icon = Icons.Default.PictureAsPdf,
                    subtitle = "PDF uploaded",
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onFilterByDocVisibility(RegisterDocVisibilityFilter.ORIGINAL_RECEIVED) }
                    .testTag("kpi_original_received")
            ) {
                KpiTile(
                    label = "Original Recv.",
                    value = metrics.originalReportsReceivedCount.toString(),
                    accentColor = PassGreen,
                    icon = Icons.Default.FactCheck,
                    subtitle = "Physical signed",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        // Row 4: Original Pending & Await Verify
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onFilterByDocVisibility(RegisterDocVisibilityFilter.ORIGINAL_HARD_COPY_PENDING) }
                    .testTag("kpi_original_pending")
            ) {
                KpiTile(
                    label = "Original Pend.",
                    value = metrics.originalReportsPendingCount.toString(),
                    accentColor = ManualAmber,
                    icon = Icons.Default.Science,
                    subtitle = "Physical due",
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onFilterByDocVisibility(RegisterDocVisibilityFilter.VERIFICATION_PENDING) }
                    .testTag("kpi_original_awaiting_verification")
            ) {
                KpiTile(
                    label = "Await Verify",
                    value = metrics.originalAwaitingVerificationCount.toString(),
                    accentColor = DeepTestIndigo,
                    icon = Icons.Default.Verified,
                    subtitle = "Original check",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        // Row 5: Consultant Approval Pending (clean full-width tile on mobile, zero squashing)
        Card(
            onClick = { onFilterByResult(FdtResult.PENDING) },
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, PendingOrange.copy(alpha = 0.28f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("kpi_consultant_approval_pending")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Gavel,
                        contentDescription = null,
                        tint = PendingOrange,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Consultant Approval Pending",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Tap to view pending records in Register",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = metrics.consultantApprovalPendingCount.toString(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = PendingOrange
                )
            }
        }
    }
}

@Composable
fun DashboardSearchAndFilterBar(
    filters: FdtFilters,
    availableLocations: List<String>,
    filteredCount: Int,
    totalCount: Int,
    showAdvancedFilters: Boolean,
    onToggleAdvancedFilters: () -> Unit,
    onUpdateFilters: ((FdtFilters) -> FdtFilters) -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showLocationMenu by remember { mutableStateOf(false) }
    var showDateMenu by remember { mutableStateOf(false) }
    val hasDateFilter = filters.dateFrom.isNotBlank() || filters.dateTo.isNotBlank()

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_search_filter_bar")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = filters.searchQuery,
                onValueChange = { q -> onUpdateFilters { it.copy(searchQuery = q) } },
                label = { Text("Search FDT, WIR, lab, chainage…", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                placeholder = { Text("FDT-001, WIR-12, Ch 0+150", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search FDT records",
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    if (filters.searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onUpdateFilters { it.copy(searchQuery = "") } },
                            modifier = Modifier.testTag("dashboard_search_clear_btn")
                        ) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_search_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    FilterChip(
                        selected = !filters.locationFilter.isNullOrBlank(),
                        onClick = { showLocationMenu = true },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = filters.locationFilter?.takeIf { it.isNotBlank() }?.let { "Loc: $it" }
                                    ?: "All Locations",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.testTag("dashboard_location_filter_btn")
                    )
                    DropdownMenu(
                        expanded = showLocationMenu,
                        onDismissRequest = { showLocationMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("All Locations") },
                            onClick = {
                                showLocationMenu = false
                                onUpdateFilters { it.copy(locationFilter = null) }
                            }
                        )
                        availableLocations.forEach { loc ->
                            DropdownMenuItem(
                                text = { Text(loc) },
                                onClick = {
                                    showLocationMenu = false
                                    onUpdateFilters {
                                        it.copy(locationFilter = if (it.locationFilter == loc) null else loc)
                                    }
                                }
                            )
                        }
                    }
                }

                Box {
                    val dateChipLabel = when {
                        filters.dateFrom.isNotBlank() && filters.dateFrom == filters.dateTo -> filters.dateFrom
                        filters.dateFrom.isNotBlank() || filters.dateTo.isNotBlank() ->
                            listOfNotNull(
                                filters.dateFrom.takeIf { it.isNotBlank() },
                                filters.dateTo.takeIf { it.isNotBlank() }
                            ).joinToString(" – ")
                        else -> "All Dates"
                    }
                    FilterChip(
                        selected = hasDateFilter,
                        onClick = { showDateMenu = true },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = dateChipLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.testTag("dashboard_date_filter_btn")
                    )
                    DropdownMenu(
                        expanded = showDateMenu,
                        onDismissRequest = { showDateMenu = false }
                    ) {
                        val dateFmt = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US)
                        val todayStr = dateFmt.format(java.util.Date())
                        val weekAgoCal = java.util.Calendar.getInstance().apply {
                            add(java.util.Calendar.DAY_OF_YEAR, -6)
                        }
                        val weekAgoStr = dateFmt.format(weekAgoCal.time)
                        DropdownMenuItem(
                            text = { Text("All Dates") },
                            onClick = {
                                showDateMenu = false
                                onUpdateFilters { it.copy(dateFrom = "", dateTo = "") }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Today ($todayStr)") },
                            onClick = {
                                showDateMenu = false
                                onUpdateFilters { it.copy(dateFrom = todayStr, dateTo = todayStr) }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Last 7 Days") },
                            onClick = {
                                showDateMenu = false
                                onUpdateFilters { it.copy(dateFrom = weekAgoStr, dateTo = todayStr) }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Custom Date Range...") },
                            onClick = {
                                showDateMenu = false
                                if (!showAdvancedFilters) {
                                    onToggleAdvancedFilters()
                                }
                            }
                        )
                    }
                }

                listOf(FdtResult.PASS, FdtResult.FAIL, FdtResult.PENDING).forEach { res ->
                    FilterChip(
                        selected = filters.resultFilter == res,
                        onClick = {
                            onUpdateFilters {
                                it.copy(resultFilter = if (it.resultFilter == res) null else res)
                            }
                        },
                        label = { Text(res.label) },
                        modifier = Modifier.testTag("dashboard_result_chip_${res.name}")
                    )
                }

                FilterChip(
                    selected = showAdvancedFilters,
                    onClick = onToggleAdvancedFilters,
                    leadingIcon = {
                        Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text("More") },
                    modifier = Modifier.testTag("dashboard_more_filters_btn")
                )
            }

            AnimatedVisibility(visible = filters.hasActiveFilters()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Showing $filteredCount of $totalCount FDT record(s)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("dashboard_filter_match_count")
                    )
                    TextButton(
                        onClick = onClearFilters,
                        modifier = Modifier.testTag("dashboard_clear_filters_btn")
                    ) {
                        Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear")
                    }
                }
            }
        }
    }
}

@Composable
fun RecentFieldDensityTestsSummaryCard(
    summary: FieldDensityTestSummary,
    sourceLabel: String,
    isLoading: Boolean,
    errorMessage: String?,
    canEditFdt: Boolean,
    hasActiveFilters: Boolean = false,
    isBusy: Boolean = false,
    onNewFdt: () -> Unit,
    onOpenRegister: () -> Unit,
    onClearFilters: () -> Unit = {},
    onShareRecentPdf: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    recordsContent: @Composable (() -> Unit)? = null
) {
    val complianceColor = when {
        summary.totalCount == 0 -> MaterialTheme.colorScheme.primary
        summary.compliancePercentage >= 90.0 -> PassGreen
        summary.compliancePercentage >= 75.0 -> PendingOrange
        else -> FailRed
    }
    val complianceBg = when {
        summary.totalCount == 0 -> PrimaryBlueContainer.copy(alpha = 0.45f)
        summary.compliancePercentage >= 90.0 -> PassGreenContainer.copy(alpha = 0.55f)
        summary.compliancePercentage >= 75.0 -> PendingOrangeContainer.copy(alpha = 0.55f)
        else -> FailRedContainer.copy(alpha = 0.55f)
    }
    val animatedProgress by animateFloatAsState(
        targetValue = (summary.compliancePercentage.toFloat() / 100f).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 280f),
        label = "ComplianceProgress"
    )

    SectionCard(
        title = "Recent Field Density Tests",
        subtitle = "$sourceLabel • ${summary.totalCount} total test(s)",
        leadingIcon = Icons.AutoMirrored.Filled.Assignment,
        modifier = modifier.testTag("dashboard_fdt_compliance_summary"),
        action = {
            TextButton(onClick = onOpenRegister) {
                Text("Register")
            }
        }
    ) {
        Surface(
            color = complianceBg,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, complianceColor.copy(alpha = 0.25f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("dashboard_compliance_banner")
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
                    Column {
                        Text(
                            text = "Tests Logged",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${summary.totalCount}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("dashboard_summary_count")
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Overall Compliance",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${String.format(Locale.US, "%.1f", summary.compliancePercentage)}%",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = complianceColor,
                            modifier = Modifier.testTag("dashboard_summary_compliance_pct")
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { animatedProgress },
                    color = complianceColor,
                    trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${summary.compliantCount} Compliant",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = PassGreen
                    )
                    Text(
                        text = "${summary.nonCompliantCount} Non-Compliant",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = FailRed
                    )
                    Text(
                        text = "${summary.pendingCount} Pending",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = PendingOrange
                    )
                }

                if (onShareRecentPdf != null) {
                    FilledTonalButton(
                        onClick = onShareRecentPdf,
                        enabled = summary.recentTests.isNotEmpty() && !isBusy,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("dashboard_share_recent_pdf_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Generate & Share PDF Report",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        when {
            isLoading -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Fetching Field Density Tests from Firestore...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            errorMessage != null -> {
                Surface(
                    color = FailRedContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Unable to sync records: $errorMessage",
                        style = MaterialTheme.typography.bodySmall,
                        color = FailRed,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
            summary.recentTests.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp, horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = CircleShape,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (hasActiveFilters) Icons.Default.Search else Icons.AutoMirrored.Filled.Assignment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Text(
                        text = if (hasActiveFilters) "No matching FDT records" else "No Field Density Tests yet",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (hasActiveFilters) {
                            "No Field Density Tests match your current project reference, location, or result filter."
                        } else {
                            "Record a test with location, moisture content, dry density, and project reference to track compliance here."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    if (hasActiveFilters) {
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = onClearFilters,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("summary_clear_filters_btn")
                        ) {
                            Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clear Search & Filters")
                        }
                    } else if (canEditFdt) {
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = onNewFdt,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrimaryBlue,
                                contentColor = PureWhite
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Record First FDT")
                        }
                    }
                }
            }
            recordsContent != null -> {
                recordsContent()
            }
            else -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    summary.recentTests.forEach { test ->
                        FieldDensityTestSummaryItem(test = test)
                    }
                }
            }
        }
    }
}

@Composable
internal fun FieldDensityTestSummaryItem(
    test: FieldDensityTest,
    onClick: (() -> Unit)? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = test.projectReference.ifBlank { "-" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = test.siteLocation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val tsSuffix = test.timestampDisplay.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
                Text(
                    text = "Dry: ${FdtCalculations.formatNumber(test.dryDensity, 3)} g/cc • Moist: ${FdtCalculations.formatNumber(test.moistureContent, 1)}%$tsSuffix",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.width(8.dp))
            ResultBadge(test.resultEnum)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecentFdtRecordCard(
    rec: FdtRecord,
    canAttachNote: Boolean,
    canDelete: Boolean,
    onViewDetails: () -> Unit = {},
    onEdit: () -> Unit,
    onAttachNote: () -> Unit,
    onExportPdf: () -> Unit,
    onDelete: () -> Unit
) {
    val spotWet = rec.spots.mapNotNull { it.wetDensity }
    val spotMoist = rec.spots.mapNotNull { it.moistureContentPct }
    val spotDry = rec.spots.mapNotNull {
        it.fieldDryDensity ?: FdtCalculations.calculateDryDensity(it.wetDensity, it.moistureContentPct)
    }
    val spotComp = rec.spots.mapNotNull { spot ->
        FdtCalculations.validPositiveDoubleOrNull(spot.compactionPct)
            ?: FdtCalculations.calculateCompactionPercentage(
                FdtCalculations.validPositiveDoubleOrNull(spot.fieldDryDensity)
                    ?: FdtCalculations.calculateDryDensity(spot.wetDensity, spot.moistureContentPct),
                FdtCalculations.validPositiveDoubleOrNull(spot.mddOverride)
                    ?: FdtCalculations.validPositiveDoubleOrNull(rec.mdd)
            )
    }

    val avgWet = if (spotWet.isNotEmpty()) String.format(Locale.US, "%.2f", spotWet.average()) else "-"
    val avgMoist = if (spotMoist.isNotEmpty()) String.format(Locale.US, "%.1f%%", spotMoist.average()) else "-"
    val avgDry = if (spotDry.isNotEmpty()) String.format(Locale.US, "%.2f", spotDry.average()) else "-"
    val avgComp = if (spotComp.isNotEmpty()) String.format(Locale.US, "%.1f%%", spotComp.average()) else "-"

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onViewDetails() }
            .testTag("recent_fdt_card_${rec.senderRefNumber}")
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
                        text = rec.senderRefNumber,
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = rec.testingDate + if (!rec.wirNumber.isNullOrBlank()) " • WIR: ${rec.wirNumber}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                ResultBadge(rec.overallResultEnum)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                val soilPart = rec.resolvedSoilType()
                val layerPart = rec.layerReference?.takeIf { it.isNotBlank() && !it.equals(soilPart, ignoreCase = true) }
                val desc = buildString {
                    append(rec.resolvedLocation())
                    append(" • ")
                    append(soilPart)
                    if (layerPart != null) {
                        append(" ($layerPart)")
                    }
                }
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MetricMiniCell("Wet", avgWet)
                    MetricMiniCell("Moist", avgMoist)
                    MetricMiniCell("Dry", avgDry)
                    MetricMiniCell(
                        label = "Compaction",
                        value = avgComp,
                        highlightColor = when (rec.overallResultEnum) {
                            FdtResult.PASS -> PassGreen
                            FdtResult.FAIL -> FailRed
                            else -> MaterialTheme.colorScheme.primary
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CategoryBadge(rec.testCategoryEnum)
                    val labSt = rec.labReportStatusEnum
                    val (lBg, lFg) = when (labSt) {
                        LabReportStatus.APPROVED -> PassGreenContainer to PassGreen
                        LabReportStatus.REJECTED -> FailRedContainer to FailRed
                        LabReportStatus.RECEIVED -> PrimaryBlueContainer to PrimaryBlue
                        LabReportStatus.UNDER_REVIEW -> PrimaryBlueContainer to DeepTestIndigo
                        LabReportStatus.PENDING -> PendingOrangeContainer to PendingOrange
                    }
                    Surface(color = lBg, shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = "Lab: ${labSt.label}",
                            color = lFg,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    if (rec.pendingSync) {
                        Surface(color = PendingOrangeContainer, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = "Queued",
                                color = PendingOrange,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("recent_edit_${rec.senderRefNumber}")
                    ) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = "Edit FDT Record",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (canAttachNote) {
                        TextButton(
                            onClick = onAttachNote,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("recent_attach_note_${rec.senderRefNumber}")
                        ) {
                            Icon(
                                Icons.Default.Draw,
                                contentDescription = "Attach Field Note or Technical Sketch",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Note")
                        }
                    }
                    TextButton(
                        onClick = onExportPdf,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("recent_pdf_${rec.senderRefNumber}")
                    ) {
                        Icon(
                            Icons.Default.PictureAsPdf,
                            contentDescription = "Generate PDF Report",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("PDF")
                    }
                    if (canDelete) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("recent_delete_${rec.senderRefNumber}")
                        ) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "Archive FDT Record",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricMiniCell(
    label: String,
    value: String,
    highlightColor: Color? = null
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            color = highlightColor ?: MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
internal fun DashboardResultsAndTrendsCard(metrics: DashboardMetrics) {
    SectionCard(
        title = "FDT Results & Monthly Trend",
        subtitle = "Pass vs Fail ratio and monthly grouped counts",
        leadingIcon = Icons.Default.Insights
    ) {
        if (metrics.totalIndividualTests == 0) {
            Text(
                "Log FDT tests to populate FDT Results donut and monthly trends.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (maxWidth < 360.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        FdtResultsDonutChart(
                            passTests = metrics.totalPassTests,
                            failTests = metrics.totalFailTests,
                            pendingTests = metrics.pendingTests,
                            passPercentage = metrics.passPercentage
                        )
                        if (metrics.monthlyTrends.isNotEmpty()) {
                            MonthlyTrendChart(metrics.monthlyTrends)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FdtResultsDonutChart(
                            passTests = metrics.totalPassTests,
                            failTests = metrics.totalFailTests,
                            pendingTests = metrics.pendingTests,
                            passPercentage = metrics.passPercentage,
                            modifier = Modifier.weight(0.95f)
                        )
                        Box(modifier = Modifier.weight(1.25f)) {
                            if (metrics.monthlyTrends.isEmpty()) {
                                Text(
                                    "Monthly trend populates once dates are logged.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                MonthlyTrendChart(metrics.monthlyTrends)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DashboardLocationBreakdownCard(metrics: DashboardMetrics) {
    SectionCard(
        title = "By Location / Chainage",
        subtitle = "Test spot volume & outcomes by location",
        leadingIcon = Icons.Default.LocationOn
    ) {
        if (metrics.locationStats.isEmpty()) {
            Text(
                "No location breakdown available yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LocationStatsChart(metrics.locationStats)
        }
    }
}

@Composable
internal fun DashboardPackageBreakdownCard(metrics: DashboardMetrics) {
    SectionCard(
        title = "Package-Wise FDT Statistics",
        subtitle = "PASS vs FAIL test spots per package",
        leadingIcon = Icons.Default.Layers
    ) {
        if (metrics.packageStats.isEmpty()) {
            Text(
                "No test records yet. Add an FDT entry or import a register.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            PackageStatsChart(metrics.packageStats)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DashboardAutomaticAlertsCard(
    alerts: List<FdtAlertItem>,
    onOpenRecordById: (String) -> Unit
) {
    SectionCard(
        title = "QA/QC Document Control Alerts (${alerts.size})",
        subtitle = "Automatic monitoring across all 7 compliance rules — tap an alert to open record",
        leadingIcon = Icons.Default.NotificationsActive,
        modifier = Modifier.testTag("dashboard_automatic_alerts_card")
    ) {
        val typeCounts = remember(alerts) {
            FdtAlertType.entries.mapNotNull { type ->
                val count = alerts.count { it.type == type }
                if (count > 0) type to count else null
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            typeCounts.forEach { (type, count) ->
                val isCrit = type == FdtAlertType.FAILED_FDT_RESULT || type == FdtAlertType.DUPLICATE_LAB_REPORT_NO
                val bg = if (isCrit) FailRedContainer else ManualAmberContainer
                val fg = if (isCrit) FailRed else ManualAmber
                Surface(color = bg, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = "${type.label}: $count",
                        color = fg,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            alerts.take(8).forEach { alert ->
                val (bg, fg) = when (alert.severity) {
                    FdtAlertSeverity.CRITICAL -> FailRedContainer.copy(alpha = 0.45f) to FailRed
                    FdtAlertSeverity.WARNING -> ManualAmberContainer.copy(alpha = 0.55f) to ManualAmber
                    FdtAlertSeverity.INFO -> PrimaryBlueContainer.copy(alpha = 0.45f) to PrimaryBlue
                }
                Surface(
                    color = bg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, fg.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenRecordById(alert.recordId) }
                        .testTag("alert_item_${alert.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = alert.type.label,
                            tint = fg,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = alert.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = alert.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "Open",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = fg
                        )
                    }
                }
            }
            if (alerts.size > 8) {
                Text(
                    text = "+${alerts.size - 8} more alert(s) active across this project",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun DashboardFailedAlertsCard(
    failedAlerts: List<FdtRecord>,
    canEditFdt: Boolean,
    onCreateRetest: (FdtRecord) -> Unit
) {
    SectionCard(
        title = "Failed FDT Alerts (${failedAlerts.size})",
        subtitle = "Require corrective action & linked retest verification",
        leadingIcon = Icons.Default.Warning
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            failedAlerts.take(5).forEach { failed ->
                Surface(
                    color = FailRedContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, FailRed.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = "Failed FDT",
                                tint = FailRed,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "${failed.senderRefNumber} • ${failed.resolvedSoilType()}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${failed.resolvedLocation()} • ${failed.testingDate}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (canEditFdt) {
                            TextButton(
                                onClick = { onCreateRetest(failed) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("alert_retest_${failed.senderRefNumber}")
                            ) {
                                Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Retest")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FdtResultsDonutChart(
    passTests: Int,
    failTests: Int,
    pendingTests: Int,
    passPercentage: Double,
    modifier: Modifier = Modifier
) {
    val total = (passTests + failTests + pendingTests).coerceAtLeast(1)
    val passSweep = 360f * (passTests.toFloat() / total)
    val failSweep = 360f * (failTests.toFloat() / total)
    val pendSweep = (360f - passSweep - failSweep).coerceAtLeast(0f)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(120.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                val stroke = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Butt)
                drawArc(
                    color = Slate300.copy(alpha = 0.45f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = stroke
                )
                var start = -90f
                if (passSweep > 0f) {
                    drawArc(color = PassGreen, startAngle = start, sweepAngle = passSweep, useCenter = false, style = stroke)
                    start += passSweep
                }
                if (failSweep > 0f) {
                    drawArc(color = FailRed, startAngle = start, sweepAngle = failSweep, useCenter = false, style = stroke)
                    start += failSweep
                }
                if (pendSweep > 0f) {
                    drawArc(color = PendingOrange, startAngle = start, sweepAngle = pendSweep, useCenter = false, style = stroke)
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "$passPercentage%",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "PASS",
                    style = MaterialTheme.typography.labelSmall,
                    color = PassGreen,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Pass: $passTests", style = MaterialTheme.typography.labelSmall, color = PassGreen, fontWeight = FontWeight.SemiBold)
            Text("Fail: $failTests", style = MaterialTheme.typography.labelSmall, color = FailRed, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun LocationStatsChart(stats: List<LocationStat>) {
    val maxTotal = (stats.maxOfOrNull { it.totalSpots } ?: 1).coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        stats.take(5).forEach { stat ->
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stat.locationLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${stat.totalSpots} spots (${stat.passSpots}P / ${stat.failSpots}F)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(4.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                ) {
                    drawRect(color = Slate300.copy(alpha = 0.45f), size = size)
                    val passW = size.width * (stat.passSpots.toFloat() / maxTotal)
                    val failW = size.width * (stat.failSpots.toFloat() / maxTotal)
                    drawRect(color = PrimaryBlue, size = Size(passW, size.height))
                    drawRect(color = FailRed, topLeft = Offset(passW, 0f), size = Size(failW, size.height))
                }
            }
        }
    }
}

@Composable
private fun PackageStatsChart(stats: List<PackageStat>) {
    val maxTotal = (stats.maxOfOrNull { it.totalSpots } ?: 1).coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        stats.take(6).forEach { stat ->
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stat.packageName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${stat.passSpots} PASS / ${stat.failSpots} FAIL (${stat.totalFdtRefs} refs)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(4.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(999.dp))
                ) {
                    val trackColor = Slate300.copy(alpha = 0.45f)
                    drawRect(color = trackColor, size = size)
                    val passW = size.width * (stat.passSpots.toFloat() / maxTotal)
                    val failW = size.width * (stat.failSpots.toFloat() / maxTotal)
                    drawRect(color = PassGreen, size = Size(passW, size.height))
                    drawRect(
                        color = FailRed,
                        topLeft = Offset(passW, 0f),
                        size = Size(failW, size.height)
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthlyTrendChart(points: List<MonthlyTrendPoint>) {
    val maxCount = (points.maxOfOrNull { maxOf(it.passCount, it.failCount) } ?: 1).coerceAtLeast(1)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        points.forEach { pt ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(48.dp)
            ) {
                Text(
                    text = "${pt.passCount}/${pt.failCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Canvas(
                    modifier = Modifier
                        .width(30.dp)
                        .height(82.dp)
                ) {
                    val barW = size.width * 0.44f
                    val hPass = size.height * (pt.passCount.toFloat() / maxCount)
                    val hFail = size.height * (pt.failCount.toFloat() / maxCount)
                    if (hPass > 0f) {
                        drawRect(
                            PassGreen,
                            topLeft = Offset(0f, size.height - hPass),
                            size = Size(barW, hPass)
                        )
                    }
                    if (hFail > 0f) {
                        drawRect(
                            FailRed,
                            topLeft = Offset(size.width - barW, size.height - hFail),
                            size = Size(barW, hFail)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = pt.monthKey.takeLast(5),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}
