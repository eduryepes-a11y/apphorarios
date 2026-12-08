@file:OptIn(ExperimentalComposeUiApi::class)

package com.eduardo.horarios.ui.backup

import androidx.compose.ui.ExperimentalComposeUiApi
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Checkbox
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.eduardo.horarios.HorariosApp
import com.eduardo.horarios.R
import com.eduardo.horarios.data.HorariosFile
import com.eduardo.horarios.data.durationOf
import com.eduardo.horarios.daysSummary
import com.eduardo.horarios.hm
import com.eduardo.horarios.hmEnd
import com.eduardo.horarios.shortDay
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Muestra el diálogo de importar cuando llega un archivo de Horarios. */
@Composable
fun ImportHandler() {
    val context = LocalContext.current
    val app = context.applicationContext as HorariosApp
    val pendingUri by ImportController.pending.collectAsState()
    var file by remember { mutableStateOf<HorariosFile?>(null) }
    var invalid by remember { mutableStateOf(false) }

    LaunchedEffect(pendingUri) {
        val uri = pendingUri ?: return@LaunchedEffect
        try {
            file = BackupIO.readFile(context, uri)
        } catch (e: Exception) {
            invalid = true
        }
        ImportController.pending.value = null
    }

    fun doImport(f: HorariosFile, replace: Boolean) {
        file = null
        app.appScope.launch {
            val n = app.repository.import(f, replace)
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    context,
                    context.resources.getQuantityString(R.plurals.import_done, n, n),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    file?.let { f ->
        if (f.isCalendar) {
            CalendarImportDialog(
                file = f,
                onImport = { chosen -> doImport(chosen, replace = false) },
                onDismiss = { file = null },
            )
        } else if (f.isBackup) {
            AlertDialog(
                onDismissRequest = { file = null },
                title = { Text(stringResource(R.string.import_backup_title)) },
                text = {
                    Text(
                        pluralStringResource(R.plurals.import_backup_text, f.schedules.size, f.schedules.size)
                    )
                },
                confirmButton = {
                    Row {
                        TextButton(onClick = { doImport(f, replace = false) }) { Text(stringResource(R.string.import_add)) }
                        TextButton(onClick = { doImport(f, replace = true) }) {
                            Text(stringResource(R.string.import_replace), color = MaterialTheme.colorScheme.error)
                        }
                    }
                },
                dismissButton = { TextButton(onClick = { file = null }) { Text(stringResource(R.string.cancel)) } },
            )
        } else {
            val s = f.schedules.first()
            AlertDialog(
                onDismissRequest = { file = null },
                title = { Text(stringResource(R.string.import_schedule_title, "${s.emoji} ${s.name}")) },
                text = {
                    Text(pluralStringResource(R.plurals.import_schedule_text, s.activities.size, s.activities.size))
                },
                confirmButton = {
                    TextButton(onClick = { doImport(f, replace = false) }) { Text(stringResource(R.string.import_button)) }
                },
                dismissButton = { TextButton(onClick = { file = null }) { Text(stringResource(R.string.cancel)) } },
            )
        }
    }

    if (invalid) {
        AlertDialog(
            onDismissRequest = { invalid = false },
            title = { Text(stringResource(R.string.import_invalid_title)) },
            text = { Text(stringResource(R.string.import_invalid_text)) },
            confirmButton = { TextButton(onClick = { invalid = false }) { Text(stringResource(R.string.ok)) } },
        )
    }
}

/** Calendario .ics: elegir qué eventos pasan a ser actividades de un horario nuevo. */
@Composable
private fun CalendarImportDialog(
    file: HorariosFile,
    onImport: (HorariosFile) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val s = file.schedules.first()
    var selected by remember(file) { mutableStateOf(s.activities.indices.toSet()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.import_schedule_title, "${s.emoji} ${s.name}")) },
        text = {
            Column {
                if (s.activities.isEmpty()) {
                    Text(stringResource(R.string.import_calendar_empty))
                } else {
                    Text(stringResource(R.string.import_calendar_text))
                }
                if (file.skipped > 0) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        pluralStringResource(R.plurals.import_calendar_skipped, file.skipped, file.skipped),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    itemsIndexed(s.activities) { i, a ->
                        val checked = i in selected
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selected = if (checked) selected - i else selected + i },
                        ) {
                            Checkbox(checked = checked, onCheckedChange = { selected = if (it) selected + i else selected - i })
                            Column {
                                Text(a.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    (a.onDate?.let { shortDay(context, LocalDate.ofEpochDay(it)) } ?: daysSummary(context, a.daysMask)) +
                                        " · ${hm(a.startMinute)} – ${hmEnd(a.startMinute + durationOf(a.startMinute, a.endMinute))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val chosen = s.activities.filterIndexed { i, _ -> i in selected }
                    onImport(file.copy(schedules = listOf(s.copy(activities = chosen))))
                },
                enabled = selected.isNotEmpty(),
            ) { Text(stringResource(R.string.import_button)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
