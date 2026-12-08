package com.eduardo.horarios.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class IcsExporterTest {

    private val monday = LocalDate.of(2026, 9, 28) // semana A
    private val sunday = monday.plusDays(6)

    private fun act(id: Long, title: String, days: Int, start: Int, end: Int) = ActivityEntity(
        id = id, scheduleId = 1, title = title, emoji = "📌", daysMask = days,
        startMinute = start, endMinute = end, colorIndex = 0, reminderMinutes = 10,
    )

    private fun export(from: LocalDate, to: LocalDate, acts: List<ActivityEntity>, overrides: List<OverrideEntity> = emptyList()) =
        IcsExporter.export(from, to, acts, overrides, "Clase")

    /** Cada VEVENT como mapa campo → valor. */
    private fun events(ics: String): List<Map<String, String>> =
        ics.split("BEGIN:VEVENT").drop(1).map { block ->
            block.substringBefore("END:VEVENT").lines().filter { ':' in it }
                .associate { it.substringBefore(':') to it.substringAfter(':') }
        }

    @Test
    fun calendarHasHeaderAndFooterAndEscapedName() {
        val ics = IcsExporter.export(monday, sunday, emptyList(), emptyList(), "Clase, 1º; A")
        val lines = ics.trim().lines()
        assertEquals("BEGIN:VCALENDAR", lines.first())
        assertEquals("END:VCALENDAR", lines.last())
        assertTrue("VERSION:2.0" in lines)
        assertTrue("CALSCALE:GREGORIAN" in lines)
        assertTrue("X-WR-CALNAME:Clase\\, 1º\\; A" in lines)
        assertTrue(events(ics).isEmpty())
    }

    @Test
    fun weeklyActivityOnItsDaysInLocalTime() {
        val gym = act(1, "Gimnasio", 0b0010101, 9 * 60, 10 * 60 + 30) // L, X, V
        val ics = export(monday, sunday, listOf(gym))
        val ev = events(ics)
        assertEquals(listOf("20260928T090000", "20260930T090000", "20261002T090000"), ev.map { it["DTSTART"] })
        assertEquals(listOf("20260928T103000", "20260930T103000", "20261002T103000"), ev.map { it["DTEND"] })
        assertTrue(ev.all { it["SUMMARY"] == "📌 Gimnasio" && it["STATUS"] == "CONFIRMED" })
        // Hora local «flotante»: sin zona horaria ni UTC, para que el calendario la deje a la misma hora
        assertFalse(ics.contains("TZID"))
        assertTrue(ev.none { it.getValue("DTSTART").endsWith("Z") || it.getValue("DTEND").endsWith("Z") })
    }

    @Test
    fun oneOffActivityOnlyOnItsDate() {
        val wednesday = monday.plusDays(2)
        val dentist = act(2, "Dentista", 0b0000100, 17 * 60, 18 * 60).copy(onDate = wednesday.toEpochDay())
        val ev = events(export(monday, sunday.plusWeeks(1), listOf(dentist)))
        assertEquals(listOf("20260930T170000"), ev.map { it["DTSTART"] })
    }

    @Test
    fun alternateWeeksOnlyOnTheirWeek() {
        val padel = act(3, "Pádel", 0b0000001, 18 * 60, 19 * 60).copy(weekParity = WeekParity.A)
        val ev = events(export(monday, sunday.plusWeeks(1), listOf(padel))) // semana A y semana B
        assertEquals(listOf("20260928T180000"), ev.map { it["DTSTART"] })
    }

    @Test
    fun skipsAndDaysOffAreLeftOutAndDelaysApplied() {
        val work = act(1, "Trabajo", 0b0011111, 9 * 60, 10 * 60)
        val overrides = listOf(
            OverrideEntity(scheduleId = 1, epochDay = monday.toEpochDay(), type = OverrideEntity.TYPE_SKIP, activityId = 1),
            OverrideEntity(scheduleId = 1, epochDay = monday.plusDays(1).toEpochDay(), type = OverrideEntity.TYPE_SKIP),
            OverrideEntity(id = 7, scheduleId = 1, epochDay = monday.plusDays(2).toEpochDay(), type = OverrideEntity.TYPE_SHIFT, minutes = 15),
        )
        val ev = events(export(monday, sunday, listOf(work), overrides))
        assertEquals(listOf("20260930T091500", "20261001T090000", "20261002T090000"), ev.map { it["DTSTART"] })
        assertEquals("20260930T101500", ev.first()["DTEND"])
    }

    @Test
    fun endAtMidnightEndsNextDayAtZero() {
        val late = act(1, "Turno de noche", 0b0000001, 22 * 60, 24 * 60)
        val ev = events(export(monday, sunday, listOf(late)))
        assertEquals(listOf("20260928T220000"), ev.map { it["DTSTART"] })
        assertEquals(listOf("20260929T000000"), ev.map { it["DTEND"] })
    }

    @Test
    fun nightShiftEndsTheNextMorning() {
        val night = act(1, "Turno de noche", 0b0000001, 22 * 60, 6 * 60)
        val ev = events(export(monday, sunday, listOf(night)))
        assertEquals(listOf("20260928T220000"), ev.map { it["DTSTART"] })
        assertEquals(listOf("20260929T060000"), ev.map { it["DTEND"] })
    }

    @Test
    fun summaryIsEscapedAndUidsAreUnique() {
        val a = act(1, "Leer, estudiar; repasar", 0b1111111, 8 * 60, 9 * 60)
        val ev = events(export(monday, sunday, listOf(a)))
        assertEquals(7, ev.size)
        assertEquals("📌 Leer\\, estudiar\\; repasar", ev.first()["SUMMARY"])
        assertEquals(7, ev.map { it["UID"] }.toSet().size)
    }
}
