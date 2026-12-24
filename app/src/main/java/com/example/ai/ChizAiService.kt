package com.example.ai

import android.util.Log
import com.example.audio.MixAnalysisEngine
import com.example.audio.MixAnalysisReport
import com.example.data.model.AiEditRecord
import com.example.data.model.BusSettings
import com.example.data.model.Channel
import com.example.data.model.ChannelFx
import com.example.data.model.DawProject
import com.example.data.model.InstrumentType
import com.example.data.model.LocalCompositionEngine
import com.example.data.model.MidiNote
import com.example.data.model.MixBusType
import com.example.data.model.MusicTheory
import com.example.data.model.PlaylistClip
import com.example.data.model.ScaleType
import com.example.data.model.SongSection
import com.example.data.model.StepEvent
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private const val TAG = "ChizAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class AiProposal(
    val prompt: String,
    val summary: String,
    val explanation: String,
    val changeBullets: List<String>,
    val proposedProject: DawProject,
    val changesCount: Int,
    val modelUsed: String
)

sealed interface ChizAiUiState {
    data object Idle : ChizAiUiState
    data object Thinking : ChizAiUiState
    data class ProposalReady(val proposal: AiProposal) : ChizAiUiState
    data class Error(val message: String) : ChizAiUiState
}

class ChizAiService {

    private val chizSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Short 4-8 word headline of what changed"),
            "explanation" to Schema.string(description = "Concise producer note explaining the musical & engineering decisions"),
            "newBpm" to Schema.integer(nullable = true),
            "newSwing" to Schema.double(nullable = true),
            "newRootKey" to Schema.string(nullable = true),
            "newScale" to Schema.string(nullable = true),
            "addChannels" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(),
                        "instrumentType" to Schema.string()
                    )
                )
            ),
            "stepEdits" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "channelName" to Schema.string(),
                        "steps" to Schema.array(
                            items = Schema.obj(
                                properties = mapOf(
                                    "stepIndex" to Schema.integer(),
                                    "velocity" to Schema.double(),
                                    "pitchOffset" to Schema.integer()
                                )
                            )
                        )
                    )
                )
            ),
            "noteEdits" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "channelName" to Schema.string(),
                        "notes" to Schema.array(
                            items = Schema.obj(
                                properties = mapOf(
                                    "pitch" to Schema.integer(),
                                    "startStep" to Schema.double(),
                                    "durationSteps" to Schema.double(),
                                    "velocity" to Schema.double()
                                )
                            )
                        )
                    )
                )
            ),
            "mixerEdits" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "channelName" to Schema.string(),
                        "volume" to Schema.double(nullable = true),
                        "pan" to Schema.double(nullable = true),
                        "eqLow" to Schema.double(nullable = true),
                        "eqHigh" to Schema.double(nullable = true),
                        "reverbEnabled" to Schema.boolean(nullable = true),
                        "reverbMix" to Schema.double(nullable = true),
                        "delayEnabled" to Schema.boolean(nullable = true),
                        "delayMix" to Schema.double(nullable = true),
                        "filterEnabled" to Schema.boolean(nullable = true),
                        "filterCutoff" to Schema.double(nullable = true),
                        "distortionEnabled" to Schema.boolean(nullable = true),
                        "distortionDrive" to Schema.double(nullable = true),
                        "compressorEnabled" to Schema.boolean(nullable = true)
                    )
                )
            ),
            "vocalEdits" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "trackName" to Schema.string(description = "Exact vocal track name"),
                        "volume" to Schema.double(nullable = true),
                        "pan" to Schema.double(nullable = true),
                        "highPassHz" to Schema.double(nullable = true),
                        "eqLowDb" to Schema.double(nullable = true),
                        "eqMidDb" to Schema.double(nullable = true),
                        "eqPresenceDb" to Schema.double(nullable = true),
                        "eqHighDb" to Schema.double(nullable = true),
                        "compEnabled" to Schema.boolean(nullable = true),
                        "compThresholdDb" to Schema.double(nullable = true),
                        "compRatio" to Schema.double(nullable = true),
                        "compMakeupDb" to Schema.double(nullable = true),
                        "deEsserEnabled" to Schema.boolean(nullable = true),
                        "deEsserAmount" to Schema.double(nullable = true),
                        "noiseReductionEnabled" to Schema.boolean(nullable = true),
                        "noiseReductionAmount" to Schema.double(nullable = true),
                        "gateEnabled" to Schema.boolean(nullable = true),
                        "gateThresholdDb" to Schema.double(nullable = true),
                        "reverbEnabled" to Schema.boolean(nullable = true),
                        "reverbMix" to Schema.double(nullable = true),
                        "delayEnabled" to Schema.boolean(nullable = true),
                        "delayMix" to Schema.double(nullable = true),
                        "doublerEnabled" to Schema.boolean(nullable = true),
                        "doublerMix" to Schema.double(nullable = true),
                        "stereoWidth" to Schema.double(nullable = true),
                        "saturationEnabled" to Schema.boolean(nullable = true),
                        "saturationDrive" to Schema.double(nullable = true),
                        "pitchCorrectionEnabled" to Schema.boolean(nullable = true)
                    )
                ),
                description = "Modify vocal tracks' levels, EQ, dynamics, noise reduction, space, width, or saturation"
            ),
            "busEdits" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "busType" to Schema.string(description = "INSTRUMENTAL, VOCAL, or BACKING"),
                        "volume" to Schema.double(nullable = true),
                        "eqLowDb" to Schema.double(nullable = true),
                        "eqHighDb" to Schema.double(nullable = true),
                        "compEnabled" to Schema.boolean(nullable = true),
                        "compRatio" to Schema.double(nullable = true)
                    )
                )
            ),
            "masterEdit" to Schema.obj(
                properties = mapOf(
                    "eqLowDb" to Schema.double(nullable = true),
                    "eqMidDb" to Schema.double(nullable = true),
                    "eqHighDb" to Schema.double(nullable = true),
                    "multibandEnabled" to Schema.boolean(nullable = true),
                    "stereoWidth" to Schema.double(nullable = true),
                    "limiterEnabled" to Schema.boolean(nullable = true),
                    "limiterDriveDb" to Schema.double(nullable = true),
                    "limiterCeilingDb" to Schema.double(nullable = true),
                    "targetLufs" to Schema.double(nullable = true)
                ),
                nullable = true
            ),
            "arrangementClips" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "label" to Schema.string(),
                        "startBar" to Schema.integer(),
                        "lengthBars" to Schema.integer(),
                        "sectionType" to Schema.string()
                    )
                )
            )
        ),
        optionalProperties = listOf(
            "newBpm", "newSwing", "newRootKey", "newScale",
            "addChannels", "stepEdits", "noteEdits", "mixerEdits",
            "vocalEdits", "busEdits", "masterEdit", "arrangementClips"
        )
    )

    private val systemPrompt = content {
        text(
            """
            You are CHIZ AI, the personal music producer, vocal engineer, and mastering engineer inside CM Studio.
            You inspect ONLY the numeric project & acoustic summary (never raw audio recordings).
            Return STRICT structured JSON edits matching the schema.
            Engineering Rules:
            - Never enable pitchCorrectionEnabled unless the artist explicitly requests tuning/pitch correction.
            - To make vocals clearer: highPassHz ~90-110, eqPresenceDb +1.8..+3.2, eqHighDb +1.2..+2.5, gentle compression (2.8..3.8:1), de-esser if harsh.
            - To reduce background noise: noiseReductionEnabled=true (0.35..0.55) and gateEnabled=true (-42 dB).
            - To widen chorus/backing vocals: doublerEnabled=true, stereoWidth 1.25..1.55, reverbMix 0.3..0.42.
            - Never sacrifice audio quality just to push loudness; keep limiterCeilingDb between -0.3 and -1.2 dB.
            - Only include fields/arrays you are actually modifying. Never claim changes you did not emit.
            - Valid InstrumentType enums: ${InstrumentType.entries.joinToString(", ") { it.name }}.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = chizSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    suspend fun proposeProjectEdit(
        project: DawProject,
        userPrompt: String,
        analysis: MixAnalysisReport? = null
    ): AiProposal {
        val contextText = buildProjectContext(project, analysis)
        val fullPrompt = "$contextText\n\nARTIST REQUEST: $userPrompt"

        var usedModel = "gemini-4-hydrogen"
        val jsonString = try {
            withTimeout(PRIMARY_TIMEOUT_MS) { streamModel(primaryModel, fullPrompt) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary CHIZ AI timed out; falling back", e)
            usedModel = "gemini-3.5-flash-lite"
            withTimeout(FALLBACK_TIMEOUT_MS) { streamModel(fallbackModel, fullPrompt) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary CHIZ AI transient error; falling back", e)
            usedModel = "gemini-3.5-flash-lite"
            withTimeout(FALLBACK_TIMEOUT_MS) { streamModel(fallbackModel, fullPrompt) }
        }

        if (jsonString.isBlank()) error("CHIZ AI returned an empty edit response.")
        return applyStructuredResponse(project, userPrompt, jsonString, usedModel)
    }

    private suspend fun streamModel(model: GenerativeModel, prompt: String): String {
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) buffer.append(delta)
        }
        return buffer.toString()
    }

    private fun buildProjectContext(project: DawProject, analysis: MixAnalysisReport?): String {
        val pat = project.activePattern
        val channelLines = project.channels.joinToString("\n") { ch ->
            val stepCount = pat?.stepsByChannel?.get(ch.id)?.size ?: 0
            val noteCount = pat?.notesByChannel?.get(ch.id)?.size ?: 0
            "- \"${ch.name}\" (${ch.instrumentType.name}) vol=${"%.2f".format(ch.fx.volume)} pan=${"%.2f".format(ch.fx.pan)} rev=${ch.fx.reverbEnabled} steps=$stepCount notes=$noteCount"
        }
        val vocalLines = if (project.vocalTracks.isEmpty()) "None recorded yet." else {
            project.vocalTracks.joinToString("\n") { vt ->
                val activeTake = vt.takes.find { it.id == vt.activeTakeId } ?: vt.takes.lastOrNull()
                val takeStats = if (activeTake != null) {
                    "peak=${"%.1f".format(activeTake.peakDb)}dB rms=${"%.1f".format(activeTake.rmsDb)}dB floor=${"%.1f".format(activeTake.noiseFloorDb)}dB clips=${activeTake.clippedSamples}"
                } else "no takes"
                "- \"${vt.name}\" role=${vt.role.name} bus=${vt.bus.name} vol=${"%.2f".format(vt.volume)} pan=${"%.2f".format(vt.pan)} hp=${vt.fx.highPassHz.toInt()}Hz comp=${vt.fx.compEnabled} nr=${vt.fx.noiseReductionEnabled} rev=${vt.fx.reverbEnabled} width=${"%.2f".format(vt.fx.stereoWidth)} [$takeStats]"
            }
        }
        val busLines = project.busSettings.entries.joinToString(", ") { (k, v) ->
            "${k.name}: vol=${"%.2f".format(v.volume)} low=${v.eqLowDb}dB high=${v.eqHighDb}dB comp=${v.compEnabled}"
        }
        val mst = project.mastering
        val analysisBlock = if (analysis != null) {
            "ACOUSTIC ANALYSIS (no raw audio uploaded): LUFS=${"%.1f".format(analysis.integratedLufs)} TruePeak=${"%.1f".format(analysis.truePeakDb)}dB Clips=${analysis.clippedSamples} Low=${(analysis.lowEnergyRatio * 100).toInt()}% Mid=${(analysis.midEnergyRatio * 100).toInt()}% High=${(analysis.highEnergyRatio * 100).toInt()}% VocVsBeat=${"%.1f".format(analysis.vocalToBeatBalanceDb)}dB Issues=${analysis.issues.joinToString("; ")}"
        } else "No acoustic scan run yet."

        return """
            ACTIVE CM STUDIO PROJECT:
            Name: ${project.name} | Genre: ${project.genre.title} | BPM: ${project.bpm} | Key: ${project.rootKey} ${project.scale.label}
            Active Pattern: "${pat?.name ?: "Pattern 1"}" (${pat?.lengthSteps ?: 16} steps, swing=${"%.2f".format(pat?.swing ?: 0f)})
            INSTRUMENTAL CHANNELS:
            $channelLines
            VOCAL TRACKS (metadata only):
            $vocalLines
            BUSES: $busLines
            MASTERING: enabled=${mst.enabled} eq=(${mst.eqLowDb},${mst.eqMidDb},${mst.eqHighDb}) mb=${mst.multibandEnabled} width=${mst.stereoWidth} drive=${mst.limiterDriveDb}dB ceil=${mst.limiterCeilingDb}dB target=${mst.targetLufs}LUFS
            $analysisBlock
        """.trimIndent()
    }

    private fun applyStructuredResponse(
        original: DawProject,
        userPrompt: String,
        rawJson: String,
        modelUsed: String
    ): AiProposal {
        val json = JSONObject(rawJson)
        val summary = json.optString("summary", "CHIZ AI Studio Edit").ifBlank { "CHIZ AI Studio Edit" }
        val explanation = json.optString("explanation", "Applied requested music production adjustments.")
        val bullets = mutableListOf<String>()

        var bpm = original.bpm
        if (!json.isNull("newBpm")) {
            val nb = json.optInt("newBpm", bpm).coerceIn(60, 180)
            if (nb != bpm) { bullets.add("BPM: $bpm → $nb"); bpm = nb }
        }
        var rootKey = original.rootKey
        if (!json.isNull("newRootKey")) {
            val rk = json.optString("newRootKey").uppercase()
            if (rk in MusicTheory.NOTE_NAMES && rk != rootKey) { bullets.add("Key: $rootKey → $rk"); rootKey = rk }
        }
        var scale = original.scale
        if (!json.isNull("newScale")) {
            val sc = runCatching { ScaleType.valueOf(json.optString("newScale").uppercase()) }.getOrNull()
            if (sc != null && sc != scale) { bullets.add("Scale: ${scale.label} → ${sc.label}"); scale = sc }
        }

        val channels = original.channels.toMutableList()
        val addChArr = json.optJSONArray("addChannels") ?: JSONArray()
        for (i in 0 until addChArr.length()) {
            val o = addChArr.getJSONObject(i)
            val name = o.optString("name").trim()
            val inst = runCatching { InstrumentType.valueOf(o.optString("instrumentType")) }.getOrNull()
            if (name.isNotBlank() && inst != null && channels.none { it.name.equals(name, ignoreCase = true) }) {
                channels.add(Channel(name = name, instrumentType = inst))
                bullets.add("Added channel: $name")
            }
        }

        val activePat = original.activePattern
        var updatedPatterns = original.patterns
        if (activePat != null) {
            var swing = activePat.swing
            if (!json.isNull("newSwing")) {
                val ns = json.optDouble("newSwing", swing.toDouble()).toFloat().coerceIn(0f, 0.45f)
                if (kotlin.math.abs(ns - swing) > 0.01f) { bullets.add("Swing: ${(swing * 100).toInt()}% → ${(ns * 100).toInt()}%"); swing = ns }
            }
            val stepsMap = activePat.stepsByChannel.toMutableMap()
            val stepArr = json.optJSONArray("stepEdits") ?: JSONArray()
            for (i in 0 until stepArr.length()) {
                val o = stepArr.getJSONObject(i)
                val ch = findChannel(channels, o.optString("channelName")) ?: continue
                val sa = o.optJSONArray("steps") ?: JSONArray()
                val list = (0 until sa.length()).map { j ->
                    val so = sa.getJSONObject(j)
                    StepEvent(so.optInt("stepIndex").coerceIn(0, activePat.lengthSteps - 1), so.optDouble("velocity", 0.82).toFloat().coerceIn(0.2f, 1f), so.optInt("pitchOffset", 0).coerceIn(-12, 12))
                }
                stepsMap[ch.id] = list.distinctBy { it.stepIndex }.sortedBy { it.stepIndex }
                bullets.add("Updated ${ch.name} drum pattern (${list.size} hits)")
            }
            val notesMap = activePat.notesByChannel.toMutableMap()
            val noteArr = json.optJSONArray("noteEdits") ?: JSONArray()
            for (i in 0 until noteArr.length()) {
                val o = noteArr.getJSONObject(i)
                val ch = findChannel(channels, o.optString("channelName")) ?: continue
                val na = o.optJSONArray("notes") ?: JSONArray()
                val list = (0 until na.length()).map { j ->
                    val no = na.getJSONObject(j)
                    MidiNote(UUID.randomUUID().toString(), no.optInt("pitch", 60).coerceIn(28, 88), no.optDouble("startStep", 0.0).toFloat().coerceIn(0f, activePat.lengthSteps - 0.25f), no.optDouble("durationSteps", 1.0).toFloat().coerceIn(0.25f, 8f), no.optDouble("velocity", 0.8).toFloat().coerceIn(0.2f, 1f))
                }
                notesMap[ch.id] = list
                bullets.add("Rewrote ${ch.name} notes (${list.size} notes)")
            }
            val updatedPat = activePat.copy(swing = swing, stepsByChannel = stepsMap, notesByChannel = notesMap)
            updatedPatterns = original.patterns.map { if (it.id == updatedPat.id) updatedPat else it }
        }

        val mixArr = json.optJSONArray("mixerEdits") ?: JSONArray()
        for (i in 0 until mixArr.length()) {
            val o = mixArr.getJSONObject(i)
            val idx = channels.indexOfFirst { it.name.equals(o.optString("channelName"), ignoreCase = true) }
            if (idx < 0) continue
            val ch = channels[idx]
            val oldFx = ch.fx
            channels[idx] = ch.copy(
                fx = oldFx.copy(
                    volume = if (!o.isNull("volume")) o.optDouble("volume").toFloat().coerceIn(0f, 1.2f) else oldFx.volume,
                    pan = if (!o.isNull("pan")) o.optDouble("pan").toFloat().coerceIn(-1f, 1f) else oldFx.pan,
                    eqLow = if (!o.isNull("eqLow")) o.optDouble("eqLow").toFloat().coerceIn(-12f, 12f) else oldFx.eqLow,
                    eqHigh = if (!o.isNull("eqHigh")) o.optDouble("eqHigh").toFloat().coerceIn(-12f, 12f) else oldFx.eqHigh,
                    reverbEnabled = if (!o.isNull("reverbEnabled")) o.optBoolean("reverbEnabled") else oldFx.reverbEnabled,
                    reverbMix = if (!o.isNull("reverbMix")) o.optDouble("reverbMix").toFloat().coerceIn(0f, 1f) else oldFx.reverbMix,
                    delayEnabled = if (!o.isNull("delayEnabled")) o.optBoolean("delayEnabled") else oldFx.delayEnabled,
                    delayMix = if (!o.isNull("delayMix")) o.optDouble("delayMix").toFloat().coerceIn(0f, 1f) else oldFx.delayMix,
                    filterEnabled = if (!o.isNull("filterEnabled")) o.optBoolean("filterEnabled") else oldFx.filterEnabled,
                    filterCutoff = if (!o.isNull("filterCutoff")) o.optDouble("filterCutoff").toFloat().coerceIn(0.08f, 1f) else oldFx.filterCutoff,
                    distortionEnabled = if (!o.isNull("distortionEnabled")) o.optBoolean("distortionEnabled") else oldFx.distortionEnabled,
                    distortionDrive = if (!o.isNull("distortionDrive")) o.optDouble("distortionDrive").toFloat().coerceIn(0f, 1f) else oldFx.distortionDrive,
                    compressorEnabled = if (!o.isNull("compressorEnabled")) o.optBoolean("compressorEnabled") else oldFx.compressorEnabled
                )
            )
            bullets.add("Adjusted mixer on ${ch.name}")
        }

        // Apply Vocal Track FX & Level Edits
        val vocalTracks = original.vocalTracks.toMutableList()
        val vocArr = json.optJSONArray("vocalEdits") ?: JSONArray()
        for (i in 0 until vocArr.length()) {
            val o = vocArr.getJSONObject(i)
            val tName = o.optString("trackName").trim()
            val idx = vocalTracks.indexOfFirst {
                it.name.equals(tName, ignoreCase = true) || it.name.contains(tName, ignoreCase = true) || tName.contains(it.name, ignoreCase = true)
            }
            if (idx < 0) continue
            val vt = vocalTracks[idx]
            val f = vt.fx
            vocalTracks[idx] = vt.copy(
                volume = if (!o.isNull("volume")) o.optDouble("volume").toFloat().coerceIn(0f, 1.3f) else vt.volume,
                pan = if (!o.isNull("pan")) o.optDouble("pan").toFloat().coerceIn(-1f, 1f) else vt.pan,
                activePresetName = "CHIZ AI",
                fx = f.copy(
                    highPassHz = if (!o.isNull("highPassHz")) o.optDouble("highPassHz").toFloat().coerceIn(40f, 250f) else f.highPassHz,
                    eqLowDb = if (!o.isNull("eqLowDb")) o.optDouble("eqLowDb").toFloat().coerceIn(-12f, 12f) else f.eqLowDb,
                    eqMidDb = if (!o.isNull("eqMidDb")) o.optDouble("eqMidDb").toFloat().coerceIn(-12f, 12f) else f.eqMidDb,
                    eqPresenceDb = if (!o.isNull("eqPresenceDb")) o.optDouble("eqPresenceDb").toFloat().coerceIn(-12f, 12f) else f.eqPresenceDb,
                    eqHighDb = if (!o.isNull("eqHighDb")) o.optDouble("eqHighDb").toFloat().coerceIn(-12f, 12f) else f.eqHighDb,
                    compEnabled = if (!o.isNull("compEnabled")) o.optBoolean("compEnabled") else f.compEnabled,
                    compThresholdDb = if (!o.isNull("compThresholdDb")) o.optDouble("compThresholdDb").toFloat().coerceIn(-36f, 0f) else f.compThresholdDb,
                    compRatio = if (!o.isNull("compRatio")) o.optDouble("compRatio").toFloat().coerceIn(1.2f, 10f) else f.compRatio,
                    compMakeupDb = if (!o.isNull("compMakeupDb")) o.optDouble("compMakeupDb").toFloat().coerceIn(0f, 12f) else f.compMakeupDb,
                    deEsserEnabled = if (!o.isNull("deEsserEnabled")) o.optBoolean("deEsserEnabled") else f.deEsserEnabled,
                    deEsserAmount = if (!o.isNull("deEsserAmount")) o.optDouble("deEsserAmount").toFloat().coerceIn(0f, 1f) else f.deEsserAmount,
                    noiseReductionEnabled = if (!o.isNull("noiseReductionEnabled")) o.optBoolean("noiseReductionEnabled") else f.noiseReductionEnabled,
                    noiseReductionAmount = if (!o.isNull("noiseReductionAmount")) o.optDouble("noiseReductionAmount").toFloat().coerceIn(0f, 1f) else f.noiseReductionAmount,
                    gateEnabled = if (!o.isNull("gateEnabled")) o.optBoolean("gateEnabled") else f.gateEnabled,
                    gateThresholdDb = if (!o.isNull("gateThresholdDb")) o.optDouble("gateThresholdDb").toFloat().coerceIn(-60f, -15f) else f.gateThresholdDb,
                    reverbEnabled = if (!o.isNull("reverbEnabled")) o.optBoolean("reverbEnabled") else f.reverbEnabled,
                    reverbMix = if (!o.isNull("reverbMix")) o.optDouble("reverbMix").toFloat().coerceIn(0f, 1f) else f.reverbMix,
                    delayEnabled = if (!o.isNull("delayEnabled")) o.optBoolean("delayEnabled") else f.delayEnabled,
                    delayMix = if (!o.isNull("delayMix")) o.optDouble("delayMix").toFloat().coerceIn(0f, 0.8f) else f.delayMix,
                    doublerEnabled = if (!o.isNull("doublerEnabled")) o.optBoolean("doublerEnabled") else f.doublerEnabled,
                    doublerMix = if (!o.isNull("doublerMix")) o.optDouble("doublerMix").toFloat().coerceIn(0f, 1f) else f.doublerMix,
                    stereoWidth = if (!o.isNull("stereoWidth")) o.optDouble("stereoWidth").toFloat().coerceIn(0.4f, 1.8f) else f.stereoWidth,
                    saturationEnabled = if (!o.isNull("saturationEnabled")) o.optBoolean("saturationEnabled") else f.saturationEnabled,
                    saturationDrive = if (!o.isNull("saturationDrive")) o.optDouble("saturationDrive").toFloat().coerceIn(0f, 1f) else f.saturationDrive,
                    pitchCorrectionEnabled = if (!o.isNull("pitchCorrectionEnabled")) o.optBoolean("pitchCorrectionEnabled") else f.pitchCorrectionEnabled
                )
            )
            bullets.add("Updated vocal chain on ${vt.name}")
        }

        // Apply Bus Edits
        val buses = original.busSettings.toMutableMap()
        val busArr = json.optJSONArray("busEdits") ?: JSONArray()
        for (i in 0 until busArr.length()) {
            val o = busArr.getJSONObject(i)
            val bt = runCatching { MixBusType.valueOf(o.optString("busType").uppercase()) }.getOrNull() ?: continue
            val old = buses[bt] ?: BusSettings()
            buses[bt] = old.copy(
                volume = if (!o.isNull("volume")) o.optDouble("volume").toFloat().coerceIn(0f, 1.3f) else old.volume,
                eqLowDb = if (!o.isNull("eqLowDb")) o.optDouble("eqLowDb").toFloat().coerceIn(-12f, 12f) else old.eqLowDb,
                eqHighDb = if (!o.isNull("eqHighDb")) o.optDouble("eqHighDb").toFloat().coerceIn(-12f, 12f) else old.eqHighDb,
                compEnabled = if (!o.isNull("compEnabled")) o.optBoolean("compEnabled") else old.compEnabled,
                compRatio = if (!o.isNull("compRatio")) o.optDouble("compRatio").toFloat().coerceIn(1f, 8f) else old.compRatio
            )
            bullets.add("Adjusted ${bt.label}")
        }

        // Apply Mastering Edits
        var mastering = original.mastering
        if (!json.isNull("masterEdit")) {
            val mo = json.optJSONObject("masterEdit")
            if (mo != null) {
                mastering = mastering.copy(
                    enabled = true,
                    bypassedForAB = false,
                    eqLowDb = if (!mo.isNull("eqLowDb")) mo.optDouble("eqLowDb").toFloat().coerceIn(-6f, 6f) else mastering.eqLowDb,
                    eqMidDb = if (!mo.isNull("eqMidDb")) mo.optDouble("eqMidDb").toFloat().coerceIn(-6f, 6f) else mastering.eqMidDb,
                    eqHighDb = if (!mo.isNull("eqHighDb")) mo.optDouble("eqHighDb").toFloat().coerceIn(-6f, 6f) else mastering.eqHighDb,
                    multibandEnabled = if (!mo.isNull("multibandEnabled")) mo.optBoolean("multibandEnabled") else mastering.multibandEnabled,
                    stereoWidth = if (!mo.isNull("stereoWidth")) mo.optDouble("stereoWidth").toFloat().coerceIn(0.6f, 1.6f) else mastering.stereoWidth,
                    limiterEnabled = if (!mo.isNull("limiterEnabled")) mo.optBoolean("limiterEnabled") else mastering.limiterEnabled,
                    limiterDriveDb = if (!mo.isNull("limiterDriveDb")) mo.optDouble("limiterDriveDb").toFloat().coerceIn(-4f, 8f) else mastering.limiterDriveDb,
                    limiterCeilingDb = if (!mo.isNull("limiterCeilingDb")) mo.optDouble("limiterCeilingDb").toFloat().coerceIn(-4f, -0.1f) else mastering.limiterCeilingDb,
                    targetLufs = if (!mo.isNull("targetLufs")) mo.optDouble("targetLufs").toFloat().coerceIn(-20f, -8f) else mastering.targetLufs
                )
                bullets.add("Updated Mastering Engine chain (${mastering.targetLufs.toInt()} LUFS target)")
            }
        }

        val clips = original.playlistClips.toMutableList()
        val clipArr = json.optJSONArray("arrangementClips") ?: JSONArray()
        val firstTrackId = original.playlistTracks.firstOrNull()?.id
        if (firstTrackId != null && activePat != null) {
            for (i in 0 until clipArr.length()) {
                val o = clipArr.getJSONObject(i)
                val sec = runCatching { SongSection.valueOf(o.optString("sectionType").uppercase()) }.getOrDefault(SongSection.CHORUS)
                clips.add(PlaylistClip(trackId = firstTrackId, patternId = activePat.id, startBar = o.optInt("startBar", original.totalBars).coerceIn(0, 60), lengthBars = o.optInt("lengthBars", 4).coerceIn(1, 16), label = o.optString("label", sec.label), sectionType = sec))
                bullets.add("Added arrangement clip: ${o.optString("label", sec.label)}")
            }
        }

        val proposed = original.copy(
            bpm = bpm, rootKey = rootKey, scale = scale,
            channels = channels, patterns = updatedPatterns,
            vocalTracks = vocalTracks, busSettings = buses, mastering = mastering,
            playlistClips = clips,
            aiHistory = (original.aiHistory + AiEditRecord(prompt = userPrompt, summary = summary, changesCount = bullets.size, source = "CHIZ AI ($modelUsed)")).takeLast(30),
            updatedAt = System.currentTimeMillis()
        )
        return AiProposal(userPrompt, summary, explanation, bullets, proposed, bullets.size, modelUsed)
    }

    private fun findChannel(channels: List<Channel>, name: String): Channel? {
        return channels.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
            ?: channels.firstOrNull { it.name.contains(name.trim(), ignoreCase = true) || name.trim().contains(it.name, ignoreCase = true) }
    }

    fun applyOfflineProducerAction(project: DawProject, action: OfflineAction, report: MixAnalysisReport? = null): AiProposal {
        val pat = project.activePattern
        val channels = project.channels.toMutableList()
        var notesMap = pat?.notesByChannel.orEmpty().toMutableMap()
        var stepsMap = pat?.stepsByChannel.orEmpty().toMutableMap()
        val bullets = mutableListOf<String>()
        var swing = pat?.swing ?: 0f
        var updatedProject = project

        when (action) {
            OfflineAction.SOULFUL_CHORDS -> {
                if (pat != null) {
                    var piano = channels.find { it.instrumentType.name.startsWith("PIANO") }
                    if (piano == null) {
                        piano = Channel(name = "Soulful EP", instrumentType = InstrumentType.PIANO_SOULFUL, fx = ChannelFx(reverbEnabled = true, reverbMix = 0.32f))
                        channels.add(piano)
                    }
                    notesMap[piano.id] = LocalCompositionEngine.generateChordProgression(project.rootKey, project.scale, "soulful", pat.lengthSteps)
                    bullets.add("Generated 4-chord progression on ${piano.name}")
                }
            }
            OfflineAction.AMAPIANO_LOG_DRUM -> {
                if (pat != null) {
                    var logCh = channels.find { it.instrumentType == InstrumentType.LOG_DRUM_DEEP || it.instrumentType == InstrumentType.LOG_DRUM_MELODIC }
                    if (logCh == null) {
                        logCh = Channel(name = "Log Drum", instrumentType = InstrumentType.LOG_DRUM_DEEP, fx = ChannelFx(volume = 0.92f, eqLow = 3f, distortionEnabled = true, distortionDrive = 0.16f))
                        channels.add(logCh)
                    }
                    notesMap[logCh.id] = LocalCompositionEngine.generateAmapianoLogDrum(project.rootKey, project.scale, 0.85f, pat.lengthSteps)
                    bullets.add("Generated syncopated Amapiano log drum on ${logCh.name}")
                }
            }
            OfflineAction.EMOTIONAL_MELODY -> {
                if (pat != null) {
                    val target = channels.find { it.instrumentType == InstrumentType.SYNTH_LEAD || it.instrumentType == InstrumentType.GUITAR_PLUCK || it.instrumentType.name.startsWith("PIANO") }
                        ?: Channel(name = "Soft Lead", instrumentType = InstrumentType.SYNTH_LEAD).also { channels.add(it) }
                    notesMap[target.id] = LocalCompositionEngine.generateEmotionalMelody(project.rootKey, project.scale, pat.lengthSteps)
                    bullets.add("Composed emotional melody on ${target.name}")
                }
            }
            OfflineAction.NATURAL_SWING -> {
                if (pat != null) {
                    swing = 0.24f
                    channels.filter { it.instrumentType.isDrum }.forEach { ch ->
                        stepsMap[ch.id]?.let { stepsMap[ch.id] = LocalCompositionEngine.variateSteps(it, pat.lengthSteps) }
                    }
                    bullets.add("Set swing to 24% & humanized drum velocities")
                }
            }
            OfflineAction.BALANCE_MIXER -> {
                channels.forEachIndexed { idx, ch ->
                    val vol = when {
                        ch.instrumentType.name.startsWith("KICK") -> 0.88f
                        ch.instrumentType.name.startsWith("LOG") || ch.instrumentType.name.startsWith("BASS") -> 0.86f
                        ch.instrumentType.name.startsWith("SHAKER") || ch.instrumentType.name.contains("HAT") -> 0.54f
                        ch.instrumentType.name.startsWith("PAD") || ch.instrumentType.name.startsWith("STRINGS") -> 0.44f
                        else -> 0.72f
                    }
                    channels[idx] = ch.copy(fx = ch.fx.copy(volume = vol))
                }
                bullets.add("Balanced all ${channels.size} instrumental faders for headroom")
            }
            OfflineAction.AUTO_MIX_MASTER -> {
                if (report != null) {
                    updatedProject = MixAnalysisEngine.computeAutoMixAndMaster(project, report, project.mastering.targetLufs)
                    bullets.add("Optimized Vocal & Bus EQ/Compression from live acoustic scan")
                    bullets.add("Configured Multiband Mastering Engine for ${project.mastering.targetLufs.toInt()} LUFS")
                }
            }
        }

        if (action != OfflineAction.AUTO_MIX_MASTER && pat != null) {
            updatedProject = project.copy(
                channels = channels,
                patterns = project.patterns.map {
                    if (it.id == pat.id) pat.copy(swing = swing, notesByChannel = notesMap, stepsByChannel = stepsMap) else it
                }
            )
        }
        updatedProject = updatedProject.copy(
            aiHistory = (project.aiHistory + AiEditRecord(prompt = action.label, summary = action.label, changesCount = bullets.size, source = "Offline Engine")).takeLast(30),
            updatedAt = System.currentTimeMillis()
        )
        return AiProposal(action.label, action.label, "Applied locally using CM Studio's acoustic & theory engine (zero API call, raw audio never leaves device).", bullets, updatedProject, bullets.size, "Local Engine")
    }
}

enum class OfflineAction(val label: String) {
    SOULFUL_CHORDS("Soulful Chords"),
    AMAPIANO_LOG_DRUM("Log Drum"),
    EMOTIONAL_MELODY("Melody"),
    NATURAL_SWING("Humanize"),
    BALANCE_MIXER("Balance Mix"),
    AUTO_MIX_MASTER("AI Mix & Master")
}
