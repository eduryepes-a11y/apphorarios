package com.eduardo.horarios.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.eduardo.horarios.HorariosApp
import com.eduardo.horarios.data.HorariosRepository
import com.eduardo.horarios.data.MonthDay
import com.eduardo.horarios.data.MonthPlanner
import com.eduardo.horarios.data.ScheduleEntity
import com.eduardo.horarios.data.WeekParity
import com.eduardo.horarios.data.alternateCycleOf
import com.eduardo.horarios.pro.Pro
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth

data class MonthState(
    val loading: Boolean = true,
    val month: YearMonth = YearMonth.now(),
    /** Semanas completas de lunes a domingo (incluye días del mes anterior y del siguiente). */
    val days: List<MonthDay> = emptyList(),
    val active: ScheduleEntity? = null,
    /** Ciclo de semanas alternas del horario activo, para poner la letra de cada semana (null si no tiene). */
    val alternateCycle: Int? = null,
) {
    val isCurrentMonth: Boolean get() = month == YearMonth.now()
}

@OptIn(ExperimentalCoroutinesApi::class)
class MonthViewModel(private val repo: HorariosRepository) : ViewModel() {

    private val month = MutableStateFlow(YearMonth.from(DaySelection.date.value))

    val state: StateFlow<MonthState> = month
        .flatMapLatest { m ->
            val days = MonthPlanner.gridDays(m)
            combine(
                repo.schedules,
                repo.allActivities,
                repo.allOverridesBetween(days.first().toEpochDay(), days.last().toEpochDay()),
                Pro.state,
                // Las letras de las semanas alternas también cambian lo que toca cada día
                WeekParity.offsets,
            ) { schedules, activities, overrides, pro, _ ->
                val active = schedules.firstOrNull { it.isActive }
                val ids = MonthPlanner.scheduleIds(
                    days, LocalDate.now(), schedules, active?.id, repo.savedBaseId(), autoDates = pro.active,
                )
                MonthState(
                    loading = false,
                    month = m,
                    days = MonthPlanner.plan(days, ids, schedules, activities, overrides),
                    active = active,
                    alternateCycle = alternateCycleOf(activities.filter { it.scheduleId == active?.id }),
                )
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MonthState(month = month.value))

    fun moveMonths(months: Long) {
        month.value = month.value.plusMonths(months)
    }

    fun goThisMonth() {
        month.value = YearMonth.now()
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { MonthViewModel((this[APPLICATION_KEY] as HorariosApp).repository) }
        }
    }
}
