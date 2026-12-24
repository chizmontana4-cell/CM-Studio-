package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.AiProposal
import com.example.ai.ChizAiUiState
import com.example.ai.OfflineAction
import com.example.data.model.DawProject
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.ElectricAmberSoft
import com.example.ui.theme.PlayGreen
import com.example.ui.theme.RecordRed
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioElevated
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioPanel
import com.example.ui.theme.StudioTeal
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChizAiSheet(
    project: DawProject,
    aiState: ChizAiUiState,
    onAskAi: (String) -> Unit,
    onRunOfflineAction: (OfflineAction) -> Unit,
    onPreviewProposal: (AiProposal) -> Unit,
    onAcceptProposal: (AiProposal) -> Unit,
    onRejectProposal: () -> Unit,
    onClearError: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioPanel
    ) {
        ChizAiContent(
            project = project,
            aiState = aiState,
            onAskAi = onAskAi,
            onRunOfflineAction = onRunOfflineAction,
            onPreviewProposal = onPreviewProposal,
            onAcceptProposal = onAcceptProposal,
            onRejectProposal = onRejectProposal,
            onClearError = onClearError,
            onDismiss = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp)
        )
    }
}

/**
 * Landscape docked right-side panel keeping the DAW workspace visible and interactive beside CHIZ AI.
 */
@Composable
fun ChizAiSidePanel(
    project: DawProject,
    aiState: ChizAiUiState,
    onAskAi: (String) -> Unit,
    onRunOfflineAction: (OfflineAction) -> Unit,
    onPreviewProposal: (AiProposal) -> Unit,
    onAcceptProposal: (AiProposal) -> Unit,
    onRejectProposal: () -> Unit,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = StudioPanel,
        shadowElevation = 12.dp,
        modifier = modifier
            .width(340.dp)
            .fillMaxHeight()
            .border(width = 1.dp, color = ElectricAmber.copy(alpha = 0.45f))
            .testTag("chiz_ai_side_panel")
    ) {
        ChizAiContent(
            project = project,
            aiState = aiState,
            onAskAi = onAskAi,
            onRunOfflineAction = onRunOfflineAction,
            onPreviewProposal = onPreviewProposal,
            onAcceptProposal = onAcceptProposal,
            onRejectProposal = onRejectProposal,
            onClearError = onClearError,
            onDismiss = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun ChizAiContent(
    project: DawProject,
    aiState: ChizAiUiState,
    onAskAi: (String) -> Unit,
    onRunOfflineAction: (OfflineAction) -> Unit,
    onPreviewProposal: (AiProposal) -> Unit,
    onAcceptProposal: (AiProposal) -> Unit,
    onRejectProposal: () -> Unit,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var prompt by remember { mutableStateOf("") }
    val quickPrompts = listOf(
        "Create a soulful Amapiano beat",
        "Make me a melodic drill melody",
        "Add a powerful log drum pattern",
        "Give me emotional piano chords",
        "Arrange this beat into a complete song",
        "Make the drums hit harder",
        "Improve the mixing",
        "Add a second melody",
        "Create a bridge",
        "Make the beat darker",
        "Change the tempo to 118 BPM",
        "Make my vocals clearer"
    )

        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ElectricAmberSoft)
                        .border(1.dp, ElectricAmber, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = ElectricAmber)
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("CHIZ AI PRODUCER", style = MaterialTheme.typography.titleMedium.copy(color = ElectricAmber))
                    Text(
                        "${project.name} • ${project.bpm} BPM • ${project.channels.size} inst • ${project.vocalTracks.size} vocal",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
                    )
                    Text(
                        "Private: raw vocal audio never leaves your device (numeric stats only).",
                        style = MaterialTheme.typography.labelSmall.copy(color = StudioTeal)
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = TextMuted)
                }
            }

            // Natural language prompt box
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                placeholder = { Text("Tell CHIZ AI how to shape this beat...", color = TextMuted) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chiz_ai_prompt_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricAmber,
                    unfocusedBorderColor = StudioBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedContainerColor = StudioObsidian,
                    unfocusedContainerColor = StudioObsidian
                ),
                trailingIcon = {
                    IconButton(
                        onClick = {
                            if (prompt.isNotBlank()) onAskAi(prompt)
                        },
                        enabled = prompt.isNotBlank() && aiState !is ChizAiUiState.Thinking,
                        modifier = Modifier.testTag("chiz_ai_send_button")
                    ) {
                        Icon(Icons.Default.Send, contentDescription = "Send to CHIZ AI", tint = ElectricAmber)
                    }
                },
                maxLines = 3
            )

            // Quick Producer Prompt Chips
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickPrompts.forEach { q ->
                    Surface(
                        onClick = {
                            prompt = q
                            onAskAi(q)
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = StudioElevated,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(1.dp, StudioBorder, RoundedCornerShape(8.dp))
                    ) {
                        Text(
                            text = q,
                            style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // Active State Area (Thinking / Proposal Diff Preview / Error)
            when (aiState) {
                is ChizAiUiState.Thinking -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(StudioObsidian)
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = ElectricAmber, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                        Column {
                            Text("Analyzing your project & composing edits...", style = MaterialTheme.typography.titleSmall.copy(color = TextPrimary))
                            Text("No changes will be applied until you approve them.", style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
                        }
                    }
                }
                is ChizAiUiState.ProposalReady -> {
                    val prop = aiState.proposal
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(StudioObsidian)
                            .border(1.5.dp, StudioTeal, RoundedCornerShape(12.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("PROPOSED EDIT PREVIEW", style = MaterialTheme.typography.labelSmall.copy(color = StudioTeal, fontWeight = FontWeight.Bold))
                            Text(prop.modelUsed, style = MaterialTheme.typography.labelSmall.copy(color = TextMuted))
                        }
                        Text(prop.summary, style = MaterialTheme.typography.titleMedium.copy(color = TextPrimary))
                        Text(prop.explanation, style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
                        if (prop.changeBullets.isEmpty()) {
                            Text("No structural changes were emitted for this request.", style = MaterialTheme.typography.bodySmall.copy(color = ElectricAmber))
                        } else {
                            prop.changeBullets.forEach { bullet ->
                                Text("• $bullet", style = MaterialTheme.typography.labelSmall.copy(color = PlayGreen))
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onPreviewProposal(prop) },
                                modifier = Modifier.weight(1f).testTag("ai_preview_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Preview")
                            }
                            OutlinedButton(
                                onClick = onRejectProposal,
                                modifier = Modifier.weight(1f).testTag("ai_reject_button")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null, tint = RecordRed, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reject", color = RecordRed)
                            }
                            Button(
                                onClick = { onAcceptProposal(prop) },
                                colors = ButtonDefaults.buttonColors(containerColor = PlayGreen, contentColor = StudioObsidian),
                                modifier = Modifier.weight(1f).testTag("ai_accept_button")
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Accept")
                            }
                        }
                    }
                }
                is ChizAiUiState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(RecordRed.copy(alpha = 0.14f))
                            .border(1.dp, RecordRed, RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(aiState.message, style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary))
                        OutlinedButton(onClick = onClearError) { Text("Dismiss") }
                    }
                }
                ChizAiUiState.Idle -> {}
            }

            // Built-in Offline Theory Tools (Zero API needed)
            Text("OFFLINE THEORY ENGINE (INSTANT • NO API)", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontWeight = FontWeight.Bold))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OfflineAction.entries.forEach { act ->
                    Surface(
                        onClick = { onRunOfflineAction(act) },
                        shape = RoundedCornerShape(8.dp),
                        color = StudioTeal.copy(alpha = 0.14f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(1.dp, StudioTeal.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                            .testTag("offline_${act.name.lowercase()}")
                    ) {
                        Text(
                            text = act.label,
                            style = MaterialTheme.typography.labelSmall.copy(color = StudioTeal, fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // AI Edit History
            if (project.aiHistory.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.History, contentDescription = null, tint = TextMuted, modifier = Modifier.size(16.dp))
                    Text("RECENT AI EDITS (USE UNDO TO REVERT)", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted))
                }
                project.aiHistory.reversed().take(5).forEach { rec ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(StudioObsidian)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.summary, style = MaterialTheme.typography.titleSmall.copy(color = TextPrimary))
                            Text("\"${rec.prompt}\" • ${rec.changesCount} edits", style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
                        }
                        Text(rec.source, style = MaterialTheme.typography.labelSmall.copy(color = StudioTeal))
                    }
                }
            }
        }
}
