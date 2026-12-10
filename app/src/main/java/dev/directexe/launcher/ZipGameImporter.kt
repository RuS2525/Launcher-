
package dev.directexe.launcher

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.zip.ZipInputStream

data class ZipImportResult(
    val success: Boolean,
    val gameDirectory: File? = null,
    val exeFiles: List<File> = emptyList(),
    val error: String? = null
)

object ZipGameImporter {

    private const val MAX_ENTRIES = 20000
    private const val MAX_TOTAL_SIZE = 4L * 1024 * 1024 * 1024

    fun importZip(
        context: Context,
        uri: Uri
    ): ZipImportResult {

        val gameId = "game_${System.currentTimeMillis()}"
        val destination = File(
            context.filesDir,
            "games/$gameId"
        )

        return try {
            if (!destination.mkdirs()) {
                if (!destination.isDirectory) {
                    return failure("Не удалось создать папку игры")
                }
            }

            val canonicalRoot = destination.canonicalFile
            var totalBytes = 0L
            var entryCount = 0

            val input = context.contentResolver.openInputStream(uri)
                ?: return failure("Не удалось открыть ZIP-архив")

            input.use { source ->
                ZipInputStream(source).use { zip ->

                    val buffer = ByteArray(8192)
                    var entry = zip.nextEntry

                    while (entry != null) {
                        entryCount++

                        if (entryCount > MAX_ENTRIES) {
                            throw IllegalStateException(
                                "Слишком много файлов в архиве"
                            )
                        }

                        val outputFile = File(
                            destination,
                            entry.name
                        ).canonicalFile

                        if (!outputFile.toPath().startsWith(
                                canonicalRoot.toPath()
                            )) {
                            throw SecurityException(
                                "Архив содержит недопустимый путь"
                            )
                        }

                        if (entry.isDirectory) {
                            if (!outputFile.exists() &&
                                !outputFile.mkdirs()
                            ) {
                                throw IllegalStateException(
                                    "Не удалось создать папку"
                                )
                            }
                        } else {
                            outputFile.parentFile?.let { parent ->
                                if (!parent.exists() && !parent.mkdirs()) {
                                    throw IllegalStateException(
                                        "Не удалось создать папку файла"
                                    )
                                }
                            }

                            outputFile.outputStream().use { output ->
                                while (true) {
                                    val count = zip.read(buffer)

                                    if (count == -1) break

                                    totalBytes += count

                                    if (totalBytes > MAX_TOTAL_SIZE) {
                                        throw IllegalStateException(
                                            "Архив слишком большой"
                                        )
                                    }

                                    output.write(buffer, 0, count)
                                }
                            }
                        }

                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            }

            val exeFiles = destination.walkTopDown()
                .filter { it.isFile }
                .filter { it.extension.equals("exe", true) }
                .toList()

            ZipImportResult(
                success = true,
                gameDirectory = destination,
                exeFiles = exeFiles
            )

        } catch (e: Exception) {
            destination.deleteRecursively()
            failure(
                e.message ?: "Ошибка распаковки ZIP"
            )
        }
    }

    private fun failure(message: String): ZipImportResult {
        return ZipImportResult(
            success = false,
            error = message
        )
    }
}
