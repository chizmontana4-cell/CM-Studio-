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
import com.example.data.model.MixBusType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

private const val TAG = "RealTimeAudioEngine"
private const val BUFFER_FRAMES = 512

data class TransportSnapshot(
    val isPlaying: Boolean = false,
    val currentBar: Int = 0,
    val currentStep: Int = 0,
    val masterPeakL: Float = 0f,
    val masterPeakR: Float = 0f,
    val channelPeaks: Map<String, Float> = emptyMap(),
    val vocalTrackPeaks: Map<String, Float> = emptyMap(),
    val busPeaks: Map<MixBusType, Float> = emptyMap(),
    val masterClipping: Boolean = false
)

class RealTimeAudioEngine {
    @Volatile private var project: DawProject? = null
    @Volatile private var isPlaying: Boolean = false
    @Volatile private var loopSongMode: Boolean = false
    @Volatile private var metronomeEnabled: Boolean = false
    @Volatile private var released: Boolean = false

    private val pendingVoices = ConcurrentLinkedQueue<Voice>()
    private val activeVoices = mutableListOf<Voice>()
    private val channelFxStates = ConcurrentHashMap<String, ChannelFxState>()
    private val vocalFxStates = ConcurrentHashMap<String, VocalFxState>()
    private val busStates = ConcurrentHashMap<MixBusType, BusProcessorState>()
    private val wavCache = ConcurrentHashMap<String, WavFileReader.PcmData>()
    private val masterBus = MasterFxBus()
    private val masteringProc = MasteringProcessor()

    private val _transportState = MutableStateFlow(TransportSnapshot())
    val transportState: StateFlow<TransportSnapshot> = _transportState.asStateFlow()

    private var audioThread: Thread? = null
    private var sampleCursor: Double = 0.0
    private var lastTriggeredStepIndex: Int = -1
    private var lastSongBar: Int = 0
    private var metroAge: Int = 100000
    private var metroAccent: Boolean = false

    @Synchronized
    fun startEngine() {
        if (audioThread != null || released) return
        audioThread = Thread(::renderLoop, "CM-AudioEngine").apply {
            isDaemon = true
            start()
        }
    }

    fun updateProject(newProject: DawProject) {
        project = newProject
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
        val proj = project ?: return
        val samplesPerBar = (SAMPLE_RATE * 60.0 / proj.bpm.coerceIn(55, 200)) * 4.0
        sampleCursor = (bar.coerceAtLeast(0) * samplesPerBar)
        lastTriggeredStepIndex = -1
        lastSongBar = bar.coerceAtLeast(0)
    }

    fun play() {
        startEngine()
        if (!isPlaying) isPlaying = true
    }

    fun pause() {
        isPlaying = false
    }

    fun stop() {
        isPlaying = false
        sampleCursor = 0.0
        lastTriggeredStepIndex = -1
        lastSongBar = 0
        _transportState.value = TransportSnapshot(isPlaying = false, currentBar = 0, currentStep = 0)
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
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        } catch (_: Throwable) {
        }
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(BUFFER_FRAMES * 4)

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
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize AudioTrack", e)
            return
        }

        val pcmOut = ShortArray(BUFFER_FRAMES * 2)
        val channelPair = FloatArray(2)
        val instBusPair = FloatArray(2)
        val vocalBusPair = FloatArray(2)
        val backingBusPair = FloatArray(2)
        val masterPair = FloatArray(2)
        val reverbSendPair = FloatArray(2)
        val perChannelAccum = HashMap<String, Float>()
        val perChannelPeak = HashMap<String, Float>()
        val perVocalPeak = HashMap<String, Float>()
        var meterTick = 0

        try {
            track.play()
            while (!released) {
                val proj = project
                val bpm = (proj?.bpm ?: 112).coerceIn(55, 200)
                val samplesPerStep = (SAMPLE_RATE * 60.0) / bpm / 4.0
                val samplesPerBar = samplesPerStep * 16.0

                while (true) {
                    val v = pendingVoices.poll() ?: break
                    activeVoices.add(v)
                }
                while (activeVoices.size > 48) activeVoices.removeAt(0)

                var blockPeakL = 0f
                var blockPeakR = 0f
                var blockClipped = false
                var peakInstBus = 0f
                var peakVocBus = 0f
                var peakBackBus = 0f

                for (frame in 0 until BUFFER_FRAMES) {
                    if (isPlaying && proj != null) {
                        val pattern = proj.activePattern
                        val patSteps = pattern?.lengthSteps ?: 16
                        val totalSongSteps = (proj.totalBars * 16).coerceAtLeast(16)
                        val loopLength = if (loopSongMode) totalSongSteps else patSteps
                        val absStep = (sampleCursor / samplesPerStep).toInt()
                        val wrappedStep = absStep % loopLength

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
                                val swingDelay = if (stepInBar % 2 == 1) pattern.swing * 0.45f else 0f
                                schedulePatternStep(proj, pattern, wrappedStep, samplesPerStep, swingDelay)
                            }
                        }

                        sampleCursor += 1.0
                        if (sampleCursor >= loopLength * samplesPerStep) {
                            sampleCursor -= loopLength * samplesPerStep
                        }
                    }

                    // Mix active synth/drum voices grouped by channel
                    perChannelAccum.clear()
                    val it = activeVoices.iterator()
                    while (it.hasNext()) {
                        val v = it.next()
                        val s = v.nextSample()
                        if (v.done) it.remove()
                        else perChannelAccum[v.channelId] = (perChannelAccum[v.channelId] ?: 0f) + s
                    }

                    instBusPair[0] = 0f; instBusPair[1] = 0f
                    vocalBusPair[0] = 0f; vocalBusPair[1] = 0f
                    backingBusPair[0] = 0f; backingBusPair[1] = 0f
                    reverbSendPair[0] = 0f; reverbSendPair[1] = 0f

                    if (proj != null) {
                        val anySolo = proj.channels.any { it.soloed }
                        for (ch in proj.channels) {
                            val raw = perChannelAccum[ch.id] ?: continue
                            val audible = if (anySolo) ch.soloed else !ch.muted
                            if (!audible) continue
                            val fxState = channelFxStates.getOrPut(ch.id) { ChannelFxState() }
                            channelPair[0] = 0f; channelPair[1] = 0f
                            val chPeak = fxState.processSample(raw, ch.fx, channelPair)
                            instBusPair[0] += channelPair[0]
                            instBusPair[1] += channelPair[1]
                            if (ch.fx.reverbEnabled && ch.fx.reverbMix > 0.01f) {
                                reverbSendPair[0] += channelPair[0] * ch.fx.reverbMix
                                reverbSendPair[1] += channelPair[1] * ch.fx.reverbMix
                            }
                            perChannelPeak[ch.id] = max(perChannelPeak[ch.id] ?: 0f, chPeak)
                        }

                        // Mix multitrack recorded vocal clips synchronously when playing in Song Mode (or overdubbing)
                        if (isPlaying && proj.vocalTracks.isNotEmpty()) {
                            val playPosMs = (sampleCursor * 1000.0 / SAMPLE_RATE) + proj.inputLatencyMs
                            val anyVocalSolo = proj.vocalTracks.any { it.soloed }
                            for (vt in proj.vocalTracks) {
                                val audible = if (anyVocalSolo) vt.soloed else !vt.muted
                                if (!audible) continue
                                var rawL = 0f
                                var rawR = 0f
                                for (clip in vt.clips) {
                                    val take = vt.takes.find { it.id == clip.takeId } ?: continue
                                    val pcm = wavCache[take.filePath] ?: continue
                                    val clipStartMs = (clip.startBar * samplesPerBar * 1000.0 / SAMPLE_RATE) + clip.offsetMs
                                    val relMs = playPosMs - clipStartMs
                                    val effEndMs = if (clip.trimEndMs > clip.trimStartMs) clip.trimEndMs else take.durationMs
                                    val effDurMs = (effEndMs - clip.trimStartMs).coerceAtLeast(0L)
                                    if (relMs >= 0.0 && relMs < effDurMs) {
                                        val srcSampleIdx = (((relMs + clip.trimStartMs) / 1000.0) * pcm.sampleRate).toInt()
                                        if (srcSampleIdx in pcm.samplesMonoOrL.indices) {
                                            var fade = 1f
                                            if (clip.fadeInMs > 0 && relMs < clip.fadeInMs) {
                                                fade *= (relMs / clip.fadeInMs).toFloat().coerceIn(0f, 1f)
                                            }
                                            val remainingMs = effDurMs - relMs
                                            if (clip.fadeOutMs > 0 && remainingMs < clip.fadeOutMs) {
                                                fade *= (remainingMs / clip.fadeOutMs).toFloat().coerceIn(0f, 1f)
                                            }
                                            val g = clip.gain * fade
                                            rawL += pcm.samplesMonoOrL[srcSampleIdx] * g
                                            rawR += pcm.samplesR[srcSampleIdx] * g
                                        }
                                    }
                                }
                                if (rawL != 0f || rawR != 0f) {
                                    val vfx = vocalFxStates.getOrPut(vt.id) { VocalFxState() }
                                    val targetBus = when (vt.bus) {
                                        MixBusType.INSTRUMENTAL -> instBusPair
                                        MixBusType.VOCAL -> vocalBusPair
                                        MixBusType.BACKING -> backingBusPair
                                    }
                                    val vp = vfx.processStereoSample(rawL, rawR, vt.fx, vt.volume, vt.pan, targetBus, reverbSendPair)
                                    perVocalPeak[vt.id] = max(perVocalPeak[vt.id] ?: 0f, vp)
                                }
                            }
                        }

                        // Sub-Bus Processing (Instrumental / Vocal / Backing)
                        val anyBusSolo = proj.busSettings.values.any { it.soloed }
                        val instSet = proj.busSettings[MixBusType.INSTRUMENTAL] ?: BusSettings()
                        val vocSet = proj.busSettings[MixBusType.VOCAL] ?: BusSettings()
                        val backSet = proj.busSettings[MixBusType.BACKING] ?: BusSettings()

                        peakInstBus = max(peakInstBus, if (!anyBusSolo || instSet.soloed) {
                            busStates.getOrPut(MixBusType.INSTRUMENTAL) { BusProcessorState() }.processInPlace(instBusPair, instSet)
                        } else { instBusPair[0] = 0f; instBusPair[1] = 0f; 0f })

                        peakVocBus = max(peakVocBus, if (!anyBusSolo || vocSet.soloed) {
                            busStates.getOrPut(MixBusType.VOCAL) { BusProcessorState() }.processInPlace(vocalBusPair, vocSet)
                        } else { vocalBusPair[0] = 0f; vocalBusPair[1] = 0f; 0f })

                        peakBackBus = max(peakBackBus, if (!anyBusSolo || backSet.soloed) {
                            busStates.getOrPut(MixBusType.BACKING) { BusProcessorState() }.processInPlace(backingBusPair, backSet)
                        } else { backingBusPair[0] = 0f; backingBusPair[1] = 0f; 0f })
                    }

                    var dryL = instBusPair[0] + vocalBusPair[0] + backingBusPair[0]
                    var dryR = instBusPair[1] + vocalBusPair[1] + backingBusPair[1]

                    // Audition preview straight to master
                    val aud = perChannelAccum["__audition__"]
                    if (aud != null) {
                        dryL += aud * 0.72f
                        dryR += aud * 0.72f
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

                    val mfx = proj?.masterFx ?: com.example.data.model.MasterFx()
                    masterBus.processMaster(dryL, dryR, reverbSendPair[0], reverbSendPair[1], mfx, masterPair)

                    // Apply Mastering Engine (respects A/B Bypass!)
                    if (proj != null) {
                        masteringProc.process(masterPair, proj.mastering)
                    }

                    val outL = masterPair[0]
                    val outR = masterPair[1]
                    val peakNow = max(abs(outL), abs(outR))
                    if (peakNow >= 0.99f) blockClipped = true
                    blockPeakL = max(blockPeakL, abs(outL))
                    blockPeakR = max(blockPeakR, abs(outR))

                    pcmOut[frame * 2] = (outL.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                    pcmOut[frame * 2 + 1] = (outR.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                }

                track.write(pcmOut, 0, pcmOut.size)

                meterTick++
                if (meterTick >= 3) {
                    meterTick = 0
                    val stepShown = (lastTriggeredStepIndex.coerceAtLeast(0)) % 16
                    _transportState.value = TransportSnapshot(
                        isPlaying = isPlaying,
                        currentBar = if (loopSongMode) lastSongBar else 0,
                        currentStep = stepShown,
                        masterPeakL = blockPeakL.coerceIn(0f, 1f),
                        masterPeakR = blockPeakR.coerceIn(0f, 1f),
                        channelPeaks = perChannelPeak.toMap(),
                        vocalTrackPeaks = perVocalPeak.toMap(),
                        busPeaks = mapOf(
                            MixBusType.INSTRUMENTAL to peakInstBus.coerceIn(0f, 1f),
                            MixBusType.VOCAL to peakVocBus.coerceIn(0f, 1f),
                            MixBusType.BACKING to peakBackBus.coerceIn(0f, 1f)
                        ),
                        masterClipping = blockClipped
                    )
                    perChannelPeak.keys.toList().forEach { k -> perChannelPeak[k] = (perChannelPeak[k] ?: 0f) * 0.65f }
                    perVocalPeak.keys.toList().forEach { k -> perVocalPeak[k] = (perVocalPeak[k] ?: 0f) * 0.65f }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Audio render loop error", e)
        } finally {
            try {
                track.stop()
                track.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun schedulePatternStep(
        proj: DawProject,
        pattern: com.example.data.model.Pattern,
        stepIdx: Int,
        samplesPerStep: Double,
        swingOffset: Float
    ) {
        val secPerStep = (samplesPerStep / SAMPLE_RATE).toFloat()
        proj.channels.forEach { ch ->
            pattern.stepsByChannel[ch.id]?.forEach { st ->
                if (st.stepIndex == stepIdx) {
                    activeVoices.add(
                        VoiceFactory.create(
                            channelId = ch.id,
                            type = ch.instrumentType,
                            midiPitch = ch.instrumentType.defaultPitch + st.pitchOffset,
                            velocity = st.velocity * (1f - swingOffset * 0.1f),
                            durationSeconds = if (ch.instrumentType.isDrum) 0.55f else secPerStep * 1.4f,
                            pitchOffset = ch.pitchSemitones,
                            attackScale = ch.attackScale,
                            decayScale = ch.decayScale
                        )
                    )
                }
            }
            pattern.notesByChannel[ch.id]?.forEach { note ->
                if (note.startStep >= stepIdx && note.startStep < stepIdx + 1f) {
                    activeVoices.add(
                        VoiceFactory.create(
                            channelId = ch.id,
                            type = ch.instrumentType,
                            midiPitch = note.pitch,
                            velocity = note.velocity,
                            durationSeconds = (note.durationSteps * secPerStep).coerceAtLeast(0.18f),
                            pitchOffset = ch.pitchSemitones,
                            attackScale = ch.attackScale,
                            decayScale = ch.decayScale
                        )
                    )
                }
            }
        }
    }

    private fun scheduleSongStep(proj: DawProject, bar: Int, stepInBar: Int, samplesPerStep: Double) {
        val anyTrackSolo = proj.playlistTracks.any { it.soloed }
        val activeClips = proj.playlistClips.filter { clip ->
            val t = proj.playlistTracks.find { it.id == clip.trackId }
            val audible = t != null && if (anyTrackSolo) t.soloed else !t.muted
            audible && bar >= clip.startBar && bar < clip.startBar + clip.lengthBars
        }
        val seenPatterns = mutableSetOf<String>()
        activeClips.forEach { clip ->
            if (seenPatterns.add(clip.patternId)) {
                val pattern = proj.patterns.find { it.id == clip.patternId } ?: return@forEach
                val patStep = ((bar - clip.startBar) * 16 + stepInBar) % pattern.lengthSteps.coerceAtLeast(1)
                schedulePatternStep(proj, pattern, patStep, samplesPerStep, 0f)
            }
        }
    }

    fun release() {
        released = true
        isPlaying = false
        audioThread?.interrupt()
        audioThread = null
        activeVoices.clear()
        channelFxStates.clear()
        vocalFxStates.clear()
        busStates.clear()
        wavCache.clear()
        masterBus.reset()
        masteringProc.reset()
    }
}
