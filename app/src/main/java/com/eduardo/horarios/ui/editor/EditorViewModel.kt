package com.eduardo.horarios.ui.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.eduardo.horarios.HorariosApp
import com.eduardo.horarios.R
import com.eduardo.horarios.data.ActivityEntity
import com.eduardo.horarios.data.HorariosRepository
import com.eduardo.horarios.data.Tracking
import com.eduardo.horarios.data.WeekParity
import com.eduardo.horarios.pro.Paywall
import com.eduardo.horarios.pro.PaywallReason
import com.eduardo.horarios.data.isRotation
import java.time.LocalDate
import com.eduardo.horarios.todayIndex
import kotlinx.coroutines.launch

data class EditorForm(
    val title: String = "",
    val emoji: String = "📚",
    val notes: String = "",
    val daysMask: Int = 0,
    val startMinute: Int = 9 * 60,
    val endMinute: Int = 10 * 60,
    val colorIndex: Int = 0,
    val reminderMinutes: Int = 10,
    /** true = un solo día ([date]); false = cada semana ([daysMask]). */
    val oneOff: Boolean = false,
    val date: LocalDate = LocalDate.now(),
    val tracked: Boolean = true,
    /** El usuario ha tocado el interruptor: ya no lo cambiamos al escribir el nombre. */
    val trackedTouched: Boolean = false,
    /** Semanas alternas: 0 = todas; 1..[weekCycle] = semana del ciclo (ver [WeekParity]). */
    val weekParity: Int = WeekParity.EVERY,
    val weekCycle: Int = 2,
    /** Turnos por días: [rotOn] días sí y [rotOff] días no a partir de [rotStart]. */
    val rotation: Boolean = false,
    val rotStart: LocalDate = LocalDate.now(),
    val rotOn: Int = 4,
    val rotOff: Int = 4,
)

class EditorViewModel(
    private val repo: HorariosRepository,
    handle: SavedStateHandle,
) : ViewModel() {

    private val activityId: Long = handle.get<Long>("activityId") ?: -1L
    private val initialDate: LocalDate? = (handle.get<Long>("date") ?: -1L).takeIf { it >= 0 }?.let { LocalDate.ofEpochDay(it) }
    private val initialDay: Int = (handle.get<Int>("day") ?: -1).let {
        when {
            it in 0..6 -> it
            initialDate != null -> initialDate.dayOfWeek.value - 1
            else -> todayIndex()
        }
    }
    private var original: ActivityEntity? = null

    val isEditing: Boolean = activityId > 0

    var form by mutableStateOf(
        (initialDate ?: LocalDate.now()).let { d -> EditorForm(daysMask = 1 shl initialDay, date = d, rotStart = d) }
    )
        private set
    var error by mutableStateOf<Int?>(null)
        private set

    init {
        if (isEditing) {
            viewModelScope.launch {
                repo.getActivity(activityId)?.let { a ->
                    original = a
                    form = EditorForm(
                        title = a.title,
                        emoji = a.emoji,
                        notes = a.notes,
                        daysMask = a.daysMask,
                        startMinute = a.startMinute,
                        endMinute = a.endMinute,
                        colorIndex = a.colorIndex,
                        reminderMinutes = a.reminderMinutes,
                        oneOff = a.onDate != null,
                        date = a.onDate?.let { LocalDate.ofEpochDay(it) } ?: form.date,
                        tracked = a.tracked,
                        trackedTouched = true,
                        weekParity = a.weekParity,
                        weekCycle = a.weekCycle,
                        rotation = a.isRotation,
                        rotStart = a.rotStart?.let { LocalDate.ofEpochDay(it) } ?: form.date,
                        rotOn = if (a.isRotation) a.rotOn else 4,
                        rotOff = if (a.isRotation) a.rotOff else 4,
                    )
                }
            }
        }
    }

    /** Al escribir el nombre propone si cuenta en Progreso (comer o dormir no; gimnasio sí). */
    fun setTitle(value: String) = update {
        val t = value.take(50)
        copy(title = t, tracked = if (trackedTouched) tracked else Tracking.defaultTracked(t))
    }

    fun setTracked(value: Boolean) = update { copy(tracked = value, trackedTouched = true) }

    fun update(transform: EditorForm.() -> EditorForm) {
        form = form.transform()
        error = null
    }

    /**
     * Al cambiar la hora de inicio, mantiene la duración si la de fin queda antes.
     * Si ya acababa al día siguiente (turno de noche), la hora de fin no cambia.
     */
    fun setStart(minute: Int) = update {
        val duration = (endMinute - startMinute).coerceAtLeast(30)
        val newEnd = if (endMinute >= startMinute && endMinute <= minute) (minute + duration).coerceAtMost(23 * 60 + 59) else endMinute
        copy(startMinute = minute, endMinute = newEnd)
    }

    fun setEnd(minute: Int) = update { copy(endMinute = minute) }

    /** «Esta semana es la [parity]»: ajusta las letras de todas las semanas de este ciclo. */
    fun setThisWeekLetter(parity: Int) {
        val cycle = form.weekCycle
        viewModelScope.launch { repo.setThisWeekLetter(cycle, parity) }
    }

    fun save(onDone: () -> Unit) {
        val f = form
        error = when {
            f.title.isBlank() -> R.string.error_no_title
            !f.oneOff && !f.rotation && f.daysMask == 0 -> R.string.error_no_days
            // Si la de fin es anterior a la de inicio, acaba al día siguiente
            f.endMinute == f.startMinute -> R.string.error_same_start_end
            else -> null
        }
        if (error != null) return

        viewModelScope.launch {
            val scheduleId = original?.scheduleId ?: repo.getActiveSchedule()?.id
            if (scheduleId == null) {
                error = R.string.error_no_active_schedule
                return@launch
            }
            val saved = repo.saveActivity(
                ActivityEntity(
                    id = original?.id ?: 0L,
                    scheduleId = scheduleId,
                    title = f.title.trim(),
                    emoji = f.emoji,
                    notes = f.notes.trim(),
                    daysMask = when {
                        f.oneOff -> 1 shl (f.date.dayOfWeek.value - 1)
                        f.rotation -> 0b1111111 // por turnos: cualquier día puede tocar
                        else -> f.daysMask
                    },
                    startMinute = f.startMinute,
                    endMinute = f.endMinute,
                    colorIndex = f.colorIndex,
                    reminderMinutes = f.reminderMinutes,
                    onDate = if (f.oneOff) f.date.toEpochDay() else null,
                    tracked = f.tracked,
                    weekParity = if (f.oneOff || f.rotation) WeekParity.EVERY else f.weekParity,
                    weekCycle = f.weekCycle,
                    rotStart = if (!f.oneOff && f.rotation) f.rotStart.toEpochDay() else null,
                    rotOn = if (!f.oneOff && f.rotation) f.rotOn else 0,
                    rotOff = if (!f.oneOff && f.rotation) f.rotOff else 0,
                )
            )
            // Sin Pro no se guardan semanas alternas ni turnos (por si acaso: los botones ya lo impiden)
            if (!saved) {
                Paywall.show(if (f.rotation) PaywallReason.ROTATION else PaywallReason.ALTERNATE)
                return@launch
            }
            onDone()
        }
    }

    fun delete(onDone: () -> Unit) {
        val a = original ?: return
        viewModelScope.launch {
            repo.deleteActivity(a)
            onDone()
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                EditorViewModel(
                    (this[APPLICATION_KEY] as HorariosApp).repository,
                    createSavedStateHandle(),
                )
            }
        }
    }
}
