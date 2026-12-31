package app.g8se

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalTime
import java.time.format.DateTimeFormatter

enum class LogLevel { DEBUG, INFO, WARNING }

data class LogEntry(
    val id: Long,
    val time: LocalTime,
    val level: LogLevel,
    val message: String,
) {
    override fun toString() = "${time.format(TIME_FORMAT)} ${level.name.first()} $message"

    companion object {
        val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")
    }
}

class EventLog {
    private val mutableEntries = MutableStateFlow<List<LogEntry>>(emptyList())
    val entries: StateFlow<List<LogEntry>> = mutableEntries

    fun debug(message: String) = add(LogLevel.DEBUG, message)

    fun info(message: String) = add(LogLevel.INFO, message)

    fun warning(message: String) = add(LogLevel.WARNING, message)

    fun clear() {
        mutableEntries.value = emptyList()
    }

    private fun add(
        level: LogLevel,
        message: String,
    ) {
        val priority =
            when (level) {
                LogLevel.DEBUG -> Log.DEBUG
                LogLevel.INFO -> Log.INFO
                LogLevel.WARNING -> Log.WARN
            }
        Log.println(priority, "g8se", message)
        val time = LocalTime.now()
        mutableEntries.update { entries ->
            val id = (entries.lastOrNull()?.id ?: 0) + 1
            entries.takeLast(CAPACITY - 1) + LogEntry(id, time, level, message)
        }
    }

    private companion object {
        const val CAPACITY = 500
    }
}
