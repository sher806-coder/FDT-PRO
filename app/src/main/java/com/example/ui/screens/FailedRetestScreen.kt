package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.FdtCalculations
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.FdtResult
import com.example.model.FdtTestCategory
import com.example.ui.CorrectiveActionAiUiState
import com.example.ui.components.CategoryBadge
import com.example.ui.components.ResultBadge
import com.example.ui.theme.FailRed
import com.example.ui.theme.FailRedContainer
import com.example.ui.theme.PassGreen
import com.example.ui.theme.PassGreenContainer
import com.example.ui.theme.PendingOrange
import com.example.ui.theme.PendingOrangeContainer

@Composable
fun FailedRetestScreen(
    project: FdtProject?,
    records: List<FdtRecord>,
    userId: String,
    onCreateRetest: (FdtRecord) -> Unit,
    onNewDeepTest: () -> Unit,
    onSaveCorrectiveAction: (FdtRecord, String, String) -> Unit,
    correctiveActionAiState: CorrectiveActionAiUiState = CorrectiveActionAiUiState.Idle,
    onRequestCorrectiveActionAdvice: (FdtRecord) -> Unit = {},
    onClearCorrectiveActionAdvice: () -> Unit = {}
) {
    if (project == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Select or create a project to manage Failed FDTs & Retests.")
        }
        return
    }

    val role = project.roleFor(userId)
    var tabIndex by remember { mutableIntStateOf(0) }
    var editingActionTarget by remember { mutableStateOf<FdtRecord?>(null) }
    var actionText by remember { mutableStateOf("") }
    var remarksText by remember { mutableStateOf("") }

    val failedList = remember(records) { records.filter { it.overallResultEnum == FdtResult.FAIL } }
    val retestList = remember(records) { records.filter { it.testCategoryEnum == FdtTestCategory.RETEST } }
    val deepTestList = remember(records) { records.filter { it.testCategoryEnum == FdtTestCategory.DEEP_TEST } }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tabIndex) {
            Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Failed (${failedList.size})") })
            Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Retests (${retestList.size})") })
            Tab(selected = tabIndex == 2, onClick = { tabIndex = 2 }, text = { Text("Deep Tests (${deepTestList.size})") })
        }

        val displayed = when (tabIndex) {
            0 -> failedList
            1 -> retestList
            else -> deepTestList
        }

        if (tabIndex == 2 && role.canEditFdt) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.End
            ) {
                Button(onClick = onNewDeepTest, modifier = Modifier.testTag("new_deep_test_btn")) {
                    Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Log Deep Test")
                }
            }
        }

        if (displayed.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = when (tabIndex) {
                        0 -> "No failed FDT records in this project."
                        1 -> "No retest FDT records logged yet."
                        else -> "No deep test FDT records logged yet."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(displayed, key = { it.id }) { rec ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            1.dp,
                            if (rec.overallResultEnum == FdtResult.FAIL) FailRed.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = rec.senderRefNumber,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        CategoryBadge(rec.testCategoryEnum)
                                    }
                                    Text(
                                        text = "${rec.testingDate} • ${rec.packageName ?: "-"} • ${rec.layerReference ?: "-"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Location: ${rec.resolvedLocation()} (${rec.side ?: "-"})",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                ResultBadge(rec.overallResultEnum)
                            }

                            if (!rec.parentFdtRef.isNullOrBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Linked to Original Failed FDT: ${rec.parentFdtRef}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = PendingOrange
                                )
                            }

                            Spacer(Modifier.height(8.dp))
                            rec.spots.filter { it.resultEnum == FdtResult.FAIL || tabIndex != 0 }.forEach { s ->
                                Text(
                                    text = "• Spot Ch ${s.spotChainage} (${s.spotPosition}): ${FdtCalculations.formatPercent(s.compactionPct)} [${s.result}]",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (s.resultEnum == FdtResult.FAIL) FailRed else MaterialTheme.colorScheme.onSurface
                                )
                            }

                            if (!rec.correctiveAction.isNullOrBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Corrective Action: ${rec.correctiveAction}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            if (!rec.remarks.isNullOrBlank()) {
                                Text(
                                    text = "Remarks: ${rec.remarks}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (role.canEditFdt && rec.overallResultEnum == FdtResult.FAIL) {
                                Spacer(Modifier.height(10.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilledTonalButton(
                                        onClick = {
                                            editingActionTarget = rec
                                            actionText = rec.correctiveAction.orEmpty()
                                            remarksText = rec.remarks.orEmpty()
                                            onRequestCorrectiveActionAdvice(rec)
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("ai_draft_action_${rec.senderRefNumber}")
                                    ) {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("AI Root-Cause & Action Draft", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                editingActionTarget = rec
                                                actionText = rec.correctiveAction.orEmpty()
                                                remarksText = rec.remarks.orEmpty()
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                        ) {
                                            Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Corrective Action", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Button(
                                            onClick = { onCreateRetest(rec) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("create_retest_${rec.senderRefNumber}")
                                        ) {
                                            Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Retest (${rec.retestCount})", maxLines = 1, overflow = TextOverflow.Ellipsis)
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

    if (editingActionTarget != null) {
        val target = editingActionTarget!!
        val targetKey = target.id.ifBlank { target.senderRefNumber }
        val isAiLoading = correctiveActionAiState is CorrectiveActionAiUiState.Loading &&
            correctiveActionAiState.recordId == targetKey
        val aiAdvice = (correctiveActionAiState as? CorrectiveActionAiUiState.Success)
            ?.takeIf { it.recordId == targetKey }
            ?.advice
        val aiError = (correctiveActionAiState as? CorrectiveActionAiUiState.Error)
            ?.takeIf { it.recordId == targetKey }
            ?.message

        AlertDialog(
            onDismissRequest = {
                editingActionTarget = null
                onClearCorrectiveActionAdvice()
            },
            title = { Text("Corrective Action — ${target.senderRefNumber}") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = { onRequestCorrectiveActionAdvice(target) },
                        enabled = !isAiLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("dialog_draft_with_ai_btn")
                    ) {
                        if (isAiLoading) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Drafting with AI…")
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (aiAdvice != null) "Regenerate AI Draft" else "Draft with AI")
                        }
                    }

                    if (!aiError.isNullOrBlank()) {
                        Surface(
                            color = FailRedContainer,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, FailRed.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_corrective_error_banner")
                        ) {
                            Text(
                                text = aiError,
                                style = MaterialTheme.typography.bodySmall,
                                color = FailRed,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (aiAdvice != null) {
                        val (riskBg, riskFg) = when (aiAdvice.ncrRiskLevel.uppercase()) {
                            "HIGH" -> FailRedContainer to FailRed
                            "LOW" -> PassGreenContainer to PassGreen
                            else -> PendingOrangeContainer to PendingOrange
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_diagnosis_preview_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "AI Diagnosis Preview",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Surface(
                                        color = riskBg,
                                        shape = RoundedCornerShape(999.dp),
                                        border = BorderStroke(1.dp, riskFg.copy(alpha = 0.3f)),
                                        modifier = Modifier.testTag("ai_ncr_risk_badge")
                                    ) {
                                        Text(
                                            text = "NCR: ${aiAdvice.ncrRiskLevel}",
                                            color = riskFg,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Moisture: ${aiAdvice.moistureDiagnosis}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Root Cause: ${aiAdvice.likelyRootCause}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "Action: ${aiAdvice.recommendedAction}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "Retest Plan: ${aiAdvice.retestPlan}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (aiAdvice.confidenceNote.isNotBlank()) {
                                    Text(
                                        text = "Note: ${aiAdvice.confidenceNote}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = {
                                        actionText = buildString {
                                            append(aiAdvice.recommendedAction)
                                            if (aiAdvice.retestPlan.isNotBlank()) {
                                                append("\nRetest Plan: ")
                                                append(aiAdvice.retestPlan)
                                            }
                                        }
                                        remarksText = buildString {
                                            if (aiAdvice.suggestedRemarks.isNotBlank()) {
                                                append(aiAdvice.suggestedRemarks)
                                            } else {
                                                append("Root Cause: ${aiAdvice.likelyRootCause}")
                                            }
                                            append(" [NCR Risk: ${aiAdvice.ncrRiskLevel}]")
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("apply_ai_draft_btn")
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Apply Draft to Fields")
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = actionText,
                        onValueChange = { actionText = it },
                        label = { Text("Corrective Action") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("corrective_action_input")
                    )
                    OutlinedTextField(
                        value = remarksText,
                        onValueChange = { remarksText = it },
                        label = { Text("Remarks") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("corrective_remarks_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveCorrectiveAction(target, actionText, remarksText)
                        editingActionTarget = null
                        onClearCorrectiveActionAdvice()
                    },
                    modifier = Modifier.testTag("save_corrective_action_btn")
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        editingActionTarget = null
                        onClearCorrectiveActionAdvice()
                    }
                ) { Text("Cancel") }
            }
        )
    }
}
