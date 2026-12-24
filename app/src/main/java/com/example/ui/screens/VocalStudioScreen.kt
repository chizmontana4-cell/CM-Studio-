package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.audio.AudioInputDevice
import com.example.audio.RecordingMeterState
import com.example.data.model.DawProject
import com.example.data.model.VocalClip
import com.example.data.model.VocalFxChain
import com.example.data.model.VocalRole
import com.example.data.model.VocalTake
import com.example.data.model.VocalTrack
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.ElectricAmberSoft
import com.example.ui.theme.MeterYellow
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
fun VocalStudioScreen(
    project: DawProject,
    selectedTrackId: String?,
    meter: RecordingMeterState,
    inputDevices: List<AudioInputDevice>,
    selectedInputDevice: AudioInputDevice?,
    recordStereo: Boolean,
    countInEnabled: Boolean,
    punchInEnabled: Boolean,
    punchInBar: Int,
    vocalTrackPeaks: Map<String, Float>,
    onSelectTrack: (String) -> Unit,
    onAddTrack: (VocalRole) -> Unit,
    onRenameTrack: (String, String) -> Unit,
    onRemoveTrack: (String) -> Unit,
    onToggleMute: (String) -> Unit,
    onToggleSolo: (String) -> Unit,
    onUpdateVolumePan: (String, Float?, Float?) -> Unit,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onRefreshDevices: () -> Unit,
    onSelectInputDevice: (AudioInputDevice) -> Unit,
    onToggleStereo: () -> Unit,
    onToggleCountIn: () -> Unit,
    onTogglePunchIn: () -> Unit,
    onSetPunchInBar: (Int) -> Unit,
    onSetLatencyMs: (Int) -> Unit,
    onSelectActiveTake: (String, String) -> Unit,
    onDeleteTake: (String, String) -> Unit,
    onUpdateClip: (String, VocalClip) -> Unit,
    onSplitClip: (String, String) -> Unit,
    onDuplicateClip: (String, String) -> Unit,
    onDeleteClip: (String, String) -> Unit,
    onUpdateFx: (String, VocalFxChain, String) -> Unit,
    onSavePreset: (String, VocalFxChain) -> Unit,
    onOpenChizAi: () -> Unit
) {
    val context = LocalContext.current
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDeniedNote by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        permissionDeniedNote = !granted
        if (granted) {
            onRefreshDevices()
            onStartRecording()
        }
    }

    val activeTrack = project.vocalTracks.find { it.id == selectedTrackId } ?: project.vocalTracks.firstOrNull()
    var showDeviceMenu by remember { mutableStateOf(false) }
    var showAddTrackDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<VocalTrack?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header row with CHIZ AI Vocal Producer shortcut
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Mic, contentDescription = null, tint = RecordRed, modifier = Modifier.size(20.dp))
                Column {
                    Text("VOCAL STUDIO", style = MaterialTheme.typography.titleMedium.copy(color = TextPrimary))
                    Text(
                        "24-bit export • Non-destructive PCM WAV takes",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp)
                    )
                }
            }
            Surface(
                onClick = onOpenChizAi,
                shape = RoundedCornerShape(8.dp),
                color = ElectricAmberSoft,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .border(1.dp, ElectricAmber.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                    .testTag("vocal_ai_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = "AI Vocal Producer", tint = ElectricAmber, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("AI Vocal", style = MaterialTheme.typography.labelSmall.copy(color = ElectricAmber, fontWeight = FontWeight.Bold))
                }
            }
        }

        // Recorder Deck Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(StudioPanel)
                .border(
                    width = if (meter.isRecording) 1.5.dp else 0.75.dp,
                    color = if (meter.isRecording) RecordRed else StudioBorder,
                    shape = RoundedCornerShape(14.dp)
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Live waveform canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF0A0C10))
                    .border(0.75.dp, StudioBorder, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                WaveformCanvas(
                    peaks = meter.liveWaveform,
                    color = if (meter.isClipping) RecordRed else if (meter.isRecording) StudioTeal else TextMuted,
                    modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 6.dp)
                )
                if (meter.countInBeatsLeft > 0) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(ElectricAmber),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${meter.countInBeatsLeft}",
                            style = MaterialTheme.typography.headlineMedium.copy(color = StudioObsidian, fontWeight = FontWeight.Bold)
                        )
                    }
                } else if (!meter.isRecording && meter.liveWaveform.isEmpty()) {
                    Text(
                        text = "Ready to capture • Tap REC to begin take",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextMuted)
                    )
                }
                if (meter.isRecording) {
                    Text(
                        text = formatElapsed(meter.elapsedMs),
                        style = MaterialTheme.typography.labelSmall.copy(color = RecordRed, fontWeight = FontWeight.Bold),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    )
                }
            }

            // Input Peak Meter & Clipping Alert
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF0A0C10))
                        .border(0.5.dp, StudioBorder, RoundedCornerShape(4.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(meter.inputLevel.coerceIn(0f, 1f))
                            .height(10.dp)
                            .background(
                                Brush.horizontalGradient(listOf(PlayGreen, MeterYellow, RecordRed))
                            )
                    )
                }
                Text(
                    text = "${meter.inputPeakDb.toInt()} dB",
                    style = MaterialTheme.typography.labelSmall.copy(color = if (meter.isClipping) RecordRed else TextSecondary),
                    modifier = Modifier.width(46.dp)
                )
                if (meter.isClipping) {
                    Surface(color = RecordRed.copy(alpha = 0.25f), shape = RoundedCornerShape(4.dp)) {
                        Text(
                            text = "CLIP",
                            style = MaterialTheme.typography.labelSmall.copy(color = RecordRed, fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Record / Stop Primary Row + Mode Toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val recColor by animateColorAsState(if (meter.isRecording) RecordRed else RecordRed.copy(alpha = 0.85f), label = "recBtn")
                Button(
                    onClick = {
                        if (meter.isRecording || meter.countInBeatsLeft > 0) {
                            onStopRecording()
                        } else if (hasMicPermission) {
                            onStartRecording()
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = recColor, contentColor = TextPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("vocal_record_button")
                ) {
                    Icon(
                        imageVector = if (meter.isRecording || meter.countInBeatsLeft > 0) Icons.Default.Stop else Icons.Default.FiberManualRecord,
                        contentDescription = if (meter.isRecording) "Stop Recording" else "Start Vocal Recording",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (meter.isRecording || meter.countInBeatsLeft > 0) "STOP" else "REC TAKE", fontWeight = FontWeight.Bold)
                }

                // Quick recording toggles
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SmallToggleChip("Count-In", countInEnabled, ElectricAmber, onToggleCountIn)
                    SmallToggleChip(if (recordStereo) "Stereo" else "Mono", recordStereo, StudioTeal, onToggleStereo)
                    SmallToggleChip("Punch-In", punchInEnabled, Color(0xFFA855F7), onTogglePunchIn)
                }
            }

            if (punchInEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Punch Start Bar", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary), modifier = Modifier.width(102.dp))
                    Slider(
                        value = punchInBar.toFloat(),
                        onValueChange = { onSetPunchInBar(it.toInt()) },
                        valueRange = 0f..32f,
                        colors = SliderDefaults.colors(thumbColor = Color(0xFFA855F7), activeTrackColor = Color(0xFFA855F7)),
                        modifier = Modifier.weight(1f).height(26.dp)
                    )
                    Text("Bar ${punchInBar + 1}", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary), modifier = Modifier.width(50.dp))
                }
            }

            // Input device selector & latency calibration
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        onClick = { showDeviceMenu = true },
                        shape = RoundedCornerShape(8.dp),
                        color = StudioObsidian,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .border(0.75.dp, StudioBorder, RoundedCornerShape(8.dp))
                            .testTag("input_device_selector")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = selectedInputDevice?.let { "${it.name} (${it.typeLabel})" } ?: "System Default Mic",
                                style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text("Mic ▾", style = MaterialTheme.typography.labelSmall.copy(color = StudioTeal))
                        }
                    }
                    DropdownMenu(
                        expanded = showDeviceMenu,
                        onDismissRequest = { showDeviceMenu = false },
                        containerColor = StudioElevated
                    ) {
                        inputDevices.forEach { dev ->
                            DropdownMenuItem(
                                text = {
                                    Text("${dev.name} (${dev.typeLabel})", color = TextPrimary)
                                },
                                onClick = {
                                    onSelectInputDevice(dev)
                                    showDeviceMenu = false
                                }
                            )
                        }
                    }
                }
                IconButton(onClick = onRefreshDevices, modifier = Modifier.testTag("refresh_mics_button")) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh Input Devices", tint = StudioTeal, modifier = Modifier.size(19.dp))
                }
            }

            // Latency calibration
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Latency", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary), modifier = Modifier.width(56.dp))
                Slider(
                    value = project.inputLatencyMs.toFloat(),
                    onValueChange = { onSetLatencyMs(it.toInt()) },
                    valueRange = -250f..250f,
                    colors = SliderDefaults.colors(thumbColor = StudioTeal, activeTrackColor = StudioTeal),
                    modifier = Modifier.weight(1f).height(24.dp)
                )
                Text("${project.inputLatencyMs} ms", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary), modifier = Modifier.width(54.dp))
            }

            // Honest mic caveat + privacy note
            Text(
                text = "Device microphones vary; use a wired headset or USB audio interface for cleaner capture. Raw recordings stay privately on this device.",
                style = MaterialTheme.typography.bodySmall.copy(color = TextMuted, fontSize = 10.sp)
            )

            if (permissionDeniedNote && !hasMicPermission) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(RecordRed.copy(alpha = 0.14f))
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = RecordRed, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Microphone permission is needed to record vocals. Tap REC TAKE to grant access.",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary)
                    )
                }
            }
        }

        // Vocal Tracks Selector Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "VOCAL TRACKS (${project.vocalTracks.size})",
                style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontWeight = FontWeight.Bold)
            )
            OutlinedButton(
                onClick = { showAddTrackDialog = true },
                modifier = Modifier.height(40.dp).minimumInteractiveComponentSize().testTag("add_vocal_track_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Track", style = MaterialTheme.typography.labelSmall)
            }
        }

        if (project.vocalTracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioPanel)
                    .border(0.75.dp, StudioBorder, RoundedCornerShape(12.dp))
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No vocal tracks yet. Tap Add Track or press REC TAKE to auto-create Lead Vocal 1.",
                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                project.vocalTracks.forEach { vt ->
                    val sel = vt.id == activeTrack?.id
                    val accent = Color(vt.colorHex)
                    val livePeak = vocalTrackPeaks[vt.id] ?: 0f
                    Surface(
                        onClick = { onSelectTrack(vt.id) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (sel) StudioElevated else StudioPanel,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(if (sel) 1.5.dp else 0.75.dp, if (sel) accent else StudioBorder, RoundedCornerShape(10.dp))
                            .testTag("vocal_track_chip_${vt.name.lowercase().replace(' ', '_')}")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(vt.name, style = MaterialTheme.typography.labelMedium.copy(color = accent, fontWeight = FontWeight.Bold))
                            Text(
                                "${vt.role.label} • ${vt.takes.size} takes",
                                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 9.sp)
                            )
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(86.dp)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color(0xFF0A0C10))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(livePeak.coerceIn(0f, 1f))
                                        .height(3.dp)
                                        .background(if (livePeak > 0.9f) RecordRed else PlayGreen)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Selected Vocal Track Controls, Takes, Clips & 12-Module FX Chain
        if (activeTrack != null) {
            val accent = Color(activeTrack.colorHex)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioPanel)
                    .border(0.75.dp, StudioBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(activeTrack.name, style = MaterialTheme.typography.titleSmall.copy(color = accent))
                        Text("Routed to ${activeTrack.bus.label}", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SmallToggleChip("M", activeTrack.muted, RecordRed) { onToggleMute(activeTrack.id) }
                        SmallToggleChip("S", activeTrack.soloed, ElectricAmber) { onToggleSolo(activeTrack.id) }
                        IconButton(onClick = { renameTarget = activeTrack }) {
                            Icon(Icons.Default.Edit, contentDescription = "Rename Track", tint = TextSecondary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onRemoveTrack(activeTrack.id) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Track", tint = RecordRed.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Track Volume & Pan
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Vol", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary), modifier = Modifier.width(34.dp))
                    Slider(
                        value = activeTrack.volume,
                        onValueChange = { onUpdateVolumePan(activeTrack.id, it, null) },
                        valueRange = 0f..1.4f,
                        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                        modifier = Modifier.weight(1f).height(24.dp)
                    )
                    Text("${(activeTrack.volume * 100).toInt()}%", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary), modifier = Modifier.width(42.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Pan", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary), modifier = Modifier.width(34.dp))
                    Slider(
                        value = activeTrack.pan,
                        onValueChange = { onUpdateVolumePan(activeTrack.id, null, it) },
                        valueRange = -1f..1f,
                        colors = SliderDefaults.colors(thumbColor = StudioTeal, activeTrackColor = StudioTeal),
                        modifier = Modifier.weight(1f).height(24.dp)
                    )
                    val panTxt = if (activeTrack.pan < -0.05f) "L${(-activeTrack.pan * 100).toInt()}" else if (activeTrack.pan > 0.05f) "R${(activeTrack.pan * 100).toInt()}" else "C"
                    Text(panTxt, style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary), modifier = Modifier.width(42.dp))
                }
            }

            // Recorded Takes & Comping
            if (activeTrack.takes.isNotEmpty()) {
                Text("TAKES & COMPING (${activeTrack.takes.size})", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontWeight = FontWeight.Bold))
                activeTrack.takes.forEach { take ->
                    val isActive = take.id == activeTrack.activeTakeId
                    TakeRowCard(
                        take = take,
                        accent = accent,
                        isActive = isActive,
                        onActivate = { onSelectActiveTake(activeTrack.id, take.id) },
                        onDelete = { onDeleteTake(activeTrack.id, take.id) }
                    )
                }
            }

            // Non-Destructive Clips Editor
            if (activeTrack.clips.isNotEmpty()) {
                Text("NON-DESTRUCTIVE CLIP EDITOR (${activeTrack.clips.size})", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontWeight = FontWeight.Bold))
                activeTrack.clips.forEach { clip ->
                    val take = activeTrack.takes.find { it.id == clip.takeId }
                    ClipEditorCard(
                        clip = clip,
                        take = take,
                        accent = accent,
                        onUpdate = { onUpdateClip(activeTrack.id, it) },
                        onSplit = { onSplitClip(activeTrack.id, clip.id) },
                        onDuplicate = { onDuplicateClip(activeTrack.id, clip.id) },
                        onDelete = { onDeleteClip(activeTrack.id, clip.id) }
                    )
                }
            }

            // 12-Module Vocal FX Rack + Presets
            VocalFxRackSection(
                track = activeTrack,
                savedPresets = project.savedVocalPresets,
                onUpdateFx = { fx, presetName -> onUpdateFx(activeTrack.id, fx, presetName) },
                onSavePreset = onSavePreset
            )
        }

        Spacer(Modifier.height(16.dp))
    }

    if (showAddTrackDialog) {
        AlertDialog(
            onDismissRequest = { showAddTrackDialog = false },
            containerColor = StudioPanel,
            title = { Text("Add Vocal Track", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    VocalRole.entries.forEach { role ->
                        Surface(
                            onClick = {
                                onAddTrack(role)
                                showAddTrackDialog = false
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = StudioObsidian,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(role.colorHex).copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(role.label, style = MaterialTheme.typography.titleSmall.copy(color = Color(role.colorHex)))
                                Text(
                                    if (role == VocalRole.LEAD) "→ Vocal Bus" else "→ Backing Bus",
                                    style = MaterialTheme.typography.labelSmall.copy(color = TextMuted)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddTrackDialog = false }) { Text("Close") }
            }
        )
    }

    renameTarget?.let { target ->
        var name by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = StudioPanel,
            title = { Text("Rename Track", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricAmber,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenameTrack(target.id, name)
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun TakeRowCard(
    take: VocalTake,
    accent: Color,
    isActive: Boolean,
    onActivate: () -> Unit,
    onDelete: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isActive) StudioElevated else StudioPanel)
            .border(if (isActive) 1.5.dp else 0.75.dp, if (isActive) accent else StudioBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onActivate)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isActive) "★ ${take.name} (Active Comp)" else take.name,
                    style = MaterialTheme.typography.labelMedium.copy(color = if (isActive) accent else TextPrimary, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${"%.1f".format(take.durationMs / 1000f)}s • Peak ${"%.1f".format(take.peakDb)} dB • Noise ${"%.0f".format(take.noiseFloorDb)} dB" +
                        if (take.clippedSamples > 0) " • ${take.clippedSamples} CLIP" else "",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (take.clippedSamples > 0) RecordRed else TextSecondary,
                        fontSize = 10.sp
                    )
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Take", tint = TextMuted, modifier = Modifier.size(18.dp))
            }
        }
        if (take.waveformPeaks.isNotEmpty()) {
            WaveformCanvas(
                peaks = take.waveformPeaks,
                color = if (isActive) accent else TextSecondary,
                modifier = Modifier.fillMaxWidth().height(28.dp)
            )
        }
    }
}

@Composable
private fun ClipEditorCard(
    clip: VocalClip,
    take: VocalTake?,
    accent: Color,
    onUpdate: (VocalClip) -> Unit,
    onSplit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val maxDur = (take?.durationMs ?: 10_000L).coerceAtLeast(500L)
    val effectiveEnd = if (clip.trimEndMs > clip.trimStartMs) clip.trimEndMs else maxDur

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StudioPanel)
            .border(0.75.dp, StudioBorder, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (clip.reversed) "${clip.label} • REV" else clip.label,
                    style = MaterialTheme.typography.labelMedium.copy(color = accent, fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
                val pitchTxt = if (clip.pitchSemitones > 0) "+${clip.pitchSemitones}st" else "${clip.pitchSemitones}st"
                Text(
                    "Bar ${"%.1f".format(clip.startBar + 1f)} • Gain ${(clip.gain * 100).toInt()}% • $pitchTxt • ${"%.2f".format(clip.playbackRate)}x",
                    style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.sp)
                )
            }
            Row {
                IconButton(onClick = onSplit) {
                    Icon(Icons.Default.ContentCut, contentDescription = "Split Clip", tint = StudioTeal, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDuplicate) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate Clip", tint = TextSecondary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Clip", tint = RecordRed.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                }
            }
        }

        if (take != null && take.waveformPeaks.isNotEmpty()) {
            WaveformCanvas(
                peaks = if (clip.reversed) take.waveformPeaks.asReversed() else take.waveformPeaks,
                color = accent.copy(alpha = 0.8f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF0A0C10))
            )
        }

        ClipParamRow("Start Bar", clip.startBar, 0f..32f, "${"%.1f".format(clip.startBar + 1f)}") {
            onUpdate(clip.copy(startBar = it))
        }
        ClipParamRow("Trim In", clip.trimStartMs.toFloat(), 0f..(effectiveEnd - 150L).coerceAtLeast(100L).toFloat(), "${clip.trimStartMs} ms") {
            onUpdate(clip.copy(trimStartMs = it.toLong()))
        }
        ClipParamRow("Trim Out", effectiveEnd.toFloat(), (clip.trimStartMs + 150L).coerceAtMost(maxDur).toFloat()..maxDur.toFloat(), "$effectiveEnd ms") {
            onUpdate(clip.copy(trimEndMs = it.toLong()))
        }
        ClipParamRow("Fade In", clip.fadeInMs.toFloat(), 0f..1000f, "${clip.fadeInMs} ms") {
            onUpdate(clip.copy(fadeInMs = it.toLong()))
        }
        ClipParamRow("Fade Out", clip.fadeOutMs.toFloat(), 0f..1000f, "${clip.fadeOutMs} ms") {
            onUpdate(clip.copy(fadeOutMs = it.toLong()))
        }
        ClipParamRow("Gain", clip.gain, 0.2f..2.0f, "${(clip.gain * 100).toInt()}%") {
            onUpdate(clip.copy(gain = it))
        }
        ClipParamRow("Align", clip.offsetMs.toFloat(), -300f..300f, "${clip.offsetMs} ms") {
            onUpdate(clip.copy(offsetMs = it.toLong()))
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SmallToggleChip(
                label = if (clip.reversed) "⇄ Reversed" else "⇄ Reverse",
                active = clip.reversed,
                accent = ElectricAmber,
                onClick = { onUpdate(clip.copy(reversed = !clip.reversed)) }
            )
            Text(
                text = "Non-destructive clip audio DSP",
                style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.sp)
            )
        }
        ClipParamRow("Pitch", clip.pitchSemitones.toFloat(), -12f..12f, if (clip.pitchSemitones > 0) "+${clip.pitchSemitones} st" else "${clip.pitchSemitones} st") {
            onUpdate(clip.copy(pitchSemitones = it.toInt()))
        }
        ClipParamRow("Speed", clip.playbackRate, 0.5f..2.0f, "${"%.2f".format(clip.playbackRate)}x") {
            onUpdate(clip.copy(playbackRate = it))
        }
    }
}

@Composable
private fun ClipParamRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    readout: String,
    onChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp), modifier = Modifier.width(56.dp))
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = StudioTeal, activeTrackColor = StudioTeal),
            modifier = Modifier.weight(1f).height(22.dp)
        )
        Text(readout, style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontSize = 10.sp), modifier = Modifier.width(52.dp))
    }
}

@Composable
private fun WaveformCanvas(peaks: List<Float>, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        if (peaks.isEmpty()) return@Canvas
        val midY = size.height / 2f
        val stepX = size.width / peaks.size.coerceAtLeast(1)
        peaks.forEachIndexed { idx, p ->
            val h = (p.coerceIn(0f, 1f) * midY * 0.92f).coerceAtLeast(1.5f)
            val x = idx * stepX + stepX * 0.5f
            drawLine(
                color = color,
                start = Offset(x, midY - h),
                end = Offset(x, midY + h),
                strokeWidth = (stepX * 0.62f).coerceIn(1.5f, 4f),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun SmallToggleChip(label: String, active: Boolean, accent: Color, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (active) accent.copy(alpha = 0.22f) else StudioObsidian,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .border(1.dp, if (active) accent else StudioBorder, RoundedCornerShape(8.dp))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (active) accent else TextSecondary,
                fontWeight = FontWeight.Bold
            ),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
        )
    }
}

private fun formatElapsed(ms: Long): String {
    val totalSec = ms / 1000L
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%02d:%02d".format(min, sec)
}
