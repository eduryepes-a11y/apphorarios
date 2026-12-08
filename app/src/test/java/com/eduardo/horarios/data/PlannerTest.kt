package com.eduardo.horarios.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PlannerTest {

    // Lunes 21 de septiembre de 2026
    private val monday = LocalDate.of(2026, 9, 21)
    private val sunday = monday.plusDays(6)
    private val weekdays = 0b0011111

    private val first = activity(id = 1, start = 9 * 60, end = 10 * 60)
    private val second = activity(id = 2, start = 11 * 60, end = 12 * 60)
    private val activities = listOf(second, first)

    private fun activity(id: Long, start: Int, end: Int, days: Int = weekdays) = ActivityEntity(
        id = id, scheduleId = 1, title = "A$id", emoji = "📌",
        daysMask = days, startMinute = start, endMinute = end, colorIndex = 0, reminderMinutes = 10,
    )

    private fun skip(day: LocalDate, activityId: Long?, id: Long = 0) =
        OverrideEntity(id = id, scheduleId = 1, epochDay = day.toEpochDay(), type = OverrideEntity.TYPE_SKIP, activityId = activityId)

    private fun shift(day: LocalDate, from: Int, minutes: Int, id: Long) =
        OverrideEntity(id = id, scheduleId = 1, epochDay = day.toEpochDay(), type = OverrideEntity.TYPE_SHIFT, fromMinute = from, minutes = minutes)

    @Test
    fun planSortsByTimeAndFiltersDays() {
        val plan = Planner.plan(monday, activities, emptyList())
        assertEquals(listOf(1L, 2L), plan.map { it.activity.id })
        assertTrue(plan.none { it.skipped || it.shift != 0 })
        assertTrue(Planner.plan(sunday, activities, emptyList()).isEmpty())
    }

    @Test
    fun skipOnlyAffectsThatActivityAndDay() {
        val overrides = listOf(skip(monday, activityId = 1))
        val plan = Planner.plan(monday, activities, overrides)
        assertTrue(plan.first { it.activity.id == 1L }.skipped)
        assertFalse(plan.first { it.activity.id == 2L }.skipped)
        assertTrue(Planner.plan(monday.plusDays(1), activities, overrides).none { it.skipped })
    }

    @Test
    fun dayOffSkipsEverything() {
        val overrides = listOf(skip(monday, activityId = null))
        assertTrue(Planner.overridesFor(monday.toEpochDay(), overrides).dayOff)
        assertTrue(Planner.plan(monday, activities, overrides).all { it.skipped })
    }

    @Test
    fun delayOnlyMovesLaterActivities() {
        val overrides = listOf(shift(monday, from = 10 * 60, minutes = 15, id = 1))
        val plan = Planner.plan(monday, activities, overrides)
        val a = plan.first { it.activity.id == 1L }
        val b = plan.first { it.activity.id == 2L }
        assertEquals(9 * 60, a.start)
        assertEquals(0, a.shift)
        assertEquals(11 * 60 + 15, b.start)
        assertEquals(12 * 60 + 15, b.end)
        assertEquals(15, b.shift)
    }

    @Test
    fun delaysAccumulateInOrder() {
        val overrides = listOf(
            shift(monday, from = 0, minutes = 10, id = 1),
            shift(monday, from = 9 * 60 + 20, minutes = 5, id = 2),
        )
        val plan = Planner.plan(monday, activities, overrides)
        assertEquals(9 * 60 + 10, plan[0].start) // 9:10 < 9:20 → solo el primer retraso
        assertEquals(11 * 60 + 15, plan[1].start) // 11:10 → +5
        assertEquals(15, Planner.overridesFor(monday.toEpochDay(), overrides).totalShift)
    }

    @Test
    fun oneOffOnlyOnItsDate() {
        val wednesday = monday.plusDays(2)
        val dentist = activity(id = 9, start = 17 * 60, end = 18 * 60).copy(onDate = wednesday.toEpochDay(), daysMask = 0b0000100)
        assertTrue(dentist.isOneOff)
        assertEquals(listOf(2), dentist.weekDays())
        assertTrue(dentist.occursOn(wednesday))
        assertFalse(dentist.occursOn(wednesday.plusDays(7)))
        assertFalse(dentist.occursOn(monday))
        assertEquals(listOf(9L), Planner.plan(wednesday, listOf(dentist), emptyList()).map { it.activity.id })
        assertTrue(Planner.plan(wednesday.plusDays(7), listOf(dentist), emptyList()).isEmpty())
    }

    @Test
    fun weeklyActivityWeekDays() {
        assertEquals(listOf(0, 1, 2, 3, 4), first.weekDays())
        assertFalse(first.isOneOff)
    }

    @Test
    fun delayNearMidnightStaysInsideTheDay() {
        val late = activity(id = 3, start = 23 * 60 + 30, end = 23 * 60 + 59)
        val plan = Planner.plan(monday, listOf(late), listOf(shift(monday, from = 0, minutes = 60, id = 1)))
        assertEquals(24 * 60 - 1, plan[0].start)
        assertEquals(24 * 60, plan[0].end)
    }

    @Test
    fun nightShiftEndsTheNextDay() {
        val night = activity(id = 4, start = 22 * 60, end = 6 * 60)
        assertTrue(night.endsNextDay)
        assertEquals(8 * 60, night.durationMinutes)
        assertFalse(first.endsNextDay)
        assertEquals(60, first.durationMinutes)

        val p = Planner.plan(monday, listOf(night), emptyList()).single()
        assertEquals(22 * 60, p.start)
        assertEquals(30 * 60, p.end)
    }

    @Test
    fun delayedNightShiftKeepsItsLength() {
        val night = activity(id = 4, start = 22 * 60, end = 6 * 60)
        val p = Planner.plan(monday, listOf(night), listOf(shift(monday, from = 0, minutes = 30, id = 1))).single()
        assertEquals(22 * 60 + 30, p.start)
        assertEquals(30 * 60 + 30, p.end)
    }

    @Test
    fun nightShiftFromYesterdayIsStillCurrent() {
        val night = activity(id = 4, start = 22 * 60, end = 6 * 60)
        val yesterday = Planner.plan(monday, listOf(night), emptyList())
        val today = Planner.plan(monday.plusDays(1), listOf(first), emptyList())

        val atFive = Planner.currentAt(today, yesterday, 5 * 60)
        assertEquals(4L, atFive?.activity?.id)
        assertEquals(7 * 60, atFive!!.elapsedAt(monday.plusDays(1), 5 * 60))
        assertEquals(null, Planner.currentAt(today, yesterday, 6 * 60))
        assertEquals(1L, Planner.currentAt(today, yesterday, 9 * 60 + 30)?.activity?.id)
        assertEquals(4L, Planner.currentAt(yesterday, emptyList(), 23 * 60)?.activity?.id)
    }

    @Test
    fun weekSegmentsSplitAtMidnight() {
        val night = activity(id = 4, start = 22 * 60, end = 6 * 60, days = 0b0000001) // solo lunes
        val sundayNight = activity(id = 5, start = 23 * 60, end = 60, days = 0b1000000) // solo domingo
        val week = (0..6).map { Planner.plan(monday.plusDays(it.toLong()), listOf(night, first), emptyList()) }
        val before = Planner.plan(monday.minusDays(1), listOf(sundayNight), emptyList())
        val segments = Planner.segments(week, before)

        // Lunes: lo que queda del domingo anterior, la de 9:00 y el turno hasta las 24:00
        assertEquals(listOf(0 to 60, 9 * 60 to 10 * 60, 22 * 60 to 24 * 60), segments[0].map { it.start to it.end })
        assertEquals(listOf(true, false, false), segments[0].map { it.continued })
        // Martes: el turno sigue de 00:00 a 06:00
        assertEquals(0 to 6 * 60, segments[1].first().let { it.start to it.end })
        assertTrue(segments[1].first().continued)
        assertEquals(4L, segments[1].first().planned.activity.id)
        assertTrue(segments[2].none { it.continued })
    }

    private fun move(day: LocalDate, activityId: Long, start: Int, end: Int, id: Long) =
        OverrideEntity(id = id, scheduleId = 1, epochDay = day.toEpochDay(), type = OverrideEntity.TYPE_MOVE, activityId = activityId, fromMinute = start, minutes = end)

    @Test
    fun movedTimeOnlyChangesThatActivityAndDay() {
        val overrides = listOf(move(monday, activityId = 1, start = 15 * 60, end = 16 * 60 + 30, id = 1))
        val plan = Planner.plan(monday, activities, overrides)
        val a = plan.first { it.activity.id == 1L }
        assertEquals(15 * 60, a.start)
        assertEquals(16 * 60 + 30, a.end)
        assertTrue(a.moved)
        assertEquals(0, a.shift)
        assertEquals(listOf(2L, 1L), plan.map { it.activity.id }) // ahora va después de la de las 11
        assertFalse(plan.first { it.activity.id == 2L }.moved)

        val tuesday = Planner.plan(monday.plusDays(1), activities, overrides).first { it.activity.id == 1L }
        assertEquals(9 * 60, tuesday.start)
        assertFalse(tuesday.moved)
    }

    @Test
    fun movedTimeCanCrossMidnightAndStillBeDelayed() {
        val overrides = listOf(
            move(monday, activityId = 2, start = 23 * 60, end = 60, id = 1),
            shift(monday, from = 20 * 60, minutes = 15, id = 2),
        )
        val p = Planner.plan(monday, listOf(second), overrides).single()
        assertEquals(23 * 60 + 15, p.start)
        assertEquals(25 * 60 + 15, p.end)
        assertEquals(15, p.shift)
        assertTrue(p.moved)
    }

    @Test
    fun latestMoveWins() {
        val overrides = listOf(
            move(monday, activityId = 1, start = 15 * 60, end = 16 * 60, id = 1),
            move(monday, activityId = 1, start = 17 * 60, end = 18 * 60, id = 2),
        )
        assertEquals(17 * 60, Planner.plan(monday, listOf(first), overrides).single().start)
    }
}
