package com.devriez.blackwhite.data.local

import com.devriez.blackwhite.domain.DailyBreakStats
import com.devriez.blackwhite.domain.DaySchedule
import com.devriez.blackwhite.domain.PauseInterval
import java.time.Instant
import java.time.ZoneId
import org.json.JSONArray
import org.json.JSONObject

internal fun decodeUsageMap(raw: String): Map<String, Long> {
    if (raw.isBlank()) return emptyMap()
    return runCatching {
        val json = JSONObject(raw)
        json.keys().asSequence().associateWith { key -> json.optLong(key, 0L) }
    }.getOrDefault(emptyMap())
}

internal fun encodeUsageMap(values: Map<String, Long>): String {
    val json = JSONObject()
    values.forEach { (key, value) ->
        if (value > 0L) json.put(key, value)
    }
    return json.toString()
}

internal fun decodeDailyUsageMap(raw: String): Map<Long, Map<String, Long>> {
    if (raw.isBlank()) return emptyMap()
    return runCatching {
        val json = JSONObject(raw)
        json.keys().asSequence().associate { dayKey ->
            val apps = json.optJSONObject(dayKey) ?: JSONObject()
            dayKey.toLong() to apps.keys().asSequence().associateWith { packageName ->
                apps.optLong(packageName, 0L)
            }.filterValues { it > 0L }
        }.filterValues { it.isNotEmpty() }
    }.getOrDefault(emptyMap())
}

internal fun encodeDailyUsageMap(values: Map<Long, Map<String, Long>>): String {
    val json = JSONObject()
    values.forEach { (day, apps) ->
        val appsJson = JSONObject()
        apps.forEach { (packageName, duration) ->
            if (duration > 0L) appsJson.put(packageName, duration)
        }
        if (appsJson.length() > 0) json.put(day.toString(), appsJson)
    }
    return json.toString()
}

internal fun decodeBreakHistory(raw: String): Map<Long, DailyBreakStats> {
    if (raw.isBlank()) return emptyMap()
    return runCatching {
        val json = JSONObject(raw)
        json.keys().asSequence().associate { dayKey ->
            val dayJson = json.optJSONObject(dayKey) ?: JSONObject()
            dayKey.toLong() to DailyBreakStats(
                pauseCount = dayJson.optInt("pause", 0),
                allowedAppCount = dayJson.optInt("allow", 0)
            )
        }.filterValues { it.pauseCount > 0 || it.allowedAppCount > 0 }
    }.getOrDefault(emptyMap())
}

internal fun encodeBreakHistory(values: Map<Long, DailyBreakStats>): String {
    val json = JSONObject()
    values.forEach { (day, stats) ->
        if (stats.pauseCount > 0 || stats.allowedAppCount > 0) {
            json.put(
                day.toString(),
                JSONObject()
                    .put("pause", stats.pauseCount)
                    .put("allow", stats.allowedAppCount)
            )
        }
    }
    return json.toString()
}

internal fun decodeDaySchedules(raw: String, fallbackStartHour: Int, fallbackEndHour: Int): Map<Int, DaySchedule> {
    val fallback = (1..7).associateWith {
        DaySchedule(fallbackStartHour.coerceIn(0, 23), 0, fallbackEndHour.coerceIn(0, 23), 0)
    }
    if (raw.isBlank()) return fallback
    return runCatching {
        val json = JSONObject(raw)
        (1..7).associateWith { day ->
            val dayJson = json.optJSONObject(day.toString())
            DaySchedule(
                startHour = dayJson?.optInt("start", fallbackStartHour)?.coerceIn(0, 23)
                    ?: fallbackStartHour.coerceIn(0, 23),
                startMinute = dayJson?.optInt("startMin", 0)?.coerceIn(0, 59) ?: 0,
                endHour = dayJson?.optInt("end", fallbackEndHour)?.coerceIn(0, 23)
                    ?: fallbackEndHour.coerceIn(0, 23),
                endMinute = dayJson?.optInt("endMin", 0)?.coerceIn(0, 59) ?: 0
            )
        }
    }.getOrDefault(fallback)
}

internal fun encodeDaySchedules(values: Map<Int, DaySchedule>): String {
    val json = JSONObject()
    (1..7).forEach { day ->
        val schedule = values[day] ?: DaySchedule()
        json.put(
            day.toString(),
            JSONObject()
                .put("start", schedule.startHour.coerceIn(0, 23))
                .put("startMin", schedule.startMinute.coerceIn(0, 59))
                .put("end", schedule.endHour.coerceIn(0, 23))
                .put("endMin", schedule.endMinute.coerceIn(0, 59))
        )
    }
    return json.toString()
}

internal fun decodePauseIntervals(raw: String, todayEpochDay: Long): List<PauseInterval> {
    if (raw.isBlank()) return emptyList()
    return runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { i ->
            val obj = array.optJSONObject(i) ?: return@mapNotNull null
            val start = obj.optLong("start", 0L)
            val day = Instant.ofEpochMilli(start).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
            if (day != todayEpochDay) return@mapNotNull null
            PauseInterval(
                isLongPause = obj.optBoolean("isLong", false),
                startMillis = start,
                endMillis = obj.optLong("end", 0L),
                packageName = obj.optString("pkg", "")
            )
        }
    }.getOrDefault(emptyList())
}

internal fun encodePauseIntervals(values: List<PauseInterval>): String {
    val array = JSONArray()
    values.forEach { interval ->
        array.put(
            JSONObject()
                .put("isLong", interval.isLongPause)
                .put("start", interval.startMillis)
                .put("end", interval.endMillis)
                .put("pkg", interval.packageName)
        )
    }
    return array.toString()
}
