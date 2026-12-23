package com.devriez.blackwhite.util

import com.devriez.blackwhite.data.model.AppUsageInterval
import java.time.Instant
import java.time.ZoneId

/** Split foreground sessions at local midnight, including days with a daylight saving transition. */
internal fun List<AppUsageInterval>.dailyTotals(zone: ZoneId): Map<Long, Map<String, Long>> {
    val totals = mutableMapOf<Long, MutableMap<String, Long>>()
    for ((pkg, start, end) in this) {
        var cursor = start
        while (cursor < end) {
            val date = Instant.ofEpochMilli(cursor).atZone(zone).toLocalDate()
            val midnight = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val next = minOf(end, midnight)
            val day = totals.getOrPut(date.toEpochDay()) { mutableMapOf() }
            day[pkg] = (day[pkg] ?: 0L) + (next - cursor)
            cursor = next
        }
    }
    return totals
}

fun Map<Long, Map<String, Long>>.totalUsageByPackage(): Map<String, Long> = values
    .flatMap { it.entries }
    .groupBy { it.key }
    .mapValues { entry -> entry.value.sumOf { it.value } }
    .filterValues { it > 0L }

fun averageUsageOnMeasuredDays(
    selectedPackages: Set<String>,
    dailyUsage: Map<Long, Map<String, Long>>,
    totalUsage: Map<String, Long>
): Long {
    if (selectedPackages.isEmpty()) return 0L
    val dailyTotals = dailyUsage.values.map { dayUsage ->
        selectedPackages.sumOf { dayUsage[it] ?: 0L }
    }
    val measuredDays = dailyTotals.filter { it > 0L }
    if (measuredDays.isNotEmpty()) {
        return measuredDays.sum() / measuredDays.size
    }
    return selectedPackages.sumOf { totalUsage[it] ?: 0L } / BASELINE_LOOKBACK_DAYS
}

fun averageUsageOnDays(
    selectedPackages: Set<String>,
    dailyUsage: Map<Long, Map<String, Long>>,
    totalUsage: Map<String, Long>,
    days: List<Long>
): Long {
    if (selectedPackages.isEmpty()) return 0L
    if (days.isEmpty()) {
        return averageUsageOnMeasuredDays(selectedPackages, dailyUsage, totalUsage)
    }
    return days.sumOf { day ->
        selectedPackages.sumOf { packageName -> dailyUsage[day]?.get(packageName) ?: 0L }
    } / days.size
}

fun measuredUsageEpochDays(
    selectedPackages: Set<String>,
    dailyUsage: Map<Long, Map<String, Long>>
): List<Long> {
    if (selectedPackages.isEmpty()) return emptyList()
    return dailyUsage
        .filterValues { dayUsage -> selectedPackages.sumOf { dayUsage[it] ?: 0L } > 0L }
        .keys
        .sorted()
}

fun measuredUsageDays(
    selectedPackages: Set<String>,
    dailyUsage: Map<Long, Map<String, Long>>
): Int = measuredUsageEpochDays(selectedPackages, dailyUsage).size

fun bestBaselineDailyUsage(
    selectedPackages: Set<String>,
    storedDailyUsage: Map<Long, Map<String, Long>>,
    liveDailyUsage: Map<Long, Map<String, Long>>
): Map<Long, Map<String, Long>> {
    if (storedDailyUsage.isEmpty()) return liveDailyUsage
    if (liveDailyUsage.isEmpty()) return storedDailyUsage
    val liveMeasuredDays = measuredUsageDays(selectedPackages, liveDailyUsage)
    val storedMeasuredDays = measuredUsageDays(selectedPackages, storedDailyUsage)
    return if (liveMeasuredDays > storedMeasuredDays) liveDailyUsage else storedDailyUsage
}

data class CompletedUsage(val days: Int, val totals: Map<String, Long>) {
    fun average(packageName: String): Long = (totals[packageName] ?: 0L) / days.coerceAtLeast(1)
}

fun completedUsage(
    selectedPackages: Set<String>,
    dailyUsage: Map<Long, Map<String, Long>>,
    installDay: Long,
    today: Long,
    archivedDays: Int,
    archivedUsage: Map<String, Long>
): CompletedUsage {
    // Missing days are unknown. A measured day without a selected app counts as zero.
    val completed = dailyUsage.filter { (day, apps) ->
        day > installDay && day < today && apps.isNotEmpty()
    }
    val totals = selectedPackages.associateWith { pkg ->
        (archivedUsage[pkg] ?: 0L) + completed.values.sumOf { it[pkg] ?: 0L }
    }
    return CompletedUsage(completed.size + archivedDays, totals)
}

fun Map<String, Long>.maxMergedWith(other: Map<String, Long>): Map<String, Long> {
    if (isEmpty()) return other
    if (other.isEmpty()) return this
    return (keys + other.keys).associateWith { key ->
        maxOf(this[key] ?: 0L, other[key] ?: 0L)
    }.filterValues { it > 0L }
}

fun Map<String, Long>.withFallback(fallback: Map<String, Long>): Map<String, Long> {
    if (isEmpty()) return fallback
    if (fallback.isEmpty()) return this
    return (keys + fallback.keys).associateWith { key ->
        val storedValue = this[key] ?: 0L
        if (storedValue > 0L) storedValue else fallback[key] ?: 0L
    }.filterValues { it > 0L }
}

fun Map<Long, Map<String, Long>>.withDailyFallback(
    fallback: Map<Long, Map<String, Long>>
): Map<Long, Map<String, Long>> {
    if (isEmpty()) return fallback
    if (fallback.isEmpty()) return this
    return (keys + fallback.keys).associateWith { day ->
        (this[day].orEmpty()).withFallback(fallback[day].orEmpty())
    }.filterValues { it.isNotEmpty() }
}
