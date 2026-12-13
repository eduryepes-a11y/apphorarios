package com.eduardo.horarios.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eduardo.horarios.R
import com.eduardo.horarios.data.PlannedActivity
import com.eduardo.horarios.data.Planner
import com.eduardo.horarios.durationLabel
import com.eduardo.horarios.ui.theme.DefaultStatusBarIcons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.material3.IconButton
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Pestaña Semana: cuadrícula L–D con las horas. */
@Composable
fun WeekScreen(
    onOpenDay: () -> Unit,
    onAddActivity: (day: Int) -> Unit,
    onEditActivity: (id: Long) -> Unit,
    onShowMonth: () -> Unit,
    vm: PlanViewModel = viewModel(factory = PlanViewModel.Factory),
) {
    DefaultStatusBarIcons()
    val context = LocalContext.current
    val state by vm.state.collectAsStateWithLifecycle()
    val nowMinute = rememberNowMinute()
    val today = LocalDate.now()
    var sheetFor by remember { mutableStateOf<PlannedActivity?>(null) }
    var changeTimeFor by remember { mutableStateOf<PlannedActivity?>(null) }
    // Soltada a otra hora del mismo día: falta saber si solo ese día o todas las semanas
    var pendingMove by remember { mutableStateOf<Pair<PlannedActivity, Int>?>(null) }
    val graphicsLayer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()

    val days = remember(state.activities, state.overrides, state.weekStart) {
        (0..6).map { d -> state.plan(state.weekStart.plusDays(d.toLong())).filter { !it.skipped } }
    }
    val totalMin = days.flatten().sumOf { it.end - it.start }
    val segments = remember(days, state.activities, state.overrides, state.weekStart) {
        Planner.segments(days, state.plan(state.weekStart.minusDays(1)).filter { !it.skipped })
    }
    val todayIndex = if (state.isCurrentWeek) today.dayOfWeek.value - 1 else null

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = {
            if (state.schedule != null) {
                ExtendedFloatingActionButton(
                    onClick = { onAddActivity(state.date.dayOfWeek.value - 1) },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.add)) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(20.dp),
                )
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            item {
                Row(
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.view_week), style = MaterialTheme.typography.headlineSmall)
                        state.schedule?.let {
                            Text(
                                "${it.emoji} ${it.name}" +
                                    if (totalMin > 0) " · " + stringResource(R.string.week_scheduled, durationLabel(context, totalMin)) else "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    CalendarModeSwitch(month = false, onChange = { if (it) onShowMonth() })
                }
                WeekNavigator(
                    weekStart = state.weekStart,
                    isCurrentWeek = state.isCurrentWeek,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    cycle = state.alternateCycle,
                )
            }
            if (!state.loading && state.schedule == null) {
                item {
                    Text(
                        stringResource(R.string.no_schedules_text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                    )
                }
            } else {
                item {
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier.drawWithContent {
                            graphicsLayer.record { this@drawWithContent.drawContent() }
                            drawContent()
                        },
                    ) {
                        WeekGrid(
                            days = segments,
                            today = todayIndex,
                            nowMinute = nowMinute,
                            onActivityClick = { sheetFor = it },
                            onDayClick = { d ->
                                DaySelection.select(state.weekStart.plusDays(d.toLong()))
                                onOpenDay()
                            },
                            onActivityMoved = { planned, newStart, newDayIndex ->
                                if (planned.activity.onDate == null && newDayIndex == planned.date.dayOfWeek.value - 1) {
                                    if (newStart != planned.start) pendingMove = planned to newStart
                                } else {
                                    scope.launch {
                                        vm.moveActivity(planned, newStart, newDayIndex, state.weekStart)
                                    }
                                }
                            },
                        )
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.week_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = {
                            val s = state.schedule ?: return@IconButton
                            scope.launch { ShareSchedule.share(context, graphicsLayer, s.name, s.emoji) }
                        }) {
                            Icon(
                                Icons.Rounded.Share,
                                contentDescription = stringResource(R.string.share_schedule),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }

    sheetFor?.let { p ->
        val done = state.isDone(p)
        ActivitySheet(
            planned = p,
            done = done,
            canMarkDone = p.activity.tracked && !p.date.isAfter(today),
            onToggleDone = {
                vm.setDone(p, !done)
                sheetFor = null
            },
            onToggleSkip = {
                vm.setSkipped(p, !p.skipped)
                sheetFor = null
            },
            onChangeTime = {
                sheetFor = null
                changeTimeFor = p
            },
            onResetTime = {
                vm.resetMovedTime(p)
                sheetFor = null
            },
            onEdit = {
                sheetFor = null
                onEditActivity(p.activity.id)
            },
            onDismiss = { sheetFor = null },
        )
    }
    pendingMove?.let { (p, newStart) ->
        MoveScopeDialog(
            planned = p,
            onOnlyThisDay = {
                val end = newStart + (p.end - p.start)
                vm.moveOnlyThisDay(p, newStart, if (end > 24 * 60) end - 24 * 60 else end)
                pendingMove = null
            },
            onEveryWeek = {
                scope.launch { vm.moveActivity(p, newStart, p.date.dayOfWeek.value - 1, state.weekStart) }
                pendingMove = null
            },
            onDismiss = { pendingMove = null },
        )
    }
    changeTimeFor?.let { p ->
        OneDayTimeDialogs(
            planned = p,
            onConfirm = { start, end ->
                vm.moveOnlyThisDay(p, start, end)
                changeTimeFor = null
            },
            onDismiss = { changeTimeFor = null },
        )
    }
}
