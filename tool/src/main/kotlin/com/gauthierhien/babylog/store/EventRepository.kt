package com.gauthierhien.babylog.store

import com.gauthierhien.babylog.model.Event
import com.gauthierhien.babylog.model.Settings
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The few file operations the repository needs; LightFileShare on the phone, a map in tests. */
interface FileIo {
    fun read(path: String): String?
    /** Replaces the file atomically (temporary file, then rename). */
    fun write(path: String, text: String)
    fun delete(path: String)
    fun list(dir: String): List<String>
}

/**
 * Events live in one file per month, `babylog/events-YYYY-MM.json` (month of the start, in the
 * phone's zone), so a backup only resends the month that changed. Months are read on demand:
 * the timeline only needs the shown day's month and the one before.
 *
 * A file that can't be read is renamed `.bad` and skipped, so one damaged month never hides
 * the others; [damaged] lists them for the Settings screen.
 */
class EventRepository(private val io: FileIo, private val zone: () -> ZoneId = ZoneId::systemDefault) {

    @Serializable
    private data class MonthFile(val version: Int = 1, val events: List<Event> = emptyList())

    private val months = mutableMapOf<YearMonth, List<Event>>()
    private val _events = MutableStateFlow<List<Event>>(emptyList())

    /** Every loaded event, sorted by start. */
    val events: StateFlow<List<Event>> = _events.asStateFlow()

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    private val _damaged = MutableStateFlow<List<String>>(emptyList())
    val damaged: StateFlow<List<String>> = _damaged.asStateFlow()

    @Synchronized
    fun ensureLoaded(vararg wanted: YearMonth) {
        var changed = false
        for (m in wanted) if (m !in months) {
            months[m] = readMonth(m)
            changed = true
        }
        if (changed) publish()
    }

    fun find(id: String): Event? = _events.value.firstOrNull { it.id == id }

    @Synchronized
    fun upsert(event: Event) {
        val old = find(event.id)
        val target = monthOf(event)
        ensureLoaded(target)
        if (old != null && monthOf(old) != target) {
            val from = monthOf(old)
            months[from] = months[from].orEmpty().filterNot { it.id == event.id }
            writeMonth(from)
        }
        months[target] = months[target].orEmpty().filterNot { it.id == event.id } + event
        writeMonth(target)
        publish()
    }

    @Synchronized
    fun delete(id: String) {
        val old = find(id) ?: return
        val m = monthOf(old)
        months[m] = months[m].orEmpty().filterNot { it.id == id }
        writeMonth(m)
        publish()
    }

    @Synchronized
    fun updateSettings(transform: (Settings) -> Settings) {
        val next = transform(_settings.value)
        io.write(SETTINGS, json.encodeToString(Settings.serializer(), next))
        _settings.value = next
    }

    /** Forgets everything read, e.g. after the Tool Manager replaced files. */
    @Synchronized
    fun reload() {
        val loaded = months.keys.toList()
        months.clear()
        _settings.value = loadSettings()
        ensureLoaded(*loaded.toTypedArray())
        publish()
    }

    private fun monthOf(event: Event) = YearMonth.from(event.startIn(zone()))

    private fun publish() {
        _events.value = months.values.flatten().sortedBy { it.startTime.toInstant() }
    }

    private fun readMonth(m: YearMonth): List<Event> {
        val path = monthPath(m)
        val text = io.read(path) ?: return emptyList()
        return runCatching { json.decodeFromString(MonthFile.serializer(), text).events }
            .getOrElse {
                // Keep the bytes for a human to look at, and start the month afresh.
                io.write("$path.bad", text)
                io.delete(path)
                _damaged.value = _damaged.value + "$path.bad"
                emptyList()
            }
    }

    private fun writeMonth(m: YearMonth) {
        val items = months[m].orEmpty()
        val path = monthPath(m)
        if (items.isEmpty()) io.delete(path)
        else io.write(path, json.encodeToString(MonthFile.serializer(), MonthFile(events = items.sortedBy { it.startTime.toInstant() })))
    }

    private fun loadSettings(): Settings {
        val text = io.read(SETTINGS) ?: return Settings()
        return runCatching { json.decodeFromString(Settings.serializer(), text) }.getOrElse {
            io.write("$SETTINGS.bad", text)
            Settings()
        }
    }

    companion object {
        const val DIR = "babylog"
        const val SETTINGS = "$DIR/settings.json"

        fun monthPath(m: YearMonth) = "$DIR/events-$m.json"

        val json = Json {
            ignoreUnknownKeys = true
            prettyPrint = true
            explicitNulls = false
        }
    }
}
