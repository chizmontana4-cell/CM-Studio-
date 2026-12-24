package com.example.audio

import com.example.data.model.DawProject
import com.example.data.model.MasteringSettings
import com.example.data.model.MixBusType
import com.example.data.model.VocalFxChain
import com.example.data.model.VocalRole
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

data class MixAnalysisReport(
    val integratedLufs: Float,
    val truePeakDb: Float,
    val clippedSamples: Int,
    val lowEnergyRatio: Float,
    val midEnergyRatio: Float,
    val highEnergyRatio: Float,
    val vocalRmsDb: Float,
    val instrumentalRmsDb: Float,
    val vocalToBeatBalanceDb: Float,
    val maxNoiseFloorDb: Float,
    val stereoWidthRatio: Float,
    val issues: List<String>,
    val recommendations: List<String>
)

object MixAnalysisEngine {

    fun analyzePcm(
        pcmStereo: ShortArray,
        project: DawProject,
        vocalRmsOverrideDb: Float? = null
    ): MixAnalysisReport {
        val frames = pcmStereo.size / 2
        if (frames < 100) {
            return MixAnalysisReport(
                integratedLufs = -60f, truePeakDb = -60f, clippedSamples = 0,
                lowEnergyRatio = 0.33f, midEnergyRatio = 0.33f, highEnergyRatio = 0.33f,
                vocalRmsDb = -60f, instrumentalRmsDb = -60f, vocalToBeatBalanceDb = 0f,
                maxNoiseFloorDb = -60f, stereoWidthRatio = 1f,
                issues = listOf("Audio render is too short to analyze."),
                recommendations = listOf("Add drum/melody patterns or record a vocal take first.")
            )
        }

        var sumSq = 0.0
        var maxPeak = 0f
        var clipped = 0
        var lpLow = 0f
        var lpMid = 0f
        var eLow = 0.0
        var eMid = 0.0
        var eHigh = 0.0
        var eMidStereo = 0.0
        var eSideStereo = 0.0
        var prevL = 0f

        for (i in 0 until frames) {
            val l = pcmStereo[i * 2] / 32768f
            val r = pcmStereo[i * 2 + 1] / 32768f
            val mono = (l + r) * 0.5f
            val side = (l - r) * 0.5f
            sumSq += (l * l + r * r) * 0.5
            eMidStereo += mono * mono
            eSideStereo += side * side

            // 4x linear inter-sample peak approximation for true-peak estimate
            val pMid = abs((prevL + l) * 0.5f)
            prevL = l
            val p = max(max(abs(l), abs(r)), pMid)
            if (p > maxPeak) maxPeak = p
            if (p >= 0.99f) clipped++

            lpLow += 0.032f * (mono - lpLow)
            lpMid += 0.32f * (mono - lpMid)
            val low = lpLow
            val mid = lpMid - lpLow
            val high = mono - lpMid
            eLow += low * low
            eMid += mid * mid
            eHigh += high * high
        }

        val rms = sqrt(sumSq / frames).toFloat()
        val rmsDb = if (rms > 1e-5f) 20f * log10(rms) else -60f
        // Practical LUFS estimate calibrated around full-scale sine/program material
        val lufs = (rmsDb - 0.7f).coerceIn(-60f, 0f)
        val truePeakDb = if (maxPeak > 1e-5f) 20f * log10(maxPeak) else -60f

        val totalE = (eLow + eMid + eHigh).coerceAtLeast(1e-9)
        val lowRatio = (eLow / totalE).toFloat()
        val midRatio = (eMid / totalE).toFloat()
        val highRatio = (eHigh / totalE).toFloat()
        val stereoRatio = if (eMidStereo > 1e-7) sqrt(eSideStereo / eMidStereo).toFloat().coerceIn(0f, 1.5f) else 0f

        val activeVocalTakes = project.vocalTracks.mapNotNull { vt -> vt.takes.find { it.id == vt.activeTakeId } ?: vt.takes.lastOrNull() }
        val vocalRmsDb = vocalRmsOverrideDb ?: (activeVocalTakes.map { it.rmsDb }.takeIf { it.isNotEmpty() }?.average()?.toFloat() ?: -60f)
        val maxNoiseFloor = activeVocalTakes.maxOfOrNull { it.noiseFloorDb } ?: -60f
        val balanceDb = if (activeVocalTakes.isNotEmpty()) vocalRmsDb - rmsDb else 0f

        val issues = mutableListOf<String>()
        val recs = mutableListOf<String>()
        if (clipped > 0) {
            issues.add("Detected $clipped clipped samples near 0 dBFS.")
            recs.add("Enable Master Limiter with ceiling -0.5 to -1.0 dB and reduce hot channel faders.")
        }
        if (lowRatio > 0.62f) {
            issues.add("Heavy low-end build-up (${(lowRatio * 100).toInt()}% energy below 220 Hz).")
            recs.add("Apply gentle low-EQ cut (-1.5 dB) and enable High-Pass at 90 Hz on vocals.")
        }
        if (highRatio > 0.28f) {
            issues.add("Bright/harsh upper frequencies (${(highRatio * 100).toInt()}% energy above 3.5 kHz).")
            recs.add("Enable De-Esser on lead vocals and ease High EQ by -1.0 dB.")
        }
        if (activeVocalTakes.isNotEmpty()) {
            if (maxNoiseFloor > -38f) {
                issues.add("Elevated mic noise floor (${maxNoiseFloor.toInt()} dB) detected on a vocal take.")
                recs.add("Enable Noise Reduction + Gate at -42 dB on noisy vocal tracks.")
            }
            if (balanceDb < -7f) {
                issues.add("Vocals sit too quiet behind the beat (${balanceDb.toInt()} dB delta).")
                recs.add("Boost Vocal Bus and add subtle 3 kHz presence + gentle compression.")
            } else if (balanceDb > 3f) {
                issues.add("Vocals dominate the instrumental (+${balanceDb.toInt()} dB delta).")
                recs.add("Trim Lead Vocal level slightly and glue with Vocal Bus compression.")
            }
        }
        if (issues.isEmpty()) {
            issues.add("Healthy headroom and tonal balance detected.")
            recs.add("Ready for light mastering glue and target loudness optimization.")
        }

        return MixAnalysisReport(
            integratedLufs = lufs,
            truePeakDb = truePeakDb,
            clippedSamples = clipped,
            lowEnergyRatio = lowRatio,
            midEnergyRatio = midRatio,
            highEnergyRatio = highRatio,
            vocalRmsDb = vocalRmsDb,
            instrumentalRmsDb = rmsDb,
            vocalToBeatBalanceDb = balanceDb,
            maxNoiseFloorDb = maxNoiseFloor,
            stereoWidthRatio = stereoRatio,
            issues = issues,
            recommendations = recs
        )
    }

    /**
     * Deterministic offline AI Mix & Master optimizer based on actual acoustic measurements.
     */
    fun computeAutoMixAndMaster(project: DawProject, report: MixAnalysisReport, targetLufs: Float): DawProject {
        val updatedVocals = project.vocalTracks.map { vt ->
            val take = vt.takes.find { it.id == vt.activeTakeId } ?: vt.takes.lastOrNull()
            val noisy = (take?.noiseFloorDb ?: -60f) > -38f
            val hot = (take?.peakDb ?: -12f) > -1.0f
            val isLead = vt.role == VocalRole.LEAD
            val fx: VocalFxChain = vt.fx.copy(
                highPassHz = if (isLead) 90f else 130f,
                eqLowDb = if (report.lowEnergyRatio > 0.58f) -1.8f else if (isLead) -0.5f else -2.5f,
                eqPresenceDb = if (isLead) 2.2f else 0.8f,
                eqHighDb = if (report.highEnergyRatio > 0.28f) -0.5f else 1.8f,
                compEnabled = true,
                compThresholdDb = if (hot) -22f else -18f,
                compRatio = if (isLead) 3.2f else 4.0f,
                compMakeupDb = if (hot) 1.5f else 2.8f,
                deEsserEnabled = report.highEnergyRatio > 0.22f || isLead,
                deEsserAmount = if (report.highEnergyRatio > 0.28f) 0.5f else 0.35f,
                noiseReductionEnabled = noisy,
                noiseReductionAmount = if (noisy) 0.45f else 0.2f,
                gateEnabled = noisy,
                gateThresholdDb = -42f,
                reverbEnabled = true,
                reverbMix = if (isLead) 0.26f else 0.38f,
                delayEnabled = isLead,
                delayMix = 0.14f,
                doublerEnabled = !isLead,
                stereoWidth = if (isLead) 1.12f else 1.42f,
                limiterEnabled = true,
                limiterCeilingDb = -1.0f
            )
            vt.copy(
                volume = if (isLead) 0.92f else 0.68f,
                fx = fx
            )
        }

        val currentBuses = project.busSettings.toMutableMap()
        currentBuses[MixBusType.INSTRUMENTAL] = (currentBuses[MixBusType.INSTRUMENTAL] ?: com.example.data.model.BusSettings())
            .copy(volume = if (report.vocalToBeatBalanceDb < -6f && project.vocalTracks.isNotEmpty()) 0.78f else 0.88f)
        currentBuses[MixBusType.VOCAL] = (currentBuses[MixBusType.VOCAL] ?: com.example.data.model.BusSettings())
            .copy(volume = if (report.vocalToBeatBalanceDb < -6f) 1.05f else 0.95f, compEnabled = true, compRatio = 2.4f)
        currentBuses[MixBusType.BACKING] = (currentBuses[MixBusType.BACKING] ?: com.example.data.model.BusSettings())
            .copy(volume = 0.76f, eqLowDb = -2.0f)

        val lufsGap = (targetLufs - report.integratedLufs).coerceIn(-4f, 6f)
        val master = MasteringSettings(
            enabled = true,
            bypassedForAB = false,
            eqLowDb = if (report.lowEnergyRatio > 0.6f) -1.2f else if (report.lowEnergyRatio < 0.35f) 1.2f else 0.4f,
            eqMidDb = if (report.midEnergyRatio < 0.3f) 0.8f else 0f,
            eqHighDb = if (report.highEnergyRatio > 0.28f) -0.8f else 1.2f,
            multibandEnabled = true,
            mbLowGainDb = if (report.lowEnergyRatio > 0.58f) -0.8f else 0.5f,
            mbMidGainDb = 0.3f,
            mbHighGainDb = if (report.highEnergyRatio > 0.26f) -0.5f else 0.8f,
            stereoWidth = if (report.stereoWidthRatio < 0.25f) 1.18f else 1.08f,
            limiterEnabled = true,
            limiterDriveDb = (lufsGap * 0.65f).coerceIn(0f, 5.5f),
            limiterCeilingDb = if (targetLufs > -11f) -0.3f else -1.0f,
            targetLufs = targetLufs
        )

        return project.copy(
            vocalTracks = updatedVocals,
            busSettings = currentBuses,
            mastering = master,
            updatedAt = System.currentTimeMillis()
        )
    }
}
