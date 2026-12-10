package com.lj.blackshutters

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** What a command acts on: every shutter, one zone, one shutter, or one relay (trigger only). */
data class Target(val type: String = "all", val id: String? = null) {
    fun json(): JSONObject = JSONObject().put("type", type).apply { if (id != null) put("id", id) }

    companion object {
        val All = Target()
        fun zone(id: String) = Target("zone", id)
        fun shutter(id: String) = Target("shutter", id)
        fun relay(id: String) = Target("relay", id)
        fun parse(o: JSONObject?) = if (o == null) All else Target(o.optString("type", "all"), o.optStringOrNull("id"))
    }
}

data class Shutter(
    val id: String,
    val name: String,
    val model: String,
    val position: Int?,
    val moving: String?,
    val online: Boolean,
    val lqi: Int?,
    val reversed: Boolean,
    val calibration: Boolean,
)

/** An on/off relay such as a gate opener; a trigger turns it on and it turns itself off after a pulse. */
data class Relay(val id: String, val name: String, val online: Boolean, val lqi: Int?)

data class Zone(val id: String, val name: String, val shutters: List<String>)

data class Schedule(
    val id: String = UUID.randomUUID().toString().take(8),
    val name: String = "",
    val enabled: Boolean = true,
    /** 0 = Monday … 6 = Sunday, like Python's weekday(). */
    val days: List<Int> = (0..6).toList(),
    /** "time", "sunrise" or "sunset". */
    val trigger: String = "time",
    val time: String = "07:00",
    /** Minutes after (+) or before (-) sunrise/sunset. */
    val offset: Int = 0,
    /** "open", "close" or "position". */
    val action: String = "open",
    val position: Int = 50,
    val target: Target = Target.All,
)

data class Config(
    val zones: List<Zone> = emptyList(),
    val schedules: List<Schedule> = emptyList(),
    /** Not set until the user enters it; sunrise/sunset timers don't run before then. */
    val lat: Double? = null,
    val lon: Double? = null,
    val holiday: Boolean = false,
    val holidayMinutes: Int = 20,
    val paused: Boolean = false,
)

data class Gateway(
    val bridge: String = "offline",
    val permitJoin: Boolean = false,
    val permitJoinEnd: Long? = null,
    val shutters: List<Shutter> = emptyList(),
    val relays: List<Relay> = emptyList(),
)

data class Info(
    val time: String? = null,
    val sunrise: String? = null,
    val sunset: String? = null,
    /** Schedule id -> next run "yyyy-MM-ddTHH:mm". */
    val next: Map<String, String> = emptyMap(),
    val version: String? = null,
)

data class LogEntry(val time: String, val text: String)

fun JSONObject.optStringOrNull(key: String): String? = if (isNull(key) || !has(key)) null else optString(key)
private fun JSONObject.optIntOrNull(key: String): Int? = if (isNull(key) || !has(key)) null else optInt(key)
private fun <T> JSONArray?.map(f: (JSONObject) -> T): List<T> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it)?.let(f) }
private fun JSONArray?.strings(): List<String> =
    if (this == null) emptyList() else (0 until length()).map { optString(it) }
private fun JSONArray?.ints(): List<Int> =
    if (this == null) emptyList() else (0 until length()).map { optInt(it) }

object Json {
    fun gateway(text: String): Gateway {
        val o = JSONObject(text)
        return Gateway(
            bridge = o.optString("bridge", "offline"),
            permitJoin = o.optBoolean("permitJoin"),
            permitJoinEnd = if (o.isNull("permitJoinEnd")) null else o.optLong("permitJoinEnd"),
            shutters = o.optJSONArray("shutters").map {
                Shutter(
                    id = it.getString("id"),
                    name = it.optString("name"),
                    model = it.optString("model"),
                    position = it.optIntOrNull("position"),
                    moving = it.optStringOrNull("moving"),
                    online = it.optBoolean("online", true),
                    lqi = it.optIntOrNull("lqi"),
                    reversed = it.optBoolean("reversed"),
                    calibration = it.optBoolean("calibration"),
                )
            },
            relays = relays(o.optJSONArray("relays")),
        )
    }

    fun relays(a: JSONArray?): List<Relay> = a.map {
        Relay(it.getString("id"), it.optString("name"), it.optBoolean("online", true), it.optIntOrNull("lqi"))
    }

    fun relays(list: List<Relay>): String = JSONArray(list.map {
        JSONObject().put("id", it.id).put("name", it.name)
    }).toString()

    fun config(text: String): Config {
        val o = JSONObject(text)
        val loc = o.optJSONObject("location")
        val hol = o.optJSONObject("holiday")
        return Config(
            zones = o.optJSONArray("zones").map {
                Zone(it.optString("id"), it.optString("name"), it.optJSONArray("shutters").strings())
            },
            schedules = o.optJSONArray("schedules").map {
                Schedule(
                    id = it.optString("id"),
                    name = it.optString("name"),
                    enabled = it.optBoolean("enabled", true),
                    days = it.optJSONArray("days")?.ints() ?: (0..6).toList(),
                    trigger = it.optString("trigger", "time"),
                    time = it.optString("time", "07:00"),
                    offset = it.optInt("offset"),
                    action = it.optString("action", "open"),
                    position = it.optInt("position", 50),
                    target = Target.parse(it.optJSONObject("target")),
                )
            },
            lat = loc?.optDouble("lat")?.takeUnless { it.isNaN() },
            lon = loc?.optDouble("lon")?.takeUnless { it.isNaN() },
            holiday = hol?.optBoolean("enabled") ?: false,
            holidayMinutes = hol?.optInt("minutes", 20) ?: 20,
            paused = o.optBoolean("paused"),
        )
    }

    fun config(c: Config): String = JSONObject()
        .put("zones", JSONArray(c.zones.map {
            JSONObject().put("id", it.id).put("name", it.name).put("shutters", JSONArray(it.shutters))
        }))
        .put("schedules", JSONArray(c.schedules.map {
            JSONObject().put("id", it.id).put("name", it.name).put("enabled", it.enabled)
                .put("days", JSONArray(it.days)).put("trigger", it.trigger).put("time", it.time)
                .put("offset", it.offset).put("action", it.action).put("position", it.position)
                .put("target", it.target.json())
        }))
        .put("location", if (c.lat != null && c.lon != null) JSONObject().put("lat", c.lat).put("lon", c.lon) else JSONObject.NULL)
        .put("holiday", JSONObject().put("enabled", c.holiday).put("minutes", c.holidayMinutes))
        .put("paused", c.paused)
        .toString()

    fun info(text: String): Info {
        val o = JSONObject(text)
        val next = mutableMapOf<String, String>()
        o.optJSONArray("next").map { next[it.optString("id")] = it.optString("at") }
        return Info(o.optStringOrNull("time"), o.optStringOrNull("sunrise"), o.optStringOrNull("sunset"), next,
            o.optStringOrNull("version"))
    }

    fun log(text: String): List<LogEntry> = JSONArray(text).map { LogEntry(it.optString("t"), it.optString("text")) }
}
