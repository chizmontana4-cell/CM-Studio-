package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.TransportSnapshot
import com.example.data.model.DawProject
import com.example.data.model.StudioTab
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.ElectricAmberSoft
import com.example.ui.theme.MeterYellow
import com.example.ui.theme.PlayGreen
import com.example.ui.theme.RecordRed
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioElevated
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioPanel
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioTeal
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun TransportBar(
    project: DawProject,
    transport: TransportSnapshot,
    isRecording: Boolean,
    loopSongMode: Boolean,
    metronomeEnabled: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    activeTab: StudioTab = StudioTab.RACK,
    showCompactShortcuts: Boolean = false,
    onSelectTab: (StudioTab) -> Unit = {},
    onPlayPause: () -> Unit,
    onStop: () -> Unit,
    onRecord: () -> Unit,
    onToggleLoopMode: () -> Unit,
    onToggleMetronome: () -> Unit,
    onBpmChange: (Int) -> Unit,
    onCycleTimeSig: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onOpenChizAi: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenExport: () -> Unit,
    onSave: () -> Unit
) {
    var showBpmDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(StudioSurface)
            .border(width = 0.5.dp, color = StudioBorder)
    ) {
        // Row 1: Brand mark, active project pill, CHIZ AI glowing trigger, Save/Export
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenProjects)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .testTag("projects_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            Brush.linearGradient(listOf(ElectricAmber, Color(0xFFFF5E3A)))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "CM",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = StudioObsidian,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = project.name,
                        style = MaterialTheme.typography.titleSmall.copy(color = TextPrimary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${project.rootKey} ${project.scale.label} • ${project.genre.title}",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 9.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Default.FolderOpen,
                    contentDescription = "Open Projects",
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onSave,
                    modifier = Modifier.testTag("save_project_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Save,
                        contentDescription = "Save Project",
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onOpenExport,
                    modifier = Modifier.testTag("export_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.IosShare,
                        contentDescription = "Export Audio or MIDI",
                        tint = StudioTeal,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Surface(
                    onClick = onOpenChizAi,
                    shape = RoundedCornerShape(10.dp),
                    color = ElectricAmberSoft,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(1.dp, ElectricAmber.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                        .testTag("chiz_ai_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Open CHIZ AI Producer",
                            tint = ElectricAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "CHIZ AI",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = ElectricAmber,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }

        // Row 2: FL Studio Mobile style compact Transport strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioObsidian.copy(alpha = 0.65f))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Stop
            IconButton(
                onClick = onStop,
                modifier = Modifier.testTag("stop_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Stop,
                    contentDescription = "Stop Playback",
                    tint = TextPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Play/Pause
            val playBg by animateColorAsState(
                targetValue = if (transport.isPlaying) PlayGreen else StudioElevated,
                label = "playBg"
            )
            Surface(
                onClick = onPlayPause,
                shape = CircleShape,
                color = playBg,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .border(1.dp, if (transport.isPlaying) PlayGreen else StudioBorder, CircleShape)
                    .testTag("play_pause_button")
            ) {
                Box(
                    modifier = Modifier.size(36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (transport.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (transport.isPlaying) "Pause" else "Play",
                        tint = if (transport.isPlaying) StudioObsidian else PlayGreen,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Record
            IconButton(
                onClick = onRecord,
                modifier = Modifier.testTag("record_button")
            ) {
                Icon(
                    imageVector = Icons.Default.FiberManualRecord,
                    contentDescription = "Record",
                    tint = if (isRecording) RecordRed else RecordRed.copy(alpha = 0.45f),
                    modifier = Modifier.size(20.dp)
                )
            }

            // PAT / SONG mode toggle
            Surface(
                onClick = onToggleLoopMode,
                shape = RoundedCornerShape(6.dp),
                color = if (loopSongMode) StudioTeal.copy(alpha = 0.22f) else StudioPanel,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .border(
                        1.dp,
                        if (loopSongMode) StudioTeal else StudioBorder,
                        RoundedCornerShape(6.dp)
                    )
                    .testTag("loop_mode_toggle")
            ) {
                Text(
                    text = if (loopSongMode) "SONG" else "PAT",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (loopSongMode) StudioTeal else TextSecondary,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }

            // Digital Position Readout
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(StudioPanel)
                    .border(1.dp, StudioBorder, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                val bar = transport.currentBar + 1
                val beat = (transport.currentStep / 4) + 1
                val step = (transport.currentStep % 4) + 1
                Text(
                    text = "%02d:%d:%d".format(bar, beat, step),
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = if (transport.isPlaying) PlayGreen else ElectricAmber,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            // BPM Control
            Surface(
                onClick = { showBpmDialog = true },
                shape = RoundedCornerShape(6.dp),
                color = StudioPanel,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .border(1.dp, StudioBorder, RoundedCornerShape(6.dp))
                    .testTag("bpm_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${project.bpm}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "BPM",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 8.sp)
                    )
                }
            }

            // Time Signature
            Surface(
                onClick = onCycleTimeSig,
                shape = RoundedCornerShape(6.dp),
                color = StudioPanel,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .border(1.dp, StudioBorder, RoundedCornerShape(6.dp))
                    .testTag("time_sig_button")
            ) {
                Text(
                    text = "${project.timeSignatureNum}/${project.timeSignatureDen}",
                    style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp)
                )
            }

            // Metronome
            IconButton(
                onClick = onToggleMetronome,
                modifier = Modifier.testTag("metronome_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = "Toggle Metronome",
                    tint = if (metronomeEnabled) ElectricAmber else TextMuted,
                    modifier = Modifier.size(19.dp)
                )
            }

            // Undo / Redo
            IconButton(
                onClick = onUndo,
                enabled = canUndo,
                modifier = Modifier.testTag("undo_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo",
                    tint = if (canUndo) TextPrimary else TextMuted.copy(alpha = 0.4f),
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(
                onClick = onRedo,
                enabled = canRedo,
                modifier = Modifier.testTag("redo_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Redo",
                    tint = if (canRedo) TextPrimary else TextMuted.copy(alpha = 0.4f),
                    modifier = Modifier.size(19.dp)
                )
            }

            if (showCompactShortcuts) {
                listOf(StudioTab.SONG, StudioTab.SOUNDS).forEach { quickTab ->
                    val sel = activeTab == quickTab
                    Surface(
                        onClick = { onSelectTab(quickTab) },
                        shape = RoundedCornerShape(6.dp),
                        color = if (sel) ElectricAmberSoft else StudioPanel,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(
                                1.dp,
                                if (sel) ElectricAmber else StudioBorder,
                                RoundedCornerShape(6.dp)
                            )
                            .testTag("shortcut_${quickTab.name.lowercase()}")
                    ) {
                        Text(
                            text = quickTab.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (sel) ElectricAmber else TextSecondary,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Ultra-thin live stereo master level meter strip + clipping indicator
        MasterPeakStrip(
            peakL = transport.masterPeakL,
            peakR = transport.masterPeakR,
            isClipping = transport.masterClipping
        )
    }

    if (showBpmDialog) {
        var tempBpm by remember { mutableFloatStateOf(project.bpm.toFloat()) }
        AlertDialog(
            onDismissRequest = { showBpmDialog = false },
            containerColor = StudioPanel,
            title = { Text("Tempo (BPM)", color = TextPrimary) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${tempBpm.toInt()} BPM",
                        style = MaterialTheme.typography.displaySmall.copy(color = ElectricAmber)
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { tempBpm = (tempBpm - 1f).coerceAtLeast(55f) }) {
                            Icon(Icons.Default.Remove, contentDescription = "Decrease BPM", tint = TextPrimary)
                        }
                        Slider(
                            value = tempBpm,
                            onValueChange = { tempBpm = it },
                            valueRange = 55f..200f,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { tempBpm = (tempBpm + 1f).coerceAtMost(200f) }) {
                            Icon(Icons.Default.Add, contentDescription = "Increase BPM", tint = TextPrimary)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        listOf(92, 112, 128, 142).forEach { preset ->
                            TextButton(onClick = { tempBpm = preset.toFloat() }) {
                                Text("$preset", color = StudioTeal)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onBpmChange(tempBpm.toInt())
                    showBpmDialog = false
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showBpmDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun MasterPeakStrip(peakL: Float, peakR: Float, isClipping: Boolean) {
    val peak = maxOf(peakL, peakR).coerceIn(0f, 1f)
    val barColor = when {
        isClipping || peak > 0.9f -> RecordRed
        peak > 0.72f -> MeterYellow
        else -> PlayGreen
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(StudioObsidian),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(3.dp)
                .background(StudioObsidian)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = peak)
                    .height(3.dp)
                    .background(
                        Brush.horizontalGradient(listOf(PlayGreen, MeterYellow, barColor))
                    )
            )
        }
        if (isClipping) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(RecordRed)
            )
        }
    }
}
