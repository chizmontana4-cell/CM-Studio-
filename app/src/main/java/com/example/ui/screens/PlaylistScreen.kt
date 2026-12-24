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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesomeMosaic
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.TransportSnapshot
import com.example.data.model.DawProject
import com.example.data.model.PlaylistClip
import com.example.data.model.SongSection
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
fun PlaylistScreen(
    project: DawProject,
    transport: TransportSnapshot,
    loopSongMode: Boolean,
    onToggleSongMode: () -> Unit,
    onAddClip: (String, Int, SongSection) -> Unit,
    onMoveOrResizeClip: (String, Int, Int) -> Unit,
    onDuplicateClip: (String) -> Unit,
    onRemoveClip: (String) -> Unit,
    onToggleTrackMute: (String) -> Unit,
    onToggleTrackSolo: (String) -> Unit,
    onAddTrack: () -> Unit,
    onAutoArrange: () -> Unit
) {
    var barWidthDp by remember { mutableFloatStateOf(36f) }
    var selectedSection by remember { mutableStateOf(SongSection.CHORUS) }
    var editingClip by remember { mutableStateOf<PlaylistClip?>(null) }
    val hScroll = rememberScrollState()
    val visibleBars = (project.totalBars + 8).coerceAtLeast(24)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
    ) {
        // Playlist Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioPanel)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                onClick = onToggleSongMode,
                shape = RoundedCornerShape(8.dp),
                color = if (loopSongMode) PlayGreen.copy(alpha = 0.22f) else StudioElevated,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .border(1.dp, if (loopSongMode) PlayGreen else StudioBorder, RoundedCornerShape(8.dp))
            ) {
                Text(
                    text = if (loopSongMode) "SONG LOOP ON" else "SWITCH TO SONG",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (loopSongMode) PlayGreen else TextSecondary,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }

            Surface(
                onClick = onAutoArrange,
                shape = RoundedCornerShape(8.dp),
                color = ElectricAmber.copy(alpha = 0.18f),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .border(1.dp, ElectricAmber, RoundedCornerShape(8.dp))
                    .testTag("auto_arrange_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.AutoAwesomeMosaic, contentDescription = null, tint = ElectricAmber, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Auto-Arrange", style = MaterialTheme.typography.labelSmall.copy(color = ElectricAmber, fontWeight = FontWeight.Bold))
                }
            }

            Surface(
                onClick = onAddTrack,
                shape = RoundedCornerShape(8.dp),
                color = StudioElevated,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .border(1.dp, StudioBorder, RoundedCornerShape(8.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Track", tint = StudioTeal, modifier = Modifier.size(14.dp))
                    Text("Track", style = MaterialTheme.typography.labelSmall.copy(color = StudioTeal))
                }
            }

            IconButton(onClick = { barWidthDp = (barWidthDp - 8f).coerceAtLeast(22f) }) {
                Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out", tint = TextSecondary, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { barWidthDp = (barWidthDp + 8f).coerceAtMost(64f) }) {
                Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In", tint = TextSecondary, modifier = Modifier.size(18.dp))
            }
        }

        // Section Tag Picker Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioPanel.copy(alpha = 0.65f))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text("STAMP:", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.sp))
            SongSection.entries.forEach { sec ->
                val sel = sec == selectedSection
                val col = Color(sec.colorHex)
                Surface(
                    onClick = { selectedSection = sec },
                    shape = RoundedCornerShape(6.dp),
                    color = if (sel) col.copy(alpha = 0.28f) else StudioObsidian,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(1.dp, if (sel) col else StudioBorder, RoundedCornerShape(6.dp))
                ) {
                    Text(
                        text = sec.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (sel) col else TextSecondary,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal
                        ),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // Timeline Bar Ruler
        Row(modifier = Modifier.fillMaxWidth().background(StudioPanel.copy(alpha = 0.9f))) {
            Box(
                modifier = Modifier
                    .width(106.dp)
                    .height(26.dp)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text("${project.totalBars} BARS", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.sp))
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(hScroll)
            ) {
                for (bar in 0 until visibleBars) {
                    val isCurrentBar = transport.isPlaying && loopSongMode && transport.currentBar == bar
                    val isMajor = bar % 4 == 0
                    Box(
                        modifier = Modifier
                            .width(barWidthDp.dp)
                            .height(26.dp)
                            .background(if (isCurrentBar) PlayGreen.copy(alpha = 0.2f) else Color.Transparent)
                            .border(0.5.dp, if (isMajor) StudioBorder else StudioBorder.copy(alpha = 0.4f)),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (isMajor || isCurrentBar) {
                            Text(
                                text = " ${bar + 1}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (isCurrentBar) PlayGreen else ElectricAmber,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }

        // Tracks & Clips Timeline
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(project.playlistTracks, key = { it.id }) { track ->
                val trColor = Color(track.colorHex)
                val clips = project.playlistClips.filter { it.trackId == track.id }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp)
                        .padding(horizontal = 4.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioPanel)
                        .border(0.5.dp, StudioBorder, RoundedCornerShape(8.dp)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Track Header
                    Row(
                        modifier = Modifier
                            .width(102.dp)
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(40.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(trColor)
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.name,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (track.muted) TextMuted else TextPrimary,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(22.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (track.muted) RecordRed.copy(alpha = 0.3f) else StudioObsidian)
                                        .clickable { onToggleTrackMute(track.id) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (track.muted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                        contentDescription = "Mute ${track.name}",
                                        tint = if (track.muted) RecordRed else TextMuted,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(22.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (track.soloed) ElectricAmber.copy(alpha = 0.3f) else StudioObsidian)
                                        .clickable { onToggleTrackSolo(track.id) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "S",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = if (track.soloed) ElectricAmber else TextMuted,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // Scrollable Clip Grid
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                            .horizontalScroll(hScroll)
                    ) {
                        Row {
                            for (bar in 0 until visibleBars) {
                                val isCurrent = transport.isPlaying && loopSongMode && transport.currentBar == bar
                                Box(
                                    modifier = Modifier
                                        .width(barWidthDp.dp)
                                        .height(60.dp)
                                        .background(if (isCurrent) PlayGreen.copy(alpha = 0.14f) else if (bar % 4 == 0) Color(0xFF131822) else StudioObsidian)
                                        .border(0.4.dp, StudioBorder.copy(alpha = 0.45f))
                                        .clickable {
                                            if (bar % 2 == 0) onAddClip(track.id, bar, selectedSection)
                                        }
                                )
                            }
                        }
                        clips.forEach { clip ->
                            val cColor = Color(clip.sectionType.colorHex)
                            val w = (clip.lengthBars * barWidthDp).dp
                            Box(
                                modifier = Modifier
                                    .offset(x = (clip.startBar * barWidthDp).dp, y = 4.dp)
                                    .width(w - 2.dp)
                                    .height(52.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(cColor.copy(alpha = 0.28f))
                                    .border(1.2.dp, cColor, RoundedCornerShape(6.dp))
                                    .clickable { editingClip = clip }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxSize()) {
                                    Text(
                                        text = clip.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${clip.sectionType.label} • ${clip.lengthBars}b",
                                        style = MaterialTheme.typography.labelSmall.copy(color = cColor, fontSize = 8.sp),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingClip?.let { clip ->
        AlertDialog(
            onDismissRequest = { editingClip = null },
            containerColor = StudioPanel,
            title = { Text(clip.label, color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Bar ${clip.startBar + 1} • Length ${clip.lengthBars} bars (${clip.sectionType.label})",
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            onMoveOrResizeClip(clip.id, -1, 0)
                            editingClip = clip.copy(startBar = (clip.startBar - 1).coerceAtLeast(0))
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Move Left", modifier = Modifier.size(16.dp))
                        }
                        Button(onClick = {
                            onMoveOrResizeClip(clip.id, 1, 0)
                            editingClip = clip.copy(startBar = clip.startBar + 1)
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Move Right", modifier = Modifier.size(16.dp))
                        }
                        Button(onClick = {
                            onMoveOrResizeClip(clip.id, 0, -1)
                            editingClip = clip.copy(lengthBars = (clip.lengthBars - 1).coerceAtLeast(1))
                        }) { Text("-1b") }
                        Button(onClick = {
                            onMoveOrResizeClip(clip.id, 0, 1)
                            editingClip = clip.copy(lengthBars = clip.lengthBars + 1)
                        }) { Text("+1b") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            onDuplicateClip(clip.id)
                            editingClip = null
                        }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, tint = StudioTeal, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Duplicate", color = StudioTeal)
                        }
                        TextButton(onClick = {
                            onRemoveClip(clip.id)
                            editingClip = null
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = RecordRed, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Remove", color = RecordRed)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { editingClip = null }) { Text("Done") }
            }
        )
    }
}
