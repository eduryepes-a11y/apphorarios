@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.eduardo.horarios.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.eduardo.horarios.R
import com.eduardo.horarios.data.PlannedActivity
import com.eduardo.horarios.dayName
import com.eduardo.horarios.dayNameInSentence
import com.eduardo.horarios.durationLabel
import com.eduardo.horarios.hm
import com.eduardo.horarios.hmEnd
import com.eduardo.horarios.reminderChipLabel
import com.eduardo.horarios.ui.components.EmojiBubble
import com.eduardo.horarios.ui.editor.TimePickerDialog
import com.eduardo.horarios.ui.theme.paletteColor

/** Hoja de acciones al tocar una actividad: hecha, saltar este día, otra hora este día, editar. */
@Composable
fun ActivitySheet(
    planned: PlannedActivity,
    done: Boolean,
    canMarkDone: Boolean,
    onToggleDone: () -> Unit,
    onToggleSkip: () -> Unit,
    onChangeTime: () -> Unit,
    onResetTime: () -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val a = planned.activity
    val color = paletteColor(a.colorIndex)
    // «el lunes 21» en español; «Monday 21» en inglés (allí los días van en mayúscula)
    val dayLabel = dayNameInSentence(context, planned.date.dayOfWeek.value - 1) + " " + planned.date.dayOfMonth

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                EmojiBubble(emoji = a.emoji, color = color, size = 52.dp, corner = 16.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(a.title, style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${hm(planned.start)} – ${hmEnd(planned.end)} · ${durationLabel(context, planned.end - planned.start)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (planned.shift != 0) {
                        Text(
                            stringResource(R.string.delayed_by, durationLabel(context, planned.shift)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    if (planned.moved) {
                        Text(
                            stringResource(R.string.moved_this_day),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            }
            if (a.notes.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(a.notes, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                reminderChipLabel(context, a.reminderMinutes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))

            if (canMarkDone && !planned.skipped) {
                SheetAction(
                    icon = if (done) Icons.Rounded.RadioButtonUnchecked else Icons.Rounded.CheckCircle,
                    tint = color,
                    text = stringResource(if (done) R.string.mark_not_done else R.string.mark_done),
                    onClick = onToggleDone,
                )
            }
            SheetAction(
                icon = if (planned.skipped) Icons.Rounded.EventAvailable else Icons.Rounded.EventBusy,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                text = stringResource(if (planned.skipped) R.string.unskip_day else R.string.skip_day, dayLabel),
                onClick = onToggleSkip,
            )
            if (!planned.skipped) {
                SheetAction(
                    icon = Icons.Rounded.Schedule,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    text = stringResource(R.string.move_day, dayLabel),
                    onClick = onChangeTime,
                )
            }
            if (planned.moved) {
                SheetAction(
                    icon = Icons.Rounded.Restore,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    text = stringResource(R.string.unmove_day, dayLabel),
                    onClick = onResetTime,
                )
            }
            SheetAction(
                icon = Icons.Rounded.Edit,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                text = stringResource(R.string.edit_activity),
                onClick = onEdit,
            )
        }
    }
}

/**
 * «Cambiar la hora solo este día»: primero la hora de inicio y luego la de fin
 * (si es anterior a la de inicio, acaba al día siguiente).
 */
@Composable
fun OneDayTimeDialogs(
    planned: PlannedActivity,
    onConfirm: (start: Int, end: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val accent = paletteColor(planned.activity.colorIndex)
    var start by remember(planned) { mutableStateOf<Int?>(null) }
    val chosen = start
    if (chosen == null) {
        TimePickerDialog(
            title = stringResource(R.string.start_time),
            initialMinute = planned.start,
            accent = accent,
            onDismiss = onDismiss,
            onConfirm = { start = it },
        )
    } else {
        TimePickerDialog(
            title = stringResource(R.string.end_time),
            // Misma duración que tiene ese día
            initialMinute = (chosen + planned.end - planned.start) % (24 * 60),
            accent = accent,
            onDismiss = onDismiss,
            onConfirm = { end -> if (end == chosen) onDismiss() else onConfirm(chosen, end) },
        )
    }
}

/** Al soltar una actividad en otra hora del mismo día: ¿solo ese día o todas las semanas? */
@Composable
fun MoveScopeDialog(
    planned: PlannedActivity,
    onOnlyThisDay: () -> Unit,
    onEveryWeek: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val dayLabel = dayNameInSentence(context, planned.date.dayOfWeek.value - 1) + " " + planned.date.dayOfMonth
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.move_ask_title)) },
        text = { Text(stringResource(R.string.move_ask_text, dayLabel)) },
        confirmButton = { TextButton(onClick = onOnlyThisDay) { Text(stringResource(R.string.move_only_day)) } },
        dismissButton = { TextButton(onClick = onEveryWeek) { Text(stringResource(R.string.move_every_week)) } },
    )
}

@Composable
private fun SheetAction(icon: ImageVector, tint: Color, text: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

/** «Voy con retraso»: elegir cuántos minutos se retrasa lo que queda de hoy. */
@Composable
fun DelaySheet(
    currentDelay: Int,
    onDelay: (Int) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            Text(stringResource(R.string.delay_title), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.delay_text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(10, 15, 20, 30, 45, 60).forEach { m ->
                    FilterChip(
                        selected = false,
                        onClick = { onDelay(m) },
                        label = { Text("+" + durationLabel(context, m)) },
                        shape = RoundedCornerShape(12.dp),
                    )
                }
            }
            if (currentDelay > 0) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.delay_current, durationLabel(context, currentDelay)),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onReset) { Text(stringResource(R.string.delay_reset)) }
                }
            }
        }
    }
}
