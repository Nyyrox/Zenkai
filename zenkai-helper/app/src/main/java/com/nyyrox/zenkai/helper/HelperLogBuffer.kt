package com.nyyrox.zenkai.helper

import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class HelperLogLevel { INFO, OK, WARN, ERR }

data class HelperLogEntry(
    val id: Long,
    val timestamp: String,
    val level: HelperLogLevel,
    val tag: String,
    val message: String
)

/**
 * Thread-safe ring buffer of live runtime logs displayed in the Zenkai Helper UI
 * so users can verify requests, token refreshes, and stream resolutions at a glance.
 */
object HelperLogBuffer {
    private const val MAX_LOGS = 160
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)
    private val lock = Any()
    private val entries = ArrayDeque<HelperLogEntry>(MAX_LOGS + 8)
    private var nextId = 1L
    private val listeners = ConcurrentHashMap.newKeySet<(List<HelperLogEntry>) -> Unit>()

    fun log(level: HelperLogLevel, tag: String, message: String) {
        val snapshot: List<HelperLogEntry>
        synchronized(lock) {
            val ts = synchronized(timeFmt) { timeFmt.format(Date()) }
            if (entries.size >= MAX_LOGS) {
                entries.removeFirst()
            }
            entries.addLast(HelperLogEntry(nextId++, ts, level, tag, message))
            snapshot = entries.toList()
        }
        listeners.forEach { runCatching { it(snapshot) } }
    }

    fun info(tag: String, message: String) = log(HelperLogLevel.INFO, tag, message)
    fun ok(tag: String, message: String) = log(HelperLogLevel.OK, tag, message)
    fun warn(tag: String, message: String) = log(HelperLogLevel.WARN, tag, message)
    fun err(tag: String, message: String) = log(HelperLogLevel.ERR, tag, message)

    fun snapshot(): List<HelperLogEntry> = synchronized(lock) { entries.toList() }

    fun clear() {
        synchronized(lock) { entries.clear() }
        val empty = emptyList<HelperLogEntry>()
        listeners.forEach { runCatching { it(empty) } }
    }

    fun formatAll(): String = synchronized(lock) {
        entries.joinToString("\n") { "[${it.timestamp}] [${it.level.name}] ${it.tag}: ${it.message}" }
    }

    fun addListener(listener: (List<HelperLogEntry>) -> Unit) {
        listeners.add(listener)
        listener(snapshot())
    }

    fun removeListener(listener: (List<HelperLogEntry>) -> Unit) {
        listeners.remove(listener)
    }
}
