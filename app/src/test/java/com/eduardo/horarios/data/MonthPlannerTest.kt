package com.eduardo.horarios.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class MonthPlannerTest {

    private fun d(month: Int, day: Int) = LocalDate.of(2026, month, day)

    private val classes = ScheduleEntity(id = 1, name = "Clases", emoji = "📚", colorIndex = 0, isActive = true, createdAt = 1)
    private val holidays = ScheduleEntity(
        id = 2, name = "Vacaciones", emoji = "🏖️", colorIndex = 1, createdAt = 2,
        autoFrom = d(8, 1).toEpochDay(), autoTo = d(8, 15).toEpochDay(),
    )
    private val schedules = listOf(classes, holidays)

    private fun activity(
        id: Long,
        scheduleId: Long = 1,
        days: Int = 0b1111111,
        onDate: LocalDate? = null,
        rotStart: LocalDate? = null,
        weekParity: Int = 0,
    ) = ActivityEntity(
        id = id, scheduleId = scheduleId, title = "A$id", emoji = "📌", daysMask = days,
        startMinute = 9 * 60, endMinute = 10 * 60, colorIndex = 0, reminderMinutes = -1,
        onDate = onDate?.toEpochDay(), weekParity = weekParity,
        rotStart = rotStart?.toEpochDay(), rotOn = if (rotStart != null) 2 else 0, rotOff = if (rotStart != null) 2 else 0,
    )

    private fun override(day: LocalDate, type: Int, activityId: Long? = null, scheduleId: Long = 1, from: Int = 0, minutes: Int = 0) =
        OverrideEntity(scheduleId = scheduleId, epochDay = day.toEpochDay(), type = type, activityId = activityId, fromMinute = from, minutes = minutes)

    /** Plan de [days] con todo el horario «Clases». */
    private fun plan(days: List<LocalDate>, activities: List<ActivityEntity>, overrides: List<OverrideEntity> = emptyList()) =
        MonthPlanner.plan(days, days.map { 1L }, schedules, activities, overrides)

    @Before
    fun resetWeekLetters() {
        WeekParity.offsets.value = emptyMap()
    }

    @Test
    fun gridHasWholeWeeksFromMondayToSunday() {
        // El 1 de diciembre de 2026 es martes y el 31, jueves
        val days = MonthPlanner.gridDays(YearMonth.of(2026, 12))
        assertEquals(d(11, 30), days.first())
        assertEquals(LocalDate.of(2027, 1, 3), days.last())
        assertEquals(35, days.size)
    }

    @Test
    fun gridOfAMonthThatStartsOnMondayHasNoDaysBefore() {
        // Febrero de 2027 empieza en lunes y acaba en domingo: 4 semanas justas
        val days = MonthPlanner.gridDays(YearMonth.of(2027, 2))
        assertEquals(LocalDate.of(2027, 2, 1), days.first())
        assertEquals(28, days.size)
    }

    @Test
    fun weeklyActivitiesArePlannedButNotHighlighted() {
        val day = plan(listOf(d(9, 21)), listOf(activity(1))).single()
        assertEquals(1, day.plan.size)
        assertTrue(day.highlights.isEmpty())
        assertEquals(60, day.minutes)
    }

    @Test
    fun oneOffActivityIsHighlightedOnlyOnItsDay() {
        val oneOff = activity(2, onDate = d(9, 22))
        val days = plan(listOf(d(9, 21), d(9, 22)), listOf(activity(1), oneOff))
        assertTrue(days[0].highlights.isEmpty())
        assertEquals(listOf(2L), days[1].highlights.map { it.activity.id })
    }

    @Test
    fun rotationIsHighlightedOnItsDays() {
        // 2 días sí, 2 no desde el 21 de septiembre
        val shift = activity(3, rotStart = d(9, 21))
        val days = plan((21..24).map { d(9, it) }, listOf(shift))
        assertEquals(listOf(1, 1, 0, 0), days.map { it.highlights.size })
    }

    @Test
    fun oneDayChangesAreHighlightedAndSkippedOnesListed() {
        val a = activity(1)
        val b = activity(2)
        val day = d(9, 21)
        val result = plan(
            listOf(day),
            listOf(a, b),
            listOf(
                override(day, OverrideEntity.TYPE_MOVE, activityId = 1, from = 11 * 60, minutes = 12 * 60),
                override(day, OverrideEntity.TYPE_SKIP, activityId = 2),
            ),
        ).single()
        assertEquals(listOf(1L), result.highlights.map { it.activity.id })
        assertEquals(11 * 60, result.highlights.single().start)
        assertEquals(listOf(2L), result.skipped.map { it.activity.id })
        assertEquals(1, result.plan.size)
    }

    @Test
    fun delayIsHighlighted() {
        val day = d(9, 21)
        val result = plan(listOf(day), listOf(activity(1)), listOf(override(day, OverrideEntity.TYPE_SHIFT, from = 0, minutes = 15))).single()
        assertEquals(9 * 60 + 15, result.highlights.single().start)
    }

    @Test
    fun dayOffHasNothingPlannedAndNothingSkippedListed() {
        val day = d(9, 21)
        val result = plan(listOf(day), listOf(activity(1), activity(2, onDate = day)), listOf(override(day, OverrideEntity.TYPE_SKIP))).single()
        assertTrue(result.dayOff)
        assertTrue(result.plan.isEmpty())
        assertTrue(result.skipped.isEmpty())
        assertTrue(result.highlights.isEmpty())
    }

    @Test
    fun alternateWeeksOnlyCountOnTheirWeek() {
        // 5 de enero de 1970 es semana A; el lunes 21 de septiembre de 2026 cae en una semana B
        val weekA = activity(1, weekParity = WeekParity.A)
        val monday = d(9, 21)
        val days = plan(listOf(monday, monday.plusWeeks(1)), listOf(weekA))
        val (b, a) = if (WeekParity.of(monday) == WeekParity.A) days.reversed() else days
        assertTrue(b.plan.isEmpty())
        assertEquals(1, a.plan.size)
        assertTrue(a.highlights.isEmpty())
    }

    @Test
    fun eachDayUsesTheActivitiesAndChangesOfItsSchedule() {
        val day = d(8, 3)
        val result = MonthPlanner.plan(
            listOf(day),
            listOf(2L),
            schedules,
            listOf(activity(1, scheduleId = 1), activity(2, scheduleId = 2, onDate = day)),
            // Día libre en «Clases»: no afecta a «Vacaciones»
            listOf(override(day, OverrideEntity.TYPE_SKIP, scheduleId = 1)),
        ).single()
        assertEquals(holidays, result.schedule)
        assertEquals(listOf(2L), result.plan.map { it.activity.id })
        assertTrue(!result.dayOff)
    }

    @Test
    fun withoutAutoDatesEveryDayUsesTheActiveSchedule() {
        val days = (7..9).flatMap { m -> listOf(d(m, 1), d(m, 10)) }
        val ids = MonthPlanner.scheduleIds(days, d(7, 1), schedules, activeId = 1, baseId = null, autoDates = false)
        assertEquals(days.map { 1L }, ids)
    }

    @Test
    fun futureRangeSwitchesInAndBack() {
        val days = listOf(d(7, 31), d(8, 1), d(8, 15), d(8, 16))
        val ids = MonthPlanner.scheduleIds(days, d(7, 20), schedules, activeId = 1, baseId = null, autoDates = true)
        assertEquals(listOf(1L, 2L, 2L, 1L), ids)
    }

    @Test
    fun inTheMiddleOfARangePastDaysUseTheUsualOne() {
        // Hoy, 10 de agosto, manda «Vacaciones» y el «de siempre» es «Clases»
        val days = listOf(d(7, 31), d(8, 5), d(8, 10), d(8, 15), d(8, 16))
        val ids = MonthPlanner.scheduleIds(days, d(8, 10), schedules, activeId = 2, baseId = 1, autoDates = true)
        assertEquals(listOf(1L, 2L, 2L, 2L, 1L), ids)
    }

    @Test
    fun manualChangeDuringARangeIsKept() {
        // Se activó «Clases» a mano en medio de las vacaciones: se queda hasta el final y después
        val days = listOf(d(8, 11), d(8, 15), d(8, 16))
        val ids = MonthPlanner.scheduleIds(days, d(8, 10), schedules, activeId = 1, baseId = 1, autoDates = true)
        assertEquals(listOf(1L, 1L, 1L), ids)
    }
}
