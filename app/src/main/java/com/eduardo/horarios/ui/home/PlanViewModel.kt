package com.eduardo.horarios.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.eduardo.horarios.HorariosApp
import com.eduardo.horarios.data.ActivityEntity
import com.eduardo.horarios.data.CompletionEntity
import com.eduardo.horarios.data.DayOverrides
import com.eduardo.horarios.data.HorariosRepository
import com.eduardo.horarios.data.OverrideEntity
import com.eduardo.horarios.data.PlannedActivity
import com.eduardo.horarios.data.Planner
import com.eduardo.horarios.data.ScheduleEntity
import com.eduardo.horarios.data.WeekParity
import com.eduardo.horarios.data.durationMinutes
import com.eduardo.horarios.data.endsNextDay
import com.eduardo.horarios.nowMinuteOfDay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate

/** Día elegido, compartido entre las pestañas Hoy y Semana. */
object DaySelection {
    val date = MutableStateFlow(LocalDate.now())

    fun select(d: LocalDate) {
        date.value = d
    }

    fun moveWeeks(weeks: Long) {
        date.value = date.value.plusWeeks(weeks)
    }

    fun goToday() {
        date.value = LocalDate.now()
    }
}

private data class WeekData(
    val weekStart: LocalDate,
    val completions: List<CompletionEntity>,
    val overrides: List<OverrideEntity>,
    val weekOffsets: Map<Int, Int>,
)

data class PlanState(
    val loading: Boolean = true,
    val schedule: ScheduleEntity? = null,
    val activities: List<ActivityEntity> = emptyList(),
    val hasAnySchedule: Boolean = false,
    val date: LocalDate = LocalDate.now(),
    val weekStart: LocalDate = LocalDate.now().with(DayOfWeek.MONDAY),
    /** (activityId, epochDay) hechas en la semana visible. */
    val done: Set<Pair<Long, Long>> = emptySet(),
    val overrides: List<OverrideEntity> = emptyList(),
    /** Solo para que el estado cambie (y se repinte) al ajustar las letras de las semanas. */
    val weekOffsets: Map<Int, Int> = emptyMap(),
) {
    fun plan(d: LocalDate): List<PlannedActivity> = Planner.plan(d, activities, overrides)
    /**
     * Ciclo de semanas alternas del horario (2, 3 o 4) para mostrar si la semana es A, B…
     * null si no hay actividades alternas o si mezclan ciclos distintos.
     */
    val alternateCycle: Int? get() = activities
        .filter { it.weekParity != 0 && it.onDate == null && it.rotStart == null }
        .map { it.weekCycle }
        .distinct()
        .singleOrNull()
    fun dayOverrides(d: LocalDate): DayOverrides = Planner.overridesFor(d.toEpochDay(), overrides)
    fun isDone(p: PlannedActivity): Boolean = (p.activity.id to p.epochDay) in done
    val isCurrentWeek: Boolean get() = weekStart == LocalDate.now().with(DayOfWeek.MONDAY)
}

@OptIn(ExperimentalCoroutinesApi::class)
class PlanViewModel(private val repo: HorariosRepository) : ViewModel() {

    private val weekData = DaySelection.date
        .map { it.with(DayOfWeek.MONDAY) }
        .distinctUntilChanged()
        .flatMapLatest { ws ->
            val to = ws.toEpochDay() + 6
            // También el día anterior, por lo que pasa la medianoche
            val from = ws.toEpochDay() - 1
            // Las letras de las semanas alternas también cambian lo que toca cada día
            combine(repo.completionsBetween(from, to), repo.overridesBetween(from, to), WeekParity.offsets) { c, o, off ->
                WeekData(ws, c, o, off)
            }
        }

    val state: StateFlow<PlanState> = combine(
        repo.activeSchedule,
        repo.activeActivities,
        repo.schedules,
        weekData,
        DaySelection.date,
    ) { schedule, activities, all, week, date ->
        PlanState(
            loading = false,
            schedule = schedule,
            activities = activities,
            hasAnySchedule = all.isNotEmpty(),
            date = date,
            weekStart = week.weekStart,
            done = week.completions.map { it.activityId to it.epochDay }.toSet(),
            overrides = week.overrides,
            weekOffsets = week.weekOffsets,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlanState())

    fun setDone(p: PlannedActivity, done: Boolean) {
        viewModelScope.launch { repo.setDone(p.activity.id, p.epochDay, done) }
    }

    fun setSkipped(p: PlannedActivity, skipped: Boolean) {
        viewModelScope.launch { repo.setSkipped(p.activity, p.epochDay, skipped) }
    }

    /** Otra hora para [p] solo ese día. */
    fun moveOnlyThisDay(p: PlannedActivity, start: Int, end: Int) {
        viewModelScope.launch { repo.setMovedTime(p.activity, p.epochDay, start, end) }
    }

    /** Vuelve a la hora de siempre ese día. */
    fun resetMovedTime(p: PlannedActivity) {
        viewModelScope.launch { repo.setMovedTime(p.activity, p.epochDay, null, 0) }
    }

    fun setDayOff(date: LocalDate, off: Boolean) {
        viewModelScope.launch { repo.setDayOff(date.toEpochDay(), off) }
    }

    /** «Voy con retraso»: retrasa lo que aún no ha empezado hoy. */
    fun delayToday(minutes: Int) {
        viewModelScope.launch { repo.shiftDay(LocalDate.now().toEpochDay(), nowMinuteOfDay(), minutes) }
    }

    fun resetDelays(date: LocalDate) {
        viewModelScope.launch { repo.resetShifts(date.toEpochDay()) }
    }

    /** Mueve una actividad a un nuevo horario y/o día (drag & drop). */
    suspend fun moveActivity(
        planned: com.eduardo.horarios.data.PlannedActivity,
        newStartMinute: Int,
        newDayIndex: Int,
        weekStart: java.time.LocalDate,
    ) {
        val activity = planned.activity
        val newEnd = newStartMinute + activity.durationMinutes
        val oldDayIndex = planned.date.dayOfWeek.value - 1
        var updated = activity.copy(
            startMinute = newStartMinute,
            // Si pasa la medianoche, sigue acabando al día siguiente
            endMinute = if (activity.endsNextDay && newEnd > 24 * 60) newEnd - 24 * 60 else newEnd.coerceAtMost(24 * 60),
        )
        // Si cambió de día, actualizar daysMask o onDate
        if (newDayIndex != oldDayIndex) {
            if (activity.onDate != null) {
                // Actividad de un solo día: mover la fecha
                val newDate = weekStart.plusDays(newDayIndex.toLong())
                updated = updated.copy(onDate = newDate.toEpochDay())
            } else {
                // Actividad semanal: quitar día viejo, poner nuevo
                val mask = (activity.daysMask and (1 shl oldDayIndex).inv()) or (1 shl newDayIndex)
                updated = updated.copy(daysMask = mask)
            }
        }
        repo.saveActivity(updated)
    }
    fun refreshAlarms(app: HorariosApp) {
        viewModelScope.launch { app.scheduler.rescheduleAll() }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { PlanViewModel((this[APPLICATION_KEY] as HorariosApp).repository) }
        }
    }
}
