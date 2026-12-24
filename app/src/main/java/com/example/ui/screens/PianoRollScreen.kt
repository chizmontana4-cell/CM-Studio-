package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.model.MusicTheory
import com.example.data.model.ScaleType
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.PlayGreen
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioElevated
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioPanel
import com.example.ui.theme.StudioTeal
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun PianoRollScreen(
    project: DawProject,
    transport: TransportSnapshot,
    selectedChannelId: String?,
    onSelectChannel: (String) -> Unit,
    onPreviewNote: (Channel, Int) -> Unit,
    onToggleNote: (String, Int, Float, Float) -> Unit,
    onStampChord: (String, Int, Float, MusicTheory.ChordVoicing) -> Unit,
    onQuantize: (String) -> Unit,
    onDetectScale: () -> Unit,
    onChangeKeyScale: (String, ScaleType) -> Unit,
    onResizeNote: (String, String, Float) -> Unit,
    onClearNotes: (String) -> Unit
) {
    val channel = project.channels.find { it.id == selectedChannelId }
        ?: project.channels.firstOrNull { !it.instrumentType.isDrum }
        ?: project.channels.firstOrNull()
        ?: return

    val activePattern = project.activePattern ?: return
    val notes = activePattern.notesByChannel[channel.id].orEmpty()
    val chColor = Color(channel.colorHex)

    var centerOctave by remember { mutableIntStateOf(if (channel.instrumentType.name.contains("LOG") || channel.instrumentType.name.contains("BASS")) 2 else 4) }
    var stepWidthDp by remember { mutableFloatStateOf(38f) }
    var chordMode by remember { mutableStateOf<MusicTheory.ChordVoicing?>(null) }
    var showChannelPicker by remember { mutableStateOf(false) }
    var showKeyPicker by remember { mutableStateOf(false) }
    var lastNoteId by remember { mutableStateOf<String?>(null) }

    // Two full octaves visible with smooth vertical scroll
    val topPitch = ((centerOctave + 2) * 12).coerceAtMost(84)
    val bottomPitch = ((centerOctave) * 12).coerceAtLeast(28)
    val pitches = (topPitch downTo bottomPitch).toList()

    val hScroll = rememberScrollState()
    val vScroll = rememberScrollState()
    val rowHeight = 28.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
    ) {
        // Piano Roll Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioPanel)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Channel selector chip
            Box {
                Surface(
                    onClick = { showChannelPicker = true },
                    shape = RoundedCornerShape(8.dp),
                    color = chColor.copy(alpha = 0.2f),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(1.dp, chColor, RoundedCornerShape(8.dp))
                        .testTag("piano_channel_picker")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.MusicNote, contentDescription = null, tint = chColor, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                DropdownMenu(
                    expanded = showChannelPicker,
                    onDismissRequest = { showChannelPicker = false },
                    containerColor = StudioPanel
                ) {
                    project.channels.forEach { ch ->
                        DropdownMenuItem(
                            text = { Text("${ch.name} (${ch.instrumentType.shortCode})", color = TextPrimary) },
                            onClick = {
                                onSelectChannel(ch.id)
                                showChannelPicker = false
                            }
                        )
                    }
                }
            }

            // Key / Scale highlighter badge
            Box {
                Surface(
                    onClick = { showKeyPicker = true },
                    shape = RoundedCornerShape(8.dp),
                    color = StudioElevated,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(1.dp, StudioTeal.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                ) {
                    Text(
                        text = "KEY: ${project.rootKey} ${project.scale.label}",
                        style = MaterialTheme.typography.labelSmall.copy(color = StudioTeal),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                    )
                }
                DropdownMenu(
                    expanded = showKeyPicker,
                    onDismissRequest = { showKeyPicker = false },
                    containerColor = StudioPanel
                ) {
                    DropdownMenuItem(
                        text = { Text("Auto-Detect Scale", color = ElectricAmber, fontWeight = FontWeight.Bold) },
                        onClick = {
                            onDetectScale()
                            showKeyPicker = false
                        }
                    )
                    ScaleType.entries.forEach { sc ->
                        DropdownMenuItem(
                            text = { Text("${project.rootKey} ${sc.label}", color = TextPrimary) },
                            onClick = {
                                onChangeKeyScale(project.rootKey, sc)
                                showKeyPicker = false
                            }
                        )
                    }
                }
            }

            // Octave Nav
            IconButton(onClick = { centerOctave = (centerOctave - 1).coerceAtLeast(1) }) {
                Icon(Icons.Default.Remove, contentDescription = "Octave Down", tint = TextPrimary, modifier = Modifier.size(18.dp))
            }
            Text("C$centerOctave", style = MaterialTheme.typography.labelSmall.copy(color = ElectricAmber))
            IconButton(onClick = { centerOctave = (centerOctave + 1).coerceAtMost(6) }) {
                Icon(Icons.Default.Add, contentDescription = "Octave Up", tint = TextPrimary, modifier = Modifier.size(18.dp))
            }

            // Zoom
            IconButton(onClick = { stepWidthDp = (stepWidthDp - 8f).coerceAtLeast(24f) }) {
                Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out", tint = TextSecondary, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { stepWidthDp = (stepWidthDp + 8f).coerceAtMost(64f) }) {
                Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In", tint = TextSecondary, modifier = Modifier.size(18.dp))
            }

            // Quantize
            Surface(
                onClick = { onQuantize(channel.id) },
                shape = RoundedCornerShape(6.dp),
                color = StudioElevated,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .border(1.dp, StudioBorder, RoundedCornerShape(6.dp))
                    .testTag("quantize_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.AutoFixHigh, contentDescription = "Quantize", tint = ElectricAmber, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Q16", style = MaterialTheme.typography.labelSmall.copy(color = ElectricAmber))
                }
            }

            // Clear channel notes
            IconButton(onClick = { onClearNotes(channel.id) }) {
                Icon(Icons.Default.DeleteSweep, contentDescription = "Clear Notes", tint = TextMuted, modifier = Modifier.size(18.dp))
            }
        }

        // Chord Stamp Quick Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioPanel.copy(alpha = 0.6f))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text("CHORD:", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.sp))
            Surface(
                onClick = { chordMode = null },
                shape = RoundedCornerShape(6.dp),
                color = if (chordMode == null) ElectricAmber.copy(alpha = 0.25f) else StudioObsidian,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .border(1.dp, if (chordMode == null) ElectricAmber else StudioBorder, RoundedCornerShape(6.dp))
            ) {
                Text("1 Note", style = MaterialTheme.typography.labelSmall.copy(color = if (chordMode == null) ElectricAmber else TextSecondary), modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
            }
            MusicTheory.ChordVoicing.entries.forEach { v ->
                val sel = chordMode == v
                Surface(
                    onClick = { chordMode = if (sel) null else v },
                    shape = RoundedCornerShape(6.dp),
                    color = if (sel) StudioTeal.copy(alpha = 0.25f) else StudioObsidian,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(1.dp, if (sel) StudioTeal else StudioBorder, RoundedCornerShape(6.dp))
                ) {
                    Text(v.label, style = MaterialTheme.typography.labelSmall.copy(color = if (sel) StudioTeal else TextSecondary), modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                }
            }
            // Note duration quick tweak for last touched note
            if (lastNoteId != null) {
                TextButton(onClick = { lastNoteId?.let { onResizeNote(channel.id, it, 1f) } }) {
                    Text("+Len", style = MaterialTheme.typography.labelSmall.copy(color = ElectricAmber))
                }
            }
        }

        // Piano Roll Main Grid (Vertical keyboard + scrollable note canvas)
        Row(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(vScroll)
        ) {
            // Left Playable Piano Keys Column
            Column(modifier = Modifier.width(56.dp)) {
                // Header spacer
                Box(modifier = Modifier.height(22.dp).fillMaxWidth().background(StudioPanel))
                pitches.forEach { midi ->
                    val isBlack = MusicTheory.isBlackKey(midi)
                    val inScale = MusicTheory.isInScale(midi, project.rootKey, project.scale)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(rowHeight)
                            .background(
                                when {
                                    isBlack -> Color(0xFF1A1F28)
                                    else -> Color(0xFFE2E8F0)
                                }
                            )
                            .border(0.5.dp, StudioBorder)
                            .clickable { onPreviewNote(channel, midi) }
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            if (inScale) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(StudioTeal)
                                )
                            }
                            Text(
                                text = MusicTheory.midiToNoteName(midi),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (isBlack) TextSecondary else StudioObsidian,
                                    fontSize = 9.sp,
                                    fontWeight = if (midi % 12 == 0) FontWeight.Bold else FontWeight.Normal
                                )
                            )
                        }
                    }
                }
            }

            // Right Scrollable Note Grid
            Column(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(hScroll)
            ) {
                val totalWidth = (stepWidthDp * activePattern.lengthSteps).dp

                // Beat ruler row
                Row(
                    modifier = Modifier
                        .width(totalWidth)
                        .height(22.dp)
                        .background(StudioPanel)
                ) {
                    for (step in 0 until activePattern.lengthSteps) {
                        val isCurrent = transport.isPlaying && transport.currentStep == step
                        val isBeat = step % 4 == 0
                        Box(
                            modifier = Modifier
                                .width(stepWidthDp.dp)
                                .height(22.dp)
                                .border(0.5.dp, StudioBorder.copy(alpha = 0.5f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isBeat) "${step / 4 + 1}" else "·",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (isCurrent) PlayGreen else if (isBeat) ElectricAmber else TextMuted,
                                    fontWeight = if (isBeat) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }
                }

                // Pitch rows overlaid with active note bars
                Box(modifier = Modifier.width(totalWidth)) {
                    Column {
                        pitches.forEachIndexed { rowIdx, midi ->
                            val isBlack = MusicTheory.isBlackKey(midi)
                            val inScale = MusicTheory.isInScale(midi, project.rootKey, project.scale)
                            Row(
                                modifier = Modifier
                                    .width(totalWidth)
                                    .height(rowHeight)
                                    .background(
                                        when {
                                            inScale && !isBlack -> Color(0xFF17212B)
                                            inScale && isBlack -> Color(0xFF141A24)
                                            isBlack -> Color(0xFF0E1117)
                                            else -> Color(0xFF12161E)
                                        }
                                    )
                            ) {
                                for (step in 0 until activePattern.lengthSteps) {
                                    val isCurrent = transport.isPlaying && transport.currentStep == step
                                    Box(
                                        modifier = Modifier
                                            .width(stepWidthDp.dp)
                                            .height(rowHeight)
                                            .background(if (isCurrent) PlayGreen.copy(alpha = 0.14f) else Color.Transparent)
                                            .border(
                                                width = if (step % 4 == 0) 0.75.dp else 0.35.dp,
                                                color = if (step % 4 == 0) StudioBorder else StudioBorder.copy(alpha = 0.45f)
                                            )
                                            .clickable {
                                                val chord = chordMode
                                                if (chord != null) {
                                                    onStampChord(channel.id, midi, step.toFloat(), chord)
                                                } else {
                                                    onToggleNote(channel.id, midi, step.toFloat(), 1f)
                                                    onPreviewNote(channel, midi)
                                                }
                                            }
                                            .testTag("cell_${midi}_$step")
                                    )
                                }
                            }
                        }
                    }

                    // Active Note Rectangles
                    notes.forEach { note ->
                        val rowIdx = pitches.indexOf(note.pitch)
                        if (rowIdx >= 0) {
                            val xOffset = (note.startStep * stepWidthDp).dp
                            val yOffset = (rowIdx * rowHeight.value).dp
                            val w = (note.durationSteps * stepWidthDp).coerceAtLeast(20f).dp
                            Box(
                                modifier = Modifier
                                    .offset(x = xOffset, y = yOffset)
                                    .padding(1.5.dp)
                                    .width(w - 3.dp)
                                    .height(rowHeight - 3.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(chColor.copy(alpha = (0.55f + note.velocity * 0.45f).coerceIn(0.55f, 1f)))
                                    .border(
                                        width = if (note.id == lastNoteId) 1.5.dp else 0.75.dp,
                                        color = Color.White.copy(alpha = if (note.id == lastNoteId) 0.9f else 0.45f),
                                        shape = RoundedCornerShape(4.dp)
                                    )
                                    .clickable {
                                        lastNoteId = note.id
                                        onToggleNote(channel.id, note.pitch, note.startStep, note.durationSteps)
                                    }
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = MusicTheory.midiToNoteName(note.pitch),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = StudioObsidian,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 8.sp
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Velocity Lane Strip (Bottom)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(StudioPanel)
                .border(0.5.dp, StudioBorder)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("VEL", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted), modifier = Modifier.width(46.dp))
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                for (step in 0 until activePattern.lengthSteps) {
                    val stepNotes = notes.filter { it.startStep >= step && it.startStep < step + 1f }
                    val vel = stepNotes.maxOfOrNull { it.velocity } ?: 0f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height((4 + vel * 34).dp)
                            .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                            .background(if (vel > 0f) chColor else StudioBorder.copy(alpha = 0.35f))
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${notes.size} notes",
                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
            )
        }
    }
}
