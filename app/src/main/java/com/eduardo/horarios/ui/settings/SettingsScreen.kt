@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.eduardo.horarios.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eduardo.horarios.HorariosApp
import com.eduardo.horarios.BuildConfig
import com.eduardo.horarios.alarm.WeeklySummary
import androidx.compose.material.icons.rounded.Lock
import com.eduardo.horarios.pro.Paywall
import com.eduardo.horarios.pro.PaywallReason
import com.eduardo.horarios.pro.Pro
import com.eduardo.horarios.pro.ProBilling
import com.eduardo.horarios.pro.ProRules
import com.eduardo.horarios.ui.pro.openManageSubscription
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.material3.AlertDialog
import com.eduardo.horarios.data.AutoBackup
import com.eduardo.horarios.data.AutoBackupFiles
import com.eduardo.horarios.longDate
import java.io.File
import java.time.LocalDate
import com.eduardo.horarios.data.IcsExporter
import androidx.compose.ui.platform.testTag
import androidx.compose.material.icons.rounded.Build
import com.eduardo.horarios.R
import com.eduardo.horarios.alarm.Notifications
import com.eduardo.horarios.data.SettingsStore
import com.eduardo.horarios.data.ThemeMode
import com.eduardo.horarios.ui.backup.BackupIO
import com.eduardo.horarios.ui.backup.ImportController
import com.eduardo.horarios.ui.components.SectionLabel
import com.eduardo.horarios.ui.theme.Accents
import com.eduardo.horarios.ui.theme.DefaultStatusBarIcons
import com.eduardo.horarios.ui.theme.LocalDarkTheme
import com.eduardo.horarios.update.UpdateManager
import com.eduardo.horarios.update.UpdateState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(onBack: (() -> Unit)?, onOpenNotifications: () -> Unit) {
    DefaultStatusBarIcons()
    val context = LocalContext.current
    val app = context.applicationContext as HorariosApp
    val scope = rememberCoroutineScope()

    val themeMode by app.settings.themeMode.collectAsStateWithLifecycle()
    val accent by app.settings.accent.collectAsStateWithLifecycle()
    var language by remember { mutableStateOf(app.settings.language) }
    val updateState by UpdateManager.state.collectAsStateWithLifecycle()
    val proState by Pro.state.collectAsStateWithLifecycle()
    val isPro = proState.active
    var alarmMode by remember { mutableStateOf(app.scheduler.alarmClockMode) }
    var startAlerts by remember { mutableStateOf(app.scheduler.startAlerts) }
    var weeklySummary by remember { mutableStateOf(WeeklySummary.isEnabled(context)) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            app.appScope.launch {
                val ok = try {
                    BackupIO.writeBackup(context, app.repository, uri)
                    true
                } catch (e: Exception) {
                    false
                }
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        context,
                        context.getString(if (ok) R.string.backup_saved else R.string.backup_error),
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) ImportController.pending.value = uri
    }

    val icsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/calendar")
    ) { uri ->
        if (uri != null) {
            app.appScope.launch {
                val ok = try {
                    val schedule = app.repository.getActiveSchedule()
                    val activities = app.repository.getActiveActivities()
                    if (schedule != null && activities.isNotEmpty()) {
                        val from = LocalDate.now()
                        val to = from.plusWeeks(4)
                        val fromEpoch = from.toEpochDay()
                        val toEpoch = to.toEpochDay()
                        val overrides = app.repository.getOverrides(fromEpoch, toEpoch)
                        val ics = IcsExporter.export(from, to, activities, overrides, schedule.title)
                        context.contentResolver.openOutputStream(uri)?.use { it.write(ics.toByteArray()) }
                        true
                    } else false
                } catch (_: Exception) { false }
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        context,
                        context.getString(if (ok) R.string.export_ics_saved else R.string.export_ics_error),
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ---------- Horarios Pro (solo en la versión de Google Play) ----------
            if (ProBilling.canPurchase) ProCard(isPro)

            // ---------- Apariencia ----------
            SectionLabel(stringResource(R.string.settings_appearance), Modifier.padding(top = 4.dp))
            SettingsCard {
                Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(4.dp)) {
                        ThemeSegment(stringResource(R.string.theme_system), Icons.Rounded.BrightnessAuto, themeMode == ThemeMode.SYSTEM, Modifier.weight(1f)) {
                            app.settings.setThemeMode(ThemeMode.SYSTEM)
                        }
                        ThemeSegment(stringResource(R.string.theme_light), Icons.Rounded.LightMode, themeMode == ThemeMode.LIGHT, Modifier.weight(1f)) {
                            app.settings.setThemeMode(ThemeMode.LIGHT)
                        }
                        ThemeSegment(stringResource(R.string.theme_dark), Icons.Rounded.DarkMode, themeMode == ThemeMode.DARK, Modifier.weight(1f)) {
                            app.settings.setThemeMode(ThemeMode.DARK)
                        }
                    }
                }
            }
            SettingsCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.settings_accent), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Text(
                        stringResource(Accents.getOrElse(if (isPro || ProRules.isAccentFree(accent)) accent else 0) { Accents[0] }.nameRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(12.dp))
                val dark = LocalDarkTheme.current
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Accents.forEachIndexed { index, a ->
                        // Sin Pro, solo los primeros colores
                        val accentLocked = !isPro && !ProRules.isAccentFree(index)
                        val selected = index == accent && !accentLocked
                        val c = if (dark) a.dark else a.light
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (selected) 3.dp else 0.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .clickable {
                                    if (accentLocked) Paywall.show(PaywallReason.COLORS) else app.settings.setAccent(index)
                                }
                                .testTag("accent_$index"),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (accentLocked) {
                                Icon(
                                    Icons.Rounded.Lock,
                                    contentDescription = stringResource(R.string.locked),
                                    tint = if (dark) Color.Black else Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            } else if (selected) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = stringResource(a.nameRes),
                                    tint = if (dark) Color.Black else Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            // ---------- Idioma ----------
            SectionLabel(stringResource(R.string.settings_language), Modifier.padding(top = 8.dp))
            SettingsCard(padding = 4) {
                SettingsStore.LANGUAGES.forEach { tag ->
                    val label = when (tag) {
                        "es" -> "Español"
                        "en" -> "English"
                        else -> stringResource(R.string.language_system)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                if (language != tag) {
                                    language = tag
                                    app.settings.setLanguage(tag)
                                    Notifications.createChannel(context.applicationContext)
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = language == tag, onClick = null)
                        Spacer(Modifier.width(8.dp))
                        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 12.dp))
                    }
                }
            }

            // ---------- Copia de seguridad ----------
            SectionLabel(stringResource(R.string.settings_backup), Modifier.padding(top = 8.dp))
            SettingsCard {
                Text(stringResource(R.string.backup_title), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(R.string.backup_text),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { exportLauncher.launch(BackupIO.backupFileName()) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.backup_export)) }
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("*/*")) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.backup_import)) }
                }
            }

            AutoBackupSection(isPro)

            // ---------- Exportar a calendario (.ics) — solo Pro ----------
            SectionLabel(stringResource(R.string.export_ics_title), Modifier.padding(top = 8.dp))
            SettingsCard {
                Text(stringResource(R.string.export_ics_title), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(R.string.export_ics_text),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        if (isPro) {
                            icsLauncher.launch("horaria.ics")
                        } else {
                            Paywall.show(PaywallReason.GENERAL)
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(if (isPro) R.string.export_ics_button else R.string.export_ics_pro))
                }
            }

            // ---------- Avisos (lo que usa todo el mundo) ----------
            SectionLabel(stringResource(R.string.notifications_title), Modifier.padding(top = 8.dp))
            ToggleCard(
                title = stringResource(R.string.diag_start_alerts),
                text = stringResource(R.string.diag_start_alerts_text),
                checked = startAlerts,
                onChange = {
                    app.scheduler.startAlerts = it
                    startAlerts = it
                    scope.launch { app.scheduler.rescheduleAll() }
                },
            )
            ToggleCard(
                title = stringResource(R.string.diag_alarm_mode),
                text = stringResource(R.string.diag_alarm_mode_text),
                checked = alarmMode,
                onChange = {
                    app.scheduler.alarmClockMode = it
                    alarmMode = it
                    scope.launch { app.scheduler.rescheduleAll() }
                },
            )
            ToggleCard(
                title = stringResource(R.string.weekly_summary_title),
                text = stringResource(R.string.weekly_summary_text),
                checked = weeklySummary,
                onChange = {
                    WeeklySummary.setEnabled(context, it)
                    weeklySummary = it
                },
                modifier = Modifier.testTag("toggle_weekly_summary"),
            )

            // ---------- Acerca de ----------
            SectionLabel(stringResource(R.string.settings_about), Modifier.padding(top = 8.dp))
            SettingsCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.app_version, UpdateManager.currentVersion(context)),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        if (BuildConfig.SELF_UPDATE) Text(
                            when (val u = updateState) {
                                UpdateState.Checking -> stringResource(R.string.update_checking)
                                UpdateState.UpToDate -> stringResource(R.string.update_up_to_date)
                                is UpdateState.Available -> stringResource(R.string.update_available_home, u.info.versionName)
                                is UpdateState.Downloading -> stringResource(R.string.update_downloading_pct, (u.progress * 100).toInt())
                                is UpdateState.ReadyToInstall -> stringResource(R.string.update_ready_title, u.info.versionName)
                                is UpdateState.Error -> stringResource(u.messageRes)
                                UpdateState.Idle -> stringResource(R.string.update_from_github)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (BuildConfig.SELF_UPDATE) TextButton(onClick = {
                        scope.launch { UpdateManager.check(context.applicationContext, silent = false) }
                    }) { Text(stringResource(R.string.update_check)) }
                }
            }
            // ---------- Avanzado: diagnóstico técnico ----------
            SectionLabel(stringResource(R.string.settings_advanced), Modifier.padding(top = 8.dp))
            Surface(
                onClick = onOpenNotifications,
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("open_diagnostics"),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Build, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.diag_entry_title), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(R.string.settings_notifications_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SettingsCard(padding: Int = 16, content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(padding.dp)) { content() }
    }
}

@Composable
private fun ThemeSegment(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        label = "themeSegment",
    )
    val fg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = fg)
    }
}

/** Copia automática diaria: activar, carpeta extra opcional y restaurar una de las últimas. */
@Composable
private fun AutoBackupSection(isPro: Boolean) {
    val context = LocalContext.current
    val app = context.applicationContext as HorariosApp
    var enabled by remember { mutableStateOf(AutoBackup.isEnabled(context)) }
    var folder by remember { mutableStateOf(AutoBackup.folder(context)) }
    var folderError by remember { mutableStateOf(AutoBackup.folderError(context)) }
    var copies by remember { mutableStateOf(AutoBackup.list(context)) }
    var choosing by remember { mutableStateOf(false) }
    var restoring by remember { mutableStateOf<File?>(null) }

    fun refresh() {
        copies = AutoBackup.list(context)
        folderError = AutoBackup.folderError(context)
    }

    fun backupNow(force: Boolean) {
        app.appScope.launch {
            runCatching { AutoBackup.runIfDue(context, app.repository, force = force) }
            withContext(Dispatchers.Main) { refresh() }
        }
    }

    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            AutoBackup.setFolder(context, uri)
            folder = uri
            backupNow(force = true)
        }
    }

    ToggleCard(
        title = stringResource(R.string.auto_backup_title),
        text = stringResource(R.string.auto_backup_text, AutoBackupFiles.KEEP),
        checked = enabled,
        onChange = {
            AutoBackup.setEnabled(context, it)
            enabled = it
            if (it) backupNow(force = false)
        },
        modifier = Modifier.testTag("toggle_auto_backup"),
    )
    if (enabled) {
        SettingsCard {
            Text(stringResource(R.string.auto_backup_folder_title), style = MaterialTheme.typography.titleSmall)
            Text(
                folder?.let { stringResource(R.string.auto_backup_folder_set, folderLabel(it), AutoBackup.FOLDER_FILE) }
                    ?: stringResource(R.string.auto_backup_folder_none),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("auto_backup_folder"),
            )
            if (folder == null) {
                Text(
                    stringResource(R.string.auto_backup_folder_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 6.dp).testTag("auto_backup_folder_hint"),
                )
            }
            if (folder != null && !isPro) {
                Text(
                    stringResource(R.string.auto_backup_folder_paused),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("auto_backup_folder_paused"),
                )
            }
            if (folder != null && folderError) {
                Text(
                    stringResource(R.string.auto_backup_folder_error),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        // Guardar en una carpeta (Drive…) es de Pro
                        if (isPro) folderLauncher.launch(null) else Paywall.show(PaywallReason.BACKUP_FOLDER)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        stringResource(if (folder == null) R.string.auto_backup_folder_pick else R.string.auto_backup_folder_change) +
                            if (isPro) "" else " 🔒",
                    )
                }
                if (folder != null) {
                    TextButton(onClick = {
                        AutoBackup.setFolder(context, null)
                        folder = null
                    }) { Text(stringResource(R.string.auto_backup_folder_remove)) }
                }
            }
        }
    }
    Surface(
        onClick = {
            refresh()
            choosing = true
        },
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("restore_auto"),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.auto_backup_restore), style = MaterialTheme.typography.titleSmall)
                Text(
                    copies.firstOrNull()?.let { f ->
                        stringResource(R.string.auto_backup_last, backupDateLabel(context, f))
                    } ?: stringResource(R.string.auto_backup_none_yet),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
        }
    }

    if (choosing) {
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text(stringResource(R.string.auto_backup_restore)) },
            text = {
                if (copies.isEmpty()) {
                    Text(stringResource(R.string.auto_backup_none_yet))
                } else {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        copies.forEachIndexed { i, f ->
                            Surface(
                                onClick = {
                                    choosing = false
                                    restoring = f
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = Color.Transparent,
                                modifier = Modifier.fillMaxWidth().testTag("auto_copy_$i"),
                            ) {
                                Text(
                                    backupDateLabel(context, f),
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosing = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    restoring?.let { f ->
        AlertDialog(
            onDismissRequest = { restoring = null },
            title = { Text(stringResource(R.string.auto_backup_restore_title, backupDateLabel(context, f))) },
            text = { Text(stringResource(R.string.auto_backup_restore_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        restoring = null
                        app.appScope.launch {
                            val ok = runCatching { app.repository.import(AutoBackup.read(f), replace = true) }.isSuccess
                            withContext(Dispatchers.Main) {
                                Toast.makeText(
                                    context,
                                    context.getString(if (ok) R.string.auto_backup_restored else R.string.import_invalid_title),
                                    Toast.LENGTH_LONG,
                                ).show()
                            }
                        }
                    },
                    modifier = Modifier.testTag("confirm_restore"),
                ) { Text(stringResource(R.string.auto_backup_restore_button), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { restoring = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** «Hoy», «Ayer» o la fecha larga de una copia automática. */
private fun backupDateLabel(context: Context, file: File): String {
    val date = AutoBackupFiles.dateOf(file.name) ?: return file.name
    val today = LocalDate.now()
    return when (date) {
        today -> context.getString(R.string.today)
        today.minusDays(1) -> context.getString(R.string.yesterday)
        else -> longDate(context, date)
    }
}

/** Nombre corto de la carpeta elegida («Download», «Drive/Horarios»…). */
private fun folderLabel(uri: Uri): String =
    runCatching { DocumentsContract.getTreeDocumentId(uri).substringAfter(':').ifBlank { "/" } }.getOrDefault(uri.lastPathSegment ?: "")

/** Tarjeta de Horarios Pro en Ajustes: estado y botón para suscribirse o gestionar la suscripción. */
@Composable
private fun ProCard(isPro: Boolean) {
    val context = LocalContext.current
    Surface(
        onClick = { if (isPro) openManageSubscription(context) else Paywall.show(PaywallReason.GENERAL) },
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth().testTag("pro_card"),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("✨", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(if (isPro) R.string.pro_active_title else R.string.pro_card_title),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    stringResource(if (isPro) R.string.pro_active_text else R.string.pro_card_text),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
        }
    }
}
