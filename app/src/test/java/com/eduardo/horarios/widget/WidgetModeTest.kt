package com.eduardo.horarios.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetModeTest {

    @Test
    fun nextCyclesTodayTomorrowWeekAndBack() {
        assertEquals(WidgetMode.TODAY_TOMORROW, WidgetMode.TODAY.next())
        assertEquals(WidgetMode.WEEK, WidgetMode.TODAY_TOMORROW.next())
        assertEquals(WidgetMode.TODAY, WidgetMode.WEEK.next())
    }

    @Test
    fun savedModeIsReadBack() {
        for (mode in WidgetMode.entries) assertEquals(mode, WidgetMode.fromString(mode.name))
    }

    @Test
    fun missingOrUnknownModeFallsBackToToday() {
        assertEquals(WidgetMode.TODAY, WidgetMode.fromString(null))
        assertEquals(WidgetMode.TODAY, WidgetMode.fromString(""))
        assertEquals(WidgetMode.TODAY, WidgetMode.fromString("week"))
        assertEquals(WidgetMode.TODAY, WidgetMode.fromString("MONTH"))
    }
}
