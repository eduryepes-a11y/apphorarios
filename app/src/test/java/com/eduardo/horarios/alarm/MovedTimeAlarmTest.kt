package com.eduardo.horarios.alarm

import com.eduardo.horarios.data.ActivityEntity
import com.eduardo.horarios.data.OverrideEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** «Cambiar la hora solo este día»: el aviso de ese día va a la hora nueva y los demás siguen igual. */
class MovedTimeAlarmTest {
    private val zone = ZoneId.systemDefault()
    private val tuesday = LocalDate.of(2026, 10, 6)
    private val classes = ActivityEntity(
        id = 3, scheduleId = 1, title = "Clase", emoji = "📚", daysMask = 0b0000010,
        startMinute = 9 * 60, endMinute = 10 * 60, colorIndex = 0, reminderMinutes = 10,
    )
    private val move = OverrideEntity(
        id = 1, scheduleId = 1, epochDay = tuesday.toEpochDay(), type = OverrideEntity.TYPE_MOVE,
        activityId = 3, fromMinute = 11 * 60, minutes = 12 * 60,
    )

    private fun millis(d: LocalDate, minute: Int) = d.atStartOfDay(zone).plusMinutes(minute.toLong()).toInstant().toEpochMilli()

    @Test
    fun thatDayFiresAtTheNewTime() {
        val before = millis(tuesday.minusDays(1), 8 * 60)
        assertEquals(millis(tuesday, 11 * 60), AlarmScheduler.triggerFor(classes, 1, AlarmScheduler.KIND_START, before, listOf(move)))
        assertEquals(millis(tuesday, 11 * 60 - 10), AlarmScheduler.triggerFor(classes, 1, AlarmScheduler.KIND_BEFORE, before, listOf(move)))
    }

    @Test
    fun nextWeekKeepsTheUsualTime() {
        val after = millis(tuesday, 12 * 60)
        assertEquals(millis(tuesday.plusDays(7), 9 * 60), AlarmScheduler.triggerFor(classes, 1, AlarmScheduler.KIND_START, after, listOf(move)))
    }
}
