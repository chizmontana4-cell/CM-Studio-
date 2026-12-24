package com.example.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow

/**
 * Shared real-time and offline vocal/audio clip sampler supporting non-destructive
 * Reverse playback, Playback Rate (0.5x..2.0x), and independent Granular Pitch Shift (-12..+12 st).
 * Zero heap allocation in the hot per-sample loop.
 */
object VocalClipSampler {

    private const val GRAIN_MS = 44.0

    fun accumulateClipSample(
        pcm: WavFileReader.PcmData,
        relMs: Double,
        trimStartMs: Long,
        effDurMs: Long,
        fadeInMs: Long,
        fadeOutMs: Long,
        gain: Float,
        reversed: Boolean,
        pitchSemitones: Int,
        playbackRate: Float,
        outLR: FloatArray
    ): Boolean {
        if (effDurMs <= 0L || pcm.samplesMonoOrL.isEmpty()) return false
        val rate = playbackRate.coerceIn(0.5f, 2.0f).toDouble()
        val playDurMs = effDurMs / rate
        if (relMs < 0.0 || relMs >= playDurMs) return false

        val srcOffsetMs = relMs * rate
        val centerMs = if (reversed) {
            (trimStartMs + effDurMs) - srcOffsetMs
        } else {
            trimStartMs + srcOffsetMs
        }
        val minMs = trimStartMs.toDouble()
        val maxMs = (trimStartMs + effDurMs).toDouble()
        val sr = pcm.sampleRate.toDouble()
        val maxIdx = pcm.samplesMonoOrL.lastIndex

        var fade = 1f
        if (fadeInMs > 0L && relMs < fadeInMs) {
            fade *= (relMs / fadeInMs).toFloat().coerceIn(0f, 1f)
        }
        val remMs = playDurMs - relMs
        if (fadeOutMs > 0L && remMs < fadeOutMs) {
            fade *= (remMs / fadeOutMs).toFloat().coerceIn(0f, 1f)
        }
        val g = gain * fade

        if (pitchSemitones == 0) {
            val fIdx = (centerMs / 1000.0) * sr
            val l = lerpSample(pcm.samplesMonoOrL, fIdx, maxIdx)
            val r = lerpSample(pcm.samplesR, fIdx, maxIdx)
            outLR[0] += l * g
            outLR[1] += r * g
            return true
        }

        // Dual overlapping Hann-windowed granular pitch shift (preserves clip duration!)
        val pitchRatio = 2.0.pow(pitchSemitones.coerceIn(-12, 12) / 12.0)
        val deltaRate = pitchRatio - 1.0
        val dir = if (reversed) -1.0 else 1.0

        val phaseA = (relMs / GRAIN_MS) % 1.0
        val phaseB = (phaseA + 0.5) % 1.0
        val winA = 0.5 * (1.0 - cos(2.0 * PI * phaseA))
        val winB = 0.5 * (1.0 - cos(2.0 * PI * phaseB))

        val offsetA = (phaseA - 0.5) * GRAIN_MS * deltaRate * dir
        val offsetB = (phaseB - 0.5) * GRAIN_MS * deltaRate * dir

        val msA = (centerMs + offsetA).coerceIn(minMs, maxMs)
        val msB = (centerMs + offsetB).coerceIn(minMs, maxMs)
        val idxA = (msA / 1000.0) * sr
        val idxB = (msB / 1000.0) * sr

        val lA = lerpSample(pcm.samplesMonoOrL, idxA, maxIdx)
        val rA = lerpSample(pcm.samplesR, idxA, maxIdx)
        val lB = lerpSample(pcm.samplesMonoOrL, idxB, maxIdx)
        val rB = lerpSample(pcm.samplesR, idxB, maxIdx)

        val wSum = (winA + winB).coerceAtLeast(1e-4)
        outLR[0] += (((lA * winA + lB * winB) / wSum).toFloat()) * g
        outLR[1] += (((rA * winA + rB * winB) / wSum).toFloat()) * g
        return true
    }

    private fun lerpSample(buf: FloatArray, fIdx: Double, maxIdx: Int): Float {
        if (fIdx <= 0.0) return buf[0]
        if (fIdx >= maxIdx) return buf[maxIdx]
        val i0 = floor(fIdx).toInt()
        val frac = (fIdx - i0).toFloat()
        val s0 = buf[i0]
        val s1 = buf[i0 + 1]
        return s0 + (s1 - s0) * frac
    }
}
