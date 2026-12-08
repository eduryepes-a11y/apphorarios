package com.eduardo.horarios.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class IcsImporterTest {

    private val madrid = ZoneId.of("Europe/Madrid")
    // Lunes 5 de octubre de 2026 (en Madrid, UTC+2)
    private val today = LocalDate.of(2026, 10, 5)

    private fun ics(vararg events: String, name: String? = "Clases") = buildString {
        append("BEGIN:VCALENDAR\r\nVERSION:2.0\r\n")
        if (name != null) append("X-WR-CALNAME:$name\r\n")
        for (e in events) append("BEGIN:VEVENT\r\n").append(e.trimIndent().replace("\n", "\r\n")).append("\r\nEND:VEVENT\r\n")
        append("END:VCALENDAR\r\n")
    }

    private fun parse(text: String) = IcsImporter.parse(text, today, madrid)

    @Test
    fun weeklyEventBecomesWeeklyActivity() {
        val r = parse(
            ics(
                """
                DTSTART;TZID=Europe/Madrid:20260907T090000
                DTEND;TZID=Europe/Madrid:20260907T103000
                RRULE:FREQ=WEEKLY;BYDAY=MO,WE
                SUMMARY:Matemáticas\, aula 2
                """
            )
        )
        assertEquals("Clases", r.calendarName)
        assertEquals(0, r.skipped)
        val a = r.activities.single()
        assertEquals("Matemáticas, aula 2", a.title)
        assertEquals(0b0000101, a.daysMask)
        assertEquals(9 * 60, a.startMinute)
        assertEquals(10 * 60 + 30, a.endMinute)
        assertNull(a.onDate)
    }

    @Test
    fun utcTimesAndFoldedLinesAreRead() {
        val r = parse(
            "BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\nDTSTART:20261007T150000Z\r\nDTEND:20261007T160000Z\r\n" +
                "SUMMARY:Reunión con el equi\r\n po\r\nEND:VEVENT\r\nEND:VCALENDAR\r\n"
        )
        val a = r.activities.single()
        assertEquals("Reunión con el equipo", a.title)
        assertEquals(17 * 60, a.startMinute) // 15:00 UTC = 17:00 en Madrid
        assertEquals(LocalDate.of(2026, 10, 7).toEpochDay(), a.onDate)
        assertEquals(0b0000100, a.daysMask)
        assertNull(r.calendarName)
    }

    @Test
    fun nightEventEndsTheNextDay() {
        val a = parse(
            ics(
                """
                DTSTART:20261009T220000
                DTEND:20261010T060000
                RRULE:FREQ=WEEKLY
                SUMMARY:Turno de noche
                """
            )
        ).activities.single()
        assertEquals(22 * 60, a.startMinute)
        assertEquals(6 * 60, a.endMinute)
        assertEquals(0b0010000, a.daysMask) // viernes
    }

    @Test
    fun unsupportedEventsAreCountedAndPastOnesIgnored() {
        val r = parse(
            ics(
                // De todo el día
                "DTSTART;VALUE=DATE:20261010\nDTEND;VALUE=DATE:20261011\nSUMMARY:Cumpleaños",
                // Mensual
                "DTSTART:20261010T100000\nDTEND:20261010T110000\nRRULE:FREQ=MONTHLY\nSUMMARY:Médico",
                // Cada dos semanas
                "DTSTART:20261010T100000\nDTEND:20261010T110000\nRRULE:FREQ=WEEKLY;INTERVAL=2\nSUMMARY:Pádel",
                // De varios días
                "DTSTART:20261010T100000\nDTEND:20261012T110000\nSUMMARY:Viaje",
                // Ya pasó: ni se importa ni se cuenta
                "DTSTART:20260901T100000\nDTEND:20260901T110000\nSUMMARY:Dentista",
                // Semanal que ya acabó
                "DTSTART:20260101T100000\nDTEND:20260101T110000\nRRULE:FREQ=WEEKLY;UNTIL=20260601T000000Z\nSUMMARY:Curso",
                // Cambio de un día de un evento que se repite
                "DTSTART:20261012T100000\nDTEND:20261012T110000\nRECURRENCE-ID:20261012T090000\nSUMMARY:Clase",
            )
        )
        assertTrue(r.activities.isEmpty())
        assertEquals(5, r.skipped)
    }

    @Test
    fun sameWeeklyEventOnSeveralDaysIsMergedAndColoursFollowTitles() {
        val r = parse(
            ics(
                "DTSTART:20260907T090000\nDTEND:20260907T100000\nRRULE:FREQ=WEEKLY\nSUMMARY:Inglés",
                "DTSTART:20260910T090000\nDTEND:20260910T100000\nRRULE:FREQ=WEEKLY\nSUMMARY:Inglés",
                "DTSTART:20260907T110000\nDTEND:20260907T120000\nRRULE:FREQ=DAILY\nSUMMARY:Paseo",
            )
        )
        assertEquals(listOf("Inglés", "Paseo"), r.activities.map { it.title })
        assertEquals(0b0001001, r.activities[0].daysMask) // lunes y jueves
        assertEquals(0b1111111, r.activities[1].daysMask)
        assertEquals(listOf(0, 1), r.activities.map { it.colorIndex })
    }

    @Test
    fun durationIsUsedWhenThereIsNoEnd() {
        val a = parse(ics("DTSTART:20261008T180000\nDURATION:PT1H30M\nSUMMARY:Gimnasio")).activities.single()
        assertEquals(19 * 60 + 30, a.endMinute)
    }

    @Test(expected = InvalidFileException::class)
    fun notACalendar() {
        parse("hola")
    }
}
