package com.example.data.model

import org.json.JSONArray
import org.json.JSONObject

object DawJsonCodec {
    fun encode(project: DawProject): String {
        val root = JSONObject()
        root.put("id", project.id)
        root.put("name", project.name)
        root.put("genre", project.genre.name)
        root.put("bpm", project.bpm)
        root.put("timeSignatureNum", project.timeSignatureNum)
        root.put("timeSignatureDen", project.timeSignatureDen)
        root.put("rootKey", project.rootKey)
        root.put("scale", project.scale.name)
        root.put("activePatternId", project.activePatternId)
        root.put("updatedAt", project.updatedAt)

        root.put("channels", JSONArray().apply {
            project.channels.forEach { ch ->
                put(JSONObject().apply {
                    put("id", ch.id)
                    put("name", ch.name)
                    put("instrumentType", ch.instrumentType.name)
                    put("colorHex", ch.colorHex)
                    put("muted", ch.muted)
                    put("soloed", ch.soloed)
                    put("attackScale", ch.attackScale.toDouble())
                    put("decayScale", ch.decayScale.toDouble())
                    put("pitchSemitones", ch.pitchSemitones)
                    put("fx", encodeFx(ch.fx))
                })
            }
        })

        root.put("patterns", JSONArray().apply {
            project.patterns.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("lengthSteps", p.lengthSteps)
                    put("swing", p.swing.toDouble())
                    put("stepsByChannel", JSONObject().apply {
                        p.stepsByChannel.forEach { (chId, steps) ->
                            put(chId, JSONArray().apply {
                                steps.forEach { st ->
                                    put(JSONObject().apply {
                                        put("i", st.stepIndex)
                                        put("v", st.velocity.toDouble())
                                        put("p", st.pitchOffset)
                                    })
                                }
                            })
                        }
                    })
                    put("notesByChannel", JSONObject().apply {
                        p.notesByChannel.forEach { (chId, notes) ->
                            put(chId, JSONArray().apply {
                                notes.forEach { n ->
                                    put(JSONObject().apply {
                                        put("id", n.id)
                                        put("pitch", n.pitch)
                                        put("start", n.startStep.toDouble())
                                        put("dur", n.durationSteps.toDouble())
                                        put("vel", n.velocity.toDouble())
                                    })
                                }
                            })
                        }
                    })
                })
            }
        })

        root.put("playlistTracks", JSONArray().apply {
            project.playlistTracks.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("name", t.name)
                    put("colorHex", t.colorHex)
                    put("muted", t.muted)
                    put("soloed", t.soloed)
                })
            }
        })

        root.put("playlistClips", JSONArray().apply {
            project.playlistClips.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("trackId", c.trackId)
                    put("patternId", c.patternId)
                    put("startBar", c.startBar)
                    put("lengthBars", c.lengthBars)
                    put("label", c.label)
                    put("sectionType", c.sectionType.name)
                })
            }
        })

        root.put("masterFx", JSONObject().apply {
            put("volume", project.masterFx.volume.toDouble())
            put("limiterThreshold", project.masterFx.limiterThreshold.toDouble())
            put("limiterEnabled", project.masterFx.limiterEnabled)
            put("eqLow", project.masterFx.eqLow.toDouble())
            put("eqHigh", project.masterFx.eqHigh.toDouble())
            put("reverbTail", project.masterFx.reverbTail.toDouble())
        })

        root.put("favorites", JSONArray().apply {
            project.favoriteSounds.forEach { put(it.name) }
        })

        root.put("aiHistory", JSONArray().apply {
            project.aiHistory.takeLast(30).forEach { h ->
                put(JSONObject().apply {
                    put("id", h.id)
                    put("timestamp", h.timestamp)
                    put("prompt", h.prompt)
                    put("summary", h.summary)
                    put("changesCount", h.changesCount)
                    put("source", h.source)
                })
            }
        })

        return root.toString()
    }

    fun decode(json: String): DawProject {
        val root = JSONObject(json)
        val genre = runCatching { GenrePreset.valueOf(root.optString("genre")) }
            .getOrDefault(GenrePreset.SOULFUL_AMAPIANO)
        val scale = runCatching { ScaleType.valueOf(root.optString("scale")) }
            .getOrDefault(ScaleType.MINOR)

        val channels = mutableListOf<Channel>()
        val chArr = root.optJSONArray("channels") ?: JSONArray()
        for (i in 0 until chArr.length()) {
            val o = chArr.getJSONObject(i)
            val inst = runCatching { InstrumentType.valueOf(o.getString("instrumentType")) }
                .getOrDefault(InstrumentType.KICK_AMAPIANO)
            channels.add(
                Channel(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    instrumentType = inst,
                    colorHex = o.optLong("colorHex", inst.defaultColor),
                    muted = o.optBoolean("muted", false),
                    soloed = o.optBoolean("soloed", false),
                    fx = decodeFx(o.optJSONObject("fx")),
                    attackScale = o.optDouble("attackScale", 1.0).toFloat(),
                    decayScale = o.optDouble("decayScale", 1.0).toFloat(),
                    pitchSemitones = o.optInt("pitchSemitones", 0)
                )
            )
        }

        val patterns = mutableListOf<Pattern>()
        val pArr = root.optJSONArray("patterns") ?: JSONArray()
        for (i in 0 until pArr.length()) {
            val o = pArr.getJSONObject(i)
            val stepsMap = mutableMapOf<String, List<StepEvent>>()
            val stepsObj = o.optJSONObject("stepsByChannel") ?: JSONObject()
            stepsObj.keys().forEach { chId ->
                val arr = stepsObj.optJSONArray(chId) ?: JSONArray()
                val list = mutableListOf<StepEvent>()
                for (j in 0 until arr.length()) {
                    val so = arr.getJSONObject(j)
                    list.add(
                        StepEvent(
                            stepIndex = so.getInt("i"),
                            velocity = so.optDouble("v", 0.85).toFloat(),
                            pitchOffset = so.optInt("p", 0)
                        )
                    )
                }
                stepsMap[chId] = list
            }
            val notesMap = mutableMapOf<String, List<MidiNote>>()
            val notesObj = o.optJSONObject("notesByChannel") ?: JSONObject()
            notesObj.keys().forEach { chId ->
                val arr = notesObj.optJSONArray(chId) ?: JSONArray()
                val list = mutableListOf<MidiNote>()
                for (j in 0 until arr.length()) {
                    val no = arr.getJSONObject(j)
                    list.add(
                        MidiNote(
                            id = no.optString("id"),
                            pitch = no.getInt("pitch"),
                            startStep = no.getDouble("start").toFloat(),
                            durationSteps = no.optDouble("dur", 1.0).toFloat(),
                            velocity = no.optDouble("vel", 0.82).toFloat()
                        )
                    )
                }
                notesMap[chId] = list
            }
            patterns.add(
                Pattern(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    lengthSteps = o.optInt("lengthSteps", 16),
                    swing = o.optDouble("swing", 0.0).toFloat(),
                    stepsByChannel = stepsMap,
                    notesByChannel = notesMap
                )
            )
        }

        val tracks = mutableListOf<PlaylistTrack>()
        val tArr = root.optJSONArray("playlistTracks") ?: JSONArray()
        for (i in 0 until tArr.length()) {
            val o = tArr.getJSONObject(i)
            tracks.add(
                PlaylistTrack(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    colorHex = o.optLong("colorHex", 0xFFFF8A2B),
                    muted = o.optBoolean("muted", false),
                    soloed = o.optBoolean("soloed", false)
                )
            )
        }

        val clips = mutableListOf<PlaylistClip>()
        val cArr = root.optJSONArray("playlistClips") ?: JSONArray()
        for (i in 0 until cArr.length()) {
            val o = cArr.getJSONObject(i)
            val sec = runCatching { SongSection.valueOf(o.optString("sectionType")) }
                .getOrDefault(SongSection.VERSE)
            clips.add(
                PlaylistClip(
                    id = o.getString("id"),
                    trackId = o.getString("trackId"),
                    patternId = o.getString("patternId"),
                    startBar = o.getInt("startBar"),
                    lengthBars = o.optInt("lengthBars", 4),
                    label = o.optString("label", "Pattern"),
                    sectionType = sec
                )
            )
        }

        val mfx = root.optJSONObject("masterFx")
        val masterFx = if (mfx != null) {
            MasterFx(
                volume = mfx.optDouble("volume", 0.85).toFloat(),
                limiterThreshold = mfx.optDouble("limiterThreshold", 0.92).toFloat(),
                limiterEnabled = mfx.optBoolean("limiterEnabled", true),
                eqLow = mfx.optDouble("eqLow", 0.0).toFloat(),
                eqHigh = mfx.optDouble("eqHigh", 0.0).toFloat(),
                reverbTail = mfx.optDouble("reverbTail", 0.45).toFloat()
            )
        } else MasterFx()

        val favs = mutableSetOf<InstrumentType>()
        val fArr = root.optJSONArray("favorites") ?: JSONArray()
        for (i in 0 until fArr.length()) {
            runCatching { InstrumentType.valueOf(fArr.getString(i)) }.getOrNull()?.let { favs.add(it) }
        }

        val history = mutableListOf<AiEditRecord>()
        val hArr = root.optJSONArray("aiHistory") ?: JSONArray()
        for (i in 0 until hArr.length()) {
            val o = hArr.getJSONObject(i)
            history.add(
                AiEditRecord(
                    id = o.optString("id"),
                    timestamp = o.optLong("timestamp"),
                    prompt = o.optString("prompt"),
                    summary = o.optString("summary"),
                    changesCount = o.optInt("changesCount"),
                    source = o.optString("source", "CHIZ AI")
                )
            )
        }

        return DawProject(
            id = root.getString("id"),
            name = root.optString("name", "Untitled Beat"),
            genre = genre,
            bpm = root.optInt("bpm", 112).coerceIn(55, 200),
            timeSignatureNum = root.optInt("timeSignatureNum", 4),
            timeSignatureDen = root.optInt("timeSignatureDen", 4),
            rootKey = root.optString("rootKey", "F"),
            scale = scale,
            channels = channels,
            patterns = patterns,
            activePatternId = root.optString("activePatternId", patterns.firstOrNull()?.id.orEmpty()),
            playlistTracks = tracks,
            playlistClips = clips,
            masterFx = masterFx,
            favoriteSounds = favs,
            aiHistory = history,
            updatedAt = root.optLong("updatedAt", System.currentTimeMillis())
        )
    }

    private fun encodeFx(fx: ChannelFx): JSONObject = JSONObject().apply {
        put("volume", fx.volume.toDouble())
        put("pan", fx.pan.toDouble())
        put("eqLow", fx.eqLow.toDouble())
        put("eqMid", fx.eqMid.toDouble())
        put("eqHigh", fx.eqHigh.toDouble())
        put("filterCutoff", fx.filterCutoff.toDouble())
        put("filterEnabled", fx.filterEnabled)
        put("reverbMix", fx.reverbMix.toDouble())
        put("reverbEnabled", fx.reverbEnabled)
        put("delayMix", fx.delayMix.toDouble())
        put("delayTimeMs", fx.delayTimeMs)
        put("delayEnabled", fx.delayEnabled)
        put("distortionDrive", fx.distortionDrive.toDouble())
        put("distortionEnabled", fx.distortionEnabled)
        put("compressorRatio", fx.compressorRatio.toDouble())
        put("compressorEnabled", fx.compressorEnabled)
    }

    private fun decodeFx(o: JSONObject?): ChannelFx {
        if (o == null) return ChannelFx()
        return ChannelFx(
            volume = o.optDouble("volume", 0.8).toFloat(),
            pan = o.optDouble("pan", 0.0).toFloat(),
            eqLow = o.optDouble("eqLow", 0.0).toFloat(),
            eqMid = o.optDouble("eqMid", 0.0).toFloat(),
            eqHigh = o.optDouble("eqHigh", 0.0).toFloat(),
            filterCutoff = o.optDouble("filterCutoff", 1.0).toFloat(),
            filterEnabled = o.optBoolean("filterEnabled", false),
            reverbMix = o.optDouble("reverbMix", 0.18).toFloat(),
            reverbEnabled = o.optBoolean("reverbEnabled", false),
            delayMix = o.optDouble("delayMix", 0.15).toFloat(),
            delayTimeMs = o.optInt("delayTimeMs", 280),
            delayEnabled = o.optBoolean("delayEnabled", false),
            distortionDrive = o.optDouble("distortionDrive", 0.2).toFloat(),
            distortionEnabled = o.optBoolean("distortionEnabled", false),
            compressorRatio = o.optDouble("compressorRatio", 0.4).toFloat(),
            compressorEnabled = o.optBoolean("compressorEnabled", false)
        )
    }
}
