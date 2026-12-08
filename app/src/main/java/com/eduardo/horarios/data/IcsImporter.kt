package com.eduardo.horarios.data

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Lo que se ha podido leer de un archivo .ics. */
data class IcsImport(
    /** Nombre del calendario (X-WR-CALNAME), si lo trae. */
    val calendarName: String?,
    val activities: List<ActivityExport>,
    /** Eventos que no se pueden pasar a actividades (de todo el día, mensuales, de varios días…). */
    val skipped: Int,
)

/**
 * Lee un archivo .ics (iCalendar) de Google Calendar, Outlook… y lo pasa a actividades.
 * Sin Android: se prueba con JUnit.
 *
 * - Eventos que se repiten cada semana (o cada día) → actividades semanales en sus días.
 * - Eventos sueltos de hoy en adelante → actividades de un solo día (los pasados se ignoran).
 * - El resto (de todo el día, de 24 h o más, mensuales, cada 2 semanas…) se cuenta en [IcsImport.skipped].
 *
 * Las horas se pasan a la zona horaria [zone] del móvil. Lanza [InvalidFileException] si no es un .ics.
 */
object IcsImporter {

    private const val DAY = 24 * 60
    private val dateTime = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")
    private val date = DateTimeFormatter.ofPattern("yyyyMMdd")
    private val days = listOf("MO", "TU", "WE", "TH", "FR", "SA", "SU")

    private class Prop(val name: String, val params: Map<String, String>, val value: String)

    fun parse(text: String, today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): IcsImport {
        val lines = unfold(text)
        if (lines.none { it.trim().equals("BEGIN:VCALENDAR", ignoreCase = true) }) throw InvalidFileException()

        var calendarName: String? = null
        val events = mutableListOf<List<Prop>>()
        var current: MutableList<Prop>? = null
        for (line in lines) {
            val p = prop(line) ?: continue
            when {
                p.name == "BEGIN" && p.value.equals("VEVENT", ignoreCase = true) -> current = mutableListOf()
                p.name == "END" && p.value.equals("VEVENT", ignoreCase = true) -> {
                    current?.let { events += it }
                    current = null
                }
                current != null -> current += p
                p.name == "X-WR-CALNAME" -> calendarName = unescape(p.value).trim().take(40).ifEmpty { null }
            }
        }

        var skipped = 0
        val found = mutableListOf<ActivityExport>()
        for (e in events) {
            val a = runCatching { toActivity(e, today, zone) }.getOrNull()
            when {
                a != null -> found += a
                // Cambios de un día de un evento que se repite, y eventos cancelados: no son eventos nuevos
                e.any { it.name == "RECURRENCE-ID" } -> Unit
                e.firstOrNull { it.name == "STATUS" }?.value.equals("CANCELLED", ignoreCase = true) -> Unit
                isPastOneOff(e, today, zone) -> Unit
                else -> skipped++
            }
        }
        return IcsImport(calendarName, merge(found), skipped)
    }

    /** Une las líneas partidas (las que empiezan por espacio o tabulador siguen la anterior). */
    private fun unfold(text: String): List<String> {
        val out = mutableListOf<String>()
        for (raw in text.removePrefix("\uFEFF").split("\r\n", "\n", "\r")) {
            if ((raw.startsWith(" ") || raw.startsWith("\t")) && out.isNotEmpty()) {
                out[out.lastIndex] = out.last() + raw.substring(1)
            } else {
                out += raw
            }
        }
        return out
    }

    /** «DTSTART;TZID=Europe/Madrid:20261005T090000» → nombre, parámetros y valor. */
    private fun prop(line: String): Prop? {
        val colon = line.indexOf(':')
        if (colon <= 0) return null
        val head = line.substring(0, colon).split(';')
        val params = head.drop(1).mapNotNull { p ->
            val eq = p.indexOf('=')
            if (eq <= 0) null else p.substring(0, eq).uppercase() to p.substring(eq + 1).trim('"')
        }.toMap()
        return Prop(head[0].trim().uppercase(), params, line.substring(colon + 1))
    }

    private fun unescape(s: String): String =
        s.replace("\\n", " ").replace("\\N", " ").replace("\\,", ",").replace("\\;", ";").replace("\\\\", "\\")

    /** Fecha y hora en la zona del móvil; null si es un día entero (VALUE=DATE). */
    private fun time(p: Prop, zone: ZoneId): LocalDateTime? {
        val v = p.value.trim()
        if (p.params["VALUE"].equals("DATE", ignoreCase = true) || v.length == 8) return null
        return when {
            v.endsWith("Z") -> LocalDateTime.parse(v.dropLast(1), dateTime).atOffset(ZoneOffset.UTC).atZoneSameInstant(zone).toLocalDateTime()
            p.params["TZID"] != null -> {
                val from = runCatching { ZoneId.of(p.params["TZID"]) }.getOrDefault(zone)
                LocalDateTime.parse(v, dateTime).atZone(from).withZoneSameInstant(zone).toLocalDateTime()
            }
            else -> LocalDateTime.parse(v, dateTime)
        }
    }

    private fun isPastOneOff(e: List<Prop>, today: LocalDate, zone: ZoneId): Boolean {
        if (e.any { it.name == "RRULE" }) return false
        val start = e.firstOrNull { it.name == "DTSTART" } ?: return false
        val day = runCatching { time(start, zone)?.toLocalDate() ?: LocalDate.parse(start.value.trim().take(8), date) }.getOrNull()
        return day != null && day.isBefore(today)
    }

    /** Un evento como actividad, o null si no se puede (o si es un evento suelto que ya pasó). */
    private fun toActivity(e: List<Prop>, today: LocalDate, zone: ZoneId): ActivityExport? {
        if (e.any { it.name == "RECURRENCE-ID" }) return null
        if (e.firstOrNull { it.name == "STATUS" }?.value.equals("CANCELLED", ignoreCase = true)) return null
        val start = time(e.firstOrNull { it.name == "DTSTART" } ?: return null, zone) ?: return null
        val end = e.firstOrNull { it.name == "DTEND" }?.let { time(it, zone) ?: return null }
            ?: e.firstOrNull { it.name == "DURATION" }?.let { start.plus(Duration.parse(it.value.trim())) }
            ?: start.plusHours(1)
        val minutes = Duration.between(start, end).toMinutes()
        if (minutes <= 0 || minutes >= DAY) return null

        val startMinute = start.hour * 60 + start.minute
        val endMinute = (startMinute + minutes.toInt()).let { if (it > DAY) it - DAY else it }
        val title = unescape(e.firstOrNull { it.name == "SUMMARY" }?.value.orEmpty()).trim().take(50).ifEmpty { return null }
        val notes = unescape(e.firstOrNull { it.name == "DESCRIPTION" }?.value.orEmpty()).trim().take(300)

        val rrule = e.firstOrNull { it.name == "RRULE" }?.value
        val startDay = start.dayOfWeek.value - 1
        val (mask, onDate) = if (rrule == null) {
            if (start.toLocalDate().isBefore(today)) return null
            (1 shl startDay) to start.toLocalDate().toEpochDay()
        } else {
            (weeklyMask(rrule, startDay, today) ?: return null) to null
        }
        return ActivityExport(
            title = title,
            emoji = "📅",
            notes = notes,
            daysMask = mask,
            startMinute = startMinute,
            endMinute = endMinute,
            colorIndex = 0,
            reminderMinutes = 10,
            onDate = onDate,
            tracked = Tracking.defaultTracked(title),
        )
    }

    /** Días (bit 0 = lunes) de una regla semanal o diaria; null si no se puede representar o ya acabó. */
    private fun weeklyMask(rrule: String, startDay: Int, today: LocalDate): Int? {
        val r = rrule.split(';').mapNotNull { part ->
            val eq = part.indexOf('=')
            if (eq <= 0) null else part.substring(0, eq).uppercase() to part.substring(eq + 1).uppercase()
        }.toMap()
        if ((r["INTERVAL"] ?: "1") != "1") return null
        r["UNTIL"]?.let { until ->
            val last = runCatching { LocalDate.parse(until.take(8), date) }.getOrNull()
            if (last != null && last.isBefore(today)) return null
        }
        return when (r["FREQ"]) {
            "DAILY" -> if (r.keys.any { it.startsWith("BY") }) null else 0b1111111
            "WEEKLY" -> {
                val by = r["BYDAY"] ?: return 1 shl startDay
                var mask = 0
                for (d in by.split(',')) {
                    val i = days.indexOf(d.trim())
                    if (i < 0) return null // «1MO» y parecidos: no es semanal
                    mask = mask or (1 shl i)
                }
                mask.takeIf { it != 0 }
            }
            else -> null
        }
    }

    /** Une las semanales iguales (mismo nombre y hora) en una con todos sus días, y da un color a cada nombre. */
    private fun merge(list: List<ActivityExport>): List<ActivityExport> {
        val weekly = list.filter { it.onDate == null }
            .groupBy { Triple(it.title, it.startMinute, it.endMinute) }
            .map { (_, same) -> same.first().copy(daysMask = same.fold(0) { m, a -> m or a.daysMask }) }
        val oneOff = list.filter { it.onDate != null }.distinctBy { listOf(it.title, it.startMinute, it.endMinute, it.onDate) }
        val colors = (weekly + oneOff).map { it.title }.distinct().withIndex().associate { (i, t) -> t to i % 10 } // los mismos 10 colores que acepta una copia
        return (weekly.sortedWith(compareBy({ it.startMinute }, { it.title })) + oneOff.sortedWith(compareBy({ it.onDate }, { it.startMinute })))
            .map { it.copy(colorIndex = colors.getValue(it.title)) }
    }
}
