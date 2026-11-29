package com.wl.pacebeat.data

import org.json.JSONArray
import org.json.JSONObject

object PlanCodec {
    fun encode(plan: WorkoutPlan): String = toJson(plan).toString()

    fun encodeLibrary(library: PlanLibrary): String = JSONObject().apply {
        put("plans", JSONArray().apply { library.plans.forEach { put(toJson(it)) } })
        put("selectedPlanId", library.selectedPlanId)
    }.toString()

    fun decodeLibrary(raw: String?, legacyVoice: Boolean = true): PlanLibrary? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val json = JSONObject(raw)
            val array = json.getJSONArray("plans")
            val plans = buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    add(fromJson(item, legacyVoice))
                }
            }.distinctBy { it.id }
            if (plans.isEmpty()) return null
            val selectedId = json.optString("selectedPlanId")
                .takeIf { id -> plans.any { it.id == id } } ?: plans.first().id
            PlanLibrary(plans, selectedId)
        }.getOrNull()
    }

    private fun toJson(plan: WorkoutPlan): JSONObject = JSONObject().apply {
        put("id", plan.id)
        put("name", plan.name)
        put("type", plan.type.name)
        put("segments", JSONArray().apply {
            plan.segments.forEach { segment ->
                put(JSONObject().apply {
                    put("id", segment.id)
                    put("name", segment.name)
                    put("duration", segment.durationSec)
                    put("spm", segment.spm)
                    put("soundId", segment.soundId)
                    put("beatsPerBar", segment.beatsPerBar)
                    put("countdown", JSONObject().apply {
                        put("enabled", segment.countdown.enabled)
                        put("seconds", segment.countdown.seconds)
                        put("sound", segment.countdown.sound.name)
                        put("audioFile", segment.countdown.audioFile)
                        put("audioName", segment.countdown.audioName)
                    })
                })
            }
        })
    }

    fun decode(raw: String?, legacyVoice: Boolean = true): WorkoutPlan? {
        if (raw.isNullOrBlank()) return null
        return runCatching { fromJson(JSONObject(raw), legacyVoice) }.getOrNull()
    }

    private fun fromJson(json: JSONObject, legacyVoice: Boolean): WorkoutPlan {
        val array = json.optJSONArray("segments") ?: JSONArray()
        val segments = buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val name = item.optString("name", "分段").ifBlank { "分段" }
                val duration = item.optInt("duration", 60).coerceIn(5, 3600)
                val spm = item.optInt("spm", 160).coerceIn(100, 240)
                val id = item.optString("id", "").ifBlank { java.util.UUID.randomUUID().toString() }
                val countdownJson = item.optJSONObject("countdown")
                val countdown = if (countdownJson == null) {
                    CountdownConfig(enabled = legacyVoice)
                } else {
                    CountdownConfig(
                        enabled = countdownJson.optBoolean("enabled", true),
                        seconds = countdownJson.optInt("seconds", 3).takeIf { it in listOf(3, 5, 10) } ?: 3,
                        sound = CountdownSound.entries.firstOrNull {
                            it.name == countdownJson.optString("sound")
                        } ?: CountdownSound.VOICE,
                        audioFile = countdownJson.optionalString("audioFile")
                            ?.takeIf { it.matches(Regex("countdown_[a-fA-F0-9-]+\\.[a-zA-Z0-9]+")) },
                        audioName = countdownJson.optionalString("audioName")?.take(120)
                    )
                }
                add(Segment(
                    id = id, name = name, durationSec = duration, spm = spm,
                    soundId = item.optionalString("soundId")?.let { SoundProfile.fromId(it).id },
                    beatsPerBar = item.optInt("beatsPerBar").takeIf { it in 2..4 },
                    countdown = countdown
                ))
            }
        }
        return WorkoutPlan(
            id = json.optString("id", "").ifBlank { java.util.UUID.randomUUID().toString() },
            name = json.optString("name", "我的计划").ifBlank { "我的计划" },
            type = PlanType.fromName(json.optString("type", PlanType.EASY.name)),
            segments = segments
        )
    }

    private fun JSONObject.optionalString(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }
}
