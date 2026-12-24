package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import android.util.Log
import com.example.data.model.BusSettings
import com.example.data.model.Channel
import com.example.data.model.DawProject
import com.example.data.model.InstrumentType
import com.example.data.model.MasterFx
import com.example.data.model.MixBusType
import com.example.data.model.Pattern
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

private const val TAG = "RealTimeAudioEngine"
private const val BUFFER_FRAMES = 512
private const val MAX_VOICES = 56
private const val MAX_CHANNELS_FAST = 64

data class TransportSnapshot(
    val isPlaying: Boolean = false,
    val currentBar: Int = 0,
    val currentStep: Int = 0,
    val exactStep: Float = 0f,
    val masterPeakL: Float = 0f,
    val masterPeakR: Float = 0f,
    val channelPeaks: Map<String, Float> = emptyMap(),
    val vocalTrackPeaks: Map<String, Float> = emptyMap(),
    val busPeaks: Map<MixBusType, Float> = emptyMap(),
    val masterClipping: Boolean = false
)

private class PendingScheduledVoice(
    val delaySamples: Int,
    val voice: Voice
)

private class ResolvedVocalClip(
    val pcm: WavFileReader.PcmData,
    val startMs: Double,
    val trimStartMs: Long,
    val effDurMs: Long,
    val fadeInMs: Long,
    val fadeOutMs: Long,
    val gain: Float,
    val reversed: Boolean,
    val pitchSemitones: Int,
    val playbackRate: Float
)

private class ResolvedVocalTrack(
    val id: String,
    val bus: MixBusType,
    val volume: Float,
    val pan: Float,
    val fx: com.example.data.model.VocalFxChain,
    val clips: List<ResolvedVocalClip>
)

class RealTimeAudioEngine {
    @Volatile private var project: DawProject? = null
    @Volatile private var lastProjectId: String? = null
    @Volatile private var isPlaying: Boolean = false
    @Volatile private var loopSongMode: Boolean = false
    @Volatile private var metronomeEnabled: Boolean = false
    @Volatile private var released: Boolean = false

    // Atomic commands consumed strictly by the audio thread to eliminate races
    private val pendingSeekBar = AtomicInteger(-1)
    private val pendingStopReset = AtomicBoolean(false)
    private val pendingProjectFlush = AtomicBoolean(false)

    private val pendingVoices = ConcurrentLinkedQueue<Voice>()
    private val activeVoices = ArrayList<Voice>(MAX_VOICES + 8)
    private val delayedVoices = ArrayList<PendingScheduledVoice>(32)

    private val channelFxStates = ConcurrentHashMap<String, ChannelFxState>()
    private val vocalFxStates = ConcurrentHashMap<String, VocalFxState>()
    private val busStates = ConcurrentHashMap<MixBusType, BusProcessorState>()
    private val wavCache = ConcurrentHashMap<String, WavFileReader.PcmData>()
    private val masterBus = MasterFxBus()
    private val masteringProc = MasteringProcessor()

    private val _transportState = MutableStateFlow(TransportSnapshot())
    val transportState: StateFlow<TransportSnapshot> = _transportState.asStateFlow()

    private var audioThread: Thread? = null

    // Audio-thread-owned musical clock (measured in 16th-note steps, immune to BPM jump bugs!)
    private var songPosSteps: Double = 0.0
    private var lastTriggeredStepIndex: Int = -1
    private var lastSongBar: Int = 0
    private var metroAge: Int = 100000
    private var metroAccent: Boolean = false
    private var transportGain: Float = 0f

    // Pre-allocated flat DSP scratch buffers (zero allocation inside the 44.1 kHz loop)
    private val channelAccum = FloatArray(MAX_CHANNELS_FAST)
    private val channelPanSum = FloatArray(MAX_CHANNELS_FAST)
    private val channelPanWeight = FloatArray(MAX_CHANNELS_FAST)
    private val channelIdToIdx = HashMap<String, Int>(MAX_CHANNELS_FAST)
    private val channelPeakArr = FloatArray(MAX_CHANNELS_FAST)
    private val channelFxList = ArrayList<ChannelFxState>(MAX_CHANNELS_FAST)
    private val channelListSnapshot = ArrayList<Channel>(MAX_CHANNELS_FAST)
    private val channelAudibleArr = BooleanArray(MAX_CHANNELS_FAST)
    private var auditionAccum: Float = 0f

    private val channelPair = FloatArray(2)
    private val instBusPair = FloatArray(2)
    private val vocalBusPair = FloatArray(2)
    private val backingBusPair = FloatArray(2)
    private val masterPair = FloatArray(2)
    private val reverbSendPair = FloatArray(2)
    private val vocalClipAccumPair = FloatArray(2)
    private val perChannelPeakOut = HashMap<String, Float>()
    private val perVocalPeakOut = HashMap<String, Float>()
    private val resolvedVocalTracks = ArrayList<ResolvedVocalTrack>(16)

    // Pre-cached block metrics
    private var lastBlockPeakL = 0f
    private var lastBlockPeakR = 0f
    private var lastBlockClipped = false
    private var lastPeakInstBus = 0f
    private var lastPeakVocBus = 0f
    private var lastPeakBackBus = 0f

    @Synchronized
    fun startEngine() {
        if (audioThread != null || released) return
        audioThread = Thread(::renderLoop, "CM-AudioEngine").apply {
            isDaemon = true
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    fun updateProject(newProject: DawProject) {
        val oldId = lastProjectId
        project = newProject
        if (oldId != null && oldId != newProject.id) {
            // Switching projects or creating a new empty project must completely purge old audio!
            lastProjectId = newProject.id
            pendingProjectFlush.set(true)
            pendingVoices.clear()
        } else {
            lastProjectId = newProject.id
        }
    }

    fun resetForNewProject(newProject: DawProject) {
        isPlaying = false
        project = newProject
        lastProjectId = newProject.id
        pendingVoices.clear()
        pendingStopReset.set(true)
        pendingProjectFlush.set(true)
        _transportState.value = TransportSnapshot(isPlaying = false, currentBar = 0, currentStep = 0, exactStep = 0f)
    }

    fun preloadTake(filePath: String) {
        if (!wavCache.containsKey(filePath)) {
            WavFileReader.readWav(filePath)?.let { wavCache[filePath] = it }
        }
    }

    fun evictTakeCache(filePath: String) {
        wavCache.remove(filePath)
    }

    fun setLoopSongMode(songMode: Boolean) {
        loopSongMode = songMode
    }

    fun setMetronome(enabled: Boolean) {
        metronomeEnabled = enabled
    }

    fun seekToBar(bar: Int) {
        val clamped = bar.coerceAtLeast(0)
        pendingSeekBar.set(clamped)
        _transportState.value = _transportState.value.copy(
            currentBar = clamped,
            currentStep = 0,
            exactStep = (clamped * 16).toFloat()
        )
    }

    fun play() {
        startEngine()
        if (!isPlaying) {
            isPlaying = true
            _transportState.value = _transportState.value.copy(isPlaying = true)
        }
    }

    /**
     * Enables playback state without spawning an AudioTrack thread, for deterministic JVM tests.
     */
    internal fun playForTest() {
        isPlaying = true
        _transportState.value = _transportState.value.copy(isPlaying = true)
    }

    fun pause() {
        isPlaying = false
        _transportState.value = _transportState.value.copy(isPlaying = false)
    }

    fun stop() {
        isPlaying = false
        pendingVoices.clear()
        pendingStopReset.set(true)
        _transportState.value = TransportSnapshot(isPlaying = false, currentBar = 0, currentStep = 0, exactStep = 0f)
    }

    fun triggerPreview(channel: Channel, midiPitch: Int? = null, velocity: Float = 0.88f) {
        startEngine()
        val pitch = midiPitch ?: channel.instrumentType.defaultPitch
        val dur = if (channel.instrumentType.isDrum) 0.55f else 0.95f
        pendingVoices.add(
            VoiceFactory.create(
                channelId = channel.id,
                type = channel.instrumentType,
                midiPitch = pitch,
                velocity = velocity,
                durationSeconds = dur,
                pitchOffset = channel.pitchSemitones,
                attackScale = channel.attackScale,
                decayScale = channel.decayScale
            )
        )
    }

    fun triggerInstrumentAudition(type: InstrumentType, midiPitch: Int? = null) {
        startEngine()
        val pitch = midiPitch ?: type.defaultPitch
        pendingVoices.add(
            VoiceFactory.create(
                channelId = "__audition__",
                type = type,
                midiPitch = pitch,
                velocity = 0.85f,
                durationSeconds = if (type.isDrum) 0.6f else 1.0f
            )
        )
    }

    private fun renderLoop() {
        try {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        } catch (_: Throwable) {
            try {
                Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            } catch (_: Throwable) {
            }
        }

        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(BUFFER_FRAMES * 4)

        // Use a generous 3x ring buffer (~90-140ms) to completely eliminate underrun glitches during UI work
        val targetBufBytes = maxOf(minBuf * 3, 4096 * 4)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(targetBufBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize AudioTrack", e)
            return
        }

        val pcmOut = ShortArray(BUFFER_FRAMES * 2)
        var meterTick = 0

        try {
            track.play()
            while (!released) {
                renderBlockInternal(pcmOut, BUFFER_FRAMES)

                val written = track.write(pcmOut, 0, pcmOut.size)
                if (written < 0) {
                    Log.w(TAG, "AudioTrack.write returned error $written")
                    if (written == AudioTrack.ERROR_DEAD_OBJECT) break
                    Thread.sleep(10)
                }

                meterTick++
                if (meterTick >= 3) {
                    meterTick = 0
                    publishTransportSnapshot()
                }
            }
        } catch (_: InterruptedException) {
            // Normal shutdown
        } catch (e: Exception) {
            Log.e(TAG, "Audio render loop error", e)
        } finally {
            try {
                track.pause()
                track.flush()
                track.stop()
                track.release()
            } catch (_: Throwable) {
            }
        }
    }

    /**
     * Renders one stereo PCM-16 block. Exposed internally for deterministic JVM audio stability tests.
     */
    internal fun renderBlockForTest(pcmOut: ShortArray, frames: Int = pcmOut.size / 2): TransportSnapshot {
        renderBlockInternal(pcmOut, frames)
        publishTransportSnapshot()
        return _transportState.value
    }

    private fun renderBlockInternal(pcmOut: ShortArray, frames: Int) {
        // 1. Handle atomic flush/stop/seek requests cleanly on audio thread
        if (pendingProjectFlush.getAndSet(false)) {
            activeVoices.clear()
            delayedVoices.clear()
            channelFxStates.clear()
            vocalFxStates.clear()
            busStates.clear()
            masterBus.reset()
            masteringProc.reset()
            songPosSteps = 0.0
            lastTriggeredStepIndex = -1
            lastSongBar = 0
            metroAge = 100000
            perChannelPeakOut.clear()
            perVocalPeakOut.clear()
            channelPeakArr.fill(0f)
            transportGain = 0f
            // Clear stale WAV cache entries no longer referenced by the new project
            val validPaths = project?.vocalTracks?.flatMap { vt -> vt.takes.map { it.filePath } }?.toSet().orEmpty()
            wavCache.keys.removeAll { it !in validPaths }
        }

        if (pendingStopReset.getAndSet(false)) {
            for (i in activeVoices.indices) {
                activeVoices[i].beginFastFadeOut(64)
            }
            delayedVoices.clear()
            songPosSteps = 0.0
            lastTriggeredStepIndex = -1
            lastSongBar = 0
            metroAge = 100000
            masterBus.reset()
        }

        val seekTarget = pendingSeekBar.getAndSet(-1)
        if (seekTarget >= 0) {
            songPosSteps = seekTarget * 16.0
            lastTriggeredStepIndex = -1
            lastSongBar = seekTarget
            delayedVoices.clear()
        }

        // 2. Drain UI preview/audition voices
        while (true) {
            val v = pendingVoices.poll() ?: break
            enqueueActiveVoice(v)
        }

        val proj = project
        val bpm = (proj?.bpm ?: 112).coerceIn(55, 200)
        // Musical clock rate in 16th-note steps per sample — changing BPM NEVER jumps playhead!
        val stepsPerSample = (bpm * 4.0) / (60.0 * SAMPLE_RATE)
        val samplesPerStep = (SAMPLE_RATE * 60.0) / bpm / 4.0
        val msPerBar = (60_000.0 / bpm) * 4.0

        // 3. Snapshot channel index table ONCE per block (zero HashMap lookups inside inner sample loop!)
        channelIdToIdx.clear()
        channelFxList.clear()
        channelListSnapshot.clear()
        if (proj != null) {
            val anySolo = proj.channels.any { it.soloed }
            val count = minOf(proj.channels.size, MAX_CHANNELS_FAST)
            for (i in 0 until count) {
                val ch = proj.channels[i]
                channelIdToIdx[ch.id] = i
                channelListSnapshot.add(ch)
                channelAudibleArr[i] = if (anySolo) ch.soloed else !ch.muted
                channelFxList.add(channelFxStates.getOrPut(ch.id) { ChannelFxState() })
            }
        }
        val chCount = channelListSnapshot.size

        // 4. Pre-resolve vocal clips ONCE per block when playing
        resolvedVocalTracks.clear()
        if (isPlaying && proj != null && proj.vocalTracks.isNotEmpty()) {
            val anyVocalSolo = proj.vocalTracks.any { it.soloed }
            for (vt in proj.vocalTracks) {
                val audible = if (anyVocalSolo) vt.soloed else !vt.muted
                if (!audible || vt.clips.isEmpty()) continue
                val rClips = ArrayList<ResolvedVocalClip>(vt.clips.size)
                for (clip in vt.clips) {
                    val take = vt.takes.firstOrNull { it.id == clip.takeId } ?: continue
                    val pcm = wavCache[take.filePath] ?: continue
                    val effEndMs = if (clip.trimEndMs > clip.trimStartMs) clip.trimEndMs else take.durationMs
                    val effDurMs = (effEndMs - clip.trimStartMs).coerceAtLeast(0L)
                    if (effDurMs <= 0L) continue
                    rClips.add(
                        ResolvedVocalClip(
                            pcm = pcm,
                            startMs = (clip.startBar * msPerBar) + clip.offsetMs,
                            trimStartMs = clip.trimStartMs,
                            effDurMs = effDurMs,
                            fadeInMs = clip.fadeInMs,
                            fadeOutMs = clip.fadeOutMs,
                            gain = clip.gain,
                            reversed = clip.reversed,
                            pitchSemitones = clip.pitchSemitones,
                            playbackRate = clip.playbackRate
                        )
                    )
                }
                if (rClips.isNotEmpty()) {
                    resolvedVocalTracks.add(ResolvedVocalTrack(vt.id, vt.bus, vt.volume, vt.pan, vt.fx, rClips))
                }
            }
        }

        val mfx = proj?.masterFx ?: MasterFx()
        val masteringSettings = proj?.mastering
        val instBusSet = proj?.busSettings?.get(MixBusType.INSTRUMENTAL) ?: BusSettings()
        val vocBusSet = proj?.busSettings?.get(MixBusType.VOCAL) ?: BusSettings()
        val backBusSet = proj?.busSettings?.get(MixBusType.BACKING) ?: BusSettings()
        val anyBusSolo = proj?.busSettings?.values?.any { it.soloed } ?: false

        var blockPeakL = 0f
        var blockPeakR = 0f
        var blockClipped = false
        var peakInstBus = 0f
        var peakVocBus = 0f
        var peakBackBus = 0f

        val pattern = proj?.activePattern
        val patSteps = (pattern?.lengthSteps ?: 16).coerceAtLeast(16)
        val totalSongSteps = ((proj?.totalBars ?: 8) * 16).coerceAtLeast(16)
        val useSongLoop = loopSongMode && (proj?.loopEnabled == true)
        val loopStartStep = if (useSongLoop && proj != null) (proj.loopStartBar.coerceAtLeast(0) * 16) else 0
        val loopEndStep = if (useSongLoop && proj != null) {
            (proj.loopEndBar.coerceAtLeast(proj.loopStartBar + 1) * 16)
        } else if (loopSongMode) {
            totalSongSteps
        } else {
            patSteps
        }
        val loopSpanSteps = (loopEndStep - loopStartStep).coerceAtLeast(16)

        val playingNow = isPlaying && proj != null
        val targetTransportGain = if (playingNow) 1f else 0f

        for (frame in 0 until frames) {
            // Smooth de-click envelope when pausing/starting (never clicks!)
            val rampStep = 1f / 96f
            transportGain = when {
                transportGain < targetTransportGain -> (transportGain + rampStep).coerceAtMost(targetTransportGain)
                transportGain > targetTransportGain -> (transportGain - rampStep).coerceAtLeast(targetTransportGain)
                else -> transportGain
            }

            // Trigger any swing-delayed voices ready on this exact sample
            var dvIdx = delayedVoices.size - 1
            while (dvIdx >= 0) {
                val dv = delayedVoices[dvIdx]
                val nextDelay = dv.delaySamples - 1
                if (nextDelay <= 0) {
                    enqueueActiveVoice(dv.voice)
                    val last = delayedVoices.size - 1
                    delayedVoices[dvIdx] = delayedVoices[last]
                    delayedVoices.removeAt(last)
                } else {
                    delayedVoices[dvIdx] = PendingScheduledVoice(nextDelay, dv.voice)
                }
                dvIdx--
            }

            if (playingNow) {
                // Keep cursor safely inside loop boundaries
                if (songPosSteps < loopStartStep.toDouble()) {
                    songPosSteps = loopStartStep.toDouble()
                }
                val absStep = songPosSteps.toInt()
                val wrappedStep = if (useSongLoop) {
                    loopStartStep + (((absStep - loopStartStep) % loopSpanSteps + loopSpanSteps) % loopSpanSteps)
                } else {
                    absStep % loopEndStep
                }

                if (wrappedStep != lastTriggeredStepIndex) {
                    lastTriggeredStepIndex = wrappedStep
                    val bar = wrappedStep / 16
                    val stepInBar = wrappedStep % 16
                    lastSongBar = bar

                    if (metronomeEnabled && stepInBar % 4 == 0) {
                        metroAge = 0
                        metroAccent = (stepInBar == 0)
                    }

                    if (loopSongMode) {
                        scheduleSongStep(proj, bar, stepInBar, samplesPerStep)
                    } else if (pattern != null) {
                        val swingDelay = if (stepInBar % 2 == 1) (pattern.swing * 0.45f * samplesPerStep).toInt() else 0
                        schedulePatternStep(proj, pattern, wrappedStep % patSteps, samplesPerStep, swingDelay, 1f, 0f)
                    }
                }

                songPosSteps += stepsPerSample
                if (songPosSteps >= loopEndStep.toDouble()) {
                    songPosSteps = loopStartStep.toDouble() + (songPosSteps - loopEndStep.toDouble()) % loopSpanSteps
                    lastTriggeredStepIndex = -1
                }
            }

            // Mix active voices using flat FloatArray (ZERO allocation, ZERO boxing!)
            for (i in 0 until chCount) {
                channelAccum[i] = 0f
                channelPanSum[i] = 0f
                channelPanWeight[i] = 0f
            }
            auditionAccum = 0f

            var vIdx = activeVoices.size - 1
            while (vIdx >= 0) {
                val v = activeVoices[vIdx]
                val s = v.nextSample()
                if (v.done) {
                    val last = activeVoices.size - 1
                    activeVoices[vIdx] = activeVoices[last]
                    activeVoices.removeAt(last)
                } else if (v.channelId == "__audition__") {
                    auditionAccum += s
                } else {
                    val idx = channelIdToIdx[v.channelId]
                    if (idx != null) {
                        channelAccum[idx] += s
                        if (v.trackPan != 0f) {
                            val w = abs(s) + 0.0001f
                            channelPanSum[idx] += v.trackPan * w
                            channelPanWeight[idx] += w
                        }
                    }
                }
                vIdx--
            }

            instBusPair[0] = 0f; instBusPair[1] = 0f
            vocalBusPair[0] = 0f; vocalBusPair[1] = 0f
            backingBusPair[0] = 0f; backingBusPair[1] = 0f
            reverbSendPair[0] = 0f; reverbSendPair[1] = 0f

            if (proj != null) {
                for (i in 0 until chCount) {
                    val raw = channelAccum[i]
                    if (raw == 0f || !channelAudibleArr[i]) continue
                    val ch = channelListSnapshot[i]
                    val fxState = channelFxList[i]
                    channelPair[0] = 0f; channelPair[1] = 0f
                    val chPeak = fxState.processSample(raw, ch.fx, channelPair)
                    // Apply Playlist track stereo pan bias if active
                    val pw = channelPanWeight[i]
                    if (pw > 0f) {
                        val trPan = (channelPanSum[i] / pw).coerceIn(-1f, 1f)
                        if (trPan > 0f) channelPair[0] *= (1f - trPan)
                        else if (trPan < 0f) channelPair[1] *= (1f + trPan)
                    }
                    instBusPair[0] += channelPair[0]
                    instBusPair[1] += channelPair[1]
                    if (ch.fx.reverbEnabled && ch.fx.reverbMix > 0.01f) {
                        reverbSendPair[0] += channelPair[0] * ch.fx.reverbMix
                        reverbSendPair[1] += channelPair[1] * ch.fx.reverbMix
                    }
                    if (chPeak > channelPeakArr[i]) channelPeakArr[i] = chPeak
                }

                // Mix pre-resolved multitrack vocal recordings in sync with musical clock
                if (playingNow && resolvedVocalTracks.isNotEmpty()) {
                    val playPosMs = (songPosSteps / 16.0) * msPerBar + proj.inputLatencyMs
                    for (tIdx in resolvedVocalTracks.indices) {
                        val rvt = resolvedVocalTracks[tIdx]
                        vocalClipAccumPair[0] = 0f
                        vocalClipAccumPair[1] = 0f
                        for (cIdx in rvt.clips.indices) {
                            val cl = rvt.clips[cIdx]
                            val relMs = playPosMs - cl.startMs
                            VocalClipSampler.accumulateClipSample(
                                pcm = cl.pcm,
                                relMs = relMs,
                                trimStartMs = cl.trimStartMs,
                                effDurMs = cl.effDurMs,
                                fadeInMs = cl.fadeInMs,
                                fadeOutMs = cl.fadeOutMs,
                                gain = cl.gain,
                                reversed = cl.reversed,
                                pitchSemitones = cl.pitchSemitones,
                                playbackRate = cl.playbackRate,
                                outLR = vocalClipAccumPair
                            )
                        }
                        val rawL = vocalClipAccumPair[0]
                        val rawR = vocalClipAccumPair[1]
                        if (rawL != 0f || rawR != 0f) {
                            val vfx = vocalFxStates.getOrPut(rvt.id) { VocalFxState() }
                            val targetBus = when (rvt.bus) {
                                MixBusType.INSTRUMENTAL -> instBusPair
                                MixBusType.VOCAL -> vocalBusPair
                                MixBusType.BACKING -> backingBusPair
                            }
                            val vp = vfx.processStereoSample(rawL, rawR, rvt.fx, rvt.volume, rvt.pan, targetBus, reverbSendPair)
                            val prev = perVocalPeakOut[rvt.id] ?: 0f
                            if (vp > prev) perVocalPeakOut[rvt.id] = vp
                        }
                    }
                }

                // Sub-bus processing
                peakInstBus = max(peakInstBus, if (!anyBusSolo || instBusSet.soloed) {
                    busStates.getOrPut(MixBusType.INSTRUMENTAL) { BusProcessorState() }.processInPlace(instBusPair, instBusSet)
                } else { instBusPair[0] = 0f; instBusPair[1] = 0f; 0f })

                peakVocBus = max(peakVocBus, if (!anyBusSolo || vocBusSet.soloed) {
                    busStates.getOrPut(MixBusType.VOCAL) { BusProcessorState() }.processInPlace(vocalBusPair, vocBusSet)
                } else { vocalBusPair[0] = 0f; vocalBusPair[1] = 0f; 0f })

                peakBackBus = max(peakBackBus, if (!anyBusSolo || backBusSet.soloed) {
                    busStates.getOrPut(MixBusType.BACKING) { BusProcessorState() }.processInPlace(backingBusPair, backBusSet)
                } else { backingBusPair[0] = 0f; backingBusPair[1] = 0f; 0f })
            }

            // Apply smooth de-click transport ramp only to sequenced song output (not live audition previews!)
            var dryL = (instBusPair[0] + vocalBusPair[0] + backingBusPair[0]) * (if (activeVoices.isNotEmpty() || transportGain > 0f) 1f else 0f)
            var dryR = (instBusPair[1] + vocalBusPair[1] + backingBusPair[1]) * (if (activeVoices.isNotEmpty() || transportGain > 0f) 1f else 0f)

            if (auditionAccum != 0f) {
                dryL += auditionAccum * 0.72f
                dryR += auditionAccum * 0.72f
            }

            // Metronome click
            if (metroAge < (SAMPLE_RATE * 0.035f).toInt()) {
                val mt = metroAge.toFloat() / SAMPLE_RATE
                val mf = if (metroAccent) 1760f else 1175f
                val click = sin(mt * 2 * PI * mf).toFloat() * exp(-mt * 95f) * 0.25f
                dryL += click
                dryR += click
                metroAge++
            }

            masterBus.processMaster(dryL, dryR, reverbSendPair[0], reverbSendPair[1], mfx, masterPair)
            if (masteringSettings != null) {
                masteringProc.process(masterPair, masteringSettings)
            }

            val outL = if (masterPair[0].isFinite()) masterPair[0].coerceIn(-1f, 1f) else 0f
            val outR = if (masterPair[1].isFinite()) masterPair[1].coerceIn(-1f, 1f) else 0f
            val peakNow = max(abs(outL), abs(outR))
            if (peakNow >= 0.99f) blockClipped = true
            if (abs(outL) > blockPeakL) blockPeakL = abs(outL)
            if (abs(outR) > blockPeakR) blockPeakR = abs(outR)

            pcmOut[frame * 2] = (outL * 32767f).toInt().toShort()
            pcmOut[frame * 2 + 1] = (outR * 32767f).toInt().toShort()
        }

        lastBlockPeakL = blockPeakL
        lastBlockPeakR = blockPeakR
        lastBlockClipped = blockClipped
        lastPeakInstBus = peakInstBus
        lastPeakVocBus = peakVocBus
        lastPeakBackBus = peakBackBus
    }

    private fun enqueueActiveVoice(voice: Voice) {
        if (activeVoices.size >= MAX_VOICES) {
            // Soft-steal oldest voice with micro fade-out to avoid audible clicks/kicks
            activeVoices[0].beginFastFadeOut(128)
        }
        activeVoices.add(voice)
    }

    private fun publishTransportSnapshot() {
        val proj = project
        val patSteps = (proj?.activePattern?.lengthSteps ?: 16).coerceAtLeast(16)
        perChannelPeakOut.clear()
        for (i in 0 until minOf(channelListSnapshot.size, MAX_CHANNELS_FAST)) {
            val ch = channelListSnapshot[i]
            val p = channelPeakArr[i].coerceIn(0f, 1f)
            if (p > 0.005f) perChannelPeakOut[ch.id] = p
            channelPeakArr[i] = p * 0.65f
        }

        val currentStepRaw = lastTriggeredStepIndex.coerceAtLeast(0)
        val stepShown = if (loopSongMode) currentStepRaw % 16 else currentStepRaw % patSteps
        val barShown = if (loopSongMode) lastSongBar else currentStepRaw / 16

        _transportState.value = TransportSnapshot(
            isPlaying = isPlaying,
            currentBar = barShown,
            currentStep = stepShown,
            exactStep = songPosSteps.toFloat(),
            masterPeakL = lastBlockPeakL.coerceIn(0f, 1f),
            masterPeakR = lastBlockPeakR.coerceIn(0f, 1f),
            channelPeaks = perChannelPeakOut.toMap(),
            vocalTrackPeaks = perVocalPeakOut.toMap(),
            busPeaks = mapOf(
                MixBusType.INSTRUMENTAL to lastPeakInstBus.coerceIn(0f, 1f),
                MixBusType.VOCAL to lastPeakVocBus.coerceIn(0f, 1f),
                MixBusType.BACKING to lastPeakBackBus.coerceIn(0f, 1f)
            ),
            masterClipping = lastBlockClipped
        )
        perVocalPeakOut.keys.toList().forEach { k -> perVocalPeakOut[k] = (perVocalPeakOut[k] ?: 0f) * 0.65f }
    }

    private fun schedulePatternStep(
        proj: DawProject,
        pattern: Pattern,
        stepIdx: Int,
        samplesPerStep: Double,
        swingDelaySamples: Int,
        trackGain: Float,
        trackPan: Float
    ) {
        val secPerStep = (samplesPerStep / SAMPLE_RATE).toFloat()
        for (i in proj.channels.indices) {
            val ch = proj.channels[i]
            val steps = pattern.stepsByChannel[ch.id]
            if (steps != null) {
                for (s in steps.indices) {
                    val st = steps[s]
                    if (st.stepIndex == stepIdx) {
                        val voice = VoiceFactory.create(
                            channelId = ch.id,
                            type = ch.instrumentType,
                            midiPitch = ch.instrumentType.defaultPitch + st.pitchOffset,
                            velocity = st.velocity,
                            durationSeconds = if (ch.instrumentType.isDrum) 0.55f else secPerStep * 1.4f,
                            pitchOffset = ch.pitchSemitones,
                            attackScale = ch.attackScale,
                            decayScale = ch.decayScale,
                            trackGain = trackGain,
                            trackPan = trackPan
                        )
                        if (swingDelaySamples > 8) {
                            delayedVoices.add(PendingScheduledVoice(swingDelaySamples, voice))
                        } else {
                            enqueueActiveVoice(voice)
                        }
                    }
                }
            }
            val notes = pattern.notesByChannel[ch.id]
            if (notes != null) {
                for (n in notes.indices) {
                    val note = notes[n]
                    if (note.startStep >= stepIdx && note.startStep < stepIdx + 1f) {
                        val fracDelay = ((note.startStep - stepIdx) * samplesPerStep).toInt()
                        val totalDelay = (fracDelay + swingDelaySamples).coerceAtLeast(0)
                        val voice = VoiceFactory.create(
                            channelId = ch.id,
                            type = ch.instrumentType,
                            midiPitch = note.pitch,
                            velocity = note.velocity,
                            durationSeconds = (note.durationSteps * secPerStep).coerceAtLeast(0.18f),
                            pitchOffset = ch.pitchSemitones,
                            attackScale = ch.attackScale,
                            decayScale = ch.decayScale,
                            trackGain = trackGain,
                            trackPan = trackPan
                        )
                        if (totalDelay > 8) {
                            delayedVoices.add(PendingScheduledVoice(totalDelay, voice))
                        } else {
                            enqueueActiveVoice(voice)
                        }
                    }
                }
            }
        }
    }

    private fun scheduleSongStep(proj: DawProject, bar: Int, stepInBar: Int, samplesPerStep: Double) {
        val anyTrackSolo = proj.playlistTracks.any { it.soloed }
        val seenTrackPattern = HashSet<Long>(8)
        for (cIdx in proj.playlistClips.indices) {
            val clip = proj.playlistClips[cIdx]
            if (bar < clip.startBar || bar >= clip.startBar + clip.lengthBars) continue
            val track = proj.playlistTracks.firstOrNull { it.id == clip.trackId } ?: continue
            val audible = if (anyTrackSolo) track.soloed else !track.muted
            if (!audible) continue
            // Only deduplicate identical pattern on the exact SAME track so multi-track overlaps always play!
            val dedupKey = (clip.trackId.hashCode().toLong() shl 32) or (clip.patternId.hashCode().toLong() and 0xFFFFFFFFL)
            if (!seenTrackPattern.add(dedupKey)) continue
            val pattern = proj.patterns.firstOrNull { it.id == clip.patternId } ?: continue
            val patLen = pattern.lengthSteps.coerceAtLeast(1)
            val patStep = ((bar - clip.startBar) * 16 + stepInBar) % patLen
            val swingDelay = if (stepInBar % 2 == 1) (pattern.swing * 0.45f * samplesPerStep).toInt() else 0
            schedulePatternStep(proj, pattern, patStep, samplesPerStep, swingDelay, track.volume, track.pan)
        }
    }

    fun release() {
        released = true
        isPlaying = false
        val t = audioThread
        audioThread = null
        t?.interrupt()
        if (t != null && t !== Thread.currentThread()) {
            try {
                t.join(150)
            } catch (_: InterruptedException) {
            }
        }
        activeVoices.clear()
        delayedVoices.clear()
        channelFxStates.clear()
        vocalFxStates.clear()
        busStates.clear()
        wavCache.clear()
        masterBus.reset()
        masteringProc.reset()
    }
}
