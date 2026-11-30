package com.eduardo.horarios.ui.home

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.core.content.FileProvider
import com.eduardo.horarios.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Comparte el WeekGrid como imagen PNG.
 * Se usa junto con [rememberGraphicsLayer] en WeekScreen para capturar la cuadrícula.
 */
object ShareSchedule {

    suspend fun share(
        context: Context,
        graphicsLayer: GraphicsLayer,
        scheduleName: String,
        scheduleEmoji: String,
    ) {
        val file = withContext(Dispatchers.IO) {
            saveCapture(context, graphicsLayer)
        } ?: run {
            Toast.makeText(context, R.string.share_error, Toast.LENGTH_SHORT).show()
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "$scheduleEmoji $scheduleName")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.share_schedule)))
    }

    private suspend fun saveCapture(context: Context, graphicsLayer: GraphicsLayer): File? = runCatching {
        val bitmap = graphicsLayer.toImageBitmap().asAndroidBitmap()
        val dir = File(context.cacheDir, "shared")
        dir.mkdirs()
        val file = File(dir, "horario.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 90, it) }
        file
    }.getOrNull()
}
