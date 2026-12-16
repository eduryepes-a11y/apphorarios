package com.eduardo.horarios.data

import com.eduardo.horarios.hasDay
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow

/** Actividad de un solo día (no se repite cada semana). */
val ActivityEntity.isOneOff: Boolean get() = onDate != null

/**
 * Semanas alternas (A/B, A/B/C, A/B/C/D). Las semanas van de lunes a domingo y se numeran desde
 * el lunes 5 de enero de 1970 (epochDay 4), que es semana A en todos los ciclos si no hay ajuste.
 *
 * [offsets]: ajuste de cada ciclo para que las letras coincidan con las de la vida real
 * («en el cole, esta semana es la A»). Lo guarda y carga [WeekCalibration].
 */
object WeekParity {
    const val EVERY = 0
    const val A = 1
    const val B = 2
    val CYCLES = 2..4

    /** Ciclo (2, 3, 4) → cuántas semanas se desplazan las letras. */
    val offsets = MutableStateFlow<Map<Int, Int>>(emptyMap())

    fun weekIndex(date: LocalDate): Long = Math.floorDiv(date.toEpochDay() - 4, 7L)

    /** Semana del ciclo de [cycle] semanas en la que cae [date]: 1 = A, 2 = B… */
    fun of(date: LocalDate, cycle: Int = 2): Int {
        val c = cycle.coerceIn(CYCLES)
        return Math.floorMod(weekIndex(date) + (offsets.value[c] ?: 0), c.toLong()).toInt() + 1
    }

    /** Ajuste para que la semana de [date] sea la [parity] (1 = A…) en un ciclo de [cycle]. */
    fun offsetFor(date: LocalDate, cycle: Int, parity: Int): Int {
        val c = cycle.coerceIn(CYCLES)
        return Math.floorMod((parity - 1).toLong() - weekIndex(date), c.toLong()).toInt()
    }

    /** Solo ajustes válidos: ciclos 2–4 y desplazamientos dentro del ciclo (0 no hace falta guardarlo). */
    fun clean(map: Map<Int, Int>): Map<Int, Int> =
        map.filterKeys { it in CYCLES }.mapValues { (c, o) -> Math.floorMod(o, c) }.filterValues { it != 0 }

    /** «A», «B», «C», «D». */
    fun letter(parity: Int): String = ('A' + (parity - 1).coerceIn(0, 25)).toString()
}

/** Turnos por días: ¿toca [date] en un patrón de [on] días sí y [off] días no que empieza en [start]? */
object Rotation {
    val DAYS = 1..14

    fun occurs(start: Long, on: Int, off: Int, date: LocalDate): Boolean {
        if (on <= 0) return false
        val length = on + off.coerceAtLeast(0)
        return Math.floorMod(date.toEpochDay() - start, length.toLong()) < on
    }
}

/** Actividad por turnos de días (no depende de los días de la semana). */
val ActivityEntity.isRotation: Boolean get() = onDate == null && rotStart != null && rotOn > 0

/** ¿Toca esta actividad en [date]? */
fun ActivityEntity.occursOn(date: LocalDate): Boolean {
    onDate?.let { return it == date.toEpochDay() }
    if (isRotation) return Rotation.occurs(rotStart!!, rotOn, rotOff, date)
    return daysMask.hasDay(date.dayOfWeek.value - 1) &&
        (weekParity == WeekParity.EVERY || weekParity == WeekParity.of(date, weekCycle))
}

/**
 * Ciclo de semanas alternas de un horario (2, 3 o 4) para mostrar si la semana es A, B…
 * null si no hay actividades alternas o si mezclan ciclos distintos.
 */
fun alternateCycleOf(activities: List<ActivityEntity>): Int? = activities
    .filter { it.weekParity != 0 && it.onDate == null && it.rotStart == null }
    .map { it.weekCycle }
    .distinct()
    .singleOrNull()

/** Días de la semana (0 = lunes) en los que puede tocar: el de su fecha si es de un solo día. */
fun ActivityEntity.weekDays(): List<Int> = when {
    onDate != null -> listOf(LocalDate.ofEpochDay(onDate).dayOfWeek.value - 1)
    isRotation -> (0..6).toList() // por turnos puede caer cualquier día
    else -> (0..6).filter { daysMask.hasDay(it) }
}

/** Minutos de [start] a [end]; si [end] es anterior a [start], la actividad acaba al día siguiente. */
fun durationOf(start: Int, end: Int): Int = if (end < start) end + 24 * 60 - start else end - start

/** Duración en minutos (las que pasan la medianoche acaban al día siguiente). */
val ActivityEntity.durationMinutes: Int get() = durationOf(startMinute, endMinute)

/** ¿Acaba al día siguiente (p. ej. un turno de 22:00 a 06:00)? */
val ActivityEntity.endsNextDay: Boolean get() = endMinute < startMinute

/**
 * Una actividad tal y como queda un día concreto, con excepciones y retrasos aplicados.
 * [end] pasa de 24 * 60 si acaba al día siguiente (06:00 del día siguiente = 30 * 60).
 */
data class PlannedActivity(
    val activity: ActivityEntity,
    val date: LocalDate,
    val start: Int,
    val end: Int,
    val skipped: Boolean,
    val shift: Int,
    /** Tiene otra hora solo este día ([OverrideEntity.TYPE_MOVE]). */
    val moved: Boolean = false,
) {
    val epochDay: Long get() = date.toEpochDay()

    /** Minutos desde que empezó hasta el minuto [minute] del día [day] (negativo si aún no ha empezado). */
    fun elapsedAt(day: LocalDate, minute: Int): Int =
        ((day.toEpochDay() - epochDay) * 24 * 60 + minute - start).toInt()
}

/**
 * Trozo de una actividad dentro de un día de la vista Semana: las que pasan la medianoche se
 * dibujan hasta las 24:00 y siguen en el día siguiente desde las 00:00 ([continued]).
 */
data class DaySegment(
    val planned: PlannedActivity,
    val start: Int,
    val end: Int,
    val continued: Boolean,
)

/** Resumen de los cambios puntuales de un día. */
data class DayOverrides(
    val dayOff: Boolean = false,
    val skipped: Set<Long> = emptySet(),
    /** (a partir de qué minuto, cuántos minutos), en el orden en que se hicieron. */
    val shifts: List<Pair<Int, Int>> = emptyList(),
    /** Actividad → (inicio, fin) que tiene solo este día. */
    val moved: Map<Long, Pair<Int, Int>> = emptyMap(),
) {
    val totalShift: Int get() = shifts.sumOf { it.second }
}

object Planner {

    fun overridesFor(epochDay: Long, all: List<OverrideEntity>): DayOverrides {
        val day = all.filter { it.epochDay == epochDay }
        if (day.isEmpty()) return DayOverrides()
        return DayOverrides(
            dayOff = day.any { it.type == OverrideEntity.TYPE_SKIP && it.activityId == null },
            skipped = day.filter { it.type == OverrideEntity.TYPE_SKIP }.mapNotNull { it.activityId }.toSet(),
            shifts = day.filter { it.type == OverrideEntity.TYPE_SHIFT }.sortedBy { it.id }.map { it.fromMinute to it.minutes },
            moved = day.filter { it.type == OverrideEntity.TYPE_MOVE && it.activityId != null }.sortedBy { it.id }
                .associate { it.activityId!! to (it.fromMinute to it.minutes) },
        )
    }

    /** Minuto de inicio tras aplicar los retrasos del día, en orden. */
    fun shiftedStart(start: Int, o: DayOverrides): Int {
        var s = start
        for ((from, minutes) in o.shifts) if (s >= from) s += minutes
        return s
    }

    fun isSkipped(activityId: Long, o: DayOverrides): Boolean = o.dayOff || activityId in o.skipped

    /**
     * Inicio y fin de [a] un día con los cambios [o]: la hora de ese día (si se cambió) y los retrasos.
     * El fin pasa de 24 * 60 si acaba al día siguiente.
     */
    fun timesFor(a: ActivityEntity, o: DayOverrides): Pair<Int, Int> {
        val (baseStart, baseEnd) = o.moved[a.id] ?: (a.startMinute to a.endMinute)
        val start = shiftedStart(baseStart, o).coerceAtMost(24 * 60 - 1)
        val shift = start - baseStart
        // Las que pasan la medianoche acaban al día siguiente; las demás, como mucho a las 24:00
        val end = if (baseEnd < baseStart) start + durationOf(baseStart, baseEnd) else (baseEnd + shift).coerceIn(start + 1, 24 * 60)
        return start to end
    }

    /** Actividades de [date], ordenadas por hora, con excepciones y retrasos aplicados. */
    fun plan(date: LocalDate, activities: List<ActivityEntity>, overrides: List<OverrideEntity>): List<PlannedActivity> {
        val o = overridesFor(date.toEpochDay(), overrides)
        return activities
            .filter { it.occursOn(date) }
            .map { a ->
                val (start, end) = timesFor(a, o)
                PlannedActivity(
                    activity = a,
                    date = date,
                    start = start,
                    end = end,
                    skipped = isSkipped(a.id, o),
                    shift = start - (o.moved[a.id]?.first ?: a.startMinute),
                    moved = a.id in o.moved,
                )
            }
            .sortedBy { it.start }
    }

    /**
     * Lo que está en curso en el minuto [minute] de hoy: una actividad de hoy o una de ayer
     * que pasa la medianoche y aún no ha acabado. [today] y [yesterday], sin las saltadas.
     */
    fun currentAt(today: List<PlannedActivity>, yesterday: List<PlannedActivity>, minute: Int): PlannedActivity? =
        today.firstOrNull { minute >= it.start && minute < it.end }
            ?: yesterday.firstOrNull { minute + 24 * 60 >= it.start && minute + 24 * 60 < it.end }

    /**
     * Trozos de cada día para la vista Semana. [days]: plan de cada día (sin las saltadas);
     * [before]: plan del día anterior al primero, por si algo suyo pasa la medianoche.
     */
    fun segments(days: List<List<PlannedActivity>>, before: List<PlannedActivity>): List<List<DaySegment>> =
        days.mapIndexed { i, plan ->
            val previous = if (i == 0) before else days[i - 1]
            val carried = previous.filter { it.end > 24 * 60 }
                .map { DaySegment(it, 0, it.end - 24 * 60, continued = true) }
            carried + plan.map { DaySegment(it, it.start, it.end.coerceAtMost(24 * 60), continued = false) }
        }
}
