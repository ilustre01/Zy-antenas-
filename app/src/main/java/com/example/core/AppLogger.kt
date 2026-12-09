package com.example.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LogEntry(
    val timestamp: Long,
    val level: String,
    val module: String,
    val message: String
) {
    fun formattedTime(): String {
        val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }
}

object AppLogger {
    private const val MAX_LOGS = 200
    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

    fun info(module: String, message: String) {
        append("INFO", module, message)
    }

    fun warn(module: String, message: String) {
        append("WARN", module, message)
    }

    fun error(module: String, message: String) {
        append("ERROR", module, message)
    }

    private fun append(level: String, module: String, message: String) {
        val next = (listOf(LogEntry(System.currentTimeMillis(), level, module, message)) + _logs.value)
            .take(MAX_LOGS)
        _logs.value = next
    }

    fun clear() {
        _logs.value = emptyList()
    }
}
