package com.devriez.blackwhite.service

import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.MutableStateFlow

/** Opt-in, in-memory only. Do not retain node text or app content. */
internal object OverviewDiagnostics {
    val enabled = MutableStateFlow(false)
    val entries = MutableStateFlow<List<String>>(emptyList())
    private val clock = DateTimeFormatter.ofPattern("HH:mm:ss")
    private var previous = ""

    fun toggle(value: Boolean) {
        enabled.value = value
        entries.value = emptyList()
        previous = ""
    }

    fun record(message: String) {
        if (!enabled.value || previous == message) return
        previous = message
        entries.value = listOf("${LocalTime.now().format(clock)}  $message") + entries.value.take(14)
    }
}
