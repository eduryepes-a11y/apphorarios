package com.eduardo.horarios.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

/**
 * Genera un archivo .ics (iCalendar) con las actividades planificadas
 * en un rango de fechas. Compatible con Google Calendar, Outlook, Apple Calendar, etc.
 */
object IcsExporter {

    private val dtFormat = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")

    fun export(
        from: LocalDate,
        to: LocalDate,
        activities: List<ActivityEntity>,
        overrides: List<OverrideEntity>,
        calendarName: String,
    ): String = buildString {
        appendLine("BEGIN:VCALENDAR")
        appendLine("VERSION:2.0")
        appendLine("PRODID:-//Horaria//Horaria//ES")
        appendLine("CALSCALE:GREGORIAN")
        appendLine("X-WR-CALNAME:${escapeIcs(calendarName)}")
        appendLine("METHOD:PUBLISH")

        var date = from
        while (!date.isAfter(to)) {
            val plan = Planner.plan(date, activities, overrides).filter { !it.skipped }
            for (p in plan) {
                val startHour = p.start / 60
                val startMin = p.start % 60
                val endHour = p.end / 60
                val endMin = p.end % 60
                val dtStart = date.atTime(startHour, startMin)
                val dtEnd = date.atTime(
                    endHour.coerceAtMost(23),
                    endMin.coerceAtMost(59),
                )

                appendLine("BEGIN:VEVENT")
                appendLine("UID:${UUID.randomUUID()}@horaria")
                appendLine("DTSTART:${dtFormat.format(dtStart)}")
                appendLine("DTEND:${dtFormat.format(if (dtEnd.isAfter(dtStart)) dtEnd else dtStart.plusMinutes(1))}")
                appendLine("SUMMARY:${escapeIcs("${p.activity.emoji} ${p.activity.title}")}")
                appendLine("STATUS:CONFIRMED")
                appendLine("END:VEVENT")
            }
            date = date.plusDays(1)
        }

        appendLine("END:VCALENDAR")
    }

    private fun escapeIcs(s: String): String =
        s.replace("\\", "\\\\")
            .replace(",", "\\,")
            .replace(";", "\\;")
            .replace("\n", "\\n")
}
