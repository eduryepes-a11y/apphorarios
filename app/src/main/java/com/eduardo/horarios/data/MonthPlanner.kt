package com.eduardo.horarios.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/**
 * Lo que toca un día en la vista Mes. [plan]: todas las actividades del día sin las saltadas, ordenadas
 * por hora. [schedule]: horario que manda ese día (el activo o el de unas fechas automáticas).
 */
data class MonthDay(
    val date: LocalDate,
    val schedule: ScheduleEntity?,
    val plan: List<PlannedActivity>,
    /** Actividades saltadas solo ese día (vacío si es día libre). */
    val skipped: List<PlannedActivity>,
    val dayOff: Boolean,
) {
    /** Minutos programados ese día. */
    val minutes: Int get() = plan.sumOf { it.end - it.start }

    /**
     * Lo que se sale de la semana normal y es lo que enseña la vista Mes: actividades de un solo día,
     * turnos por días y las que tienen otra hora o un retraso solo ese día.
     */
    val highlights: List<PlannedActivity>
        get() = plan.filter { it.activity.isOneOff || it.activity.isRotation || it.moved || it.shift != 0 }
}

/** Vista Mes: qué horario manda y qué toca cada día. Sin Android: se prueba con JUnit. */
object MonthPlanner {

    /** Días que se ven en la cuadrícula de [month]: semanas completas de lunes a domingo. */
    fun gridDays(month: YearMonth): List<LocalDate> {
        val first = month.atDay(1).with(DayOfWeek.MONDAY)
        val last = month.atEndOfMonth().with(DayOfWeek.SUNDAY)
        return generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }.toList()
    }

    /**
     * Horario que manda cada día de [days] (ordenados), o null si no hay ninguno.
     * - Sin [autoDates] (sin Pro no hay fechas automáticas), siempre el activo.
     * - Del día siguiente a [today] en adelante, se repite día a día lo que hará [ScheduleSwitcher]
     *   (respeta que se haya activado otro a mano en medio de un periodo).
     * - Hasta [today]: el de las fechas que cubren ese día o, si no hay, el «de siempre».
     */
    fun scheduleIds(
        days: List<LocalDate>,
        today: LocalDate,
        schedules: List<ScheduleEntity>,
        activeId: Long?,
        baseId: Long?,
        autoDates: Boolean,
    ): List<Long?> {
        if (!autoDates) return days.map { activeId }
        val ids = schedules.map { it.id }.toSet()
        // El «de siempre»: si ahora manda un periodo con fechas, el guardado para cuando termine
        val inPeriod = activeId != null && ScheduleSwitcher.ownerOn(today.toEpochDay(), schedules)?.id == activeId
        val normal = if (inPeriod) baseId?.takeIf { it in ids } ?: activeId else activeId
        val result = HashMap<LocalDate, Long?>()
        for (d in days.filter { !it.isAfter(today) }) {
            result[d] = if (d == today) activeId else ScheduleSwitcher.ownerOn(d.toEpochDay(), schedules)?.id ?: normal
        }
        val future = days.filter { it.isAfter(today) }
        if (future.isNotEmpty()) {
            var active = activeId
            var base = baseId
            var day = today
            val lastDay = future.last()
            while (day.isBefore(lastDay)) {
                val next = day.plusDays(1)
                val d = ScheduleSwitcher.onNewDay(day.toEpochDay(), next.toEpochDay(), schedules, active, base)
                d.activateId?.let { active = it }
                base = d.baseId
                result[next] = active
                day = next
            }
        }
        return days.map { result[it] }
    }

    /**
     * Lo que toca cada día de [days]. [activities] y [overrides] pueden ser de todos los horarios:
     * cada día usa solo los del horario que manda (ver [scheduleIds]).
     */
    fun plan(
        days: List<LocalDate>,
        scheduleIds: List<Long?>,
        schedules: List<ScheduleEntity>,
        activities: List<ActivityEntity>,
        overrides: List<OverrideEntity>,
    ): List<MonthDay> {
        val byId = schedules.associateBy { it.id }
        val activitiesBySchedule = activities.groupBy { it.scheduleId }
        val overridesBySchedule = overrides.groupBy { it.scheduleId }
        return days.mapIndexed { i, date ->
            val id = scheduleIds.getOrNull(i)
            val dayOverrides = overridesBySchedule[id].orEmpty()
            val all = Planner.plan(date, activitiesBySchedule[id].orEmpty(), dayOverrides)
            val o = Planner.overridesFor(date.toEpochDay(), dayOverrides)
            MonthDay(
                date = date,
                schedule = id?.let { byId[it] },
                plan = all.filter { !it.skipped },
                skipped = if (o.dayOff) emptyList() else all.filter { it.skipped },
                dayOff = o.dayOff,
            )
        }
    }
}
