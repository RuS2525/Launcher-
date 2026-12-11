
package dev.directexe.launcher

import android.content.Context
import java.io.File

enum class RuntimeStatus {
    NOT_INSTALLED,
    READY,
    ERROR
}

data class RuntimeInfo(
    val status: RuntimeStatus,
    val message: String,
    val runtimeDirectory: String
)

object RuntimeManager {

    fun checkRuntime(context: Context): RuntimeInfo {
        return try {
            val runtimeDirectory = File(context.filesDir, "runtime")
            val wineDirectory = File(runtimeDirectory, "wine")
            val box64Directory = File(runtimeDirectory, "box64")

            if (!wineDirectory.exists()) {
                wineDirectory.mkdirs()
            }

            if (!box64Directory.exists()) {
                box64Directory.mkdirs()
            }

            val wineBinary = File(wineDirectory, "bin/wine")
            val box64Binary = File(box64Directory, "box64")

            val installed =
                wineBinary.isFile && box64Binary.isFile

            RuntimeInfo(
                status = if (installed) {
                    RuntimeStatus.READY
                } else {
                    RuntimeStatus.NOT_INSTALLED
                },
                message = if (installed) {
                    "Wine и Box64 найдены"
                } else {
                    "Локальный Windows-движок ещё не установлен"
                },
                runtimeDirectory = runtimeDirectory.absolutePath
            )
        } catch (e: Exception) {
            RuntimeInfo(
                status = RuntimeStatus.ERROR,
                message = e.message ?: "Ошибка проверки движка",
                runtimeDirectory = ""
            )
        }
    }
}
