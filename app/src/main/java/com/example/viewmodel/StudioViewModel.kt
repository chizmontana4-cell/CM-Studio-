package com.example.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiProposal
import com.example.ai.ChizAiService
import com.example.ai.ChizAiUiState
import com.example.ai.OfflineAction
import com.example.audio.AudioExporter
import com.example.audio.AudioInputDevice
import com.example.audio.ExportFormat
import com.example.audio.ExportScope
import com.example.audio.MixAnalysisEngine
import com.example.audio.MixAnalysisReport
import com.example.audio.RealTimeAudioEngine
import com.example.audio.RecordingMeterState
import com.example.audio.ReferenceAnalysisResult
import com.example.audio.ReferenceAudioAnalyzer
import com.example.audio.TransportSnapshot
import com.example.audio.VocalRecorder
import com.example.data.db.CmStudioDatabase
import com.example.data.db.ProjectRepository
import com.example.data.db.ProjectSummary
import com.example.data.model.BusSettings
import com.example.data.model.Channel
import com.example.data.model.ChannelFx
import com.example.data.model.DawJsonCodec
import com.example.data.model.DawProject
import com.example.data.model.GenrePreset
import com.example.data.model.GenrePresets
import com.example.data.model.InstrumentType
import com.example.data.model.LocalCompositionEngine
import com.example.data.model.MasterFx
import com.example.data.model.MasteringSettings
import com.example.data.model.MidiNote
import com.example.data.model.MixBusType
import com.example.data.model.MusicTheory
import com.example.data.model.Pattern
import com.example.data.model.PlaylistClip
import com.example.data.model.PlaylistTrack
import com.example.data.model.SavedVocalPreset
import com.example.data.model.ScaleType
import com.example.data.model.SongSection
import com.example.data.model.StepEvent
import com.example.data.model.StudioTab
import com.example.data.model.VocalClip
import com.example.data.model.VocalFxChain
import com.example.data.model.VocalRole
import com.example.data.model.VocalTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

private const val TAG = "StudioViewModel"

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Rendering(val progress: Float, val format: ExportFormat) : ExportUiState
    data class Done(val format: ExportFormat, val scope: ExportScope, val bytesWritten: Long) : ExportUiState
    data class Error(val message: String) : ExportUiState
}

sealed interface ReferenceUiState {
    data object Idle : ReferenceUiState
    data object Analyzing : ReferenceUiState
    data class Ready(val result: ReferenceAnalysisResult) : ReferenceUiState
    data class Error(val message: String) : ReferenceUiState
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ProjectRepository(CmStudioDatabase.getInstance(application).projectDao())
    private val audioEngine = RealTimeAudioEngine()
    private val vocalRecorder = VocalRecorder(application)
    private val chizAiService = ChizAiService()

    val savedProjects: StateFlow<List<ProjectSummary>> = repository.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val transport: StateFlow<TransportSnapshot> = audioEngine.transportState
    val recorderMeter: StateFlow<RecordingMeterState> = vocalRecorder.meter

    private val _project = MutableStateFlow(GenrePresets.createEmptyProject("My First Project"))
    val project: StateFlow<DawProject> = _project.asStateFlow()

    private val _activeTab = MutableStateFlow(StudioTab.SONG)
    val activeTab: StateFlow<StudioTab> = _activeTab.asStateFlow()

    private val _selectedChannelId = MutableStateFlow<String?>(null)
    val selectedChannelId: StateFlow<String?> = _selectedChannelId.asStateFlow()

    private val _selectedVocalTrackId = MutableStateFlow<String?>(null)
    val selectedVocalTrackId: StateFlow<String?> = _selectedVocalTrackId.asStateFlow()

    private val _inputDevices = MutableStateFlow<List<AudioInputDevice>>(emptyList())
    val inputDevices: StateFlow<List<AudioInputDevice>> = _inputDevices.asStateFlow()

    private val _selectedInputDevice = MutableStateFlow<AudioInputDevice?>(null)
    val selectedInputDevice: StateFlow<AudioInputDevice?> = _selectedInputDevice.asStateFlow()

    private val _recordStereo = MutableStateFlow(false)
    val recordStereo: StateFlow<Boolean> = _recordStereo.asStateFlow()

    private val _countInEnabled = MutableStateFlow(true)
    val countInEnabled: StateFlow<Boolean> = _countInEnabled.asStateFlow()

    private val _punchInEnabled = MutableStateFlow(false)
    val punchInEnabled: StateFlow<Boolean> = _punchInEnabled.asStateFlow()

    private val _punchInBar = MutableStateFlow(0)
    val punchInBar: StateFlow<Int> = _punchInBar.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _loopSongMode = MutableStateFlow(false)
    val loopSongMode: StateFlow<Boolean> = _loopSongMode.asStateFlow()

    private val _metronomeEnabled = MutableStateFlow(false)
    val metronomeEnabled: StateFlow<Boolean> = _metronomeEnabled.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _chizAiState = MutableStateFlow<ChizAiUiState>(ChizAiUiState.Idle)
    val chizAiState: StateFlow<ChizAiUiState> = _chizAiState.asStateFlow()

    private val _exportState = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
    val exportState: StateFlow<ExportUiState> = _exportState.asStateFlow()

    private val _referenceState = MutableStateFlow<ReferenceUiState>(ReferenceUiState.Idle)
    val referenceState: StateFlow<ReferenceUiState> = _referenceState.asStateFlow()

    private val _mixAnalysis = MutableStateFlow<MixAnalysisReport?>(null)
    val mixAnalysis: StateFlow<MixAnalysisReport?> = _mixAnalysis.asStateFlow()

    private val _isAnalyzingMix = MutableStateFlow(false)
    val isAnalyzingMix: StateFlow<Boolean> = _isAnalyzingMix.asStateFlow()

    private val undoStack = ArrayDeque<DawProject>()
    private val redoStack = ArrayDeque<DawProject>()
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()
    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private var autosaveJob: Job? = null
    private var prePreviewProject: DawProject? = null
    private var activeRecordingJob: Job? = null

    init {
        refreshInputDevices()
        viewModelScope.launch {
            val loaded = repository.loadOrCreateEmpty()
            setProjectDirect(loaded, fullReset = true)
        }
    }

    private fun setProjectDirect(p: DawProject, fullReset: Boolean = false) {
        _project.value = p
        if (fullReset) {
            audioEngine.resetForNewProject(p)
            _loopSongMode.value = false
            _isRecording.value = false
            _mixAnalysis.value = null
            _chizAiState.value = ChizAiUiState.Idle
            _selectedChannelId.value = p.channels.firstOrNull { !it.instrumentType.isDrum }?.id
                ?: p.channels.firstOrNull()?.id
            _selectedVocalTrackId.value = p.vocalTracks.firstOrNull()?.id
        } else {
            audioEngine.updateProject(p)
            if (_selectedChannelId.value == null || p.channels.none { it.id == _selectedChannelId.value }) {
                _selectedChannelId.value = p.channels.firstOrNull { !it.instrumentType.isDrum }?.id
                    ?: p.channels.firstOrNull()?.id
            }
            if (_selectedVocalTrackId.value == null || p.vocalTracks.none { it.id == _selectedVocalTrackId.value }) {
                _selectedVocalTrackId.value = p.vocalTracks.firstOrNull()?.id
            }
        }
        p.vocalTracks.flatMap { it.takes }.forEach { audioEngine.preloadTake(it.filePath) }
    }

    private fun commitEdit(transform: (DawProject) -> DawProject, recordUndo: Boolean = true) {
        val current = _project.value
        val updated = transform(current).copy(updatedAt = System.currentTimeMillis())
        if (updated == current) return
        if (recordUndo) {
            if (undoStack.size >= 40) undoStack.removeFirst()
            undoStack.addLast(current)
            redoStack.clear()
            updateUndoFlags()
        }
        _project.value = updated
        audioEngine.updateProject(updated)
        scheduleAutosave()
    }

    private fun updateUndoFlags() {
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
    }

    private fun scheduleAutosave() {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(1800)
            repository.saveProject(_project.value, isAutosave = true)
        }
    }

    fun showToast(msg: String) {
        _statusBanner.value = msg
        viewModelScope.launch {
            delay(2800)
            if (_statusBanner.value == msg) _statusBanner.value = null
        }
    }

    fun selectTab(tab: StudioTab) { _activeTab.value = tab }
    fun selectChannel(channelId: String) { _selectedChannelId.value = channelId }
    fun selectVocalTrack(trackId: String) { _selectedVocalTrackId.value = trackId }

    // --- Transport ---
    fun togglePlayPause() {
        if (transport.value.isPlaying) audioEngine.pause()
        else { audioEngine.updateProject(_project.value); audioEngine.play() }
    }

    fun stopPlayback() {
        if (recorderMeter.value.isRecording || recorderMeter.value.countInBeatsLeft > 0) stopVocalRecording()
        audioEngine.stop()
        _isRecording.value = false
    }

    fun toggleRecord() {
        toggleUnifiedRecord(hasMicPermission = false)
    }

    /**
     * Unified recording workflow shared between the main studio Record button and Vocal Studio:
     * captures real PCM WAV microphone audio when permitted AND arms MIDI/drum pad overdub.
     */
    fun toggleUnifiedRecord(hasMicPermission: Boolean) {
        val activelyRecording = _isRecording.value ||
            recorderMeter.value.isRecording ||
            recorderMeter.value.countInBeatsLeft > 0
        if (activelyRecording) {
            if (recorderMeter.value.isRecording || recorderMeter.value.countInBeatsLeft > 0) {
                stopVocalRecording()
            }
            _isRecording.value = false
            showToast("Recording stopped")
            return
        }

        _isRecording.value = true
        if (hasMicPermission) {
            startVocalRecording()
            showToast("Recording audio & MIDI armed")
        } else {
            if (!transport.value.isPlaying) {
                audioEngine.updateProject(_project.value)
                audioEngine.play()
            }
            showToast("MIDI overdub armed — grant mic access to record vocals")
        }
    }

    fun rewindBars(deltaBars: Int = 2) {
        val target = computeRewindBar(transport.value.currentBar, deltaBars)
        audioEngine.setLoopSongMode(true)
        _loopSongMode.value = true
        audioEngine.seekToBar(target)
    }

    fun fastForwardBars(deltaBars: Int = 2) {
        val maxBar = (_project.value.totalBars + 4).coerceAtLeast(16)
        val target = computeFastForwardBar(transport.value.currentBar, deltaBars, maxBar)
        audioEngine.setLoopSongMode(true)
        _loopSongMode.value = true
        audioEngine.seekToBar(target)
    }

    fun toggleLoopMode() {
        _loopSongMode.value = !_loopSongMode.value
        audioEngine.setLoopSongMode(_loopSongMode.value)
        showToast(if (_loopSongMode.value) "Song Arrangement Loop" else "Pattern Loop")
    }

    fun toggleMetronome() {
        _metronomeEnabled.value = !_metronomeEnabled.value
        audioEngine.setMetronome(_metronomeEnabled.value)
    }

    fun setBpm(bpm: Int) { commitEdit({ it.copy(bpm = bpm.coerceIn(55, 200)) }) }
    fun cycleTimeSignature() { commitEdit({ it.copy(timeSignatureNum = when (it.timeSignatureNum) { 4 -> 3; 3 -> 6; else -> 4 }) }) }
    fun setKeyAndScale(rootKey: String, scale: ScaleType) { commitEdit({ it.copy(rootKey = rootKey, scale = scale) }) }
    fun setInputLatencyMs(ms: Int) { commitEdit({ it.copy(inputLatencyMs = ms.coerceIn(-250, 250)) }, recordUndo = false) }
    fun seekToBar(bar: Int) {
        audioEngine.setLoopSongMode(true)
        _loopSongMode.value = true
        audioEngine.seekToBar(bar.coerceAtLeast(0))
        showToast("Playhead moved to Bar ${bar + 1}")
    }
    fun setLoopRegion(enabled: Boolean, startBar: Int, endBar: Int) {
        val s = startBar.coerceIn(0, 60)
        val e = endBar.coerceIn(s + 1, 64)
        commitEdit({ it.copy(loopEnabled = enabled, loopStartBar = s, loopEndBar = e) }, recordUndo = false)
        if (enabled) {
            audioEngine.setLoopSongMode(true)
            _loopSongMode.value = true
        }
    }

    fun detectProjectScale() {
        val pat = _project.value.activePattern ?: return
        val (root, scale) = MusicTheory.detectScale(pat.notesByChannel.values.flatten())
        setKeyAndScale(root, scale)
        showToast("Detected key: $root ${scale.label}")
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val prev = undoStack.removeLast()
        redoStack.addLast(_project.value)
        updateUndoFlags()
        _project.value = prev
        audioEngine.updateProject(prev)
        scheduleAutosave()
        showToast("Undid last edit")
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val next = redoStack.removeLast()
        undoStack.addLast(_project.value)
        updateUndoFlags()
        _project.value = next
        audioEngine.updateProject(next)
        scheduleAutosave()
        showToast("Redid edit")
    }

    // --- Multitrack Vocal Recording ---
    fun refreshInputDevices() {
        val devs = vocalRecorder.listInputDevices()
        _inputDevices.value = devs
        if (_selectedInputDevice.value == null) _selectedInputDevice.value = devs.firstOrNull()
    }

    fun selectInputDevice(device: AudioInputDevice) { _selectedInputDevice.value = device }
    fun toggleRecordStereo() { _recordStereo.value = !_recordStereo.value }
    fun toggleCountIn() { _countInEnabled.value = !_countInEnabled.value }
    fun togglePunchIn() { _punchInEnabled.value = !_punchInEnabled.value }
    fun setPunchInBar(bar: Int) { _punchInBar.value = bar.coerceIn(0, 60) }

    fun addVocalTrack(role: VocalRole, customName: String? = null) {
        val count = _project.value.vocalTracks.count { it.role == role } + 1
        val track = VocalTrack(
            name = customName?.takeIf { it.isNotBlank() } ?: "${role.label} $count",
            role = role
        )
        commitEdit({ it.copy(vocalTracks = it.vocalTracks + track) })
        _selectedVocalTrackId.value = track.id
        showToast("Added ${track.name}")
    }

    fun renameVocalTrack(trackId: String, newName: String) {
        val trimmed = newName.trim().ifBlank { return }
        commitEdit({ p -> p.copy(vocalTracks = p.vocalTracks.map { if (it.id == trackId) it.copy(name = trimmed) else it }) })
    }

    fun removeVocalTrack(trackId: String) {
        val track = _project.value.vocalTracks.find { it.id == trackId }
        track?.takes?.forEach { audioEngine.evictTakeCache(it.filePath) }
        commitEdit({ p -> p.copy(vocalTracks = p.vocalTracks.filterNot { it.id == trackId }) })
        if (_selectedVocalTrackId.value == trackId) _selectedVocalTrackId.value = _project.value.vocalTracks.firstOrNull()?.id
    }

    fun startVocalRecording() {
        if (recorderMeter.value.isRecording) return
        val targetTrack = _project.value.vocalTracks.find { it.id == _selectedVocalTrackId.value }
            ?: run {
                val created = VocalTrack(name = "Lead Vocal 1", role = VocalRole.LEAD)
                commitEdit({ it.copy(vocalTracks = it.vocalTracks + created) })
                _selectedVocalTrackId.value = created.id
                created
            }

        val startBar = if (_punchInEnabled.value) _punchInBar.value else 0
        val takeNum = targetTrack.takes.size + 1
        val takeName = "${targetTrack.name} - Take $takeNum"

        activeRecordingJob?.cancel()
        activeRecordingJob = viewModelScope.launch {
            // Optional 4-beat count-in at current BPM
            if (_countInEnabled.value) {
                val beatMs = (60_000L / _project.value.bpm.coerceIn(55, 200))
                audioEngine.setMetronome(true)
                for (b in 4 downTo 1) {
                    vocalRecorder.setCountInBeats(b)
                    delay(beatMs)
                }
                vocalRecorder.setCountInBeats(0)
                if (!_metronomeEnabled.value) audioEngine.setMetronome(false)
            }

            // Play backing instrumental synchronously in Song Mode while recording!
            audioEngine.setLoopSongMode(true)
            _loopSongMode.value = true
            audioEngine.seekToBar(startBar)
            audioEngine.play()

            vocalRecorder.startRecording(
                takeName = takeName,
                preferredDevice = _selectedInputDevice.value,
                stereo = _recordStereo.value,
                onTakeSaved = { take ->
                    audioEngine.preloadTake(take.filePath)
                    val newClip = VocalClip(
                        takeId = take.id,
                        label = take.name,
                        startBar = startBar.toFloat(),
                        trimStartMs = 0L,
                        trimEndMs = take.durationMs
                    )
                    commitEdit({ p ->
                        p.copy(vocalTracks = p.vocalTracks.map { vt ->
                            if (vt.id == targetTrack.id) {
                                vt.copy(
                                    takes = vt.takes + take,
                                    activeTakeId = take.id,
                                    clips = vt.clips + newClip
                                )
                            } else vt
                        })
                    })
                    showToast(
                        if (take.clippedSamples > 0) "Saved $takeName (${take.clippedSamples} clipped samples!)"
                        else "Saved $takeName (Peak ${"%.1f".format(take.peakDb)} dB)"
                    )
                },
                onError = { err -> showToast(err) }
            )
        }
    }

    fun stopVocalRecording() {
        activeRecordingJob?.cancel()
        vocalRecorder.setCountInBeats(0)
        vocalRecorder.stopRecording()
        _isRecording.value = false
        audioEngine.pause()
    }

    // --- Non-Destructive Vocal Editing & Comping ---
    fun selectActiveTake(trackId: String, takeId: String) {
        commitEdit({ p ->
            p.copy(vocalTracks = p.vocalTracks.map { vt ->
                if (vt.id == trackId) {
                    val tk = vt.takes.find { it.id == takeId }
                    val updatedClips = if (tk != null && vt.clips.isNotEmpty()) {
                        // Swap active take on first clip non-destructively (quick comping!)
                        vt.clips.mapIndexed { idx, cl -> if (idx == 0) cl.copy(takeId = tk.id, label = tk.name, trimStartMs = 0L, trimEndMs = tk.durationMs) else cl }
                    } else vt.clips
                    vt.copy(activeTakeId = takeId, clips = updatedClips)
                } else vt
            })
        })
        showToast("Switched active take")
    }

    fun updateVocalClip(trackId: String, clip: VocalClip) {
        commitEdit({ p ->
            p.copy(vocalTracks = p.vocalTracks.map { vt ->
                if (vt.id == trackId) vt.copy(clips = vt.clips.map { if (it.id == clip.id) clip else it }) else vt
            })
        })
    }

    fun splitVocalClipAtMidpoint(trackId: String, clipId: String) {
        commitEdit({ p ->
            p.copy(vocalTracks = p.vocalTracks.map { vt ->
                if (vt.id != trackId) vt else {
                    val src = vt.clips.find { it.id == clipId } ?: return@map vt
                    val take = vt.takes.find { it.id == src.takeId } ?: return@map vt
                    val endMs = if (src.trimEndMs > src.trimStartMs) src.trimEndMs else take.durationMs
                    val midMs = src.trimStartMs + ((endMs - src.trimStartMs) / 2L)
                    val msPerBar = (60_000.0 / p.bpm.coerceIn(55, 200)) * 4.0
                    val deltaBars = ((midMs - src.trimStartMs) / msPerBar).toFloat()
                    val first = src.copy(trimEndMs = midMs, label = "${src.label} (A)")
                    val second = src.copy(id = UUID.randomUUID().toString(), startBar = src.startBar + deltaBars, trimStartMs = midMs, trimEndMs = endMs, label = "${src.label} (B)")
                    vt.copy(clips = vt.clips.flatMap { if (it.id == clipId) listOf(first, second) else listOf(it) })
                }
            })
        })
        showToast("Split vocal clip non-destructively")
    }

    fun duplicateVocalClip(trackId: String, clipId: String) {
        commitEdit({ p ->
            p.copy(vocalTracks = p.vocalTracks.map { vt ->
                if (vt.id != trackId) vt else {
                    val src = vt.clips.find { it.id == clipId } ?: return@map vt
                    val dup = src.copy(id = UUID.randomUUID().toString(), startBar = src.startBar + 4f, label = "${src.label} Copy")
                    vt.copy(clips = vt.clips + dup)
                }
            })
        })
    }

    fun deleteVocalClip(trackId: String, clipId: String) {
        commitEdit({ p ->
            p.copy(vocalTracks = p.vocalTracks.map { vt ->
                if (vt.id == trackId) vt.copy(clips = vt.clips.filterNot { it.id == clipId }) else vt
            })
        })
    }

    fun deleteVocalTake(trackId: String, takeId: String) {
        val take = _project.value.vocalTracks.find { it.id == trackId }?.takes?.find { it.id == takeId }
        take?.let {
            audioEngine.evictTakeCache(it.filePath)
            runCatching { File(it.filePath).delete() }
        }
        commitEdit({ p ->
            p.copy(vocalTracks = p.vocalTracks.map { vt ->
                if (vt.id == trackId) {
                    val remaining = vt.takes.filterNot { it.id == takeId }
                    vt.copy(
                        takes = remaining,
                        clips = vt.clips.filterNot { it.takeId == takeId },
                        activeTakeId = if (vt.activeTakeId == takeId) remaining.lastOrNull()?.id else vt.activeTakeId
                    )
                } else vt
            })
        })
    }

    fun updateVocalTrackVolumePan(trackId: String, volume: Float? = null, pan: Float? = null) {
        commitEdit({ p ->
            p.copy(vocalTracks = p.vocalTracks.map { vt ->
                if (vt.id == trackId) vt.copy(volume = volume ?: vt.volume, pan = pan ?: vt.pan) else vt
            })
        }, recordUndo = false)
    }

    fun toggleVocalMute(trackId: String) {
        commitEdit({ p -> p.copy(vocalTracks = p.vocalTracks.map { if (it.id == trackId) it.copy(muted = !it.muted) else it }) }, recordUndo = false)
    }

    fun toggleVocalSolo(trackId: String) {
        commitEdit({ p -> p.copy(vocalTracks = p.vocalTracks.map { if (it.id == trackId) it.copy(soloed = !it.soloed) else it }) }, recordUndo = false)
    }

    fun updateVocalFx(trackId: String, fx: VocalFxChain, presetName: String = "Custom") {
        commitEdit({ p ->
            p.copy(vocalTracks = p.vocalTracks.map { if (it.id == trackId) it.copy(fx = fx, activePresetName = presetName) else it })
        }, recordUndo = false)
    }

    fun saveCustomVocalPreset(name: String, fx: VocalFxChain) {
        val preset = SavedVocalPreset(name = name.trim().ifBlank { "My Vocal" }, genreTag = _project.value.genre.title, fx = fx)
        commitEdit({ it.copy(savedVocalPresets = it.savedVocalPresets + preset) })
        showToast("Saved vocal preset \"${preset.name}\"")
    }

    // --- Sub-Buses & Mastering Engine ---
    fun updateBusSettings(bus: MixBusType, settings: BusSettings) {
        commitEdit({ it.copy(busSettings = it.busSettings + (bus to settings)) }, recordUndo = false)
    }

    fun updateMastering(settings: MasteringSettings) {
        commitEdit({ it.copy(mastering = settings) }, recordUndo = false)
    }

    fun toggleMasterAB() {
        val m = _project.value.mastering
        updateMastering(m.copy(bypassedForAB = !m.bypassedForAB))
        showToast(if (!m.bypassedForAB) "A/B: Raw Unmastered Mix" else "A/B: Mastered Output")
    }

    fun analyzeCurrentSong() {
        viewModelScope.launch {
            _isAnalyzingMix.value = true
            try {
                val pcm = AudioExporter.renderToPcm16(_project.value, exportSongArrangement = true)
                val report = MixAnalysisEngine.analyzePcm(pcm, _project.value)
                _mixAnalysis.value = report
                showToast("Analyzed: ${"%.1f".format(report.integratedLufs)} LUFS • Peak ${"%.1f".format(report.truePeakDb)} dB")
            } catch (e: Exception) {
                Log.e(TAG, "Mix analysis failed", e)
                showToast("Analysis failed: ${e.localizedMessage}")
            } finally {
                _isAnalyzingMix.value = false
            }
        }
    }

    fun runAiMixAndMasterOffline() {
        viewModelScope.launch {
            _isAnalyzingMix.value = true
            try {
                val report = _mixAnalysis.value ?: run {
                    val pcm = AudioExporter.renderToPcm16(_project.value, exportSongArrangement = true)
                    MixAnalysisEngine.analyzePcm(pcm, _project.value).also { _mixAnalysis.value = it }
                }
                val prop = chizAiService.applyOfflineProducerAction(_project.value, OfflineAction.AUTO_MIX_MASTER, report)
                prePreviewProject = _project.value
                _chizAiState.value = ChizAiUiState.ProposalReady(prop)
            } finally {
                _isAnalyzingMix.value = false
            }
        }
    }

    // --- Instrument Audition, Channel Rack & Piano Roll ---
    fun previewChannel(channel: Channel, pitch: Int? = null, velocity: Float = 0.88f) {
        audioEngine.triggerPreview(channel, pitch, velocity)
        if (_isRecording.value && transport.value.isPlaying) {
            val step = transport.value.currentStep
            if (channel.instrumentType.isDrum) setStep(channel.id, step, true, velocity)
            else addOrToggleNote(channel.id, pitch ?: channel.instrumentType.defaultPitch, step.toFloat(), 1f, velocity)
        }
    }

    /**
     * Triggers a real velocity-sensitive drum pad hit, auto-adding the drum channel if missing,
     * and recording the hit into the active pattern when recording is armed.
     */
    fun triggerDrumPad(type: InstrumentType, velocity: Float = 0.9f) {
        val vel = velocity.coerceIn(0.2f, 1.0f)
        val existing = _project.value.channels.firstOrNull { it.instrumentType == type }
        val channel = existing ?: Channel(name = type.displayName, instrumentType = type).also { created ->
            commitEdit({ it.copy(channels = it.channels + created) })
        }
        _selectedChannelId.value = channel.id
        audioEngine.triggerPreview(channel, null, vel)
        if (_isRecording.value && transport.value.isPlaying) {
            setStep(channel.id, transport.value.currentStep, true, vel)
        }
    }

    fun auditionInstrument(type: InstrumentType) { audioEngine.triggerInstrumentAudition(type) }

    fun addChannel(type: InstrumentType, customName: String? = null) {
        val ch = Channel(name = customName?.takeIf { it.isNotBlank() } ?: type.displayName, instrumentType = type)
        commitEdit({ it.copy(channels = it.channels + ch) })
        _selectedChannelId.value = ch.id
        audioEngine.triggerPreview(ch)
        showToast("Added ${ch.name}")
    }

    fun replaceSelectedChannelInstrument(type: InstrumentType) {
        val id = _selectedChannelId.value ?: return
        commitEdit({ p -> p.copy(channels = p.channels.map { if (it.id == id) it.copy(instrumentType = type, name = type.displayName, colorHex = type.defaultColor) else it }) })
        audioEngine.triggerInstrumentAudition(type)
        showToast("Loaded ${type.displayName}")
    }

    fun removeChannel(channelId: String) {
        if (_project.value.channels.size <= 1) return
        commitEdit({ p -> p.copy(channels = p.channels.filterNot { it.id == channelId }, patterns = p.patterns.map { it.copy(stepsByChannel = it.stepsByChannel - channelId, notesByChannel = it.notesByChannel - channelId) }) })
        if (_selectedChannelId.value == channelId) _selectedChannelId.value = _project.value.channels.firstOrNull()?.id
    }

    fun toggleChannelMute(channelId: String) { commitEdit({ p -> p.copy(channels = p.channels.map { if (it.id == channelId) it.copy(muted = !it.muted) else it }) }, recordUndo = false) }
    fun toggleChannelSolo(channelId: String) { commitEdit({ p -> p.copy(channels = p.channels.map { if (it.id == channelId) it.copy(soloed = !it.soloed) else it }) }, recordUndo = false) }
    fun updateChannelFx(channelId: String, fx: ChannelFx) { commitEdit({ p -> p.copy(channels = p.channels.map { if (it.id == channelId) it.copy(fx = fx) else it }) }, recordUndo = false) }
    fun updateChannelSynthParams(channelId: String, attack: Float, decay: Float, pitchSemi: Int) { commitEdit({ p -> p.copy(channels = p.channels.map { if (it.id == channelId) it.copy(attackScale = attack, decayScale = decay, pitchSemitones = pitchSemi) else it }) }, recordUndo = false) }
    fun updateMasterFx(fx: MasterFx) { commitEdit({ it.copy(masterFx = fx) }, recordUndo = false) }

    fun toggleStep(channelId: String, stepIndex: Int) {
        val pat = _project.value.activePattern ?: return
        val has = pat.stepsByChannel[channelId].orEmpty().any { it.stepIndex == stepIndex }
        setStep(channelId, stepIndex, !has, 0.85f)
        if (!has) _project.value.channels.find { it.id == channelId }?.let { audioEngine.triggerPreview(it) }
    }

    fun setStep(channelId: String, stepIndex: Int, active: Boolean, velocity: Float = 0.85f) {
        commitEdit({ p ->
            val pat = p.activePattern ?: return@commitEdit p
            val cur = pat.stepsByChannel[channelId].orEmpty().toMutableList()
            cur.removeAll { it.stepIndex == stepIndex }
            if (active) cur.add(StepEvent(stepIndex, velocity.coerceIn(0.15f, 1f)))
            val up = pat.copy(stepsByChannel = pat.stepsByChannel + (channelId to cur.sortedBy { it.stepIndex }))
            p.copy(patterns = p.patterns.map { if (it.id == pat.id) up else it })
        })
    }

    fun setPatternSwing(swing: Float) {
        commitEdit({ p ->
            val pat = p.activePattern ?: return@commitEdit p
            val up = pat.copy(swing = swing.coerceIn(0f, 0.45f))
            p.copy(patterns = p.patterns.map { if (it.id == pat.id) up else it })
        }, recordUndo = false)
    }

    fun variatePattern() {
        commitEdit({ p ->
            val pat = p.activePattern ?: return@commitEdit p
            val ns = pat.stepsByChannel.mapValues { (_, list) -> LocalCompositionEngine.variateSteps(list, pat.lengthSteps) }
            p.copy(patterns = p.patterns.map { if (it.id == pat.id) pat.copy(stepsByChannel = ns) else it })
        })
        showToast("Generated groove variation")
    }

    fun setStepVelocity(channelId: String, stepIndex: Int, velocity: Float) {
        commitEdit({ p ->
            val pat = p.activePattern ?: return@commitEdit p
            val cur = pat.stepsByChannel[channelId].orEmpty().map {
                if (it.stepIndex == stepIndex) it.copy(velocity = velocity.coerceIn(0.15f, 1f)) else it
            }
            val up = pat.copy(stepsByChannel = pat.stepsByChannel + (channelId to cur))
            p.copy(patterns = p.patterns.map { if (it.id == pat.id) up else it })
        }, recordUndo = false)
    }

    fun setActivePatternLength(steps: Int) {
        val clamped = if (steps >= 32) 32 else 16
        commitEdit({ p ->
            val pat = p.activePattern ?: return@commitEdit p
            p.copy(patterns = p.patterns.map { if (it.id == pat.id) pat.copy(lengthSteps = clamped) else it })
        })
        showToast("Pattern length: $clamped steps")
    }

    fun selectPattern(patternId: String) { commitEdit({ it.copy(activePatternId = patternId) }, recordUndo = false) }
    fun addPattern() { val pat = Pattern(name = "Pattern ${_project.value.patterns.size + 1}"); commitEdit({ it.copy(patterns = it.patterns + pat, activePatternId = pat.id) }) }
    fun duplicateActivePattern() { val pat = _project.value.activePattern ?: return; val copy = pat.copy(id = UUID.randomUUID().toString(), name = "${pat.name} B"); commitEdit({ it.copy(patterns = it.patterns + copy, activePatternId = copy.id) }) }
    fun clearActiveChannelPattern(channelId: String) { commitEdit({ p -> val pat = p.activePattern ?: return@commitEdit p; p.copy(patterns = p.patterns.map { if (it.id == pat.id) pat.copy(stepsByChannel = pat.stepsByChannel - channelId, notesByChannel = pat.notesByChannel - channelId) else it }) }) }

    fun addOrToggleNote(channelId: String, pitch: Int, startStep: Float, durationSteps: Float = 1f, velocity: Float = 0.85f) {
        commitEdit({ p ->
            val pat = p.activePattern ?: return@commitEdit p
            val list = pat.notesByChannel[channelId].orEmpty().toMutableList()
            val idx = list.indexOfFirst { it.pitch == pitch && startStep >= it.startStep && startStep < it.startStep + it.durationSteps }
            if (idx >= 0) list.removeAt(idx) else list.add(MidiNote(pitch = pitch.coerceIn(28, 88), startStep = startStep, durationSteps = durationSteps, velocity = velocity))
            p.copy(patterns = p.patterns.map { if (it.id == pat.id) pat.copy(notesByChannel = pat.notesByChannel + (channelId to list)) else it })
        })
    }

    fun stampChord(channelId: String, rootPitch: Int, startStep: Float, voicing: MusicTheory.ChordVoicing) {
        commitEdit({ p ->
            val pat = p.activePattern ?: return@commitEdit p
            val list = pat.notesByChannel[channelId].orEmpty().toMutableList()
            voicing.offsets.forEach { off -> list.add(MidiNote(pitch = (rootPitch + off).coerceIn(30, 86), startStep = startStep, durationSteps = 3.75f, velocity = 0.78f)) }
            p.copy(patterns = p.patterns.map { if (it.id == pat.id) pat.copy(notesByChannel = pat.notesByChannel + (channelId to list)) else it })
        })
        _project.value.channels.find { it.id == channelId }?.let { audioEngine.triggerPreview(it, rootPitch) }
    }

    fun quantizeChannelNotes(channelId: String) {
        commitEdit({ p ->
            val pat = p.activePattern ?: return@commitEdit p
            val q = pat.notesByChannel[channelId].orEmpty().map { it.copy(startStep = it.startStep.roundToInt().toFloat(), durationSteps = (it.durationSteps * 2f).roundToInt().coerceAtLeast(1) / 2f) }
            p.copy(patterns = p.patterns.map { if (it.id == pat.id) pat.copy(notesByChannel = pat.notesByChannel + (channelId to q)) else it })
        })
        showToast("Quantized to 1/16 grid")
    }

    fun resizeLastNote(channelId: String, noteId: String, deltaSteps: Float) {
        commitEdit({ p ->
            val pat = p.activePattern ?: return@commitEdit p
            val up = pat.notesByChannel[channelId].orEmpty().map { if (it.id == noteId) it.copy(durationSteps = (it.durationSteps + deltaSteps).coerceIn(0.25f, 16f)) else it }
            p.copy(patterns = p.patterns.map { if (it.id == pat.id) pat.copy(notesByChannel = pat.notesByChannel + (channelId to up)) else it })
        })
    }

    fun moveMidiNote(channelId: String, noteId: String, pitchDelta: Int, startStepDelta: Float) {
        commitEdit({ p ->
            val pat = p.activePattern ?: return@commitEdit p
            val maxStart = (pat.lengthSteps - 0.5f).coerceAtLeast(1f)
            val up = pat.notesByChannel[channelId].orEmpty().map {
                if (it.id == noteId) it.copy(
                    pitch = (it.pitch + pitchDelta).coerceIn(28, 88),
                    startStep = (it.startStep + startStepDelta).coerceIn(0f, maxStart)
                ) else it
            }
            p.copy(patterns = p.patterns.map { if (it.id == pat.id) pat.copy(notesByChannel = pat.notesByChannel + (channelId to up)) else it })
        })
    }

    fun setNoteVelocity(channelId: String, noteId: String, velocity: Float) {
        commitEdit({ p ->
            val pat = p.activePattern ?: return@commitEdit p
            val up = pat.notesByChannel[channelId].orEmpty().map {
                if (it.id == noteId) it.copy(velocity = velocity.coerceIn(0.15f, 1f)) else it
            }
            p.copy(patterns = p.patterns.map { if (it.id == pat.id) pat.copy(notesByChannel = pat.notesByChannel + (channelId to up)) else it })
        }, recordUndo = false)
    }

    fun duplicateMidiNote(channelId: String, noteId: String) {
        commitEdit({ p -> applyDuplicateMidiNote(p, channelId, noteId) })
        showToast("Duplicated note")
    }

    fun addPlaylistClip(trackId: String, startBar: Int, section: SongSection) {
        val pat = _project.value.activePattern ?: return
        commitEdit({ it.copy(playlistClips = it.playlistClips + PlaylistClip(trackId = trackId, patternId = pat.id, startBar = startBar.coerceIn(0, 60), lengthBars = 4, label = "${pat.name} (${section.label})", sectionType = section)) })
    }
    fun moveOrResizeClip(clipId: String, startBarDelta: Int = 0, lengthDelta: Int = 0) { commitEdit({ p -> p.copy(playlistClips = p.playlistClips.map { c -> if (c.id == clipId) c.copy(startBar = (c.startBar + startBarDelta).coerceIn(0, 60), lengthBars = (c.lengthBars + lengthDelta).coerceIn(1, 16)) else c }) }) }
    fun moveClipToTrack(clipId: String, targetTrackId: String) {
        commitEdit({ p -> applyMoveClipToTrack(p, clipId, targetTrackId) })
        showToast("Moved clip to track")
    }
    fun splitPlaylistClip(clipId: String) {
        commitEdit({ p ->
            val src = p.playlistClips.find { it.id == clipId } ?: return@commitEdit p
            if (src.lengthBars < 2) return@commitEdit p
            val half = src.lengthBars / 2
            val first = src.copy(lengthBars = half, label = "${src.label} A")
            val second = src.copy(id = UUID.randomUUID().toString(), startBar = src.startBar + half, lengthBars = src.lengthBars - half, label = "${src.label} B")
            p.copy(playlistClips = p.playlistClips.flatMap { if (it.id == clipId) listOf(first, second) else listOf(it) })
        })
        showToast("Split clip in Playlist")
    }
    fun duplicateClip(clipId: String) { commitEdit({ p -> val s = p.playlistClips.find { it.id == clipId } ?: return@commitEdit p; p.copy(playlistClips = p.playlistClips + s.copy(id = UUID.randomUUID().toString(), startBar = s.startBar + s.lengthBars)) }) }
    fun removeClip(clipId: String) { commitEdit({ p -> p.copy(playlistClips = p.playlistClips.filterNot { it.id == clipId }) }) }
    fun toggleTrackMute(trackId: String) { commitEdit({ p -> p.copy(playlistTracks = p.playlistTracks.map { if (it.id == trackId) it.copy(muted = !it.muted) else it }) }, recordUndo = false) }
    fun toggleTrackSolo(trackId: String) { commitEdit({ p -> p.copy(playlistTracks = p.playlistTracks.map { if (it.id == trackId) it.copy(soloed = !it.soloed) else it }) }, recordUndo = false) }
    fun renamePlaylistTrack(trackId: String, newName: String) {
        val t = newName.trim().ifBlank { return }
        commitEdit({ p -> p.copy(playlistTracks = p.playlistTracks.map { if (it.id == trackId) it.copy(name = t) else it }) })
    }
    fun setPlaylistTrackVolume(trackId: String, volume: Float) {
        commitEdit({ p -> p.copy(playlistTracks = p.playlistTracks.map { if (it.id == trackId) it.copy(volume = volume.coerceIn(0f, 1.3f)) else it }) }, recordUndo = false)
    }
    fun setPlaylistTrackPan(trackId: String, pan: Float) {
        commitEdit({ p -> p.copy(playlistTracks = p.playlistTracks.map { if (it.id == trackId) it.copy(pan = pan.coerceIn(-1f, 1f)) else it }) }, recordUndo = false)
    }
    fun removePlaylistTrack(trackId: String) {
        if (_project.value.playlistTracks.size <= 1) {
            showToast("At least one track must remain")
            return
        }
        commitEdit({ p -> applyRemovePlaylistTrack(p, trackId) })
        showToast("Deleted playlist track")
    }
    private var clipboardClip: PlaylistClip? = null
    fun copyPlaylistClip(clipId: String) {
        clipboardClip = _project.value.playlistClips.find { it.id == clipId }
        if (clipboardClip != null) showToast("Copied clip \"${clipboardClip!!.label}\"")
    }
    fun pastePlaylistClip(trackId: String, startBar: Int) {
        val src = clipboardClip ?: run {
            showToast("Copy a clip first to paste")
            return
        }
        val pasted = src.copy(id = UUID.randomUUID().toString(), trackId = trackId, startBar = startBar.coerceIn(0, 60))
        commitEdit({ it.copy(playlistClips = it.playlistClips + pasted) })
        showToast("Pasted \"${pasted.label}\" at Bar ${pasted.startBar + 1}")
    }
    fun addPlaylistTrack() { commitEdit({ it.copy(playlistTracks = it.playlistTracks + PlaylistTrack(name = "Track ${it.playlistTracks.size + 1}", colorHex = 0xFF38BDF8)) }) }

    companion object {
        internal fun computeRewindBar(currentBar: Int, deltaBars: Int = 2): Int =
            (currentBar - deltaBars.coerceAtLeast(1)).coerceAtLeast(0)

        internal fun computeFastForwardBar(currentBar: Int, deltaBars: Int = 2, maxBar: Int = 64): Int =
            (currentBar + deltaBars.coerceAtLeast(1)).coerceAtMost(maxBar.coerceAtLeast(1))

        internal fun applyDuplicateMidiNote(project: DawProject, channelId: String, noteId: String): DawProject {
            val pat = project.activePattern ?: return project
            val notes = pat.notesByChannel[channelId].orEmpty()
            val src = notes.firstOrNull { it.id == noteId } ?: return project
            val maxStart = (pat.lengthSteps - 0.5f).coerceAtLeast(0f)
            val newStart = (src.startStep + src.durationSteps.coerceAtLeast(1f)).coerceIn(0f, maxStart)
            val dup = src.copy(id = UUID.randomUUID().toString(), startStep = newStart)
            val updated = pat.copy(notesByChannel = pat.notesByChannel + (channelId to (notes + dup)))
            return project.copy(patterns = project.patterns.map { if (it.id == pat.id) updated else it })
        }

        internal fun applyMoveClipToTrack(project: DawProject, clipId: String, targetTrackId: String): DawProject {
            if (project.playlistTracks.none { it.id == targetTrackId }) return project
            return project.copy(
                playlistClips = project.playlistClips.map { c ->
                    if (c.id == clipId) c.copy(trackId = targetTrackId) else c
                }
            )
        }

        internal fun applyRemovePlaylistTrack(project: DawProject, trackId: String): DawProject {
            if (project.playlistTracks.size <= 1) return project
            return project.copy(
                playlistTracks = project.playlistTracks.filterNot { it.id == trackId },
                playlistClips = project.playlistClips.filterNot { it.trackId == trackId }
            )
        }
    }

    fun importUserSampleFromUri(uri: Uri, displayName: String) {
        viewModelScope.launch {
            runCatching {
                val app = getApplication<Application>()
                val dir = File(app.filesDir, "recordings").apply { mkdirs() }
                val dest = File(dir, "sample_${UUID.randomUUID()}.wav")
                app.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                } ?: error("Cannot read audio file")
                val pcm = com.example.audio.WavFileReader.readWav(dest.absolutePath)
                val cleanName = displayName.substringBeforeLast('.').ifBlank { "User Sample" }
                if (pcm == null) {
                    dest.delete()
                    showToast("Import supports uncompressed PCM WAV files right now.")
                    return@launch
                }
                val durMs = (pcm.samplesMonoOrL.size * 1000L) / pcm.sampleRate.coerceAtLeast(8000)
                val chunk = (pcm.samplesMonoOrL.size / 80).coerceAtLeast(1)
                val peaks = (0 until 80).map { i ->
                    val st = i * chunk
                    val en = ((i + 1) * chunk).coerceAtMost(pcm.samplesMonoOrL.size)
                    var mx = 0f
                    for (k in st until en) {
                        val a = kotlin.math.abs(pcm.samplesMonoOrL[k])
                        if (a > mx) mx = a
                    }
                    mx.coerceIn(0f, 1f)
                }
                val take = com.example.data.model.VocalTake(
                    name = cleanName,
                    filePath = dest.absolutePath,
                    sampleRate = pcm.sampleRate,
                    channelCount = pcm.channels,
                    durationMs = durMs,
                    waveformPeaks = peaks,
                    peakDb = -3f,
                    rmsDb = -14f,
                    noiseFloorDb = -52f
                )
                val clip = VocalClip(takeId = take.id, label = cleanName, startBar = 0f, trimStartMs = 0L, trimEndMs = durMs)
                val target = _project.value.vocalTracks.firstOrNull()
                audioEngine.preloadTake(dest.absolutePath)
                if (target != null) {
                    commitEdit({ p ->
                        p.copy(vocalTracks = p.vocalTracks.map {
                            if (it.id == target.id) it.copy(takes = it.takes + take, clips = it.clips + clip, activeTakeId = take.id) else it
                        })
                    })
                } else {
                    val created = VocalTrack(name = "Samples", role = VocalRole.BACKING, takes = listOf(take), activeTakeId = take.id, clips = listOf(clip))
                    commitEdit({ it.copy(vocalTracks = it.vocalTracks + created) })
                    _selectedVocalTrackId.value = created.id
                }
                showToast("Imported \"$cleanName\" onto timeline")
            }.onFailure {
                showToast("Import failed: ${it.localizedMessage}")
            }
        }
    }
    fun autoArrangeSong() {
        val pat = _project.value.activePattern ?: return
        val tr = _project.value.playlistTracks.ifEmpty { listOf(PlaylistTrack(name = "Main", colorHex = 0xFFFF8A2B)) }
        val t0 = tr.first().id; val t1 = tr.getOrNull(1)?.id ?: t0
        commitEdit({ it.copy(playlistTracks = tr, playlistClips = listOf(
            PlaylistClip(trackId = t0, patternId = pat.id, startBar = 0, lengthBars = 4, label = "Intro", sectionType = SongSection.INTRO),
            PlaylistClip(trackId = t0, patternId = pat.id, startBar = 4, lengthBars = 8, label = "Verse 1", sectionType = SongSection.VERSE),
            PlaylistClip(trackId = t1, patternId = pat.id, startBar = 12, lengthBars = 8, label = "Chorus Drop", sectionType = SongSection.CHORUS),
            PlaylistClip(trackId = t0, patternId = pat.id, startBar = 20, lengthBars = 4, label = "Bridge", sectionType = SongSection.BRIDGE),
            PlaylistClip(trackId = t1, patternId = pat.id, startBar = 24, lengthBars = 8, label = "Final Chorus", sectionType = SongSection.CHORUS),
            PlaylistClip(trackId = t0, patternId = pat.id, startBar = 32, lengthBars = 4, label = "Outro", sectionType = SongSection.OUTRO)
        )) })
        showToast("Built 36-bar song structure")
    }

    fun toggleFavoriteSound(type: InstrumentType) { commitEdit({ p -> p.copy(favoriteSounds = if (type in p.favoriteSounds) p.favoriteSounds - type else p.favoriteSounds + type) }, recordUndo = false) }

    // --- CHIZ AI ---
    fun askChizAi(prompt: String) {
        if (prompt.isBlank()) return
        val trimmed = prompt.trim()
        viewModelScope.launch {
            _chizAiState.value = ChizAiUiState.Thinking
            try {
                val proposal = chizAiService.proposeProjectEdit(_project.value, trimmed, _mixAnalysis.value)
                prePreviewProject = _project.value
                _chizAiState.value = ChizAiUiState.ProposalReady(proposal)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Cloud CHIZ AI unavailable; running Local Producer Engine", e)
                val localProposal = chizAiService.runLocalProducerPrompt(_project.value, trimmed, _mixAnalysis.value)
                prePreviewProject = _project.value
                _chizAiState.value = ChizAiUiState.ProposalReady(localProposal)
            }
        }
    }

    fun runOfflineAction(action: OfflineAction) {
        val prop = chizAiService.applyOfflineProducerAction(_project.value, action, _mixAnalysis.value)
        prePreviewProject = _project.value
        _chizAiState.value = ChizAiUiState.ProposalReady(prop)
    }

    fun previewProposedAiProject(proposal: AiProposal) {
        audioEngine.updateProject(proposal.proposedProject)
        audioEngine.setLoopSongMode(true)
        _loopSongMode.value = true
        audioEngine.play()
        showToast("Previewing proposed edit")
    }

    fun acceptAiProposal(proposal: AiProposal) {
        val baseline = prePreviewProject ?: _project.value
        undoStack.addLast(baseline); redoStack.clear(); updateUndoFlags()
        setProjectDirect(proposal.proposedProject)
        prePreviewProject = null
        _chizAiState.value = ChizAiUiState.Idle
        scheduleAutosave()
        showToast("Applied: ${proposal.summary}")
    }

    fun rejectAiProposal() {
        prePreviewProject?.let { audioEngine.updateProject(it) }
        prePreviewProject = null
        _chizAiState.value = ChizAiUiState.Idle
        showToast("Discarded proposal")
    }

    fun clearChizAiError() { _chizAiState.value = ChizAiUiState.Idle }

    // --- Projects Management ---
    fun saveProjectNow() { viewModelScope.launch { repository.saveProject(_project.value, false); showToast("Saved \"${_project.value.name}\"") } }
    fun createEmptyProject(name: String, bpm: Int = 112, rootKey: String = "F", scale: ScaleType = ScaleType.MINOR) {
        viewModelScope.launch {
            autosaveJob?.cancel()
            audioEngine.stop()
            val proj = GenrePresets.createEmptyProject(name, bpm, rootKey, scale)
            repository.saveProject(proj, false)
            undoStack.clear(); redoStack.clear(); updateUndoFlags()
            setProjectDirect(proj, fullReset = true)
            showToast("Created empty project \"${proj.name}\"")
        }
    }
    fun createNewProject(preset: GenrePreset, name: String) {
        viewModelScope.launch {
            autosaveJob?.cancel()
            audioEngine.stop()
            val proj = GenrePresets.createProject(preset, name)
            repository.saveProject(proj, false)
            undoStack.clear(); redoStack.clear(); updateUndoFlags()
            setProjectDirect(proj, fullReset = true)
            showToast("Loaded demo template \"${proj.name}\"")
        }
    }
    fun openProject(id: String) {
        viewModelScope.launch {
            autosaveJob?.cancel()
            audioEngine.stop()
            val loaded = repository.loadProject(id) ?: return@launch
            undoStack.clear(); redoStack.clear(); updateUndoFlags()
            setProjectDirect(loaded, fullReset = true)
            showToast("Opened ${loaded.name}")
        }
    }
    fun duplicateProject(id: String) { viewModelScope.launch { repository.duplicateProject(id); showToast("Duplicated project") } }
    fun renameCurrentProject(newName: String) { val t = newName.trim(); if (t.isNotBlank()) { commitEdit({ it.copy(name = t) }); saveProjectNow() } }
    fun deleteProject(id: String) {
        viewModelScope.launch {
            autosaveJob?.cancel()
            repository.deleteProject(id)
            if (_project.value.id == id) {
                undoStack.clear(); redoStack.clear(); updateUndoFlags()
                setProjectDirect(repository.loadOrCreateEmpty(), fullReset = true)
            }
            showToast("Deleted project")
        }
    }
    fun importProjectJson(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val text = getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: error("Empty file")
                val imported = repository.importJson(text) ?: error("Invalid JSON")
                setProjectDirect(imported)
                showToast("Imported \"${imported.name}\"")
            }.onFailure { showToast("Import failed: ${it.localizedMessage}") }
        }
    }

    // --- Export ---
    fun exportProjectToUri(uri: Uri, format: ExportFormat, scope: ExportScope) {
        viewModelScope.launch {
            _exportState.value = ExportUiState.Rendering(0f, format)
            try {
                val bytes = AudioExporter.exportToUri(getApplication(), uri, _project.value, format, scope) { p ->
                    _exportState.value = ExportUiState.Rendering(p, format)
                }
                _exportState.value = ExportUiState.Done(format, scope, bytes)
            } catch (e: Exception) {
                Log.e(TAG, "Export failed", e)
                _exportState.value = ExportUiState.Error(e.localizedMessage ?: "Export failed")
            }
        }
    }
    fun resetExportState() { _exportState.value = ExportUiState.Idle }

    // --- Reference Audio Analyzer ---
    fun analyzeReferenceAudio(uri: Uri, name: String) {
        viewModelScope.launch {
            _referenceState.value = ReferenceUiState.Analyzing
            try { _referenceState.value = ReferenceUiState.Ready(ReferenceAudioAnalyzer.analyze(getApplication(), uri, name)) }
            catch (e: Exception) { _referenceState.value = ReferenceUiState.Error(e.localizedMessage ?: "Analysis failed") }
        }
    }
    fun applyReferenceTempo(bpm: Int) { setBpm(bpm); showToast("Set tempo to $bpm BPM") }

    override fun onCleared() {
        super.onCleared()
        vocalRecorder.stopRecording()
        audioEngine.release()
    }
}
