package com.gauthierhien.babylog

import com.gauthierhien.babylog.logic.Actions
import com.gauthierhien.babylog.model.Details
import com.gauthierhien.babylog.model.Event
import com.gauthierhien.babylog.model.EventType
import com.gauthierhien.babylog.store.EventRepository
import com.gauthierhien.babylog.store.FileIo
import java.time.Duration
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MemoryIo : FileIo {
    val files = linkedMapOf<String, String>()
    override fun read(path: String) = files[path]
    override fun write(path: String, text: String) {
        files[path] = text
    }
    override fun delete(path: String) {
        files.remove(path)
    }
    override fun list(dir: String) = files.keys.filter { it.startsWith("$dir/") }.map { it.removePrefix("$dir/") }
}

val PARIS: ZoneId = ZoneId.of("Europe/Paris")
fun at(text: String): ZonedDateTime = java.time.LocalDateTime.parse(text).atZone(PARIS)

class StoreTest {
    private fun repo(io: MemoryIo = MemoryIo()) = EventRepository(io) { PARIS }

    @Test
    fun `events go to one file per month and survive a restart`() {
        val io = MemoryIo()
        val r = repo(io)
        val a = Actions(r)
        a.log(EventType.DIAPER, at("2026-11-30T23:50"))
        a.log(EventType.BOTTLE, at("2026-12-01T00:10"))

        assertTrue("babylog/events-2026-11.json" in io.files)
        assertTrue("babylog/events-2026-12.json" in io.files)

        val again = repo(io)
        again.ensureLoaded(YearMonth.of(2026, 11), YearMonth.of(2026, 12))
        assertEquals(listOf("diaper", "bottle"), again.events.value.map { it.type })
    }

    @Test
    fun `file format keeps the offset and leaves unused details out`() {
        val io = MemoryIo()
        val r = repo(io)
        r.upsert(Event.create(EventType.NAP, at("2026-12-12T10:30"), Details(place = "bed")))
        val text = io.files.getValue("babylog/events-2026-12.json")
        assertTrue("\"start\": \"2026-12-12T10:30+01:00\"" in text, text)
        assertTrue("\"place\": \"bed\"" in text)
        assertTrue("mood" !in text)
        assertTrue("\"end\"" !in text)
    }

    @Test
    fun `a damaged month is set aside without hiding the others`() {
        val io = MemoryIo()
        io.files["babylog/events-2026-11.json"] = "{ not json"
        val r = repo(io)
        Actions(r).log(EventType.DIAPER, at("2026-12-12T08:00"))
        r.ensureLoaded(YearMonth.of(2026, 11), YearMonth.of(2026, 12))

        assertEquals(1, r.events.value.size)
        assertEquals("{ not json", io.files["babylog/events-2026-11.json.bad"])
        assertNull(io.files["babylog/events-2026-11.json"])
        assertEquals(listOf("babylog/events-2026-11.json.bad"), r.damaged.value)
    }

    @Test
    fun `moving an entry to another month moves it between files, deleting removes it`() {
        val io = MemoryIo()
        val r = repo(io)
        val e = Actions(r).log(EventType.BOTTLE, at("2026-12-01T00:30"))
        r.upsert(e.copy(start = Event.stamp(at("2026-11-30T23:30"))))
        assertNull(io.files["babylog/events-2026-12.json"])
        assertNotNull(io.files["babylog/events-2026-11.json"])

        r.delete(e.id)
        assertNull(io.files["babylog/events-2026-11.json"])
        assertTrue(r.events.value.isEmpty())
    }

    @Test
    fun `a night across the daylight saving change keeps its real length`() {
        val r = repo()
        val a = Actions(r)
        // Clocks go back at 3:00 on Oct 25, 2026 in Paris: this night lasts 11 hours, not 10.
        val nap = a.log(EventType.NAP, at("2026-10-24T21:00"))
        val stopped = a.stop(nap, at("2026-10-25T07:00"))
        assertEquals(Duration.ofHours(11), stopped.duration(stopped.endTime!!))
        assertTrue(stopped.end!!.endsWith("+01:00"))
        assertTrue(stopped.start.endsWith("+02:00"))
    }

    @Test
    fun `settings remember the last details and recent foods`() {
        val io = MemoryIo()
        val r = repo(io)
        val a = Actions(r)
        val bottle = a.log(EventType.BOTTLE, at("2026-12-12T08:00"))
        a.save(bottle.copy(details = Details(ml = 150, milk = "formula")), at("2026-12-12T08:01"))
        val next = a.log(EventType.BOTTLE, at("2026-12-12T11:00"))
        assertEquals(Details(ml = 150, milk = "formula"), next.details)

        val solids = a.log(EventType.SOLIDS, at("2026-12-12T12:00"))
        a.save(solids.copy(details = Details(food = "Carrot")), at("2026-12-12T12:01"))
        assertEquals(listOf("Carrot"), repo(io).settings.value.recentFoods)
    }
}

class UnitsTest {
    @Test
    fun `changing units leaves stored entries untouched`() {
        val io = MemoryIo()
        val repo = EventRepository(io) { PARIS }
        val actions = com.gauthierhien.babylog.logic.Actions(repo)
        actions.log(com.gauthierhien.babylog.model.EventType.BOTTLE, at("2026-12-12T08:00"))
        val path = EventRepository.monthPath(java.time.YearMonth.of(2026, 12))
        val before = io.read(path)
        repo.updateSettings { it.copy(volume = "oz", temperature = "f") }
        kotlin.test.assertEquals(before, io.read(path))
        kotlin.test.assertEquals("oz", EventRepository(io) { PARIS }.settings.value.volume)
    }
}
