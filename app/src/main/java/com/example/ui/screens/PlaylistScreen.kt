package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoAwesomeMosaic
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.TransportSnapshot
import com.example.data.model.DawProject
import com.example.data.model.PlaylistClip
import com.example.data.model.PlaylistTrack
import com.example.data.model.SongSection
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

@Composable
fun PlaylistScreen(
    project: DawProject,
    transport: TransportSnapshot,
    loopSongMode: Boolean,
    onToggleSongMode: () -> Unit,
    onSeekToBar: (Int) -> Unit = {},
    onSetLoopRegion: (Boolean, Int, Int) -> Unit = { _, _, _ -> },
    onAddClip: (String, Int, SongSection) -> Unit,
    onMoveOrResizeClip: (String, Int, Int) -> Unit,
    onMoveClipToTrack: (String, String) -> Unit = { _, _ -> },
    onSplitClip: (String) -> Unit = {},
    onDuplicateClip: (String) -> Unit,
    onCopyClip: (String) -> Unit = {},
    onPasteClip: (String, Int) -> Unit = { _, _ -> },
    onRemoveClip: (String) -> Unit,
    onToggleTrackMute: (String) -> Unit,
    onToggleTrackSolo: (String) -> Unit,
    onRenameTrack: (String, String) -> Unit = { _, _ -> },
    onSetTrackVolume: (String, Float) -> Unit = { _, _ -> },
    onSetTrackPan: (String, Float) -> Unit = { _, _ -> },
    onRemoveTrack: (String) -> Unit = {},
    onAddTrack: () -> Unit,
    onAutoArrange: () -> Unit,
    onOpenVocalStudio: () -> Unit = {},
    onOpenRack: () -> Unit = {},
    onOpenSounds: () -> Unit = {},
    onOpenChizAi: () -> Unit = {}
) {
    var barWidthDp by remember { mutableFloatStateOf(48f) }
    var selectedSection by remember { mutableStateOf(SongSection.CHORUS) }
    var editingClip by remember { mutableStateOf<PlaylistClip?>(null) }
    var editingTrack by remember { mutableStateOf<PlaylistTrack?>(null) }
    var showLoopDialog by remember { mutableStateOf(false) }

    val hScroll = rememberScrollState()
    val visibleBars = maxOf(project.totalBars + 8, project.loopEndBar + 4, 24)
    val playheadFrac = if (loopSongMode) transport.currentBar + (transport.currentStep / 16f) else 0f
    val headerWidth = 112.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
    ) {
        // Primary Arrangement Toolbar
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
                    .testTag("playlist_song_mode_toggle")
            ) {
                Text(
                    text = if (loopSongMode) "SONG ACTIVE" else "PAT → SONG",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (loopSongMode) PlayGreen else TextSecondary,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }

            // Loop region pill
            Surface(
                onClick = { showLoopDialog = true },
                shape = RoundedCornerShape(8.dp),
                color = if (project.loopEnabled) ElectricAmberSoft else StudioElevated,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .border(1.dp, if (project.loopEnabled) ElectricAmber else StudioBorder, RoundedCornerShape(8.dp))
                    .testTag("loop_region_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Loop,
                        contentDescription = "Loop Region",
                        tint = if (project.loopEnabled) ElectricAmber else TextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (project.loopEnabled) "L ${project.loopStartBar + 1}-${project.loopEndBar}" else "Loop",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (project.loopEnabled) ElectricAmber else TextSecondary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Surface(
                onClick = onAutoArrange,
                shape = RoundedCornerShape(8.dp),
                color = ElectricAmberSoft,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .border(1.dp, ElectricAmber.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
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
                    .testTag("add_playlist_track_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Track", tint = StudioTeal, modifier = Modifier.size(14.dp))
                    Text("Track", style = MaterialTheme.typography.labelSmall.copy(color = StudioTeal))
                }
            }

            Surface(
                onClick = {
                    val tr = project.playlistTracks.firstOrNull() ?: return@Surface
                    onPasteClip(tr.id, transport.currentBar)
                },
                shape = RoundedCornerShape(8.dp),
                color = StudioElevated,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .border(1.dp, StudioBorder, RoundedCornerShape(8.dp))
                    .testTag("paste_clip_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.ContentPaste, contentDescription = "Paste Clip", tint = TextSecondary, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Paste", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
                }
            }

            IconButton(onClick = { barWidthDp = (barWidthDp - 8f).coerceAtLeast(24f) }) {
                Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out", tint = TextSecondary, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { barWidthDp = (barWidthDp + 8f).coerceAtMost(68f) }) {
                Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In", tint = TextSecondary, modifier = Modifier.size(18.dp))
            }
        }

        // Section Stamp Picker Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioPanel.copy(alpha = 0.65f))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text("TAP BAR:", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.sp))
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
            Spacer(Modifier.width(4.dp))
            Surface(
                onClick = onOpenRack,
                shape = RoundedCornerShape(6.dp),
                color = StudioObsidian,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .border(0.75.dp, StudioTeal.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
            ) {
                Text(
                    text = "Active: ${project.activePattern?.name ?: "Pat 1"}",
                    style = MaterialTheme.typography.labelSmall.copy(color = StudioTeal, fontSize = 9.sp),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }
        }

        // Synced Timeline Bar Ruler (click bar to seek playhead!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF12161F))
                .border(0.5.dp, StudioBorder)
        ) {
            Box(
                modifier = Modifier
                    .width(headerWidth)
                    .height(30.dp)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    "${project.totalBars} BARS • SEEK",
                    style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(30.dp)
                    .horizontalScroll(hScroll)
            ) {
                Row {
                    for (bar in 0 until visibleBars) {
                        val isCurrentBar = loopSongMode && transport.currentBar == bar
                        val inLoop = project.loopEnabled && bar >= project.loopStartBar && bar < project.loopEndBar
                        val isMajor = bar % 4 == 0
                        Box(
                            modifier = Modifier
                                .width(barWidthDp.dp)
                                .height(30.dp)
                                .background(
                                    when {
                                        isCurrentBar -> PlayGreen.copy(alpha = 0.2f)
                                        inLoop -> ElectricAmber.copy(alpha = 0.14f)
                                        else -> Color.Transparent
                                    }
                                )
                                .border(0.5.dp, if (isMajor) StudioBorder else StudioBorder.copy(alpha = 0.35f))
                                .clickable { onSeekToBar(bar) },
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (inLoop) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(2.5.dp)
                                        .align(Alignment.TopCenter)
                                        .background(ElectricAmber)
                                )
                            }
                            if (isMajor || isCurrentBar || bar % 2 == 0) {
                                Text(
                                    text = " ${bar + 1}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = when {
                                            isCurrentBar -> PlayGreen
                                            inLoop -> ElectricAmber
                                            isMajor -> TextPrimary
                                            else -> TextMuted
                                        },
                                        fontSize = 9.sp,
                                        fontWeight = if (isMajor || isCurrentBar) FontWeight.Bold else FontWeight.Normal
                                    )
                                )
                            }
                        }
                    }
                }
                // Playhead marker on ruler
                if (loopSongMode) {
                    Box(
                        modifier = Modifier
                            .offset(x = (playheadFrac * barWidthDp).dp)
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(PlayGreen)
                    )
                }
            }
        }

        // Tracks & Clips Arrangement Area
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 6.dp, horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Pattern / MIDI Tracks
            items(project.playlistTracks, key = { it.id }) { track ->
                val trColor = Color(track.colorHex)
                val clips = project.playlistClips.filter { it.trackId == track.id }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioPanel)
                        .border(0.5.dp, StudioBorder, RoundedCornerShape(8.dp)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Fixed Left Track Header
                    Row(
                        modifier = Modifier
                            .width(headerWidth)
                            .fillMaxHeight()
                            .clickable { editingTrack = track }
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(46.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(trColor)
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = track.name,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (track.muted) TextMuted else TextPrimary,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            // Compact volume bar indicator
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(StudioObsidian)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth((track.volume / 1.3f).coerceIn(0f, 1f))
                                        .height(3.dp)
                                        .background(trColor.copy(alpha = 0.85f))
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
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

                    // Scrollable Grid + Pattern Clips + Playhead
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .horizontalScroll(hScroll)
                    ) {
                        Row {
                            for (bar in 0 until visibleBars) {
                                val inLoop = project.loopEnabled && bar >= project.loopStartBar && bar < project.loopEndBar
                                Box(
                                    modifier = Modifier
                                        .width(barWidthDp.dp)
                                        .fillMaxHeight()
                                        .background(
                                            when {
                                                inLoop -> Color(0xFF1A1E28)
                                                bar % 4 == 0 -> Color(0xFF131822)
                                                else -> StudioObsidian
                                            }
                                        )
                                        .border(0.4.dp, if (bar % 4 == 0) StudioBorder.copy(alpha = 0.8f) else StudioBorder.copy(alpha = 0.35f))
                                        .clickable { onAddClip(track.id, bar, selectedSection) }
                                )
                            }
                        }

                        clips.forEach { clip ->
                            val cColor = Color(clip.sectionType.colorHex)
                            val w = (clip.lengthBars * barWidthDp).dp
                            val pattern = project.patterns.find { it.id == clip.patternId }
                            val activeStepCount = pattern?.stepsByChannel?.values?.flatten()?.size ?: 0
                            Box(
                                modifier = Modifier
                                    .offset(x = (clip.startBar * barWidthDp).dp, y = 4.dp)
                                    .width((w - 2.dp).coerceAtLeast(24.dp))
                                    .height(60.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(cColor.copy(alpha = 0.36f), cColor.copy(alpha = 0.16f))
                                        )
                                    )
                                    .border(1.2.dp, cColor, RoundedCornerShape(6.dp))
                                    .clickable { editingClip = clip }
                            ) {
                                // Colored top clip bar (classic mobile DAW header)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(17.dp)
                                        .background(cColor.copy(alpha = 0.85f))
                                        .padding(horizontal = 5.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(
                                        text = clip.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = StudioObsidian,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.sp
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                // Miniature MIDI step/note preview stripes
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(top = 21.dp, start = 5.dp, end = 5.dp, bottom = 14.dp)
                                ) {
                                    val stripes = (activeStepCount.coerceIn(4, 16))
                                    val gap = size.width / stripes
                                    for (s in 0 until stripes) {
                                        val h = ((s * 3 + 2) % 5 + 2) / 7f * size.height
                                        drawLine(
                                            color = cColor.copy(alpha = 0.75f),
                                            start = Offset(s * gap + gap * 0.25f, size.height - h * 0.2f),
                                            end = Offset(s * gap + gap * 0.75f, size.height - h),
                                            strokeWidth = 2.5f,
                                            cap = StrokeCap.Round
                                        )
                                    }
                                }
                                Text(
                                    text = "${clip.sectionType.label} • ${clip.lengthBars}b",
                                    style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary.copy(alpha = 0.85f), fontSize = 8.sp),
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }

                        if (loopSongMode) {
                            Box(
                                modifier = Modifier
                                    .offset(x = (playheadFrac * barWidthDp).dp)
                                    .width(2.dp)
                                    .fillMaxHeight()
                                    .background(PlayGreen)
                            )
                        }
                    }
                }
            }

            // Recorded Audio / Vocal Tracks in Arrangement Timeline
            items(project.vocalTracks, key = { "audio_${it.id}" }) { vt ->
                val vColor = Color(vt.colorHex)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioPanel)
                        .border(0.75.dp, vColor.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .width(headerWidth)
                            .fillMaxHeight()
                            .clickable(onClick = onOpenVocalStudio)
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = null, tint = vColor, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = vt.name,
                                style = MaterialTheme.typography.labelSmall.copy(color = vColor, fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${vt.clips.size} audio clips",
                                style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 8.sp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .horizontalScroll(hScroll)
                            .background(StudioObsidian)
                    ) {
                        val msPerBar = (60_000.0 / project.bpm.coerceIn(55, 200)) * 4.0
                        vt.clips.forEach { clip ->
                            val take = vt.takes.find { it.id == clip.takeId }
                            val durMs = if (clip.trimEndMs > clip.trimStartMs) (clip.trimEndMs - clip.trimStartMs) else (take?.durationMs ?: 4000L)
                            val bars = (durMs / msPerBar).toFloat().coerceAtLeast(0.5f)
                            Box(
                                modifier = Modifier
                                    .offset(x = (clip.startBar * barWidthDp).dp, y = 5.dp)
                                    .width((bars * barWidthDp).dp.coerceAtLeast(28.dp))
                                    .height(52.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(vColor.copy(alpha = 0.22f))
                                    .border(1.dp, vColor, RoundedCornerShape(6.dp))
                                    .clickable(onClick = onOpenVocalStudio)
                                    .padding(4.dp)
                            ) {
                                Text(
                                    text = clip.label,
                                    style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontSize = 8.sp, fontWeight = FontWeight.Bold),
                                    maxLines = 1
                                )
                                if (take != null && take.waveformPeaks.isNotEmpty()) {
                                    Canvas(modifier = Modifier.fillMaxSize().padding(top = 12.dp)) {
                                        val midY = size.height / 2f
                                        val stepX = size.width / take.waveformPeaks.size
                                        take.waveformPeaks.forEachIndexed { i, p ->
                                            val h = (p.coerceIn(0f, 1f) * midY * 0.9f).coerceAtLeast(1f)
                                            drawLine(
                                                color = vColor,
                                                start = Offset(i * stepX, midY - h),
                                                end = Offset(i * stepX, midY + h),
                                                strokeWidth = 1.8f
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (loopSongMode) {
                            Box(
                                modifier = Modifier
                                    .offset(x = (playheadFrac * barWidthDp).dp)
                                    .width(2.dp)
                                    .fillMaxHeight()
                                    .background(PlayGreen)
                            )
                        }
                    }
                }
            }

            if (project.channels.isEmpty() && project.playlistClips.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(StudioPanel)
                            .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Blank Arrangement — Ready to Build",
                            style = MaterialTheme.typography.titleSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Add instruments from Sounds or Channel Rack, tap a bar to place clips, or let CHIZ AI draft your song.",
                            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onOpenSounds,
                                colors = ButtonDefaults.buttonColors(containerColor = StudioTeal, contentColor = StudioObsidian),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("Add Sounds", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onOpenChizAi,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = ElectricAmber, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Ask CHIZ AI", color = ElectricAmber)
                            }
                        }
                    }
                }
            }

            // Helpful prompt row to add vocals/audio directly into arrangement
            item {
                OutlinedButton(
                    onClick = onOpenVocalStudio,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp).height(44.dp)
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null, tint = StudioTeal, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Record or Edit Vocals / Audio Clips", color = StudioTeal)
                }
            }
        }
    }

    // Clip Action Dialog (Move, Resize, Split, Duplicate, Remove)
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
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = {
                            onSplitClip(clip.id)
                            editingClip = null
                        }, enabled = clip.lengthBars >= 2) {
                            Icon(Icons.Default.ContentCut, contentDescription = null, tint = ElectricAmber, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("Split", color = if (clip.lengthBars >= 2) ElectricAmber else TextMuted, fontSize = 11.sp)
                        }
                        TextButton(onClick = {
                            onCopyClip(clip.id)
                            editingClip = null
                        }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("Copy", color = TextPrimary, fontSize = 11.sp)
                        }
                        TextButton(onClick = {
                            onDuplicateClip(clip.id)
                            editingClip = null
                        }) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null, tint = StudioTeal, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("Dup", color = StudioTeal, fontSize = 11.sp)
                        }
                        TextButton(onClick = {
                            onRemoveClip(clip.id)
                            editingClip = null
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = RecordRed, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("Del", color = RecordRed, fontSize = 11.sp)
                        }
                    }
                    if (project.playlistTracks.size > 1) {
                        Text("Move to Track:", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            project.playlistTracks.forEach { targetTrack ->
                                val isCur = targetTrack.id == clip.trackId
                                val tCol = Color(targetTrack.colorHex)
                                Surface(
                                    onClick = {
                                        if (!isCur) {
                                            onMoveClipToTrack(clip.id, targetTrack.id)
                                            editingClip = clip.copy(trackId = targetTrack.id)
                                        }
                                    },
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isCur) tCol.copy(alpha = 0.28f) else StudioObsidian,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .border(1.dp, if (isCur) tCol else StudioBorder, RoundedCornerShape(6.dp))
                                ) {
                                    Text(
                                        text = targetTrack.name,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = if (isCur) tCol else TextSecondary,
                                            fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal
                                        ),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { editingClip = null }) { Text("Done") }
            }
        )
    }

    // Track Rename, Volume & Pan Dialog
    editingTrack?.let { tr ->
        var name by remember(tr.id) { mutableStateOf(tr.name) }
        var vol by remember(tr.id) { mutableFloatStateOf(tr.volume) }
        var pan by remember(tr.id) { mutableFloatStateOf(tr.pan) }
        val panLabel = when {
            pan < -0.05f -> "L${(-pan * 100).toInt()}"
            pan > 0.05f -> "R${(pan * 100).toInt()}"
            else -> "Center"
        }
        AlertDialog(
            onDismissRequest = { editingTrack = null },
            containerColor = StudioPanel,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = null, tint = ElectricAmber, modifier = Modifier.size(18.dp))
                    Text("Track Settings", color = TextPrimary)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Track Name") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricAmber,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )
                    Text("Track Volume: ${(vol * 100).toInt()}%", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
                    Slider(
                        value = vol,
                        onValueChange = {
                            vol = it
                            onSetTrackVolume(tr.id, it)
                        },
                        valueRange = 0f..1.3f,
                        colors = SliderDefaults.colors(thumbColor = Color(tr.colorHex), activeTrackColor = Color(tr.colorHex))
                    )
                    Text("Track Pan: $panLabel", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
                    Slider(
                        value = pan,
                        onValueChange = {
                            pan = it
                            onSetTrackPan(tr.id, it)
                        },
                        valueRange = -1f..1f,
                        colors = SliderDefaults.colors(thumbColor = StudioTeal, activeTrackColor = StudioTeal)
                    )
                    if (project.playlistTracks.size > 1) {
                        OutlinedButton(
                            onClick = {
                                onRemoveTrack(tr.id)
                                editingTrack = null
                            },
                            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("delete_playlist_track_button")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = RecordRed, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Delete Track & Clips", color = RecordRed)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameTrack(tr.id, name)
                        editingTrack = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricAmber, contentColor = StudioObsidian)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingTrack = null }) { Text("Close") }
            }
        )
    }

    // Loop Region Configuration Dialog
    if (showLoopDialog) {
        var enabled by remember { mutableStateOf(project.loopEnabled) }
        var start by remember { mutableFloatStateOf((project.loopStartBar + 1).toFloat()) }
        var end by remember { mutableFloatStateOf(project.loopEndBar.toFloat()) }
        AlertDialog(
            onDismissRequest = { showLoopDialog = false },
            containerColor = StudioPanel,
            title = { Text("Playlist Loop Region", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        onClick = { enabled = !enabled },
                        shape = RoundedCornerShape(8.dp),
                        color = if (enabled) ElectricAmberSoft else StudioObsidian,
                        modifier = Modifier.fillMaxWidth().border(1.dp, if (enabled) ElectricAmber else StudioBorder, RoundedCornerShape(8.dp))
                    ) {
                        Text(
                            text = if (enabled) "Loop Region: ENABLED" else "Loop Region: OFF (Full Song)",
                            style = MaterialTheme.typography.labelMedium.copy(color = if (enabled) ElectricAmber else TextSecondary),
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Text("Start Bar: ${start.toInt()}", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary))
                    Slider(
                        value = start,
                        onValueChange = {
                            start = it
                            if (end <= start) end = start + 1f
                        },
                        valueRange = 1f..32f
                    )
                    Text("End Bar: ${end.toInt()}", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary))
                    Slider(
                        value = end,
                        onValueChange = { end = it.coerceAtLeast(start + 1f) },
                        valueRange = 2f..36f
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSetLoopRegion(enabled, (start.toInt() - 1).coerceAtLeast(0), end.toInt())
                    showLoopDialog = false
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showLoopDialog = false }) { Text("Cancel") }
            }
        )
    }
}
