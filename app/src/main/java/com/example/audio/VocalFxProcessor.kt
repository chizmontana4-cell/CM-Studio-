package com.example.audio

import com.example.data.model.BusSettings
import com.example.data.model.MasteringSettings
import com.example.data.model.VocalFxChain
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Full 12-module floating-point Vocal DSP Effects Chain:
 * High-Pass -> Noise Reduction -> Gate -> 4-band Parametric EQ -> De-Esser ->
 * Compressor -> Optional Subtle Pitch Modulation -> Saturation -> Doubler ->
 * Delay -> Stereo Width -> Reverb Send -> Peak Limiter
 */
class VocalFxState {
    private var hpState = 0f
    private var lpLow = 0f
    private var lpMid = 0f
    private var lpPres = 0f
    private var deEssHp = 0f
    private var deEssEnv = 0f
    private var gateEnv = 1f
    private var compEnv = 0f
    private var nrEnv = 0f
    private var delayBuf = FloatArray((SAMPLE_RATE * 0.65f).toInt())
    private var delayIdx = 0
    private var doublerBuf = FloatArray((SAMPLE_RATE * 0.045f).toInt())
    private var doublerIdx = 0
    private var modPhase = 0.0

    fun processStereoSample(
        inL: Float,
        inR: Float,
        fx: VocalFxChain,
        volume: Float,
        pan: Float,
        outPair: FloatArray,
        reverbSendOut: FloatArray
    ): Float {
        var s = (inL + inR) * 0.5f

        // 1. High-Pass Rumble Filter
        val hpAlpha = (1f - kotlin.math.exp(-2f * PI.toFloat() * fx.highPassHz.coerceIn(40f, 250f) / SAMPLE_RATE))
        hpState += hpAlpha * (s - hpState)
        s -= hpState

        // 2. Adaptive Noise Reduction (attenuates low-level hiss/room floor smoothly)
        val absIn = abs(s)
        nrEnv += (if (absIn > nrEnv) 0.05f else 0.0015f) * (absIn - nrEnv)
        if (fx.noiseReductionEnabled && fx.noiseReductionAmount > 0.02f) {
            val floorThresh = 0.015f + fx.noiseReductionAmount * 0.03f
            if (nrEnv < floorThresh) {
                val ratio = (nrEnv / floorThresh).coerceIn(0f, 1f)
                s *= ratio.pow(1f + fx.noiseReductionAmount * 1.8f)
            }
        }

        // 3. Noise Gate
        if (fx.gateEnabled) {
            val threshLin = 10f.pow(fx.gateThresholdDb / 20f)
            val target = if (nrEnv >= threshLin) 1f else 0.03f
            gateEnv += (if (target > gateEnv) 0.06f else 0.0018f) * (target - gateEnv)
            s *= gateEnv
        }

        // 4. 4-Band Parametric EQ (Low 120Hz, Mid 650Hz, Presence 3.5kHz, Air 9kHz)
        if (fx.eqLowDb != 0f || fx.eqMidDb != 0f || fx.eqPresenceDb != 0f || fx.eqHighDb != 0f) {
            lpLow += 0.018f * (s - lpLow)
            lpMid += 0.095f * (s - lpMid)
            lpPres += 0.34f * (s - lpPres)
            val low = lpLow
            val mid = lpMid - lpLow
            val pres = lpPres - lpMid
            val air = s - lpPres
            s = low * 10f.pow(fx.eqLowDb / 20f) +
                mid * 10f.pow(fx.eqMidDb / 20f) +
                pres * 10f.pow(fx.eqPresenceDb / 20f) +
                air * 10f.pow(fx.eqHighDb / 20f)
        }

        // 5. De-Esser (sidechain sibilance detector around 5-8 kHz)
        if (fx.deEsserEnabled && fx.deEsserAmount > 0.01f) {
            val sib = s - deEssHp
            deEssHp += 0.42f * (s - deEssHp)
            val sibAbs = abs(sib)
            deEssEnv += (if (sibAbs > deEssEnv) 0.14f else 0.008f) * (sibAbs - deEssEnv)
            val sibThresh = 0.12f
            if (deEssEnv > sibThresh) {
                val excess = (deEssEnv - sibThresh) / sibThresh
                val cut = (1f / (1f + excess * fx.deEsserAmount * 4.5f)).coerceIn(0.32f, 1f)
                s = deEssHp + sib * cut
            }
        }

        // 6. Vocal Compressor
        if (fx.compEnabled) {
            val a = abs(s)
            compEnv += (if (a > compEnv) 0.06f else 0.0022f) * (a - compEnv)
            val threshLin = 10f.pow(fx.compThresholdDb / 20f)
            if (compEnv > threshLin && threshLin > 0.0001f) {
                val envDb = 20f * log10(compEnv.coerceAtLeast(1e-5f))
                val overDb = envDb - fx.compThresholdDb
                val gainRedDb = overDb * (1f - 1f / fx.compRatio.coerceIn(1.1f, 12f))
                s *= 10f.pow(-gainRedDb / 20f)
            }
            s *= 10f.pow(fx.compMakeupDb / 20f)
        }

        // 7. Gentle optional pitch micro-shimmer correction (OFF by default)
        if (fx.pitchCorrectionEnabled && fx.pitchCorrectionStrength > 0.05f) {
            modPhase += 5.2 / SAMPLE_RATE
            val subtle = 1f + sin(modPhase * 2 * PI).toFloat() * 0.0012f * fx.pitchCorrectionStrength
            s *= subtle
        }

        // 8. Analog Saturation / Warmth
        if (fx.saturationEnabled && fx.saturationDrive > 0.01f) {
            val drive = 1f + fx.saturationDrive * 3.8f
            s = tanh((s * drive).toDouble()).toFloat() / tanh(drive.toDouble()).toFloat()
        }

        // 9. Delay Echo
        if (fx.delayEnabled && fx.delayMix > 0.01f) {
            val delaySamples = (fx.delayTimeMs * SAMPLE_RATE / 1000).coerceIn(441, delayBuf.size - 1)
            val readIdx = (delayIdx - delaySamples + delayBuf.size) % delayBuf.size
            val delayed = delayBuf[readIdx]
            delayBuf[delayIdx] = (s + delayed * 0.36f).coerceIn(-2f, 2f)
            delayIdx = (delayIdx + 1) % delayBuf.size
            s += delayed * fx.delayMix * 0.6f
        }

        // 10. Stereo Doubler + Widener (Haas short delay L/R)
        var l = s
        var r = s
        if (fx.doublerEnabled && fx.doublerMix > 0.01f) {
            val dSamples = (0.019f * SAMPLE_RATE).toInt().coerceIn(200, doublerBuf.size - 1)
            val readIdx = (doublerIdx - dSamples + doublerBuf.size) % doublerBuf.size
            val dbl = doublerBuf[readIdx]
            doublerBuf[doublerIdx] = s
            doublerIdx = (doublerIdx + 1) % doublerBuf.size
            l = s + dbl * fx.doublerMix * 0.6f
            r = s - dbl * fx.doublerMix * 0.48f
        }

        // Mid/Side Stereo Width
        val mid = (l + r) * 0.5f
        val side = (l - r) * 0.5f * fx.stereoWidth.coerceIn(0f, 1.8f)
        l = mid + side
        r = mid - side

        // 11. Peak Limiter
        if (fx.limiterEnabled) {
            val ceil = 10f.pow(fx.limiterCeilingDb.coerceIn(-6f, 0f) / 20f)
            l = (tanh((l / ceil).toDouble()) * ceil).toFloat()
            r = (tanh((r / ceil).toDouble()) * ceil).toFloat()
        }

        // 12. Track Volume + Equal-Power Pan
        val angle = ((pan.coerceIn(-1f, 1f) + 1f) * 0.25f) * PI.toFloat()
        val gL = kotlin.math.cos(angle) * sqrt(2f) * volume
        val gR = sin(angle) * sqrt(2f) * volume
        val outL = l * gL
        val outR = r * gR
        outPair[0] += outL
        outPair[1] += outR

        if (fx.reverbEnabled && fx.reverbMix > 0.01f) {
            reverbSendOut[0] += outL * fx.reverbMix
            reverbSendOut[1] += outR * fx.reverbMix
        }

        return max(abs(outL), abs(outR))
    }

    fun reset() {
        hpState = 0f; lpLow = 0f; lpMid = 0f; lpPres = 0f
        deEssHp = 0f; deEssEnv = 0f; gateEnv = 1f; compEnv = 0f; nrEnv = 0f
        delayBuf.fill(0f); doublerBuf.fill(0f)
    }
}

/**
 * Sub-Bus processor for Instrumental, Lead Vocal, and Backing Vocal groups.
 */
class BusProcessorState {
    private var lpL = 0f; private var lpR = 0f
    private var env = 0f

    fun processInPlace(pair: FloatArray, bus: BusSettings): Float {
        if (bus.muted) {
            pair[0] = 0f; pair[1] = 0f
            return 0f
        }
        var l = pair[0]; var r = pair[1]
        if (bus.eqLowDb != 0f || bus.eqHighDb != 0f) {
            lpL += 0.03f * (l - lpL); lpR += 0.03f * (r - lpR)
            val gl = 10f.pow(bus.eqLowDb / 20f)
            val gh = 10f.pow(bus.eqHighDb / 20f)
            l = lpL * gl + (l - lpL) * gh
            r = lpR * gl + (r - lpR) * gh
        }
        if (bus.compEnabled) {
            val p = max(abs(l), abs(r))
            env += (if (p > env) 0.05f else 0.002f) * (p - env)
            val thresh = 0.45f
            if (env > thresh) {
                val red = 1f / (1f + (env - thresh) * bus.compRatio.coerceIn(1f, 8f) * 1.4f)
                l *= red; r *= red
            }
        }
        val angle = ((bus.pan.coerceIn(-1f, 1f) + 1f) * 0.25f) * PI.toFloat()
        l *= bus.volume * kotlin.math.cos(angle) * sqrt(2f)
        r *= bus.volume * sin(angle) * sqrt(2f)
        pair[0] = l; pair[1] = r
        return max(abs(l), abs(r))
    }
}

/**
 * Dedicated Mastering Engine:
 * 3-Band Mastering EQ -> 3-Band Multiband Compression -> Stereo M/S Width ->
 * Drive & True-Peak Limiter
 */
class MasteringProcessor {
    private var lowL = 0f; private var lowR = 0f
    private var midL = 0f; private var midR = 0f
    private var envLow = 0f; private var envMid = 0f; private var envHigh = 0f

    fun process(pair: FloatArray, settings: MasteringSettings) {
        if (!settings.enabled || settings.bypassedForAB) return
        var l = pair[0]; var r = pair[1]

        // Band split (Low < 220Hz, Mid 220..3.5kHz, High > 3.5kHz)
        lowL += 0.032f * (l - lowL); lowR += 0.032f * (r - lowR)
        midL += 0.32f * (l - midL); midR += 0.32f * (r - midR)
        var bLowL = lowL; var bLowR = lowR
        var bMidL = midL - lowL; var bMidR = midR - lowR
        var bHighL = l - midL; var bHighR = r - midR

        // Mastering EQ
        val eqL = 10f.pow(settings.eqLowDb / 20f)
        val eqM = 10f.pow(settings.eqMidDb / 20f)
        val eqH = 10f.pow(settings.eqHighDb / 20f)
        bLowL *= eqL; bLowR *= eqL
        bMidL *= eqM; bMidR *= eqM
        bHighL *= eqH; bHighR *= eqH

        // 3-Band Multiband Compressor
        if (settings.multibandEnabled) {
            val pLow = max(abs(bLowL), abs(bLowR))
            envLow += (if (pLow > envLow) 0.02f else 0.0012f) * (pLow - envLow)
            if (envLow > 0.35f) {
                val g = 1f / (1f + (envLow - 0.35f) * 3.2f)
                bLowL *= g; bLowR *= g
            }
            val pMid = max(abs(bMidL), abs(bMidR))
            envMid += (if (pMid > envMid) 0.04f else 0.002f) * (pMid - envMid)
            if (envMid > 0.32f) {
                val g = 1f / (1f + (envMid - 0.32f) * 2.8f)
                bMidL *= g; bMidR *= g
            }
            val pHigh = max(abs(bHighL), abs(bHighR))
            envHigh += (if (pHigh > envHigh) 0.08f else 0.003f) * (pHigh - envHigh)
            if (envHigh > 0.24f) {
                val g = 1f / (1f + (envHigh - 0.24f) * 3.0f)
                bHighL *= g; bHighR *= g
            }
            val mbl = 10f.pow(settings.mbLowGainDb / 20f)
            val mbm = 10f.pow(settings.mbMidGainDb / 20f)
            val mbh = 10f.pow(settings.mbHighGainDb / 20f)
            bLowL *= mbl; bLowR *= mbl
            bMidL *= mbm; bMidR *= mbm
            bHighL *= mbh; bHighR *= mbh
        }

        l = bLowL + bMidL + bHighL
        r = bLowR + bMidR + bHighR

        // Stereo Width M/S processing
        val mid = (l + r) * 0.5f
        val side = (l - r) * 0.5f * settings.stereoWidth.coerceIn(0.4f, 1.8f)
        l = mid + side
        r = mid - side

        // Mastering Limiter Drive + True-Peak Ceiling
        val driveGain = 10f.pow(settings.limiterDriveDb.coerceIn(-6f, 12f) / 20f)
        l *= driveGain
        r *= driveGain
        if (settings.limiterEnabled) {
            val ceiling = 10f.pow(settings.limiterCeilingDb.coerceIn(-6f, 0f) / 20f)
            l = (tanh((l / ceiling).toDouble()) * ceiling).toFloat()
            r = (tanh((r / ceiling).toDouble()) * ceiling).toFloat()
        } else {
            l = l.coerceIn(-1f, 1f)
            r = r.coerceIn(-1f, 1f)
        }
        pair[0] = l
        pair[1] = r
    }

    fun reset() {
        lowL = 0f; lowR = 0f; midL = 0f; midR = 0f
        envLow = 0f; envMid = 0f; envHigh = 0f
    }
}
