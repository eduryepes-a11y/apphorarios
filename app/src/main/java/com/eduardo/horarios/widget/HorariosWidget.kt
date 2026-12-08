package com.eduardo.horarios.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.eduardo.horarios.dayName
import com.eduardo.horarios.data.localized
import com.eduardo.horarios.HorariosApp
import com.eduardo.horarios.MainActivity
import com.eduardo.horarios.R
import com.eduardo.horarios.data.ActivityEntity
import com.eduardo.horarios.data.ScheduleEntity
import com.eduardo.horarios.data.OverrideEntity
import com.eduardo.horarios.data.PlannedActivity
import com.eduardo.horarios.data.Planner
import java.time.LocalDate
import com.eduardo.horarios.durationLabel
import com.eduardo.horarios.hasDay
import com.eduardo.horarios.hm
import com.eduardo.horarios.hmEnd
import com.eduardo.horarios.nowMinuteOfDay
import com.eduardo.horarios.todayIndex
import com.eduardo.horarios.ui.theme.paletteColor
import kotlinx.coroutines.flow.combine
import androidx.datastore.preferences.core.Preferences
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.currentState
import androidx.glance.color.ColorProvider as DayNightColor

/** Lo que el widget necesita saber en un momento dado. */
data class WidgetData(
    val hasSchedule: Boolean,
    val scheduleTitle: String,
    val dayLabel: String,
    val summary: String,
    val emptyText: String,
    val nowLabel: String,
    val nowMinute: Int,
    val todayActs: List<PlannedActivity>,
    val tomorrowLabel: String = "",
    val tomorrowActs: List<PlannedActivity> = emptyList(),
    val weekDays: List<Pair<String, List<PlannedActivity>>> = emptyList(),
) {
    companion object {
        fun from(
            r: Context,
            schedule: ScheduleEntity?,
            activities: List<ActivityEntity>,
            overrides: List<OverrideEntity>,
        ): WidgetData {
            val today = todayIndex()
            val now = nowMinuteOfDay()
            val todayActs = Planner.plan(LocalDate.now(), activities, overrides).filter { !it.skipped }
            val yesterdayActs = Planner.plan(LocalDate.now().minusDays(1), activities, overrides).filter { !it.skipped }
            val current = Planner.currentAt(todayActs, yesterdayActs, now)
            val next = todayActs.firstOrNull { it.start > now }
            val summary = when {
                schedule == null -> r.getString(R.string.widget_tap_to_create)
                current != null -> r.getString(
                    R.string.widget_now,
                    "${current.activity.emoji} ${current.activity.title}",
                    durationLabel(r, current.end - current.start - current.elapsedAt(LocalDate.now(), now)),
                )
                next != null -> r.getString(
                    R.string.widget_next,
                    "${next.activity.emoji} ${next.activity.title}",
                    durationLabel(r, next.start - now),
                )
                todayActs.isEmpty() -> r.getString(R.string.day_free_emoji)
                else -> r.getString(R.string.day_completed_emoji)
            }
            // Datos de mañana
            val tomorrow = LocalDate.now().plusDays(1)
            val tomorrowActs = Planner.plan(tomorrow, activities, overrides).filter { !it.skipped }
            val tomorrowIdx = (today + 1) % 7

            // Datos de la semana (desde hoy, 7 días)
            val weekStart = LocalDate.now()
            val weekDays = (0L..6L).map { offset ->
                val d = weekStart.plusDays(offset)
                val idx = (today + offset.toInt()) % 7
                dayName(r, idx) to Planner.plan(d, activities, overrides).filter { !it.skipped }
            }

            return WidgetData(
                hasSchedule = schedule != null,
                scheduleTitle = schedule?.let { "${it.emoji} ${it.name}" } ?: r.getString(R.string.app_name),
                dayLabel = dayName(r, today),
                summary = summary,
                emptyText = r.getString(if (schedule != null) R.string.widget_nothing_today else R.string.widget_open_app),
                nowLabel = r.getString(R.string.now_badge),
                nowMinute = now,
                todayActs = todayActs,
                tomorrowLabel = dayName(r, tomorrowIdx),
                tomorrowActs = tomorrowActs,
                weekDays = weekDays,
            )
        }
    }
}

class HorariosWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = (context.applicationContext as HorariosApp).repository
        val todayEpoch = LocalDate.now().toEpochDay()
        val initial = WidgetData.from(
            context.localized(),
            repo.getActiveSchedule(),
            repo.getActiveActivities(),
            repo.getOverrides(todayEpoch - 1, todayEpoch),
        )
        val data = combine(
            repo.activeSchedule,
            repo.activeActivities,
            repo.overridesBetween(todayEpoch - 1, todayEpoch),
            WidgetRefresher.tick,
        ) { schedule, activities, overrides, _ -> WidgetData.from(context.localized(), schedule, activities, overrides) }

        provideContent {
            val state by data.collectAsState(initial)
            WidgetContent(state)
        }
    }
}

// ------------------------------------------------------------------
// UI del widget (Glance)
// ------------------------------------------------------------------

private val TextPrimary = DayNightColor(day = Color(0xFF15162B), night = Color(0xFFE8E8F4))
private val TextSecondary = DayNightColor(day = Color(0xFF62647A), night = Color(0xFFA6A8C0))
private val White = ColorProvider(Color.White)
private val WhiteSoft = ColorProvider(Color(0xCCFFFFFF))

@Composable
private fun WidgetContent(d: WidgetData) {
    val open = actionStartActivity<MainActivity>()
    val prefs = currentState<Preferences>()
    val mode = WidgetMode.fromString(prefs[WidgetMode.KEY])

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_bg))
            .padding(12.dp),
    ) {
        // Cabecera fija
        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(ImageProvider(R.drawable.widget_hero_bg))
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .clickable(open),
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = d.scheduleTitle,
                    style = TextStyle(color = White, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight(),
                )
                // Botón para cambiar modo del widget
                Text(
                    text = when (mode) { WidgetMode.TODAY -> "▸"; WidgetMode.TODAY_TOMORROW -> "▸▸"; WidgetMode.WEEK -> "▸▸▸" },
                    style = TextStyle(color = WhiteSoft, fontSize = 10.sp, fontWeight = FontWeight.Medium),
                    modifier = GlanceModifier.clickable(actionRunCallback<ToggleWidgetModeAction>()),
                )
            }
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = d.summary,
                    style = TextStyle(color = WhiteSoft, fontSize = 12.sp),
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight(),
                )
                Text(
                    text = d.dayLabel,
                    style = TextStyle(color = WhiteSoft, fontSize = 12.sp, fontWeight = FontWeight.Medium),
                )
            }
        }

        Spacer(GlanceModifier.height(8.dp))

        when (mode) {
            WidgetMode.TODAY -> TodayContent(d, open)
            WidgetMode.TODAY_TOMORROW -> TodayTomorrowContent(d, open)
            WidgetMode.WEEK -> WeekContent(d, open)
        }
    }
}

@Composable
private fun ColumnScope.TodayContent(d: WidgetData, open: androidx.glance.action.Action) {
    if (d.todayActs.isEmpty()) {
        EmptyDayContent(d.emptyText, open)
    } else {
        LazyColumn(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
            items(d.todayActs, itemId = { it.activity.id }) { a ->
                Column(modifier = GlanceModifier.fillMaxWidth().padding(bottom = 6.dp)) {
                    ActivityRow(a, d.nowMinute, d.nowLabel)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.TodayTomorrowContent(d: WidgetData, open: androidx.glance.action.Action) {
    LazyColumn(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
        // Hoy
        if (d.todayActs.isEmpty()) {
            item {
                Text(
                    text = d.emptyText,
                    style = TextStyle(color = TextSecondary, fontSize = 12.sp),
                    modifier = GlanceModifier.padding(vertical = 4.dp),
                )
            }
        } else {
            items(d.todayActs, itemId = { it.activity.id }) { a ->
                Column(modifier = GlanceModifier.fillMaxWidth().padding(bottom = 4.dp)) {
                    ActivityRow(a, d.nowMinute, d.nowLabel)
                }
            }
        }
        // Separador mañana
        item {
            Text(
                text = d.tomorrowLabel,
                style = TextStyle(color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                modifier = GlanceModifier.padding(top = 8.dp, bottom = 4.dp),
            )
        }
        if (d.tomorrowActs.isEmpty()) {
            item {
                Text(
                    text = "😎",
                    style = TextStyle(color = TextSecondary, fontSize = 12.sp),
                    modifier = GlanceModifier.padding(vertical = 4.dp),
                )
            }
        } else {
            items(d.tomorrowActs, itemId = { it.activity.id + 10_000 }) { a ->
                Column(modifier = GlanceModifier.fillMaxWidth().padding(bottom = 4.dp)) {
                    ActivityRow(a, -1, "")
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.WeekContent(d: WidgetData, open: androidx.glance.action.Action) {
    LazyColumn(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
        for ((i, pair) in d.weekDays.withIndex()) {
            val (dayName, acts) = pair
            item(itemId = i.toLong() + 20_000) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = dayName.take(3),
                        style = TextStyle(
                            color = if (i == 0) White else TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Normal,
                        ),
                        modifier = GlanceModifier.width(36.dp),
                    )
                    if (acts.isEmpty()) {
                        Text("😎", style = TextStyle(fontSize = 11.sp))
                    } else {
                        Text(
                            text = acts.joinToString(" · ") { "${it.activity.emoji}${hm(it.start)}" },
                            style = TextStyle(
                                color = if (i == 0) White else TextSecondary,
                                fontSize = 10.sp,
                            ),
                            maxLines = 1,
                            modifier = GlanceModifier.defaultWeight(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.EmptyDayContent(text: String, open: androidx.glance.action.Action) {
    Column(
        modifier = GlanceModifier.fillMaxWidth().defaultWeight().clickable(open),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = TextStyle(color = TextSecondary, fontSize = 13.sp),
        )
    }
}

@Composable
private fun ActivityRow(p: PlannedActivity, now: Int, nowLabel: String) {
    val a = p.activity
    val isNow = now >= p.start && now < p.end
    val isPast = now >= p.end
    val titleColor = when {
        isNow -> White
        isPast -> TextSecondary
        else -> TextPrimary
    }
    val timeColor = if (isNow) WhiteSoft else TextSecondary

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(ImageProvider(if (isNow) R.drawable.widget_hero_bg else R.drawable.widget_item_bg))
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .clickable(actionStartActivity<MainActivity>()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = GlanceModifier
                .width(4.dp)
                .height(30.dp)
                .cornerRadius(2.dp)
                .background(ColorProvider(if (isNow) Color.White else paletteColor(a.colorIndex))),
        ) {}
        Spacer(GlanceModifier.width(10.dp))
        Column(modifier = GlanceModifier.width(46.dp)) {
            Text(
                text = hm(p.start),
                style = TextStyle(color = titleColor, fontSize = 12.sp, fontWeight = FontWeight.Bold),
            )
            Text(
                text = hmEnd(p.end),
                style = TextStyle(color = timeColor, fontSize = 10.sp),
            )
        }
        Text(
            text = "${a.emoji} ${a.title}",
            style = TextStyle(color = titleColor, fontSize = 13.sp, fontWeight = FontWeight.Medium),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight(),
        )
        when {
            isNow -> Text(nowLabel, style = TextStyle(color = White, fontSize = 9.sp, fontWeight = FontWeight.Bold))
            isPast -> Text("✓", style = TextStyle(color = TextSecondary, fontSize = 12.sp))
            else -> {}
        }
    }
}
