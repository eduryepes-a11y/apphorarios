package com.eduardo.horarios.ui.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.eduardo.horarios.R
import com.eduardo.horarios.data.BackupFormat
import com.eduardo.horarios.data.HorariosFile
import com.eduardo.horarios.data.HorariosRepository
import com.eduardo.horarios.data.IcsImporter
import com.eduardo.horarios.data.ScheduleExport
import com.eduardo.horarios.data.localized
import com.eduardo.horarios.data.InvalidFileException
import com.eduardo.horarios.data.ScheduleEntity
import com.eduardo.horarios.data.ShareCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

/** Archivo pendiente de importar (abierto desde WhatsApp, Archivos…, elegido en la app o un QR `horaria://`). */
object ImportController {
    val pending = MutableStateFlow<Uri?>(null)
}

object BackupIO {
    private const val MAX_BYTES = 2 * 1024 * 1024

    fun backupFileName(): String = "horarios-backup-${LocalDate.now()}.json"

    /** Guarda una copia completa en el archivo que ha elegido el usuario. */
    suspend fun writeBackup(context: Context, repo: HorariosRepository, uri: Uri) = withContext(Dispatchers.IO) {
        val json = BackupFormat.toJson(HorariosFile.KIND_BACKUP, repo.exportAll())
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            ?: throw IllegalStateException("No output stream")
    }

    suspend fun readFile(context: Context, uri: Uri): HorariosFile = withContext(Dispatchers.IO) {
        // QR de «Compartir horario»: el horario va en el propio enlace
        if (uri.scheme.equals(ShareCode.SCHEME, ignoreCase = true)) {
            return@withContext BackupFormat.parse(ShareCode.decode(uri.toString()))
        }
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val data = input.readBytes()
            if (data.size > MAX_BYTES) throw InvalidFileException()
            data
        } ?: throw InvalidFileException()
        val text = bytes.toString(Charsets.UTF_8)
        if (text.trimStart('\uFEFF', ' ', '\r', '\n').startsWith("BEGIN:VCALENDAR", ignoreCase = true)) {
            // Calendario .ics: un horario nuevo con sus eventos
            val ics = IcsImporter.parse(text, LocalDate.now())
            val schedule = ScheduleExport(
                name = ics.calendarName ?: context.localized().getString(R.string.calendar_default_name),
                emoji = "📅",
                colorIndex = 0,
                isActive = false,
                activities = ics.activities,
            )
            return@withContext HorariosFile(HorariosFile.KIND_CALENDAR, listOf(schedule), skipped = ics.skipped)
        }
        BackupFormat.parse(text)
    }

    /** Abre el menú de compartir de Android con el horario como archivo .json. */
    suspend fun shareSchedule(context: Context, repo: HorariosRepository, schedule: ScheduleEntity) {
        val uri = withContext(Dispatchers.IO) {
            val export = repo.exportSchedule(schedule, withDone = false)
            val json = BackupFormat.toJson(HorariosFile.KIND_SCHEDULE, listOf(export))
            val dir = File(context.cacheDir, "shared").apply { mkdirs() }
            val safeName = schedule.name.filter { it.isLetterOrDigit() || it == ' ' || it == '-' }.trim().ifEmpty { "horario" }
            val file = File(dir, "$safeName.json")
            file.writeText(json, Charsets.UTF_8)
            FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, context.getString(R.string.share_text, "${schedule.emoji} ${schedule.name}"))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, context.getString(R.string.share_title))
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }
}
