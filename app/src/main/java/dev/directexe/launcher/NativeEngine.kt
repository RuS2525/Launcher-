
package dev.directexe.launcher

object NativeEngine {

    private val libraryLoaded: Boolean = try {
        System.loadLibrary("directexe")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    } catch (_: Exception) {
        false
    }

    external fun nativeGetEngineStatus(): String

    external fun nativeRunArm64Test(): String

    // JNI-функция перевода x86-64 в ARM64.
    private external fun nativeTranslateX64(
        code: ByteArray
    ): IntArray?

    fun getStatus(): String {
        if (!libraryLoaded) {
            return "Нативная библиотека не загружена"
        }

        return try {
            nativeGetEngineStatus()
        } catch (e: UnsatisfiedLinkError) {
            "Ошибка связи с C++: ${e.message}"
        } catch (e: Exception) {
            "Ошибка движка: ${e.message}"
        }
    }

    fun runArm64Test(): String {
        if (!libraryLoaded) {
            return "Нативная библиотека не загружена"
        }

        return try {
            nativeRunArm64Test()
        } catch (e: UnsatisfiedLinkError) {
            "Ошибка связи с ARM64: ${e.message}"
        } catch (e: Exception) {
            "Ошибка исполнения: ${e.message}"
        }
    }

    // Переводит поддерживаемые x86-64 инструкции в ARM64.
    fun translateX64(code: ByteArray): Result<IntArray> {
        if (!libraryLoaded) {
            return Result.failure(
                IllegalStateException(
                    "Нативная библиотека не загружена"
                )
            )
        }

        if (code.isEmpty()) {
            return Result.failure(
                IllegalArgumentException(
                    "Входной код пустой"
                )
            )
        }

        if (code.size > 1024 * 1024) {
            return Result.failure(
                IllegalArgumentException(
                    "Размер кода превышает 1 МБ"
                )
            )
        }

        return try {
            val translated = nativeTranslateX64(code)

            if (translated == null) {
                Result.failure(
                    IllegalArgumentException(
                        "Rust JIT не смог перевести инструкции"
                    )
                )
            } else if (translated.isEmpty()) {
                Result.failure(
                    IllegalArgumentException(
                        "Rust JIT вернул пустой результат"
                    )
                )
            } else {
                Result.success(translated)
            }
        } catch (e: UnsatisfiedLinkError) {
            Result.failure(
                IllegalStateException(
                    "Ошибка связи с JNI: ${e.message}"
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
