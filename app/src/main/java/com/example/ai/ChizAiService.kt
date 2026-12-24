package com.example.ai

import android.util.Log
import com.example.data.model.AiEditRecord
import com.example.data.model.Channel
import com.example.data.model.ChannelFx
import com.example.data.model.DawProject
import com.example.data.model.InstrumentType
import com.example.data.model.LocalCompositionEngine
import com.example.data.model.MidiNote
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
            "explanation" to Schema.string(description = "Concise producer note explaining the musical decisions"),
            "newBpm" to Schema.integer(description = "Optional new BPM between 60 and 180", nullable = true),
            "newSwing" to Schema.double(description = "Optional pattern swing between 0.0 and 0.45", nullable = true),
            "newRootKey" to Schema.string(description = "Optional musical key root like F, C, D, A, C#", nullable = true),
            "newScale" to Schema.string(description = "Optional scale enum: MAJOR, MINOR, DORIAN, HARMONIC_MINOR, PENTATONIC_MINOR, PHRYGIAN", nullable = true),
            "addChannels" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(),
                        "instrumentType" to Schema.string(description = "Exact enum name from provided InstrumentType list")
                    )
                ),
                description = "Channels to add if missing"
            ),
            "stepEdits" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "channelName" to Schema.string(description = "Exact existing or newly added channel name"),
                        "steps" to Schema.array(
                            items = Schema.obj(
                                properties = mapOf(
                                    "stepIndex" to Schema.integer(description = "0 to 15"),
                                    "velocity" to Schema.double(description = "0.2 to 1.0"),
                                    "pitchOffset" to Schema.integer(description = "Semitone offset, 0 for normal")
                                )
                            )
                        )
                    )
                ),
                description = "Replace drum/percussion step pattern for matching channels"
            ),
            "noteEdits" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "channelName" to Schema.string(description = "Exact existing or newly added channel name"),
                        "notes" to Schema.array(
                            items = Schema.obj(
                                properties = mapOf(
                                    "pitch" to Schema.integer(description = "MIDI pitch 30..84"),
                                    "startStep" to Schema.double(description = "0.0 to 15.75"),
                                    "durationSteps" to Schema.double(description = "0.25 to 8.0"),
                                    "velocity" to Schema.double(description = "0.2 to 1.0")
                                )
                            )
                        )
                    )
                ),
                description = "Replace Piano Roll notes for matching melodic/bass/log drum channels"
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
                ),
                description = "Adjust mixer levels, pan, EQ, or FX for matching channels"
            ),
            "arrangementClips" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "label" to Schema.string(),
                        "startBar" to Schema.integer(),
                        "lengthBars" to Schema.integer(),
                        "sectionType" to Schema.string(description = "INTRO, VERSE, CHORUS, BRIDGE, or OUTRO")
                    )
                ),
                description = "Optional new playlist clips to add to the song arrangement"
            )
        ),
        optionalProperties = listOf(
            "newBpm", "newSwing", "newRootKey", "newScale",
            "addChannels", "stepEdits", "noteEdits", "mixerEdits", "arrangementClips"
        )
    )

    private val systemPrompt = content {
        text(
            """
            You are CHIZ AI, the personal music producer inside CM Studio (a mobile-first DAW inspired by FL Studio Mobile).
            You specialize in Soulful Amapiano, Private School Amapiano, Deep Amapiano, Afro-Soul, Emotional Rap, Melodic Rap, and Melodic Drill.
            Given the active project JSON summary and the artist's instruction, return STRICT structured JSON edits matching the schema.
            Rules:
            - Make REAL, musically coherent edits in the project's key and scale (or set a better one if requested).
            - Use exact existing channel names whenever modifying existing tracks.
            - For Amapiano log drums, place notes in MIDI pitches 32..56 with syncopated bounce (steps 0, 3, 5.5, 6, 8, 10, 11, 13.5, 14).
            - For soulful/emotional piano chords, voice 4-note 7th/9th chords in MIDI pitches 52..76 across steps 0, 4, 8, 12.
            - For drill sliding 808s, include low sustained notes (30..44) with an octave jump slide at step 14.
            - Keep velocities dynamic and human (0.45..0.95), never robotic 1.0 everywhere.
            - Only include arrays/fields you are actually changing. Never claim edits you did not emit.
            - Valid InstrumentType enums: ${InstrumentType.entries.joinToString(", ") { it.name }}.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = chizSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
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

    suspend fun proposeProjectEdit(project: DawProject, userPrompt: String): AiProposal {
        val contextText = buildProjectContext(project)
        val fullPrompt = "$contextText\n\nARTIST REQUEST: $userPrompt"

        var usedModel = "gemini-4-hydrogen"
        val jsonString = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                streamModel(primaryModel, fullPrompt)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary CHIZ AI model timed out; falling back to flash-lite", e)
            usedModel = "gemini-3.5-flash-lite"
            withTimeout(FALLBACK_TIMEOUT_MS) {
                streamModel(fallbackModel, fullPrompt)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary CHIZ AI hit transient error; falling back to flash-lite", e)
            usedModel = "gemini-3.5-flash-lite"
            withTimeout(FALLBACK_TIMEOUT_MS) {
                streamModel(fallbackModel, fullPrompt)
            }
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

    private fun buildProjectContext(project: DawProject): String {
        val pat = project.activePattern
        val channelLines = project.channels.joinToString("\n") { ch ->
            val stepCount = pat?.stepsByChannel?.get(ch.id)?.size ?: 0
            val noteCount = pat?.notesByChannel?.get(ch.id)?.size ?: 0
            "- \"${ch.name}\" (${ch.instrumentType.name}) | vol=${"%.2f".format(ch.fx.volume)} pan=${"%.2f".format(ch.fx.pan)} rev=${ch.fx.reverbEnabled} steps=$stepCount notes=$noteCount"
        }
        val notesSummary = pat?.notesByChannel?.entries?.take(4)?.joinToString("\n") { (chId, notes) ->
            val name = project.channels.find { it.id == chId }?.name ?: chId
            "Notes[$name]: " + notes.take(12).joinToString(",") { "${it.pitch}@${it.startStep}(${it.durationSteps})" }
        }.orEmpty()
        return """
            ACTIVE CM STUDIO PROJECT:
            Name: ${project.name}
            Genre: ${project.genre.title}
            BPM: ${project.bpm} | TimeSig: ${project.timeSignatureNum}/${project.timeSignatureDen}
            Key: ${project.rootKey} ${project.scale.label}
            Active Pattern: "${pat?.name ?: "Pattern 1"}" (${pat?.lengthSteps ?: 16} steps, swing=${"%.2f".format(pat?.swing ?: 0f)})
            Channels:
            $channelLines
            $notesSummary
            Arrangement Bars: ${project.totalBars} | Clips: ${project.playlistClips.size}
        """.trimIndent()
    }

    private fun applyStructuredResponse(
        original: DawProject,
        userPrompt: String,
        rawJson: String,
        modelUsed: String
    ): AiProposal {
        val json = JSONObject(rawJson)
        val summary = json.optString("summary", "CHIZ AI Producer Edit").ifBlank { "CHIZ AI Producer Edit" }
        val explanation = json.optString("explanation", "Applied requested musical adjustments.")
        val bullets = mutableListOf<String>()

        var bpm = original.bpm
        if (!json.isNull("newBpm")) {
            val nb = json.optInt("newBpm", bpm).coerceIn(60, 180)
            if (nb != bpm) {
                bullets.add("BPM: $bpm → $nb")
                bpm = nb
            }
        }

        var rootKey = original.rootKey
        if (!json.isNull("newRootKey")) {
            val rk = json.optString("newRootKey").uppercase()
            if (rk in MusicTheory.NOTE_NAMES && rk != rootKey) {
                bullets.add("Key root: $rootKey → $rk")
                rootKey = rk
            }
        }

        var scale = original.scale
        if (!json.isNull("newScale")) {
            val sc = runCatching { ScaleType.valueOf(json.optString("newScale").uppercase()) }.getOrNull()
            if (sc != null && sc != scale) {
                bullets.add("Scale: ${scale.label} → ${sc.label}")
                scale = sc
            }
        }

        val channels = original.channels.toMutableList()
        val addChArr = json.optJSONArray("addChannels") ?: JSONArray()
        for (i in 0 until addChArr.length()) {
            val o = addChArr.getJSONObject(i)
            val name = o.optString("name").trim()
            val inst = runCatching { InstrumentType.valueOf(o.optString("instrumentType")) }.getOrNull()
            if (name.isNotBlank() && inst != null && channels.none { it.name.equals(name, ignoreCase = true) }) {
                channels.add(Channel(name = name, instrumentType = inst))
                bullets.add("Added channel: $name (${inst.displayName})")
            }
        }

        val activePat = original.activePattern ?: return AiProposal(
            userPrompt, "No active pattern", "Create a pattern first.", emptyList(), original, 0, modelUsed
        )
        var swing = activePat.swing
        if (!json.isNull("newSwing")) {
            val ns = json.optDouble("newSwing", swing.toDouble()).toFloat().coerceIn(0f, 0.45f)
            if (kotlin.math.abs(ns - swing) > 0.01f) {
                bullets.add("Swing: ${(swing * 100).toInt()}% → ${(ns * 100).toInt()}%")
                swing = ns
            }
        }

        val stepsMap = activePat.stepsByChannel.toMutableMap()
        val stepArr = json.optJSONArray("stepEdits") ?: JSONArray()
        for (i in 0 until stepArr.length()) {
            val o = stepArr.getJSONObject(i)
            val ch = findChannel(channels, o.optString("channelName")) ?: continue
            val list = mutableListOf<StepEvent>()
            val sa = o.optJSONArray("steps") ?: JSONArray()
            for (j in 0 until sa.length()) {
                val so = sa.getJSONObject(j)
                list.add(
                    StepEvent(
                        stepIndex = so.optInt("stepIndex").coerceIn(0, activePat.lengthSteps - 1),
                        velocity = so.optDouble("velocity", 0.82).toFloat().coerceIn(0.2f, 1f),
                        pitchOffset = so.optInt("pitchOffset", 0).coerceIn(-12, 12)
                    )
                )
            }
            stepsMap[ch.id] = list.distinctBy { it.stepIndex }.sortedBy { it.stepIndex }
            bullets.add("Updated ${ch.name} drum pattern (${list.size} hits)")
        }

        val notesMap = activePat.notesByChannel.toMutableMap()
        val noteArr = json.optJSONArray("noteEdits") ?: JSONArray()
        for (i in 0 until noteArr.length()) {
            val o = noteArr.getJSONObject(i)
            val ch = findChannel(channels, o.optString("channelName")) ?: continue
            val list = mutableListOf<MidiNote>()
            val na = o.optJSONArray("notes") ?: JSONArray()
            for (j in 0 until na.length()) {
                val no = na.getJSONObject(j)
                list.add(
                    MidiNote(
                        id = UUID.randomUUID().toString(),
                        pitch = no.optInt("pitch", 60).coerceIn(28, 88),
                        startStep = no.optDouble("startStep", 0.0).toFloat().coerceIn(0f, activePat.lengthSteps - 0.25f),
                        durationSteps = no.optDouble("durationSteps", 1.0).toFloat().coerceIn(0.25f, 8f),
                        velocity = no.optDouble("velocity", 0.8).toFloat().coerceIn(0.2f, 1f)
                    )
                )
            }
            notesMap[ch.id] = list
            bullets.add("Rewrote ${ch.name} melody/chords (${list.size} notes)")
        }

        val mixArr = json.optJSONArray("mixerEdits") ?: JSONArray()
        for (i in 0 until mixArr.length()) {
            val o = mixArr.getJSONObject(i)
            val idx = channels.indexOfFirst { it.name.equals(o.optString("channelName"), ignoreCase = true) }
            if (idx < 0) continue
            val ch = channels[idx]
            val oldFx = ch.fx
            val newFx = oldFx.copy(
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
            channels[idx] = ch.copy(fx = newFx)
            bullets.add("Adjusted mixer & FX on ${ch.name}")
        }

        val clips = original.playlistClips.toMutableList()
        val clipArr = json.optJSONArray("arrangementClips") ?: JSONArray()
        val firstTrackId = original.playlistTracks.firstOrNull()?.id
        if (firstTrackId != null) {
            for (i in 0 until clipArr.length()) {
                val o = clipArr.getJSONObject(i)
                val sec = runCatching { SongSection.valueOf(o.optString("sectionType").uppercase()) }
                    .getOrDefault(SongSection.CHORUS)
                clips.add(
                    PlaylistClip(
                        trackId = firstTrackId,
                        patternId = activePat.id,
                        startBar = o.optInt("startBar", original.totalBars).coerceIn(0, 60),
                        lengthBars = o.optInt("lengthBars", 4).coerceIn(1, 16),
                        label = o.optString("label", sec.label),
                        sectionType = sec
                    )
                )
                bullets.add("Added arrangement block: ${o.optString("label", sec.label)}")
            }
        }

        val updatedPattern = activePat.copy(
            swing = swing,
            stepsByChannel = stepsMap,
            notesByChannel = notesMap
        )
        val updatedPatterns = original.patterns.map { if (it.id == updatedPattern.id) updatedPattern else it }

        val historyRecord = AiEditRecord(
            prompt = userPrompt,
            summary = summary,
            changesCount = bullets.size,
            source = "CHIZ AI ($modelUsed)"
        )

        val proposed = original.copy(
            bpm = bpm,
            rootKey = rootKey,
            scale = scale,
            channels = channels,
            patterns = updatedPatterns,
            playlistClips = clips,
            aiHistory = (original.aiHistory + historyRecord).takeLast(30),
            updatedAt = System.currentTimeMillis()
        )

        return AiProposal(
            prompt = userPrompt,
            summary = summary,
            explanation = explanation,
            changeBullets = bullets,
            proposedProject = proposed,
            changesCount = bullets.size,
            modelUsed = modelUsed
        )
    }

    private fun findChannel(channels: List<Channel>, name: String): Channel? {
        return channels.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
            ?: channels.firstOrNull { it.name.contains(name.trim(), ignoreCase = true) || name.trim().contains(it.name, ignoreCase = true) }
    }

    /**
     * Built-in offline theory helper that works with zero network / zero API calls.
     */
    fun applyOfflineProducerAction(project: DawProject, action: OfflineAction): AiProposal {
        val pat = project.activePattern ?: return AiProposal(
            action.label, "No Pattern", "Add a pattern first.", emptyList(), project, 0, "Local Theory Engine"
        )
        val channels = project.channels.toMutableList()
        val notesMap = pat.notesByChannel.toMutableMap()
        val stepsMap = pat.stepsByChannel.toMutableMap()
        val bullets = mutableListOf<String>()
        var swing = pat.swing

        when (action) {
            OfflineAction.SOULFUL_CHORDS -> {
                var piano = channels.find { it.instrumentType.name.startsWith("PIANO") }
                if (piano == null) {
                    piano = Channel(name = "Soulful EP", instrumentType = InstrumentType.PIANO_SOULFUL, fx = ChannelFx(reverbEnabled = true, reverbMix = 0.32f))
                    channels.add(piano)
                }
                notesMap[piano.id] = LocalCompositionEngine.generateChordProgression(project.rootKey, project.scale, "soulful", pat.lengthSteps)
                bullets.add("Generated 4-chord progression on ${piano.name} (${project.rootKey} ${project.scale.label})")
            }
            OfflineAction.AMAPIANO_LOG_DRUM -> {
                var logCh = channels.find { it.instrumentType == InstrumentType.LOG_DRUM_DEEP || it.instrumentType == InstrumentType.LOG_DRUM_MELODIC }
                if (logCh == null) {
                    logCh = Channel(name = "Log Drum", instrumentType = InstrumentType.LOG_DRUM_DEEP, fx = ChannelFx(volume = 0.92f, eqLow = 3f, distortionEnabled = true, distortionDrive = 0.16f))
                    channels.add(logCh)
                }
                notesMap[logCh.id] = LocalCompositionEngine.generateAmapianoLogDrum(project.rootKey, project.scale, 0.85f, pat.lengthSteps)
                bullets.add("Generated syncopated Amapiano log drum bounce on ${logCh.name}")
            }
            OfflineAction.EMOTIONAL_MELODY -> {
                val target = channels.find { it.instrumentType == InstrumentType.SYNTH_LEAD || it.instrumentType == InstrumentType.GUITAR_PLUCK || it.instrumentType == InstrumentType.STRINGS_ENSEMBLE || it.instrumentType.name.startsWith("PIANO") }
                    ?: Channel(name = "Soft Lead", instrumentType = InstrumentType.SYNTH_LEAD).also { channels.add(it) }
                notesMap[target.id] = LocalCompositionEngine.generateEmotionalMelody(project.rootKey, project.scale, pat.lengthSteps)
                bullets.add("Composed melodic motif on ${target.name}")
            }
            OfflineAction.NATURAL_SWING -> {
                swing = 0.24f
                channels.filter { it.instrumentType.isDrum }.forEach { ch ->
                    val existing = stepsMap[ch.id]
                    if (!existing.isNullOrEmpty()) {
                        stepsMap[ch.id] = LocalCompositionEngine.variateSteps(existing, pat.lengthSteps)
                    }
                }
                bullets.add("Set swing to 24% and humanized drum velocities")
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
                bullets.add("Balanced all ${channels.size} mixer faders for headroom")
            }
        }

        val updated = project.copy(
            channels = channels,
            patterns = project.patterns.map {
                if (it.id == pat.id) pat.copy(swing = swing, notesByChannel = notesMap, stepsByChannel = stepsMap) else it
            },
            aiHistory = (project.aiHistory + AiEditRecord(
                prompt = action.label,
                summary = action.label,
                changesCount = bullets.size,
                source = "Offline Theory Engine"
            )).takeLast(30),
            updatedAt = System.currentTimeMillis()
        )
        return AiProposal(
            prompt = action.label,
            summary = action.label,
            explanation = "Generated locally using CM Studio's built-in music theory engine (no API call used).",
            changeBullets = bullets,
            proposedProject = updated,
            changesCount = bullets.size,
            modelUsed = "Local Theory"
        )
    }
}

enum class OfflineAction(val label: String) {
    SOULFUL_CHORDS("Soulful Chords"),
    AMAPIANO_LOG_DRUM("Amapiano Log Drum"),
    EMOTIONAL_MELODY("Emotional Melody"),
    NATURAL_SWING("Humanize & Swing"),
    BALANCE_MIXER("Balance Mix")
}
