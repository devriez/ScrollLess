package com.devriez.blackwhite.domain

internal const val DEFAULT_FADE_SECONDS = 60
internal const val MAX_FADE_SECONDS = 120

internal fun fadeLabel(seconds: Int): String = listOfNotNull(
    if (seconds >= 60) "${seconds / 60} мин" else null,
    if (seconds % 60 != 0) "${seconds % 60} с" else null
).joinToString(" ")

internal fun filterAlpha(elapsedMs: Long, durationMs: Long, light: Boolean): Int {
    if (elapsedMs >= durationMs) return 255
    if (elapsedMs <= 0L) return 0
    val midpoint = if (light) 220 else 205
    val half = durationMs / 2L
    val first = elapsedMs <= half
    val progress = ((if (first) elapsedMs else elapsedMs - half).toFloat() / half).coerceIn(0f, 1f)
    val smooth = progress * progress * (3f - 2f * progress)
    return if (first) (smooth * midpoint).toInt() else (midpoint + smooth * (255 - midpoint)).toInt()
}
