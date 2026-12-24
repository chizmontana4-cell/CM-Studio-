package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import android.util.Log
import com.example.data.model.Channel
import com.example.data.model.DawProject
import com.example.data.model.InstrumentType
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
    val channelPeaks: Map<String, Float> = emptyMap()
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
    private val masterBus = MasterFxBus()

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

    fun setLoopSongMode(songMode: Boolean) {
        loopSongMode = songMode
    }

    fun setMetronome(enabled: Boolean) {
        metronomeEnabled = enabled
    }

    fun play() {
        startEngine()
        if (!isPlaying) {
            isPlaying = true
        }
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
            // Ignored on host JVM tests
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
        val masterPair = FloatArray(2)
        val perChannelAccum = HashMap<String, Float>()
        val perChannelPeak = HashMap<String, Float>()
        var meterTick = 0

        try {
            track.play()
            while (!released) {
                val proj = project
                val bpm = (proj?.bpm ?: 112).coerceIn(55, 200)
                val samplesPerStep = (SAMPLE_RATE * 60.0) / bpm / 4.0

                // Drain audition / preview voices
                while (true) {
                    val v = pendingVoices.poll() ?: break
                    activeVoices.add(v)
                }

                // Prevent runaway voice count on low-end phones
                while (activeVoices.size > 48) {
                    activeVoices.removeAt(0)
                }

                var blockPeakL = 0f
                var blockPeakR = 0f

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

                    // Mix active voices grouped by channel
                    perChannelAccum.clear()
                    val it = activeVoices.iterator()
                    while (it.hasNext()) {
                        val v = it.next()
                        val s = v.nextSample()
                        if (v.done) {
                            it.remove()
                        } else {
                            perChannelAccum[v.channelId] = (perChannelAccum[v.channelId] ?: 0f) + s
                        }
                    }

                    var dryL = 0f
                    var dryR = 0f
                    var sendL = 0f
                    var sendR = 0f

                    if (proj != null) {
                        val anySolo = proj.channels.any { it.soloed }
                        for (ch in proj.channels) {
                            val raw = perChannelAccum[ch.id] ?: continue
                            val audible = if (anySolo) ch.soloed else !ch.muted
                            if (!audible) continue
                            val fxState = channelFxStates.getOrPut(ch.id) { ChannelFxState() }
                            channelPair[0] = 0f
                            channelPair[1] = 0f
                            val chPeak = fxState.processSample(raw, ch.fx, channelPair)
                            dryL += channelPair[0]
                            dryR += channelPair[1]
                            if (ch.fx.reverbEnabled && ch.fx.reverbMix > 0.01f) {
                                sendL += channelPair[0] * ch.fx.reverbMix
                                sendR += channelPair[1] * ch.fx.reverbMix
                            }
                            perChannelPeak[ch.id] = max(perChannelPeak[ch.id] ?: 0f, chPeak)
                        }
                    }

                    // Add audition preview straight to bus
                    val aud = perChannelAccum["__audition__"]
                    if (aud != null) {
                        dryL += aud * 0.72f
                        dryR += aud * 0.72f
                    }

                    // Add metronome click
                    if (metroAge < (SAMPLE_RATE * 0.035f).toInt()) {
                        val mt = metroAge.toFloat() / SAMPLE_RATE
                        val mf = if (metroAccent) 1760f else 1175f
                        val click = sin(mt * 2 * PI * mf).toFloat() * exp(-mt * 95f) * 0.25f
                        dryL += click
                        dryR += click
                        metroAge++
                    }

                    val mfx = proj?.masterFx ?: com.example.data.model.MasterFx()
                    masterBus.processMaster(dryL, dryR, sendL, sendR, mfx, masterPair)
                    val outL = masterPair[0]
                    val outR = masterPair[1]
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
                        channelPeaks = perChannelPeak.toMap()
                    )
                    perChannelPeak.keys.toList().forEach { k ->
                        perChannelPeak[k] = (perChannelPeak[k] ?: 0f) * 0.65f
                    }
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
            // Step sequencer hits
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
            // Piano roll notes starting at this step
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
            val track = proj.playlistTracks.find { it.id == clip.trackId }
            val audible = track != null && if (anyTrackSolo) track.soloed else !track.muted
            audible && bar >= clip.startBar && bar < clip.startBar + clip.lengthBars
        }
        if (activeClips.isEmpty()) return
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
        masterBus.reset()
    }
}
