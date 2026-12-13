package com.eduardo.horarios.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eduardo.horarios.R
import com.eduardo.horarios.data.MonthDay
import com.eduardo.horarios.data.ScheduleEntity
import com.eduardo.horarios.data.WeekParity
import com.eduardo.horarios.dayShort
import com.eduardo.horarios.durationLabel
import com.eduardo.horarios.hm
import com.eduardo.horarios.ui.theme.DefaultStatusBarIcons
import com.eduardo.horarios.ui.theme.paletteColor
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val WEEK_LETTER_WIDTH = 14.dp

/** Cambiar entre la vista Semana y la vista Mes (dentro de la pestaña Semana). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarModeSwitch(month: Boolean, onChange: (month: Boolean) -> Unit) {
    SingleChoiceSegmentedButtonRow {
        SegmentedButton(
            selected = !month,
            onClick = { onChange(false) },
            shape = SegmentedButtonDefaults.itemShape(0, 2),
            icon = {},
        ) { Text(stringResource(R.string.view_week)) }
        SegmentedButton(
            selected = month,
            onClick = { onChange(true) },
            shape = SegmentedButtonDefaults.itemShape(1, 2),
            icon = {},
        ) { Text(stringResource(R.string.view_month)) }
    }
}

/**
 * Vista Mes: el mes de un vistazo, solo con lo que se sale de la semana normal (lo fijo de cada
 * semana ya está en Semana). Tocar un día lo abre en Hoy.
 */
@Composable
fun MonthScreen(
    onOpenDay: () -> Unit,
    onShowWeek: () -> Unit,
    vm: MonthViewModel = viewModel(factory = MonthViewModel.Factory),
) {
    DefaultStatusBarIcons()
    val context = LocalContext.current
    val state by vm.state.collectAsStateWithLifecycle()
    val locale = context.resources.configuration.locales[0] ?: java.util.Locale.getDefault()
    val monthMinutes = state.days.filter { it.date.month == state.month.month }.sumOf { it.minutes }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            Row(
                Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.view_month), style = MaterialTheme.typography.headlineSmall)
                    state.active?.let {
                        Text(
                            "${it.emoji} ${it.name}" +
                                if (monthMinutes > 0) " · " + stringResource(R.string.week_scheduled, durationLabel(context, monthMinutes)) else "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                CalendarModeSwitch(month = true, onChange = { if (!it) onShowWeek() })
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { vm.moveMonths(-1) }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = stringResource(R.string.previous_month))
                }
                Text(
                    state.month.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)).replaceFirstChar { it.titlecase(locale) },
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                )
                IconButton(onClick = { vm.moveMonths(1) }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = stringResource(R.string.next_month))
                }
                AnimatedVisibility(!state.isCurrentMonth) {
                    TextButton(onClick = { vm.goThisMonth() }) { Text(stringResource(R.string.today)) }
                }
            }
            if (!state.loading && state.active == null) {
                Text(
                    stringResource(R.string.no_schedules_text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                )
            } else {
                val cycle = state.alternateCycle
                Row(Modifier.padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (cycle != null) Spacer(Modifier.width(WEEK_LETTER_WIDTH))
                    for (d in 0..6) {
                        Text(
                            dayShort(context, d),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                val today = LocalDate.now()
                state.days.chunked(7).forEach { week ->
                    Row(
                        Modifier
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Semanas alternas: la letra de la semana en vez de repetir sus actividades
                        if (cycle != null) {
                            Text(
                                WeekParity.letter(WeekParity.of(week.first().date, cycle)),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(WEEK_LETTER_WIDTH),
                            )
                        }
                        week.forEach { day ->
                            MonthCell(
                                day = day,
                                inMonth = day.date.month == state.month.month,
                                isToday = day.date == today,
                                otherSchedule = day.schedule?.takeIf { it.id != state.active?.id },
                                onClick = {
                                    DaySelection.select(day.date)
                                    onOpenDay()
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                Text(
                    stringResource(R.string.month_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp),
                )
            }
        }
    }
}

/**
 * Un día de la cuadrícula: solo lo que se sale de la semana normal (de un solo día, turnos, cambios
 * de ese día y días libres). Si ese día manda otro horario por fechas, se tiñe con su color.
 */
@Composable
private fun MonthCell(
    day: MonthDay,
    inMonth: Boolean,
    isToday: Boolean,
    otherSchedule: ScheduleEntity?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = day.highlights.map { it to false } + day.skipped.map { it to true }
    Surface(
        onClick = onClick,
        color = otherSchedule?.let { lerp(MaterialTheme.colorScheme.surface, paletteColor(it.colorIndex), 0.18f) }
            ?: MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = if (isToday) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier
            .height(84.dp)
            .alpha(if (inMonth) 1f else 0.45f),
    ) {
        Column(Modifier.padding(3.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${day.date.dayOfMonth}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.weight(1f))
                otherSchedule?.let { Text(it.emoji, style = MaterialTheme.typography.labelSmall) }
            }
            if (day.dayOff) {
                Text(
                    stringResource(R.string.month_day_off),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
            } else {
                val shown = if (items.size > 3) items.take(2) else items
                shown.forEach { (p, skipped) ->
                    ActivityChip("${p.activity.emoji} ${hm(p.start)}", paletteColor(p.activity.colorIndex), skipped)
                }
                if (items.size > shown.size) {
                    Text(
                        "+${items.size - shown.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ActivityChip(text: String, color: Color, skipped: Boolean) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = if (skipped) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        textDecoration = if (skipped) TextDecoration.LineThrough else null,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        modifier = Modifier
            .fillMaxWidth()
            .background(color.copy(alpha = if (skipped) 0.1f else 0.28f), RoundedCornerShape(4.dp))
            .padding(horizontal = 2.dp),
    )
}
