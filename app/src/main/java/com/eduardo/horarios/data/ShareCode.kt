package com.eduardo.horarios.data

import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.DataFormatException
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * Texto del QR de «Compartir horario»: `horaria://` + JSON comprimido (deflate) en base64 URL-safe.
 * Sin Android: se prueba con JUnit.
 */
object ShareCode {
    const val SCHEME = "horaria"
    const val PREFIX = "$SCHEME://"

    /** Lo mismo que se admite al abrir un archivo: un QR no puede descomprimir a más. */
    private const val MAX_BYTES = 2 * 1024 * 1024

    fun encode(json: String): String =
        PREFIX + Base64.getUrlEncoder().encodeToString(deflate(json.toByteArray(Charsets.UTF_8)))

    /** JSON que lleva el código. Si no es un código de Horaria o está roto, [InvalidFileException]. */
    fun decode(code: String): String {
        val text = code.trim()
        if (!text.startsWith(PREFIX, ignoreCase = true)) throw InvalidFileException()
        val compressed = try {
            Base64.getUrlDecoder().decode(text.substring(PREFIX.length))
        } catch (e: IllegalArgumentException) {
            throw InvalidFileException()
        }
        return inflate(compressed).toString(Charsets.UTF_8)
    }

    private fun deflate(data: ByteArray): ByteArray {
        val deflater = Deflater(Deflater.BEST_COMPRESSION)
        deflater.setInput(data)
        deflater.finish()
        val out = ByteArrayOutputStream(data.size)
        val buf = ByteArray(1024)
        while (!deflater.finished()) {
            val count = deflater.deflate(buf)
            out.write(buf, 0, count)
        }
        deflater.end()
        return out.toByteArray()
    }

    private fun inflate(data: ByteArray): ByteArray {
        val inflater = Inflater()
        try {
            inflater.setInput(data)
            val out = ByteArrayOutputStream()
            val buf = ByteArray(1024)
            while (!inflater.finished()) {
                val count = inflater.inflate(buf)
                // Sin avanzar: datos cortados o que piden un diccionario
                if (count == 0 && (inflater.needsInput() || inflater.needsDictionary())) throw InvalidFileException()
                out.write(buf, 0, count)
                if (out.size() > MAX_BYTES) throw InvalidFileException()
            }
            return out.toByteArray()
        } catch (e: DataFormatException) {
            throw InvalidFileException()
        } finally {
            inflater.end()
        }
    }
}
