package com.example.audio

import com.example.data.model.InstrumentType
import com.example.data.model.MusicTheory
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

const val SAMPLE_RATE = 44100

class Voice(
    val channelId: String,
    val type: InstrumentType,
    val baseFreq: Float,
    val velocity: Float,
    val totalSamples: Int,
    val attackScale: Float = 1f,
    val decayScale: Float = 1f,
    val trackGain: Float = 1f,
    val trackPan: Float = 0f
) {
    var age: Int = 0
    var phase: Double = 0.0
    var phase2: Double = 0.0
    var phase3: Double = 0.0
    var filterState: Float = 0f
    var filterState2: Float = 0f
    var prevNoise: Float = 0f
    var done: Boolean = false
    private var stealing: Boolean = false
    private var stealSamplesLeft: Int = 0
    private val rng = Random(channelId.hashCode() xor totalSamples xor baseFreq.toInt())

    fun beginFastFadeOut(fadeSamples: Int = 128) {
        if (!stealing) {
            stealing = true
            stealSamplesLeft = fadeSamples.coerceAtLeast(16)
        }
    }

    fun nextSample(): Float {
        if (age >= totalSamples) {
            done = true
            return 0f
        }
        val t = age.toFloat() / SAMPLE_RATE.toFloat()
        val dur = totalSamples.toFloat() / SAMPLE_RATE.toFloat()
        val rel = ((dur - t) / 0.045f).coerceIn(0f, 1f)
        // Micro 1.5ms fade-in removes start-of-waveform clicks on tonal instruments
        val antiClickIn = if (type.isDrum || age >= 64) 1f else (age / 64f)
        val out = when (type) {
            InstrumentType.LOG_DRUM_DEEP -> synthLogDrum(t, dur, punch = 1.0f, warmth = 1.4f)
            InstrumentType.LOG_DRUM_MELODIC -> synthLogDrum(t, dur, punch = 0.85f, warmth = 1.85f)
            InstrumentType.KICK_AMAPIANO -> synthKick(t, startMult = 2.6f, dropRate = 24f, decay = 4.2f, drive = 1.3f)
            InstrumentType.KICK_808 -> synthKick(t, startMult = 3.8f, dropRate = 34f, decay = 3.4f, drive = 1.85f)
            InstrumentType.SNARE_CRISP -> synthSnare(t)
            InstrumentType.CLAP_WIDE -> synthClap(t)
            InstrumentType.HIHAT_CLOSED -> synthHat(t, decay = 48f, brightness = 0.82f)
            InstrumentType.HIHAT_OPEN -> synthHat(t, decay = 6.8f, brightness = 0.78f)
            InstrumentType.DRILL_HAT -> synthHat(t, decay = 34f, brightness = 0.94f)
            InstrumentType.SHAKER_AMAPIANO -> synthShaker(t)
            InstrumentType.CONGA_PERC -> synthConga(t)
            InstrumentType.BASS_DEEP_SUB -> synthSubBass(t, rel, slide = false)
            InstrumentType.BASS_SLIDING_808 -> synthSubBass(t, rel, slide = true)
            InstrumentType.PIANO_SOULFUL -> synthElectricPiano(t, rel, bright = 1.0f)
            InstrumentType.PIANO_ACOUSTIC -> synthElectricPiano(t, rel, bright = 1.45f)
            InstrumentType.PIANO_DARK -> synthDarkPiano(t, rel)
            InstrumentType.PAD_ATMOSPHERIC -> synthPad(t, dur)
            InstrumentType.STRINGS_ENSEMBLE -> synthStrings(t, dur)
            InstrumentType.SYNTH_LEAD -> synthLead(t, rel)
            InstrumentType.GUITAR_PLUCK -> synthGuitar(t, rel)
            InstrumentType.BELL_SOFT -> synthBell(t, rel)
            InstrumentType.PLUCK_SYNTH -> synthPluck(t, rel)
        }
        var sample = out * velocity * trackGain * antiClickIn
        if (stealing) {
            if (stealSamplesLeft <= 0) {
                done = true
                return 0f
            }
            sample *= (stealSamplesLeft / 128f).coerceIn(0f, 1f)
            stealSamplesLeft--
        }
        age++
        return sample.coerceIn(-1.5f, 1.5f)
    }

    private fun synthLogDrum(t: Float, dur: Float, punch: Float, warmth: Float): Float {
        // Signature South African Amapiano log drum: pitch drop + woody FM overtone + soft clip
        val pitchEnv = 1.0f + 1.65f * exp(-t * 36f)
        val bodyFreq = baseFreq * pitchEnv
        phase += bodyFreq.toDouble() / SAMPLE_RATE
        phase2 += (bodyFreq * 2.01).toDouble() / SAMPLE_RATE
        phase3 += (bodyFreq * 3.0).toDouble() / SAMPLE_RATE

        val fmMod = sin(phase2 * 2.0 * PI).toFloat() * exp(-t * 18f) * 1.35f * punch
        val sub = sin(phase * 2.0 * PI + fmMod).toFloat()
        val wood = sin(phase3 * 2.0 * PI).toFloat() * exp(-t * 28f) * 0.25f
        val click = (rng.nextFloat() * 2f - 1f) * exp(-t * 140f) * 0.16f
        val env = (1f - exp(-t * 260f / attackScale.coerceAtLeast(0.4f))) * exp(-t * (4.2f / decayScale.coerceAtLeast(0.4f)))
        val rel = ((dur - t) / 0.04f).coerceIn(0f, 1f)
        return tanh(((sub + wood + click) * env * warmth).toDouble()).toFloat() * 0.92f * rel
    }

    private fun synthKick(t: Float, startMult: Float, dropRate: Float, decay: Float, drive: Float): Float {
        val freq = baseFreq + baseFreq * startMult * exp(-t * dropRate)
        phase += freq.toDouble() / SAMPLE_RATE
        val body = sin(phase * 2.0 * PI).toFloat()
        val click = exp(-t * 180f) * sin(t * 2800f) * 0.28f
        val env = exp(-t * decay / decayScale.coerceAtLeast(0.4f))
        return tanh(((body + click) * env * drive).toDouble()).toFloat() * 0.9f
    }

    private fun synthSnare(t: Float): Float {
        val toneFreq = 185f + 130f * exp(-t * 42f)
        phase += toneFreq.toDouble() / SAMPLE_RATE
        val body = sin(phase * 2.0 * PI).toFloat() * exp(-t * 24f) * 0.55f
        val white = rng.nextFloat() * 2f - 1f
        val hp = white - prevNoise
        prevNoise = white * 0.65f + prevNoise * 0.35f
        val snap = hp * exp(-t * 15f / decayScale.coerceAtLeast(0.4f)) * 0.62f
        return tanh(((body + snap) * 1.4f).toDouble()).toFloat() * 0.78f
    }

    private fun synthClap(t: Float): Float {
        val white = rng.nextFloat() * 2f - 1f
        filterState = filterState * 0.5f + white * 0.5f
        val bp = white - filterState
        // Multi-tap layered clap envelope
        val burst = when {
            t < 0.008f -> exp(-t * 160f)
            t < 0.017f -> exp(-(t - 0.008f) * 140f)
            t < 0.026f -> exp(-(t - 0.017f) * 120f)
            else -> exp(-(t - 0.026f) * 11f / decayScale.coerceAtLeast(0.4f))
        }
        return (bp * burst * 0.9f).coerceIn(-1f, 1f)
    }

    private fun synthHat(t: Float, decay: Float, brightness: Float): Float {
        // Metallic inharmonic oscillator bank + high-pass noise
        val f = 310.0
        phase += f * 1.0 / SAMPLE_RATE
        phase2 += f * 1.447 / SAMPLE_RATE
        phase3 += f * 1.617 / SAMPLE_RATE
        val metal = (sin(phase * 2 * PI) + sin(phase2 * 2 * PI) + sin(phase3 * 2 * PI)).toFloat() * 0.22f
        val white = rng.nextFloat() * 2f - 1f
        val hp = white - prevNoise
        prevNoise = white * (1f - brightness) + prevNoise * brightness
        val env = exp(-t * decay / decayScale.coerceAtLeast(0.4f))
        return (hp * 0.7f + metal) * env * 0.68f
    }

    private fun synthShaker(t: Float): Float {
        val white = rng.nextFloat() * 2f - 1f
        // Bandpass around upper mids for silky Amapiano shaker texture
        val hp = white - prevNoise
        prevNoise = prevNoise * 0.55f + white * 0.45f
        filterState = filterState * 0.6f + hp * 0.4f
        val attack = (1f - exp(-t * 180f)).coerceIn(0f, 1f)
        val env = attack * exp(-t * 24f / decayScale.coerceAtLeast(0.4f))
        return filterState * env * 0.85f
    }

    private fun synthConga(t: Float): Float {
        val f = baseFreq * (1f + 0.38f * exp(-t * 48f))
        phase += f.toDouble() / SAMPLE_RATE
        phase2 += (f * 1.56).toDouble() / SAMPLE_RATE
        val tone = sin(phase * 2 * PI).toFloat() + 0.28f * sin(phase2 * 2 * PI).toFloat() * exp(-t * 24f)
        val slap = (rng.nextFloat() * 2f - 1f) * exp(-t * 150f) * 0.2f
        val env = exp(-t * 9.5f / decayScale.coerceAtLeast(0.4f))
        return tanh(((tone + slap) * env * 1.2f).toDouble()).toFloat() * 0.78f
    }

    private fun synthSubBass(t: Float, rel: Float, slide: Boolean): Float {
        val glide = if (slide) 1f + 0.22f * exp(-t * 11f) else 1f
        val f = baseFreq * glide
        phase += f.toDouble() / SAMPLE_RATE
        phase2 += (f * 2.0).toDouble() / SAMPLE_RATE
        val raw = sin(phase * 2 * PI).toFloat() + 0.24f * sin(phase2 * 2 * PI).toFloat()
        val attack = (1f - exp(-t * 160f)).coerceIn(0f, 1f)
        val env = attack * exp(-t * (if (slide) 1.8f else 2.2f) / decayScale.coerceAtLeast(0.4f)) * rel
        val drive = if (slide) 1.65f else 1.25f
        return tanh((raw * env * drive).toDouble()).toFloat() * 0.88f
    }

    private fun synthElectricPiano(t: Float, rel: Float, bright: Float): Float {
        phase += baseFreq.toDouble() / SAMPLE_RATE
        phase2 += (baseFreq * 2.001).toDouble() / SAMPLE_RATE
        phase3 += (baseFreq * 4.0).toDouble() / SAMPLE_RATE
        val tineMod = sin(phase3 * 2 * PI).toFloat() * exp(-t * 8.5f) * 0.65f * bright
        val fundamental = sin(phase * 2 * PI + tineMod).toFloat()
        val second = sin(phase2 * 2 * PI).toFloat() * 0.26f * exp(-t * 2.8f)
        val attack = (1f - exp(-t * 220f / attackScale.coerceAtLeast(0.4f))).coerceIn(0f, 1f)
        val env = attack * exp(-t * 1.8f / decayScale.coerceAtLeast(0.4f)) * rel
        return (fundamental + second) * env * 0.42f
    }

    private fun synthDarkPiano(t: Float, rel: Float): Float {
        phase += baseFreq.toDouble() / SAMPLE_RATE
        phase2 += (baseFreq * 2.0).toDouble() / SAMPLE_RATE
        phase3 += (baseFreq * 3.0).toDouble() / SAMPLE_RATE
        val raw = sin(phase * 2 * PI).toFloat() * 0.78f +
            sin(phase2 * 2 * PI).toFloat() * 0.34f * exp(-t * 3.8f) +
            sin(phase3 * 2 * PI).toFloat() * 0.16f * exp(-t * 6.5f)
        // Warm dark low-pass filter
        val alpha = (0.14f + 0.18f * exp(-t * 5f)).coerceIn(0.05f, 0.5f)
        filterState += alpha * (raw - filterState)
        val attack = (1f - exp(-t * 160f)).coerceIn(0f, 1f)
        val env = attack * exp(-t * 1.6f / decayScale.coerceAtLeast(0.4f)) * rel
        return filterState * env * 0.55f
    }

    private fun synthPad(t: Float, dur: Float): Float {
        // Lush detuned triple-oscillator atmospheric pad
        phase += (baseFreq * 0.996).toDouble() / SAMPLE_RATE
        phase2 += baseFreq.toDouble() / SAMPLE_RATE
        phase3 += (baseFreq * 1.005).toDouble() / SAMPLE_RATE
        val tri1 = (2.0 * kotlin.math.abs(2.0 * (phase - kotlin.math.floor(phase + 0.5))) - 1.0).toFloat()
        val saw2 = (2.0 * (phase2 - kotlin.math.floor(phase2)) - 1.0).toFloat() * 0.45f
        val tri3 = (2.0 * kotlin.math.abs(2.0 * (phase3 - kotlin.math.floor(phase3 + 0.5))) - 1.0).toFloat()
        val raw = (tri1 + saw2 + tri3) * 0.32f
        filterState += 0.08f * (raw - filterState)
        filterState2 += 0.08f * (filterState - filterState2)
        val attTime = (0.18f * attackScale).coerceIn(0.04f, dur * 0.45f)
        val attack = (t / attTime).coerceIn(0f, 1f)
        val release = ((dur - t) / 0.25f).coerceIn(0f, 1f)
        return filterState2 * attack * release * 0.48f
    }

    private fun synthStrings(t: Float, dur: Float): Float {
        val vib = 1.0 + 0.004 * sin(t * 2 * PI * 5.2)
        phase += (baseFreq * vib).toDouble() / SAMPLE_RATE
        phase2 += (baseFreq * 1.004 * vib).toDouble() / SAMPLE_RATE
        val saw1 = (2.0 * (phase - kotlin.math.floor(phase)) - 1.0).toFloat()
        val saw2 = (2.0 * (phase2 - kotlin.math.floor(phase2)) - 1.0).toFloat()
        val raw = (saw1 + saw2) * 0.25f
        filterState += 0.11f * (raw - filterState)
        val attack = (t / 0.22f).coerceIn(0f, 1f)
        val release = ((dur - t) / 0.24f).coerceIn(0f, 1f)
        return filterState * attack * release * 0.46f
    }

    private fun synthLead(t: Float, rel: Float): Float {
        val vib = 1.0 + 0.006 * sin(t * 2 * PI * 5.6)
        phase += (baseFreq * vib).toDouble() / SAMPLE_RATE
        phase2 += (baseFreq * 2.002 * vib).toDouble() / SAMPLE_RATE
        val raw = sin(phase * 2 * PI).toFloat() * 0.7f +
            (2.0 * (phase2 - kotlin.math.floor(phase2)) - 1.0).toFloat() * 0.22f
        filterState += 0.22f * (raw - filterState)
        val attack = (1f - exp(-t * 95f)).coerceIn(0f, 1f)
        return filterState * attack * rel * 0.42f
    }

    private fun synthGuitar(t: Float, rel: Float): Float {
        phase += baseFreq.toDouble() / SAMPLE_RATE
        phase2 += (baseFreq * 2.0).toDouble() / SAMPLE_RATE
        phase3 += (baseFreq * 3.0).toDouble() / SAMPLE_RATE
        val pluck = sin(phase * 2 * PI).toFloat() * 0.75f +
            sin(phase2 * 2 * PI).toFloat() * 0.35f * exp(-t * 7f) +
            sin(phase3 * 2 * PI).toFloat() * 0.2f * exp(-t * 14f)
        val env = (1f - exp(-t * 420f)) * exp(-t * 3.1f / decayScale.coerceAtLeast(0.4f)) * rel
        return pluck * env * 0.5f
    }

    private fun synthBell(t: Float, rel: Float): Float {
        // FM metallic glass bell with shimmering inharmonic ratio
        phase += baseFreq.toDouble() / SAMPLE_RATE
        phase2 += (baseFreq * 2.756).toDouble() / SAMPLE_RATE
        phase3 += (baseFreq * 5.404).toDouble() / SAMPLE_RATE
        val mod = sin(phase2 * 2 * PI).toFloat() * exp(-t * 4.5f) * 1.15f
        val body = sin(phase * 2 * PI + mod).toFloat()
        val overtone = sin(phase3 * 2 * PI).toFloat() * exp(-t * 9.5f) * 0.22f
        val attack = (1f - exp(-t * 340f / attackScale.coerceAtLeast(0.4f))).coerceIn(0f, 1f)
        val env = attack * exp(-t * 2.1f / decayScale.coerceAtLeast(0.4f)) * rel
        return (body + overtone) * env * 0.38f
    }

    private fun synthPluck(t: Float, rel: Float): Float {
        // Modern bright detuned synth pluck with snappy low-pass filter envelope
        phase += baseFreq.toDouble() / SAMPLE_RATE
        phase2 += (baseFreq * 1.005).toDouble() / SAMPLE_RATE
        val saw1 = (2.0 * (phase - kotlin.math.floor(phase)) - 1.0).toFloat()
        val saw2 = (2.0 * (phase2 - kotlin.math.floor(phase2)) - 1.0).toFloat()
        val raw = (saw1 + saw2) * 0.4f
        val alpha = (0.09f + 0.55f * exp(-t * 14f)).coerceIn(0.05f, 0.72f)
        filterState += alpha * (raw - filterState)
        val attack = (1f - exp(-t * 300f / attackScale.coerceAtLeast(0.4f))).coerceIn(0f, 1f)
        val env = attack * exp(-t * 4.2f / decayScale.coerceAtLeast(0.4f)) * rel
        return filterState * env * 0.62f
    }
}

object VoiceFactory {
    fun create(
        channelId: String,
        type: InstrumentType,
        midiPitch: Int,
        velocity: Float,
        durationSeconds: Float,
        pitchOffset: Int = 0,
        attackScale: Float = 1f,
        decayScale: Float = 1f,
        trackGain: Float = 1f,
        trackPan: Float = 0f
    ): Voice {
        val clampedPitch = (midiPitch + pitchOffset).coerceIn(24, 96)
        val freq = MusicTheory.midiToFreq(clampedPitch.toFloat())
        val durSec = when {
            type.isDrum -> durationSeconds.coerceIn(0.18f, 1.4f)
            type == InstrumentType.LOG_DRUM_DEEP || type == InstrumentType.LOG_DRUM_MELODIC -> durationSeconds.coerceIn(0.28f, 1.6f)
            else -> durationSeconds.coerceIn(0.2f, 4.2f)
        }
        return Voice(
            channelId = channelId,
            type = type,
            baseFreq = freq,
            velocity = velocity.coerceIn(0.05f, 1.2f),
            totalSamples = (durSec * SAMPLE_RATE).toInt().coerceAtLeast(64),
            attackScale = attackScale,
            decayScale = decayScale,
            trackGain = trackGain.coerceIn(0f, 1.5f),
            trackPan = trackPan.coerceIn(-1f, 1f)
        )
    }
}
