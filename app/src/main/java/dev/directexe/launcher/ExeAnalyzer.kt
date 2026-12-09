
package dev.directexe.launcher

import android.content.Context
import android.net.Uri
import java.io.DataInputStream
import java.io.InputStream

enum class ExeArchitecture {
    X86,
    X64,
    ARM64,
    UNKNOWN
}

data class ExeInfo(
    val isValidExe: Boolean,
    val architecture: ExeArchitecture,
    val description: String,
    val error: String? = null
)

object ExeAnalyzer {

    fun analyze(context: Context, uri: Uri): ExeInfo {
        return try {
            val stream = context.contentResolver
                .openInputStream(uri)
                ?: return failed("Не удалось открыть файл")

            stream.use {
                readExeHeader(it)
            }
        } catch (e: Exception) {
            failed(e.message ?: "Ошибка чтения EXE")
        }
    }

    private fun readExeHeader(input: InputStream): ExeInfo {
        val data = DataInputStream(input)

        val dosHeader = ByteArray(64)
        data.readFully(dosHeader)

        // Проверяем сигнатуру MZ
        if (dosHeader[0] != 0x4D.toByte() ||
            dosHeader[1] != 0x5A.toByte()
        ) {
            return failed("Это не Windows EXE: отсутствует MZ")
        }

        // Смещение PE-заголовка
        val peOffset =
            (dosHeader[60].toInt() and 0xFF) or
            ((dosHeader[61].toInt() and 0xFF) shl 8) or
            ((dosHeader[62].toInt() and 0xFF) shl 16) or
            ((dosHeader[63].toInt() and 0xFF) shl 24)

        if (peOffset < 64 || peOffset > 16 * 1024 * 1024) {
            return failed("Некорректный PE-заголовок")
        }

        skipFully(data, (peOffset - 64).toLong())

        val peSignature = ByteArray(4)
        data.readFully(peSignature)

        if (
            peSignature[0] != 0x50.toByte() ||
            peSignature[1] != 0x45.toByte() ||
            peSignature[2] != 0.toByte() ||
            peSignature[3] != 0.toByte()
        ) {
            return failed("Повреждённый PE-заголовок")
        }

        // Читаем архитектуру процессора
        val machineBytes = ByteArray(2)
        data.readFully(machineBytes)

        val machine =
            (machineBytes[0].toInt() and 0xFF) or
            ((machineBytes[1].toInt() and 0xFF) shl 8)

        return when (machine) {
            0x014C -> ExeInfo(
                true,
                ExeArchitecture.X86,
                "Windows x86 (32-bit)"
            )

            0x8664 -> ExeInfo(
                true,
                ExeArchitecture.X64,
                "Windows x64 (64-bit)"
            )

            0xAA64 -> ExeInfo(
                true,
                ExeArchitecture.ARM64,
                "Windows ARM64"
            )

            else -> ExeInfo(
                true,
                ExeArchitecture.UNKNOWN,
                "Неизвестная архитектура: 0x${machine.toString(16)}"
            )
        }
    }

    private fun skipFully(
        input: DataInputStream,
        count: Long
    ) {
        var remaining = count

        while (remaining > 0) {
            val skipped = input.skip(remaining)

            if (skipped <= 0) {
                if (input.read() == -1) {
                    throw IllegalStateException(
                        "Файл неожиданно закончился"
                    )
                }
                remaining--
            } else {
                remaining -= skipped
            }
        }
    }

    private fun failed(message: String) = ExeInfo(
        isValidExe = false,
        architecture = ExeArchitecture.UNKNOWN,
        description = "Неизвестный формат",
        error = message
    )
}
