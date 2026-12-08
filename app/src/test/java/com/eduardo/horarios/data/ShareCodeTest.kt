package com.eduardo.horarios.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.Deflater

class ShareCodeTest {

    private val schedule = ScheduleExport(
        name = "Semana de clase",
        emoji = "🎒",
        colorIndex = 3,
        isActive = true,
        activities = listOf(
            ActivityExport("Matemáticas", "📐", "Aula 2, «llevar compás»", 0b0010101, 9 * 60, 10 * 60, 2, 10),
            ActivityExport("Pádel", "🎾", "", 0b0000001, 18 * 60, 19 * 60 + 30, 5, -1, weekParity = 2, weekCycle = 3),
            ActivityExport("Turno", "🏥", "", 0b1111111, 7 * 60, 15 * 60, 1, 0, rotStart = 20_000, rotOn = 4, rotOff = 4),
            ActivityExport("Dentista", "🦷", "", 0b0000100, 17 * 60, 18 * 60, 0, 60, onDate = 20_725, tracked = false),
            ActivityExport("Turno de noche", "🌙", "", 0b0000011, 22 * 60, 6 * 60, 4, 30),
            ActivityExport("Hasta medianoche", "🌃", "", 0b0010000, 22 * 60, 0, 6, 10),
        ),
    )

    @Test
    fun scheduleSurvivesTheRoundTrip() {
        val json = BackupFormat.toJson(HorariosFile.KIND_SCHEDULE, listOf(schedule))
        val code = ShareCode.encode(json)
        assertTrue(code.startsWith("horaria://"))
        assertEquals(json, ShareCode.decode(code))

        val file = BackupFormat.parse(ShareCode.decode(code))
        assertEquals(HorariosFile.KIND_SCHEDULE, file.kind)
        assertEquals(listOf(schedule), file.schedules)
    }

    @Test
    fun codeOnlyUsesCharactersThatFitInALink() {
        val code = ShareCode.encode(BackupFormat.toJson(HorariosFile.KIND_SCHEDULE, listOf(schedule)))
        assertTrue(code.removePrefix("horaria://").all { it.isLetterOrDigit() || it in "-_=" })
    }

    @Test
    fun schemeIsCaseInsensitiveAndSpacesAreIgnored() {
        val code = ShareCode.encode("{\"a\":1}")
        assertEquals("{\"a\":1}", ShareCode.decode("  HORARIA://" + code.removePrefix("horaria://") + "\n"))
    }

    @Test
    fun otherQrCodesAreRejected() {
        for (bad in listOf("", "https://example.com", "horaria://", "horaria://¡no es base64!", "horaria://aG9sYQ==")) {
            assertInvalid(bad)
        }
    }

    @Test
    fun cutCodeIsRejected() {
        val code = ShareCode.encode(BackupFormat.toJson(HorariosFile.KIND_SCHEDULE, listOf(schedule)))
        assertInvalid(code.dropLast(12))
    }

    @Test
    fun hugeContentIsRejected() {
        // 3 MB de espacios comprimen a unos pocos KB: no se descomprime entero
        val data = ByteArray(3 * 1024 * 1024) { ' '.code.toByte() }
        val deflater = Deflater(Deflater.BEST_COMPRESSION).apply { setInput(data); finish() }
        val out = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        while (!deflater.finished()) out.write(buf, 0, deflater.deflate(buf))
        deflater.end()
        assertInvalid("horaria://" + Base64.getUrlEncoder().encodeToString(out.toByteArray()))
    }

    private fun assertInvalid(code: String) {
        try {
            ShareCode.decode(code)
            throw AssertionError("Debería rechazar: $code")
        } catch (_: InvalidFileException) {
        }
    }
}
