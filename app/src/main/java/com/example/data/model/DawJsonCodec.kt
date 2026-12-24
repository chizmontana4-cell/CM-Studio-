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
        root.put("inputLatencyMs", project.inputLatencyMs)
        root.put("loopEnabled", project.loopEnabled)
        root.put("loopStartBar", project.loopStartBar)
        root.put("loopEndBar", project.loopEndBar)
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
                    put("volume", t.volume.toDouble())
                    put("pan", t.pan.toDouble())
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

        root.put("vocalTracks", JSONArray().apply {
            project.vocalTracks.forEach { vt ->
                put(JSONObject().apply {
                    put("id", vt.id)
                    put("name", vt.name)
                    put("role", vt.role.name)
                    put("colorHex", vt.colorHex)
                    put("bus", vt.bus.name)
                    put("muted", vt.muted)
                    put("soloed", vt.soloed)
                    put("volume", vt.volume.toDouble())
                    put("pan", vt.pan.toDouble())
                    put("activeTakeId", vt.activeTakeId ?: "")
                    put("activePresetName", vt.activePresetName)
                    put("fx", encodeVocalFx(vt.fx))
                    put("takes", JSONArray().apply {
                        vt.takes.forEach { tk ->
                            put(JSONObject().apply {
                                put("id", tk.id)
                                put("name", tk.name)
                                put("filePath", tk.filePath)
                                put("sampleRate", tk.sampleRate)
                                put("channelCount", tk.channelCount)
                                put("durationMs", tk.durationMs)
                                put("peakDb", tk.peakDb.toDouble())
                                put("rmsDb", tk.rmsDb.toDouble())
                                put("clippedSamples", tk.clippedSamples)
                                put("noiseFloorDb", tk.noiseFloorDb.toDouble())
                                put("recordedAt", tk.recordedAt)
                                put("peaks", JSONArray().apply {
                                    tk.waveformPeaks.forEach { put(it.toDouble()) }
                                })
                            })
                        }
                    })
                    put("clips", JSONArray().apply {
                        vt.clips.forEach { cl ->
                            put(JSONObject().apply {
                                put("id", cl.id)
                                put("takeId", cl.takeId)
                                put("label", cl.label)
                                put("startBar", cl.startBar.toDouble())
                                put("trimStartMs", cl.trimStartMs)
                                put("trimEndMs", cl.trimEndMs)
                                put("fadeInMs", cl.fadeInMs)
                                put("fadeOutMs", cl.fadeOutMs)
                                put("gain", cl.gain.toDouble())
                                put("offsetMs", cl.offsetMs)
                                put("reversed", cl.reversed)
                                put("pitchSemitones", cl.pitchSemitones)
                                put("playbackRate", cl.playbackRate.toDouble())
                            })
                        }
                    })
                })
            }
        })

        root.put("busSettings", JSONObject().apply {
            project.busSettings.forEach { (type, bs) ->
                put(type.name, JSONObject().apply {
                    put("volume", bs.volume.toDouble())
                    put("pan", bs.pan.toDouble())
                    put("eqLowDb", bs.eqLowDb.toDouble())
                    put("eqHighDb", bs.eqHighDb.toDouble())
                    put("compRatio", bs.compRatio.toDouble())
                    put("compEnabled", bs.compEnabled)
                    put("muted", bs.muted)
                    put("soloed", bs.soloed)
                })
            }
        })

        root.put("mastering", JSONObject().apply {
            val m = project.mastering
            put("enabled", m.enabled)
            put("bypassedForAB", m.bypassedForAB)
            put("eqLowDb", m.eqLowDb.toDouble())
            put("eqMidDb", m.eqMidDb.toDouble())
            put("eqHighDb", m.eqHighDb.toDouble())
            put("multibandEnabled", m.multibandEnabled)
            put("mbLowGainDb", m.mbLowGainDb.toDouble())
            put("mbMidGainDb", m.mbMidGainDb.toDouble())
            put("mbHighGainDb", m.mbHighGainDb.toDouble())
            put("stereoWidth", m.stereoWidth.toDouble())
            put("limiterEnabled", m.limiterEnabled)
            put("limiterDriveDb", m.limiterDriveDb.toDouble())
            put("limiterCeilingDb", m.limiterCeilingDb.toDouble())
            put("targetLufs", m.targetLufs.toDouble())
        })

        root.put("savedVocalPresets", JSONArray().apply {
            project.savedVocalPresets.forEach { sp ->
                put(JSONObject().apply {
                    put("id", sp.id)
                    put("name", sp.name)
                    put("genreTag", sp.genreTag)
                    put("fx", encodeVocalFx(sp.fx))
                })
            }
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
                    volume = o.optDouble("volume", 1.0).toFloat(),
                    pan = o.optDouble("pan", 0.0).toFloat(),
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

        val vocalTracks = mutableListOf<VocalTrack>()
        val vtArr = root.optJSONArray("vocalTracks") ?: JSONArray()
        for (i in 0 until vtArr.length()) {
            val o = vtArr.getJSONObject(i)
            val role = runCatching { VocalRole.valueOf(o.optString("role")) }.getOrDefault(VocalRole.LEAD)
            val bus = runCatching { MixBusType.valueOf(o.optString("bus")) }.getOrDefault(MixBusType.VOCAL)
            val takes = mutableListOf<VocalTake>()
            val tkArr = o.optJSONArray("takes") ?: JSONArray()
            for (j in 0 until tkArr.length()) {
                val to = tkArr.getJSONObject(j)
                val peaksArr = to.optJSONArray("peaks") ?: JSONArray()
                val peaks = (0 until peaksArr.length()).map { peaksArr.optDouble(it, 0.0).toFloat() }
                takes.add(
                    VocalTake(
                        id = to.getString("id"),
                        name = to.optString("name", "Take ${j + 1}"),
                        filePath = to.optString("filePath"),
                        sampleRate = to.optInt("sampleRate", 44100),
                        channelCount = to.optInt("channelCount", 1),
                        durationMs = to.optLong("durationMs", 0L),
                        peakDb = to.optDouble("peakDb", -60.0).toFloat(),
                        rmsDb = to.optDouble("rmsDb", -60.0).toFloat(),
                        clippedSamples = to.optInt("clippedSamples", 0),
                        noiseFloorDb = to.optDouble("noiseFloorDb", -60.0).toFloat(),
                        waveformPeaks = peaks,
                        recordedAt = to.optLong("recordedAt", System.currentTimeMillis())
                    )
                )
            }
            val vClips = mutableListOf<VocalClip>()
            val vcArr = o.optJSONArray("clips") ?: JSONArray()
            for (j in 0 until vcArr.length()) {
                val co = vcArr.getJSONObject(j)
                vClips.add(
                    VocalClip(
                        id = co.getString("id"),
                        takeId = co.getString("takeId"),
                        label = co.optString("label", "Vocal Clip"),
                        startBar = co.optDouble("startBar", 0.0).toFloat(),
                        trimStartMs = co.optLong("trimStartMs", 0L),
                        trimEndMs = co.optLong("trimEndMs", 0L),
                        fadeInMs = co.optLong("fadeInMs", 20L),
                        fadeOutMs = co.optLong("fadeOutMs", 35L),
                        gain = co.optDouble("gain", 1.0).toFloat(),
                        offsetMs = co.optLong("offsetMs", 0L),
                        reversed = co.optBoolean("reversed", false),
                        pitchSemitones = co.optInt("pitchSemitones", 0).coerceIn(-12, 12),
                        playbackRate = co.optDouble("playbackRate", 1.0).toFloat().coerceIn(0.5f, 2.0f)
                    )
                )
            }
            vocalTracks.add(
                VocalTrack(
                    id = o.getString("id"),
                    name = o.optString("name", "Vocal"),
                    role = role,
                    colorHex = o.optLong("colorHex", role.colorHex),
                    bus = bus,
                    muted = o.optBoolean("muted", false),
                    soloed = o.optBoolean("soloed", false),
                    volume = o.optDouble("volume", 0.88).toFloat(),
                    pan = o.optDouble("pan", 0.0).toFloat(),
                    fx = decodeVocalFx(o.optJSONObject("fx")),
                    takes = takes,
                    activeTakeId = o.optString("activeTakeId").takeIf { it.isNotBlank() },
                    clips = vClips,
                    activePresetName = o.optString("activePresetName", "Natural")
                )
            )
        }

        val busMap = defaultMixBuses().toMutableMap()
        val bsObj = root.optJSONObject("busSettings")
        if (bsObj != null) {
            MixBusType.entries.forEach { bt ->
                val bo = bsObj.optJSONObject(bt.name)
                if (bo != null) {
                    busMap[bt] = BusSettings(
                        volume = bo.optDouble("volume", 0.9).toFloat(),
                        pan = bo.optDouble("pan", 0.0).toFloat(),
                        eqLowDb = bo.optDouble("eqLowDb", 0.0).toFloat(),
                        eqHighDb = bo.optDouble("eqHighDb", 0.0).toFloat(),
                        compRatio = bo.optDouble("compRatio", 1.8).toFloat(),
                        compEnabled = bo.optBoolean("compEnabled", false),
                        muted = bo.optBoolean("muted", false),
                        soloed = bo.optBoolean("soloed", false)
                    )
                }
            }
        }

        val mstObj = root.optJSONObject("mastering")
        val mastering = if (mstObj != null) {
            MasteringSettings(
                enabled = mstObj.optBoolean("enabled", true),
                bypassedForAB = mstObj.optBoolean("bypassedForAB", false),
                eqLowDb = mstObj.optDouble("eqLowDb", 0.0).toFloat(),
                eqMidDb = mstObj.optDouble("eqMidDb", 0.0).toFloat(),
                eqHighDb = mstObj.optDouble("eqHighDb", 0.0).toFloat(),
                multibandEnabled = mstObj.optBoolean("multibandEnabled", false),
                mbLowGainDb = mstObj.optDouble("mbLowGainDb", 0.0).toFloat(),
                mbMidGainDb = mstObj.optDouble("mbMidGainDb", 0.0).toFloat(),
                mbHighGainDb = mstObj.optDouble("mbHighGainDb", 0.0).toFloat(),
                stereoWidth = mstObj.optDouble("stereoWidth", 1.0).toFloat(),
                limiterEnabled = mstObj.optBoolean("limiterEnabled", true),
                limiterDriveDb = mstObj.optDouble("limiterDriveDb", 0.0).toFloat(),
                limiterCeilingDb = mstObj.optDouble("limiterCeilingDb", -0.3).toFloat(),
                targetLufs = mstObj.optDouble("targetLufs", -14.0).toFloat()
            )
        } else MasteringSettings()

        val savedPresets = mutableListOf<SavedVocalPreset>()
        val spArr = root.optJSONArray("savedVocalPresets") ?: JSONArray()
        for (i in 0 until spArr.length()) {
            val so = spArr.getJSONObject(i)
            savedPresets.add(
                SavedVocalPreset(
                    id = so.optString("id"),
                    name = so.optString("name", "Custom"),
                    genreTag = so.optString("genreTag", "Custom"),
                    fx = decodeVocalFx(so.optJSONObject("fx"))
                )
            )
        }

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
            vocalTracks = vocalTracks,
            busSettings = busMap,
            mastering = mastering,
            savedVocalPresets = savedPresets,
            inputLatencyMs = root.optInt("inputLatencyMs", 0),
            loopEnabled = root.optBoolean("loopEnabled", false),
            loopStartBar = root.optInt("loopStartBar", 0),
            loopEndBar = root.optInt("loopEndBar", 8),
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
        put("chorusMix", fx.chorusMix.toDouble())
        put("chorusEnabled", fx.chorusEnabled)
        put("stereoWidth", fx.stereoWidth.toDouble())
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
            compressorEnabled = o.optBoolean("compressorEnabled", false),
            chorusMix = o.optDouble("chorusMix", 0.25).toFloat(),
            chorusEnabled = o.optBoolean("chorusEnabled", false),
            stereoWidth = o.optDouble("stereoWidth", 1.0).toFloat()
        )
    }

    private fun encodeVocalFx(fx: VocalFxChain): JSONObject = JSONObject().apply {
        put("highPassHz", fx.highPassHz.toDouble())
        put("eqLowDb", fx.eqLowDb.toDouble())
        put("eqMidDb", fx.eqMidDb.toDouble())
        put("eqPresenceDb", fx.eqPresenceDb.toDouble())
        put("eqHighDb", fx.eqHighDb.toDouble())
        put("compEnabled", fx.compEnabled)
        put("compThresholdDb", fx.compThresholdDb.toDouble())
        put("compRatio", fx.compRatio.toDouble())
        put("compMakeupDb", fx.compMakeupDb.toDouble())
        put("deEsserEnabled", fx.deEsserEnabled)
        put("deEsserAmount", fx.deEsserAmount.toDouble())
        put("noiseReductionEnabled", fx.noiseReductionEnabled)
        put("noiseReductionAmount", fx.noiseReductionAmount.toDouble())
        put("gateEnabled", fx.gateEnabled)
        put("gateThresholdDb", fx.gateThresholdDb.toDouble())
        put("reverbEnabled", fx.reverbEnabled)
        put("reverbMix", fx.reverbMix.toDouble())
        put("reverbDecay", fx.reverbDecay.toDouble())
        put("delayEnabled", fx.delayEnabled)
        put("delayMix", fx.delayMix.toDouble())
        put("delayTimeMs", fx.delayTimeMs)
        put("pitchCorrectionEnabled", fx.pitchCorrectionEnabled)
        put("pitchCorrectionStrength", fx.pitchCorrectionStrength.toDouble())
        put("doublerEnabled", fx.doublerEnabled)
        put("doublerMix", fx.doublerMix.toDouble())
        put("stereoWidth", fx.stereoWidth.toDouble())
        put("saturationEnabled", fx.saturationEnabled)
        put("saturationDrive", fx.saturationDrive.toDouble())
        put("limiterEnabled", fx.limiterEnabled)
        put("limiterCeilingDb", fx.limiterCeilingDb.toDouble())
    }

    private fun decodeVocalFx(o: JSONObject?): VocalFxChain {
        if (o == null) return VocalFxChain()
        return VocalFxChain(
            highPassHz = o.optDouble("highPassHz", 80.0).toFloat(),
            eqLowDb = o.optDouble("eqLowDb", 0.0).toFloat(),
            eqMidDb = o.optDouble("eqMidDb", 0.0).toFloat(),
            eqPresenceDb = o.optDouble("eqPresenceDb", 0.0).toFloat(),
            eqHighDb = o.optDouble("eqHighDb", 0.0).toFloat(),
            compEnabled = o.optBoolean("compEnabled", false),
            compThresholdDb = o.optDouble("compThresholdDb", -18.0).toFloat(),
            compRatio = o.optDouble("compRatio", 3.0).toFloat(),
            compMakeupDb = o.optDouble("compMakeupDb", 2.0).toFloat(),
            deEsserEnabled = o.optBoolean("deEsserEnabled", false),
            deEsserAmount = o.optDouble("deEsserAmount", 0.35).toFloat(),
            noiseReductionEnabled = o.optBoolean("noiseReductionEnabled", false),
            noiseReductionAmount = o.optDouble("noiseReductionAmount", 0.3).toFloat(),
            gateEnabled = o.optBoolean("gateEnabled", false),
            gateThresholdDb = o.optDouble("gateThresholdDb", -42.0).toFloat(),
            reverbEnabled = o.optBoolean("reverbEnabled", false),
            reverbMix = o.optDouble("reverbMix", 0.22).toFloat(),
            reverbDecay = o.optDouble("reverbDecay", 0.48).toFloat(),
            delayEnabled = o.optBoolean("delayEnabled", false),
            delayMix = o.optDouble("delayMix", 0.16).toFloat(),
            delayTimeMs = o.optInt("delayTimeMs", 260),
            pitchCorrectionEnabled = o.optBoolean("pitchCorrectionEnabled", false),
            pitchCorrectionStrength = o.optDouble("pitchCorrectionStrength", 0.25).toFloat(),
            doublerEnabled = o.optBoolean("doublerEnabled", false),
            doublerMix = o.optDouble("doublerMix", 0.24).toFloat(),
            stereoWidth = o.optDouble("stereoWidth", 1.0).toFloat(),
            saturationEnabled = o.optBoolean("saturationEnabled", false),
            saturationDrive = o.optDouble("saturationDrive", 0.18).toFloat(),
            limiterEnabled = o.optBoolean("limiterEnabled", true),
            limiterCeilingDb = o.optDouble("limiterCeilingDb", -1.0).toFloat()
        )
    }
}
