package com.example

import android.Manifest
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.configureAppCheck
import com.example.data.model.StudioTab
import com.example.ui.components.StudioBottomBar
import com.example.ui.components.StudioNavRail
import com.example.ui.components.TransportBar
import com.example.ui.screens.ChannelRackScreen
import com.example.ui.screens.ChizAiSheet
import com.example.ui.screens.ChizAiSidePanel
import com.example.ui.screens.EffectsScreen
import com.example.ui.screens.ExportSheet
import com.example.ui.screens.InstrumentsScreen
import com.example.ui.screens.MasteringScreen
import com.example.ui.screens.MixerScreen
import com.example.ui.screens.PianoRollScreen
import com.example.ui.screens.PlaylistScreen
import com.example.ui.screens.ProjectsSheet
import com.example.ui.screens.SoundBrowserScreen
import com.example.ui.screens.VocalStudioScreen
import com.example.ui.theme.CmStudioTheme
import com.example.ui.theme.RecordRed
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioElevated
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioTeal
import com.example.ui.theme.TextPrimary
import com.example.viewmodel.StudioViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Reinforce landscape-first studio orientation without recreating on sensor flips
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        // Step 1: Configure Firebase App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)

        // Step 2: Enable edge-to-edge full-bleed mobile studio layout
        enableEdgeToEdge()

        setContent {
            CmStudioTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = StudioObsidian
                ) {
                    CmStudioApp()
                }
            }
        }
    }
}

@Composable
fun CmStudioApp(vm: StudioViewModel = viewModel()) {
    val project by vm.project.collectAsStateWithLifecycle()
    val transport by vm.transport.collectAsStateWithLifecycle()
    val activeTab by vm.activeTab.collectAsStateWithLifecycle()
    val selectedChannelId by vm.selectedChannelId.collectAsStateWithLifecycle()
    val isRecording by vm.isRecording.collectAsStateWithLifecycle()
    val loopSongMode by vm.loopSongMode.collectAsStateWithLifecycle()
    val metronomeEnabled by vm.metronomeEnabled.collectAsStateWithLifecycle()
    val canUndo by vm.canUndo.collectAsStateWithLifecycle()
    val canRedo by vm.canRedo.collectAsStateWithLifecycle()
    val statusBanner by vm.statusBanner.collectAsStateWithLifecycle()
    val aiState by vm.chizAiState.collectAsStateWithLifecycle()
    val savedProjects by vm.savedProjects.collectAsStateWithLifecycle()
    val exportState by vm.exportState.collectAsStateWithLifecycle()
    val referenceState by vm.referenceState.collectAsStateWithLifecycle()
    val selectedVocalTrackId by vm.selectedVocalTrackId.collectAsStateWithLifecycle()
    val recorderMeter by vm.recorderMeter.collectAsStateWithLifecycle()
    val inputDevices by vm.inputDevices.collectAsStateWithLifecycle()
    val selectedInputDevice by vm.selectedInputDevice.collectAsStateWithLifecycle()
    val recordStereo by vm.recordStereo.collectAsStateWithLifecycle()
    val countInEnabled by vm.countInEnabled.collectAsStateWithLifecycle()
    val punchInEnabled by vm.punchInEnabled.collectAsStateWithLifecycle()
    val punchInBar by vm.punchInBar.collectAsStateWithLifecycle()
    val mixAnalysis by vm.mixAnalysis.collectAsStateWithLifecycle()
    val isAnalyzingMix by vm.isAnalyzingMix.collectAsStateWithLifecycle()

    var showChizAi by remember { mutableStateOf(false) }
    var showProjects by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val mainMicLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        vm.toggleUnifiedRecord(hasMicPermission = granted)
    }

    val handleMainRecord: () -> Unit = {
        val activeRec = isRecording || recorderMeter.isRecording || recorderMeter.countInBeatsLeft > 0
        if (activeRec) {
            vm.toggleUnifiedRecord(hasMicPermission = true)
        } else {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
                vm.toggleUnifiedRecord(hasMicPermission = true)
            } else {
                mainMicLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    // Return to Playlist Arrangement when pressing system back from secondary studio views
    BackHandler(enabled = activeTab != StudioTab.SONG && !showChizAi && !showProjects && !showExport) {
        vm.selectTab(StudioTab.SONG)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val isWide = maxWidth >= maxHeight || maxWidth >= 560.dp

        Column(modifier = Modifier.fillMaxSize()) {
            TransportBar(
                project = project,
                transport = transport,
                isRecording = isRecording || recorderMeter.isRecording,
                isMicRecording = recorderMeter.isRecording || recorderMeter.countInBeatsLeft > 0,
                loopSongMode = loopSongMode,
                metronomeEnabled = metronomeEnabled,
                canUndo = canUndo,
                canRedo = canRedo,
                activeTab = activeTab,
                showCompactShortcuts = !isWide,
                compactLandscape = isWide,
                onSelectTab = vm::selectTab,
                onRewind = { vm.rewindBars(2) },
                onPlayPause = vm::togglePlayPause,
                onFastForward = { vm.fastForwardBars(2) },
                onStop = vm::stopPlayback,
                onRecord = handleMainRecord,
                onToggleLoopMode = vm::toggleLoopMode,
                onToggleMetronome = vm::toggleMetronome,
                onBpmChange = vm::setBpm,
                onCycleTimeSig = vm::cycleTimeSignature,
                onUndo = vm::undo,
                onRedo = vm::redo,
                onOpenChizAi = { showChizAi = true },
                onOpenProjects = { showProjects = true },
                onOpenExport = { showExport = true },
                onSave = vm::saveProjectNow
            )

            Box(modifier = Modifier.weight(1f)) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (isWide) {
                        StudioNavRail(
                            activeTab = activeTab,
                            onSelectTab = vm::selectTab
                        )
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        when (activeTab) {
                            StudioTab.RACK -> ChannelRackScreen(
                                project = project,
                                transport = transport,
                                selectedChannelId = selectedChannelId,
                                onSelectChannel = vm::selectChannel,
                                onOpenPianoRollFor = { chId ->
                                    vm.selectChannel(chId)
                                    vm.selectTab(StudioTab.KEYS)
                                },
                                onPreviewChannel = { vm.previewChannel(it) },
                                onToggleStep = vm::toggleStep,
                                onToggleMute = vm::toggleChannelMute,
                                onToggleSolo = vm::toggleChannelSolo,
                                onAddChannel = vm::addChannel,
                                onRemoveChannel = vm::removeChannel,
                                onClearChannel = vm::clearActiveChannelPattern,
                                onSelectPattern = vm::selectPattern,
                                onAddPattern = vm::addPattern,
                                onDuplicatePattern = vm::duplicateActivePattern,
                                onVariatePattern = vm::variatePattern,
                                onSwingChange = vm::setPatternSwing,
                                onSetPatternLength = vm::setActivePatternLength,
                                onSetStepVelocity = vm::setStepVelocity,
                                onUpdateChannelVolPan = { id, v, p ->
                                    project.channels.find { it.id == id }?.let {
                                        vm.updateChannelFx(id, it.fx.copy(volume = v, pan = p))
                                    }
                                },
                                onOpenSounds = { vm.selectTab(StudioTab.SOUNDS) },
                                onOpenChizAi = { showChizAi = true }
                            )
                            StudioTab.KEYS -> PianoRollScreen(
                                project = project,
                                transport = transport,
                                selectedChannelId = selectedChannelId,
                                onSelectChannel = vm::selectChannel,
                                onPreviewNote = { ch, pitch -> vm.previewChannel(ch, pitch) },
                                onToggleNote = { chId, pitch, start, dur -> vm.addOrToggleNote(chId, pitch, start, dur) },
                                onStampChord = vm::stampChord,
                                onQuantize = vm::quantizeChannelNotes,
                                onDetectScale = vm::detectProjectScale,
                                onChangeKeyScale = vm::setKeyAndScale,
                                onResizeNote = vm::resizeLastNote,
                                onMoveNote = vm::moveMidiNote,
                                onDuplicateNote = vm::duplicateMidiNote,
                                onSetNoteVelocity = vm::setNoteVelocity,
                                onClearNotes = vm::clearActiveChannelPattern,
                                onAddInstrument = { vm.selectTab(StudioTab.SOUNDS) },
                                onOpenChizAi = { showChizAi = true }
                            )
                            StudioTab.VOCAL -> VocalStudioScreen(
                                project = project,
                                selectedTrackId = selectedVocalTrackId,
                                meter = recorderMeter,
                                inputDevices = inputDevices,
                                selectedInputDevice = selectedInputDevice,
                                recordStereo = recordStereo,
                                countInEnabled = countInEnabled,
                                punchInEnabled = punchInEnabled,
                                punchInBar = punchInBar,
                                vocalTrackPeaks = transport.vocalTrackPeaks,
                                onSelectTrack = vm::selectVocalTrack,
                                onAddTrack = { vm.addVocalTrack(it) },
                                onRenameTrack = vm::renameVocalTrack,
                                onRemoveTrack = vm::removeVocalTrack,
                                onToggleMute = vm::toggleVocalMute,
                                onToggleSolo = vm::toggleVocalSolo,
                                onUpdateVolumePan = vm::updateVocalTrackVolumePan,
                                onStartRecording = vm::startVocalRecording,
                                onStopRecording = vm::stopVocalRecording,
                                onRefreshDevices = vm::refreshInputDevices,
                                onSelectInputDevice = vm::selectInputDevice,
                                onToggleStereo = vm::toggleRecordStereo,
                                onToggleCountIn = vm::toggleCountIn,
                                onTogglePunchIn = vm::togglePunchIn,
                                onSetPunchInBar = vm::setPunchInBar,
                                onSetLatencyMs = vm::setInputLatencyMs,
                                onSelectActiveTake = vm::selectActiveTake,
                                onDeleteTake = vm::deleteVocalTake,
                                onUpdateClip = vm::updateVocalClip,
                                onSplitClip = vm::splitVocalClipAtMidpoint,
                                onDuplicateClip = vm::duplicateVocalClip,
                                onDeleteClip = vm::deleteVocalClip,
                                onUpdateFx = vm::updateVocalFx,
                                onSavePreset = vm::saveCustomVocalPreset,
                                onOpenChizAi = { showChizAi = true }
                            )
                            StudioTab.SONG -> PlaylistScreen(
                                project = project,
                                transport = transport,
                                loopSongMode = loopSongMode,
                                onToggleSongMode = vm::toggleLoopMode,
                                onSeekToBar = vm::seekToBar,
                                onSetLoopRegion = vm::setLoopRegion,
                                onAddClip = vm::addPlaylistClip,
                                onMoveOrResizeClip = vm::moveOrResizeClip,
                                onMoveClipToTrack = vm::moveClipToTrack,
                                onSplitClip = vm::splitPlaylistClip,
                                onDuplicateClip = vm::duplicateClip,
                                onCopyClip = vm::copyPlaylistClip,
                                onPasteClip = vm::pastePlaylistClip,
                                onRemoveClip = vm::removeClip,
                                onToggleTrackMute = vm::toggleTrackMute,
                                onToggleTrackSolo = vm::toggleTrackSolo,
                                onRenameTrack = vm::renamePlaylistTrack,
                                onSetTrackVolume = vm::setPlaylistTrackVolume,
                                onSetTrackPan = vm::setPlaylistTrackPan,
                                onRemoveTrack = vm::removePlaylistTrack,
                                onAddTrack = vm::addPlaylistTrack,
                                onAutoArrange = vm::autoArrangeSong,
                                onOpenVocalStudio = { vm.selectTab(StudioTab.VOCAL) },
                                onOpenRack = { vm.selectTab(StudioTab.RACK) },
                                onOpenSounds = { vm.selectTab(StudioTab.SOUNDS) },
                                onOpenChizAi = { showChizAi = true }
                            )
                            StudioTab.MIX -> MixerScreen(
                                project = project,
                                transport = transport,
                                selectedChannelId = selectedChannelId,
                                onSelectChannel = vm::selectChannel,
                                onUpdateChannelFx = vm::updateChannelFx,
                                onUpdateSynthParams = vm::updateChannelSynthParams,
                                onToggleMute = vm::toggleChannelMute,
                                onToggleSolo = vm::toggleChannelSolo,
                                onUpdateMasterFx = vm::updateMasterFx,
                                onUpdateBus = vm::updateBusSettings,
                                onUpdateVocalVolume = { id, vol -> vm.updateVocalTrackVolumePan(id, volume = vol) },
                                onToggleVocalMute = vm::toggleVocalMute,
                                onToggleVocalSolo = vm::toggleVocalSolo,
                                onOpenVocalStudio = { vm.selectTab(StudioTab.VOCAL) },
                                onOpenEffectsRack = { vm.selectTab(StudioTab.EFFECTS) },
                                onAnalyzeMix = {
                                    vm.analyzeCurrentSong()
                                    vm.selectTab(StudioTab.MASTER)
                                },
                                onOpenChizAi = { showChizAi = true }
                            )
                            StudioTab.INSTRUMENTS -> InstrumentsScreen(
                                project = project,
                                selectedChannelId = selectedChannelId,
                                onSelectChannel = vm::selectChannel,
                                onPreviewChannel = { ch, pitch, vel -> vm.previewChannel(ch, pitch, vel) },
                                onTriggerDrumPad = vm::triggerDrumPad,
                                onUpdateSynthParams = vm::updateChannelSynthParams,
                                onUpdateChannelFx = vm::updateChannelFx,
                                onReplaceInstrument = vm::replaceSelectedChannelInstrument,
                                onAddChannel = vm::addChannel,
                                onOpenPianoRoll = { vm.selectTab(StudioTab.KEYS) },
                                onOpenEffectsRack = { vm.selectTab(StudioTab.EFFECTS) }
                            )
                            StudioTab.EFFECTS -> EffectsScreen(
                                project = project,
                                selectedChannelId = selectedChannelId,
                                selectedVocalTrackId = selectedVocalTrackId,
                                onSelectChannel = vm::selectChannel,
                                onSelectVocalTrack = vm::selectVocalTrack,
                                onUpdateChannelFx = vm::updateChannelFx,
                                onUpdateMasterFx = vm::updateMasterFx,
                                onUpdateVocalFx = vm::updateVocalFx,
                                onSaveVocalPreset = vm::saveCustomVocalPreset,
                                onUpdateMastering = vm::updateMastering,
                                onToggleMasterAB = vm::toggleMasterAB,
                                onOpenVocalStudio = { vm.selectTab(StudioTab.VOCAL) },
                                onOpenMasteringSuite = { vm.selectTab(StudioTab.MASTER) }
                            )
                            StudioTab.MASTER -> MasteringScreen(
                                project = project,
                                transport = transport,
                                analysis = mixAnalysis,
                                isAnalyzing = isAnalyzingMix,
                                onUpdateMastering = vm::updateMastering,
                                onToggleAB = vm::toggleMasterAB,
                                onAnalyzeSong = vm::analyzeCurrentSong,
                                onAiMixAndMaster = {
                                    vm.runAiMixAndMasterOffline()
                                    showChizAi = true
                                },
                                onExportMaster = { showExport = true }
                            )
                            StudioTab.SOUNDS -> SoundBrowserScreen(
                                project = project,
                                referenceState = referenceState,
                                onAudition = vm::auditionInstrument,
                                onAddChannel = { type ->
                                    vm.addChannel(type)
                                    vm.selectTab(StudioTab.RACK)
                                },
                                onReplaceSelected = vm::replaceSelectedChannelInstrument,
                                onToggleFavorite = vm::toggleFavoriteSound,
                                onLoadPreset = { preset ->
                                    vm.createNewProject(preset, "${preset.title} Session")
                                    vm.selectTab(StudioTab.RACK)
                                },
                                onAnalyzeReference = vm::analyzeReferenceAudio,
                                onApplyReferenceBpm = vm::applyReferenceTempo,
                                onImportSample = vm::importUserSampleFromUri,
                                onOpenVocalStudio = { vm.selectTab(StudioTab.VOCAL) },
                                onOpenEffects = { vm.selectTab(StudioTab.EFFECTS) }
                            )
                        }
                    }
                    // Non-obstructing docked CHIZ AI panel in landscape
                    AnimatedVisibility(
                        visible = showChizAi && isWide,
                        enter = slideInHorizontally { it } + fadeIn(),
                        exit = slideOutHorizontally { it } + fadeOut()
                    ) {
                        ChizAiSidePanel(
                            project = project,
                            aiState = aiState,
                            onAskAi = vm::askChizAi,
                            onRunOfflineAction = vm::runOfflineAction,
                            onPreviewProposal = vm::previewProposedAiProject,
                            onAcceptProposal = { prop ->
                                vm.acceptAiProposal(prop)
                                showChizAi = false
                            },
                            onRejectProposal = vm::rejectAiProposal,
                            onClearError = vm::clearChizAiError,
                            onDismiss = { showChizAi = false }
                        )
                    }
                }

                // Live cross-tab microphone recording status strip
                androidx.compose.animation.AnimatedVisibility(
                    visible = (recorderMeter.isRecording || recorderMeter.countInBeatsLeft > 0) && activeTab != StudioTab.VOCAL,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 8.dp, end = 12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = StudioElevated,
                        shadowElevation = 6.dp,
                        border = androidx.compose.foundation.BorderStroke(1.dp, RecordRed)
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(RecordRed))
                            val sec = (recorderMeter.elapsedMs / 1000L)
                            val label = if (recorderMeter.countInBeatsLeft > 0) {
                                "COUNT-IN ${recorderMeter.countInBeatsLeft}"
                            } else {
                                "REC %02d:%02d • %d dB".format(sec / 60L, sec % 60L, recorderMeter.inputPeakDb.toInt())
                            }
                            Text(label, style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold))
                            TextButton(onClick = vm::stopVocalRecording) {
                                Text("STOP", style = MaterialTheme.typography.labelSmall.copy(color = RecordRed, fontWeight = FontWeight.Bold))
                            }
                        }
                    }
                }

                // Subtle floating toast feedback pill
                androidx.compose.animation.AnimatedVisibility(
                    visible = statusBanner != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = StudioElevated,
                        shadowElevation = 6.dp,
                        border = androidx.compose.foundation.BorderStroke(1.dp, StudioTeal.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = statusBanner.orEmpty(),
                            style = MaterialTheme.typography.labelSmall.copy(color = StudioTeal),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            if (!isWide) {
                StudioBottomBar(
                    activeTab = activeTab,
                    onSelectTab = vm::selectTab
                )
            }
        }

        if (showChizAi && !isWide) {
            ChizAiSheet(
                project = project,
                aiState = aiState,
                onAskAi = vm::askChizAi,
                onRunOfflineAction = vm::runOfflineAction,
                onPreviewProposal = vm::previewProposedAiProject,
                onAcceptProposal = { prop ->
                    vm.acceptAiProposal(prop)
                    showChizAi = false
                },
                onRejectProposal = vm::rejectAiProposal,
                onClearError = vm::clearChizAiError,
                onDismiss = { showChizAi = false }
            )
        }
    }

    if (showProjects) {
        ProjectsSheet(
            currentProject = project,
            projects = savedProjects,
            onCreateEmpty = vm::createEmptyProject,
            onCreateNew = vm::createNewProject,
            onOpenProject = vm::openProject,
            onDuplicateProject = vm::duplicateProject,
            onRenameCurrent = vm::renameCurrentProject,
            onDeleteProject = vm::deleteProject,
            onImportJson = vm::importProjectJson,
            onDismiss = { showProjects = false }
        )
    }

    if (showExport) {
        ExportSheet(
            project = project,
            exportState = exportState,
            onExportToUri = vm::exportProjectToUri,
            onResetState = vm::resetExportState,
            onDismiss = { showExport = false }
        )
    }
}
