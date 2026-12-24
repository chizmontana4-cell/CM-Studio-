package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Piano
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.TransportSnapshot
import com.example.data.model.Channel
import com.example.data.model.DawProject
import com.example.data.model.InstrumentType
import com.example.ui.theme.ElectricAmber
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

@Composable
fun ChannelRackScreen(
    project: DawProject,
    transport: TransportSnapshot,
    selectedChannelId: String?,
    onSelectChannel: (String) -> Unit,
    onOpenPianoRollFor: (String) -> Unit,
    onPreviewChannel: (Channel) -> Unit,
    onToggleStep: (String, Int) -> Unit,
    onToggleMute: (String) -> Unit,
    onToggleSolo: (String) -> Unit,
    onAddChannel: (InstrumentType) -> Unit,
    onRemoveChannel: (String) -> Unit,
    onClearChannel: (String) -> Unit,
    onSelectPattern: (String) -> Unit,
    onAddPattern: () -> Unit,
    onDuplicatePattern: () -> Unit,
    onVariatePattern: () -> Unit,
    onSwingChange: (Float) -> Unit,
    onSetPatternLength: (Int) -> Unit = {},
    onSetStepVelocity: (String, Int, Float) -> Unit = { _, _, _ -> },
    onUpdateChannelVolPan: (String, Float, Float) -> Unit = { _, _, _ -> },
    onOpenSounds: () -> Unit = {},
    onOpenChizAi: () -> Unit = {}
) {
    val activePattern = project.activePattern
    val patternSteps = (activePattern?.lengthSteps ?: 16).coerceIn(16, 32)
    val selectedChannel = project.channels.find { it.id == selectedChannelId } ?: project.channels.firstOrNull()
    val hScroll = rememberScrollState()
    var showAddDialog by remember { mutableStateOf(false) }
    var velEditMode by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
    ) {
        // Pattern & Groove Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioPanel)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            project.patterns.forEach { pat ->
                val isSelected = pat.id == activePattern?.id
                Surface(
                    onClick = { onSelectPattern(pat.id) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSelected) ElectricAmber.copy(alpha = 0.22f) else StudioElevated,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(1.dp, if (isSelected) ElectricAmber else StudioBorder, RoundedCornerShape(8.dp))
                ) {
                    Text(
                        text = pat.name,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (isSelected) ElectricAmber else TextSecondary,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }
            IconButton(
                onClick = onAddPattern,
                modifier = Modifier.testTag("add_pattern_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = "New Pattern", tint = StudioTeal, modifier = Modifier.size(20.dp))
            }
            IconButton(
                onClick = onDuplicatePattern,
                modifier = Modifier.testTag("duplicate_pattern_button")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate Pattern", tint = TextSecondary, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = onVariatePattern,
                modifier = Modifier.testTag("variate_pattern_button")
            ) {
                Icon(Icons.Default.Shuffle, contentDescription = "Generate Groove Variation", tint = ElectricAmber, modifier = Modifier.size(18.dp))
            }
        }

        // Swing slider + Step Ruler
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioPanel.copy(alpha = 0.65f))
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SWING ${((activePattern?.swing ?: 0f) * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary),
                modifier = Modifier.width(82.dp)
            )
            Slider(
                value = activePattern?.swing ?: 0f,
                onValueChange = onSwingChange,
                valueRange = 0f..0.45f,
                colors = SliderDefaults.colors(
                    thumbColor = ElectricAmber,
                    activeTrackColor = ElectricAmber,
                    inactiveTrackColor = StudioBorder
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(28.dp)
                    .testTag("swing_slider")
            )
            Spacer(Modifier.width(6.dp))
            // 16 / 32 step expandable pattern toggle
            Surface(
                onClick = { onSetPatternLength(if (patternSteps >= 32) 16 else 32) },
                shape = RoundedCornerShape(6.dp),
                color = if (patternSteps >= 32) ElectricAmber.copy(alpha = 0.22f) else StudioElevated,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .border(1.dp, if (patternSteps >= 32) ElectricAmber else StudioBorder, RoundedCornerShape(6.dp))
                    .testTag("pattern_length_toggle")
            ) {
                Text(
                    text = "${patternSteps}s",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (patternSteps >= 32) ElectricAmber else TextSecondary,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
            // Velocity edit mode toggle
            Surface(
                onClick = { velEditMode = !velEditMode },
                shape = RoundedCornerShape(6.dp),
                color = if (velEditMode) StudioTeal.copy(alpha = 0.22f) else StudioElevated,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .border(1.dp, if (velEditMode) StudioTeal else StudioBorder, RoundedCornerShape(6.dp))
                    .testTag("velocity_mode_toggle")
            ) {
                Text(
                    text = "VEL",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (velEditMode) StudioTeal else TextSecondary,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
            Surface(
                onClick = { showAddDialog = true },
                shape = RoundedCornerShape(8.dp),
                color = StudioTeal.copy(alpha = 0.2f),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .border(1.dp, StudioTeal, RoundedCornerShape(8.dp))
                    .testTag("add_channel_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Channel", tint = StudioTeal, modifier = Modifier.size(16.dp))
                    Text("CH", style = MaterialTheme.typography.labelSmall.copy(color = StudioTeal, fontWeight = FontWeight.Bold))
                }
            }
        }

        // Selected Channel Quick Volume & Pan Strip
        if (selectedChannel != null) {
            val scColor = Color(selectedChannel.colorHex)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF12161E))
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = selectedChannel.name,
                    style = MaterialTheme.typography.labelSmall.copy(color = scColor, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(86.dp)
                )
                Text("Vol", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.sp))
                Slider(
                    value = selectedChannel.fx.volume,
                    onValueChange = { onUpdateChannelVolPan(selectedChannel.id, it, selectedChannel.fx.pan) },
                    valueRange = 0f..1.2f,
                    colors = SliderDefaults.colors(thumbColor = scColor, activeTrackColor = scColor),
                    modifier = Modifier.weight(1f).height(22.dp)
                )
                Text("Pan", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.sp))
                Slider(
                    value = selectedChannel.fx.pan,
                    onValueChange = { onUpdateChannelVolPan(selectedChannel.id, selectedChannel.fx.volume, it) },
                    valueRange = -1f..1f,
                    colors = SliderDefaults.colors(thumbColor = StudioTeal, activeTrackColor = StudioTeal),
                    modifier = Modifier.weight(0.7f).height(22.dp)
                )
            }
        }

        // Step Numbers Header synced with horizontal scroll
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.width(136.dp).padding(start = 12.dp)) {
                Text(
                    if (velEditMode) "TAP PAD → VEL" else "CHANNEL RACK",
                    style = MaterialTheme.typography.labelSmall.copy(color = if (velEditMode) StudioTeal else TextMuted)
                )
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(hScroll)
                    .padding(end = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (step in 0 until patternSteps) {
                    val isCurrent = transport.isPlaying && (transport.currentStep % patternSteps) == step
                    val isBeatStart = step % 4 == 0
                    Box(
                        modifier = Modifier.width(38.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${step + 1}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = when {
                                    isCurrent -> PlayGreen
                                    isBeatStart -> ElectricAmber
                                    else -> TextMuted
                                },
                                fontWeight = if (isBeatStart || isCurrent) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 10.sp
                            )
                        )
                    }
                }
            }
        }

        // Scrollable Channel Rows
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (project.channels.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 28.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(StudioPanel)
                            .border(1.dp, StudioBorder, RoundedCornerShape(16.dp))
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.LibraryMusic, contentDescription = null, tint = StudioTeal, modifier = Modifier.size(36.dp))
                        Text(
                            text = "Start Your Beat",
                            style = MaterialTheme.typography.titleMedium.copy(color = TextPrimary, fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "This project is blank. Add your first drum or instrument, browse sounds, or ask CHIZ AI to produce a groove.",
                            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showAddDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioTeal, contentColor = StudioObsidian),
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("rack_empty_add_channel")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add Instrument", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onOpenSounds,
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("rack_empty_sounds")
                            ) {
                                Text("Sounds", color = TextPrimary)
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenChizAi,
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("rack_empty_ask_ai")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = ElectricAmber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Generate with CHIZ AI", color = ElectricAmber)
                        }
                    }
                }
            }
            items(project.channels, key = { it.id }) { channel ->
                val chColor = Color(channel.colorHex)
                val isSelected = channel.id == selectedChannelId
                val stepsSet = activePattern?.stepsByChannel?.get(channel.id)?.associateBy { it.stepIndex }.orEmpty()
                val noteCount = activePattern?.notesByChannel?.get(channel.id)?.size ?: 0
                val peak = transport.channelPeaks[channel.id] ?: 0f

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) StudioElevated else StudioPanel)
                        .border(
                            width = if (isSelected) 1.dp else 0.5.dp,
                            color = if (isSelected) chColor.copy(alpha = 0.75f) else StudioBorder,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left Channel Controls (fixed column)
                    Row(
                        modifier = Modifier
                            .width(128.dp)
                            .padding(start = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Color indicator + peak glow
                        Box(
                            modifier = Modifier
                                .width(5.dp)
                                .height(42.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(chColor.copy(alpha = (0.45f + peak * 0.55f).coerceIn(0.4f, 1f)))
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    onSelectChannel(channel.id)
                                    onPreviewChannel(channel)
                                }
                                .padding(vertical = 2.dp)
                        ) {
                            Text(
                                text = channel.name,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = if (channel.muted) TextMuted else TextPrimary,
                                    fontSize = 12.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (noteCount > 0) "$noteCount notes" else channel.instrumentType.shortCode,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (noteCount > 0) StudioTeal else TextMuted,
                                    fontSize = 9.sp
                                )
                            )
                        }
                        // Mute/Solo mini pair
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (channel.muted) RecordRed.copy(alpha = 0.28f) else StudioObsidian)
                                    .clickable { onToggleMute(channel.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (channel.muted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                    contentDescription = "Mute ${channel.name}",
                                    tint = if (channel.muted) RecordRed else TextSecondary,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (channel.soloed) ElectricAmber.copy(alpha = 0.28f) else StudioObsidian)
                                    .clickable { onToggleSolo(channel.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "S",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (channel.soloed) ElectricAmber else TextMuted,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }

                    // Right Step Grid OR Piano Roll Mini-Preview
                    if (noteCount > 0 && !channel.instrumentType.isDrum) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp)
                                .height(46.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(StudioObsidian)
                                .border(1.dp, chColor.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                .clickable {
                                    onSelectChannel(channel.id)
                                    onOpenPianoRollFor(channel.id)
                                }
                                .padding(horizontal = 10.dp)
                                .testTag("piano_preview_${channel.name}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val notes = activePattern?.notesByChannel?.get(channel.id).orEmpty()
                                for (step in 0 until 16) {
                                    val hasNote = notes.any { step >= it.startStep && step < it.startStep + it.durationSteps }
                                    val isCurrent = transport.isPlaying && transport.currentStep == step
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(if (hasNote) 18.dp else 4.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(
                                                when {
                                                    isCurrent && hasNote -> PlayGreen
                                                    hasNote -> chColor
                                                    else -> StudioBorder.copy(alpha = 0.4f)
                                                }
                                            )
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Default.Piano,
                                contentDescription = "Edit in Piano Roll",
                                tint = chColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(hScroll)
                                .padding(end = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (step in 0 until patternSteps) {
                                val event = stepsSet[step]
                                val isActive = event != null
                                val isCurrent = transport.isPlaying && (transport.currentStep % patternSteps) == step
                                val isBeatGroup = (step / 4) % 2 == 0
                                val stepBg = when {
                                    isActive && isCurrent -> PlayGreen
                                    isActive -> chColor
                                    isCurrent -> ElectricAmber.copy(alpha = 0.35f)
                                    isBeatGroup -> StudioObsidian
                                    else -> Color(0xFF151A24)
                                }
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .width(38.dp)
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(stepBg)
                                        .border(
                                            width = if (isCurrent) 1.5.dp else 0.75.dp,
                                            color = when {
                                                isCurrent -> PlayGreen
                                                isActive -> Color.White.copy(alpha = 0.35f)
                                                else -> StudioBorder
                                            },
                                            shape = RoundedCornerShape(6.dp)
                                        )
                                        .clickable {
                                            if (velEditMode && event != null) {
                                                val nextVel = when {
                                                    event.velocity < 0.55f -> 0.75f
                                                    event.velocity < 0.88f -> 1.0f
                                                    else -> 0.4f
                                                }
                                                onSetStepVelocity(channel.id, step, nextVel)
                                            } else {
                                                onToggleStep(channel.id, step)
                                            }
                                        }
                                        .testTag("step_${channel.name}_$step"),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    if (isActive) {
                                        // Velocity indicator bar at bottom of active pad
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 3.dp, vertical = 3.dp)
                                                .height((3 + (event.velocity * 10)).dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(Color.White.copy(alpha = if (velEditMode) 0.8f else 0.45f))
                                        )
                                    }
                                }
                            }
                            if (project.channels.size > 1) {
                                IconButton(
                                    onClick = { onOpenPianoRollFor(channel.id) }
                                ) {
                                    Icon(Icons.Default.Piano, contentDescription = "Open Piano Roll", tint = TextMuted, modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = { onClearChannel(channel.id) }
                                ) {
                                    Icon(Icons.Default.Shuffle, contentDescription = "Clear", tint = TextMuted, modifier = Modifier.size(14.dp))
                                }
                                IconButton(
                                    onClick = { onRemoveChannel(channel.id) }
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Remove Channel", tint = RecordRed.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = StudioPanel,
            title = { Text("Add Instrument Channel", color = TextPrimary) },
            text = {
                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(InstrumentType.entries) { type ->
                        Surface(
                            onClick = {
                                onAddChannel(type)
                                showAddDialog = false
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = StudioElevated,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(Color(type.defaultColor))
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(type.displayName, style = MaterialTheme.typography.titleSmall.copy(color = TextPrimary))
                                    Text(type.category.label, style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
                                }
                                Icon(Icons.Default.Add, contentDescription = null, tint = StudioTeal, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Close") }
            }
        )
    }
}
