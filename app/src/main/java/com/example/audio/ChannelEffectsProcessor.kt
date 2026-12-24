package com.example.audio

import com.example.data.model.ChannelFx
import com.example.data.model.MasterFx
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Per-channel DSP effects chain: 3-band EQ, low-pass filter, distortion,
 * dynamic compressor, stereo pan, delay send, and volume.
 */
class ChannelFxState {
    private var lpState = 0f
    private var eqLowState = 0f
    private var eqHighState = 0f
    private var compEnv = 0f
    private val delayBuf = FloatArray((SAMPLE_RATE * 0.65f).toInt())
    private var delayIdx = 0
    private val chorusBuf = FloatArray((SAMPLE_RATE * 0.05f).toInt())
    private var chorusIdx = 0
    private var chorusLfoPhase = 0.0
    private var lastEqLow = 0f
    private var lastEqMid = 0f
    private var lastEqHigh = 0f
    private var gLow = 1f
    private var gMid = 1f
    private var gHigh = 1f

    fun processSample(
        input: Float,
        fx: ChannelFx,
        outStereo: FloatArray // [L, R] added in-place
    ): Float {
        var s = input

        // 1. Low-Pass Filter
        if (fx.filterEnabled) {
            val cutoff = fx.filterCutoff.coerceIn(0.06f, 0.99f)
            val alpha = (cutoff * cutoff * 0.85f).coerceIn(0.01f, 0.95f)
            lpState += alpha * (s - lpState)
            s = lpState
        }

        // 2. 3-band EQ (shelving low + mid + high split, cached pow gains)
        if (fx.eqLow != 0f || fx.eqMid != 0f || fx.eqHigh != 0f) {
            if (fx.eqLow != lastEqLow || fx.eqMid != lastEqMid || fx.eqHigh != lastEqHigh) {
                lastEqLow = fx.eqLow
                lastEqMid = fx.eqMid
                lastEqHigh = fx.eqHigh
                gLow = 10f.pow(fx.eqLow / 20f)
                gMid = 10f.pow(fx.eqMid / 20f)
                gHigh = 10f.pow(fx.eqHigh / 20f)
            }
            eqLowState += 0.035f * (s - eqLowState)
            val low = eqLowState
            val high = s - eqHighState
            eqHighState += 0.28f * (s - eqHighState)
            val mid = s - low - high
            s = low * gLow + mid * gMid + high * gHigh
        }

        // 3. Soft Waveshaper Distortion / Saturation
        if (fx.distortionEnabled && fx.distortionDrive > 0.01f) {
            val drive = 1f + fx.distortionDrive * 5.5f
            s = tanh((s * drive).toDouble()).toFloat() * 0.88f
        }

        // 4. Dynamic Envelope Compressor
        if (fx.compressorEnabled && fx.compressorRatio > 0.02f) {
            val a = abs(s)
            val coeff = if (a > compEnv) 0.08f else 0.002f
            compEnv += coeff * (a - compEnv)
            val threshold = 0.42f
            if (compEnv > threshold) {
                val excess = compEnv - threshold
                val reduction = 1f / (1f + excess * (1f + fx.compressorRatio * 6f))
                s *= reduction * (1f + fx.compressorRatio * 0.3f)
            }
        }

        // 5. Delay Echo
        if (fx.delayEnabled && fx.delayMix > 0.01f) {
            val delaySamples = (fx.delayTimeMs * SAMPLE_RATE / 1000).coerceIn(441, delayBuf.size - 1)
            val readIdx = (delayIdx - delaySamples + delayBuf.size) % delayBuf.size
            val delayed = delayBuf[readIdx]
            delayBuf[delayIdx] = (s + delayed * 0.38f).coerceIn(-1.5f, 1.5f)
            delayIdx = (delayIdx + 1) % delayBuf.size
            s += delayed * fx.delayMix * 0.65f
        }

        // 6. Stereo Chorus (modulated dual-tap L/R delay)
        var chL = s
        var chR = s
        if (fx.chorusEnabled && fx.chorusMix > 0.01f) {
            chorusBuf[chorusIdx] = s
            val modL = (0.5 + 0.5 * kotlin.math.sin(chorusLfoPhase)).toFloat()
            val modR = (0.5 + 0.5 * kotlin.math.sin(chorusLfoPhase + 2.094)).toFloat()
            val offL = (350 + (modL * 420f)).toInt().coerceIn(20, chorusBuf.size - 2)
            val offR = (520 + (modR * 440f)).toInt().coerceIn(20, chorusBuf.size - 2)
            val tapL = chorusBuf[(chorusIdx - offL + chorusBuf.size) % chorusBuf.size]
            val tapR = chorusBuf[(chorusIdx - offR + chorusBuf.size) % chorusBuf.size]
            val mix = fx.chorusMix.coerceIn(0f, 1f) * 0.65f
            chL = s * (1f - mix * 0.4f) + tapL * mix
            chR = s * (1f - mix * 0.4f) + tapR * mix
            chorusIdx = (chorusIdx + 1) % chorusBuf.size
            chorusLfoPhase += (2.0 * PI * 1.15) / SAMPLE_RATE
            if (chorusLfoPhase >= 2.0 * PI) chorusLfoPhase -= 2.0 * PI
        }

        // 7. M/S Stereo Width
        val width = fx.stereoWidth.coerceIn(0f, 2f)
        if (width != 1f) {
            val mid = (chL + chR) * 0.5f
            val side = (chL - chR) * 0.5f * width
            chL = mid + side
            chR = mid - side
        }

        // 8. Channel Volume + Equal-Power Stereo Pan
        val vol = fx.volume.coerceIn(0f, 1.3f)
        val angle = ((fx.pan.coerceIn(-1f, 1f) + 1f) * 0.25f) * PI.toFloat()
        val gainL = cos(angle) * sqrt(2f) * vol
        val gainR = kotlin.math.sin(angle) * sqrt(2f) * vol
        val outL = chL * gainL
        val outR = chR * gainR
        outStereo[0] += outL
        outStereo[1] += outR
        return maxOf(abs(outL), abs(outR))
    }

    fun reset() {
        lpState = 0f
        eqLowState = 0f
        eqHighState = 0f
        compEnv = 0f
        delayBuf.fill(0f)
        delayIdx = 0
        chorusBuf.fill(0f)
        chorusIdx = 0
        chorusLfoPhase = 0.0
    }
}

/**
 * Shared stereo algorithmic Schroeder reverb send bus + Master EQ & Limiter.
 */
class MasterFxBus {
    private val combLengthsL = intArrayOf(1557, 1617, 1491, 1422)
    private val combLengthsR = intArrayOf(1617, 1557, 1422, 1491)
    private val combsL = Array(4) { FloatArray(combLengthsL[it]) }
    private val combsR = Array(4) { FloatArray(combLengthsR[it]) }
    private val combIdxL = IntArray(4)
    private val combIdxR = IntArray(4)
    private var lowStateL = 0f
    private var lowStateR = 0f

    fun processMaster(
        dryL: Float,
        dryR: Float,
        sendL: Float,
        sendR: Float,
        masterFx: MasterFx,
        outPair: FloatArray
    ) {
        val feedback = (0.58f + masterFx.reverbTail.coerceIn(0f, 1f) * 0.26f)
        var revL = 0f
        var revR = 0f
        for (i in 0 until 4) {
            val bl = combsL[i]
            val il = combIdxL[i]
            val outL = bl[il]
            bl[il] = (sendL + outL * feedback).coerceIn(-2f, 2f)
            combIdxL[i] = (il + 1) % bl.size
            revL += outL

            val br = combsR[i]
            val ir = combIdxR[i]
            val outR = br[ir]
            br[ir] = (sendR + outR * feedback).coerceIn(-2f, 2f)
            combIdxR[i] = (ir + 1) % br.size
            revR += outR
        }
        var l = dryL + revL * 0.22f
        var r = dryR + revR * 0.22f

        // Master 2-band tilt EQ
        if (masterFx.eqLow != 0f || masterFx.eqHigh != 0f) {
            lowStateL += 0.03f * (l - lowStateL)
            lowStateR += 0.03f * (r - lowStateR)
            val gl = 10f.pow(masterFx.eqLow / 20f)
            val gh = 10f.pow(masterFx.eqHigh / 20f)
            l = lowStateL * gl + (l - lowStateL) * gh
            r = lowStateR * gl + (r - lowStateR) * gh
        }

        l *= masterFx.volume.coerceIn(0f, 1.4f)
        r *= masterFx.volume.coerceIn(0f, 1.4f)

        // Master Limiter / Soft Clip
        if (masterFx.limiterEnabled) {
            val thresh = masterFx.limiterThreshold.coerceIn(0.4f, 1.0f)
            l = (tanh((l / thresh).toDouble()) * thresh).toFloat()
            r = (tanh((r / thresh).toDouble()) * thresh).toFloat()
        } else {
            l = l.coerceIn(-1f, 1f)
            r = r.coerceIn(-1f, 1f)
        }
        outPair[0] = l
        outPair[1] = r
    }

    fun reset() {
        combsL.forEach { it.fill(0f) }
        combsR.forEach { it.fill(0f) }
        lowStateL = 0f
        lowStateR = 0f
    }
}
