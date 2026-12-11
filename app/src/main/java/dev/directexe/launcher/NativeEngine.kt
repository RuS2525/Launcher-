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

    private external fun nativeTranslateX64(code: ByteArray): IntArray?

    private external fun nativeTranslateAndRunX64(code: ByteArray): String

    fun getStatus(): String {
        if (!libraryLoaded) return "Нативная библиотека не загружена"

        return try {
            nativeGetEngineStatus()
        } catch (e: UnsatisfiedLinkError) {
            "Ошибка связи с C++: ${e.message}"
        } catch (e: Exception) {
            "Ошибка движка: ${e.message}"
        }
    }

    fun runArm64Test(): String {
        if (!libraryLoaded) return "Нативная библиотека не загружена"

        return try {
            nativeRunArm64Test()
        } catch (e: UnsatisfiedLinkError) {
            "Ошибка связи с ARM64: ${e.message}"
        } catch (e: Exception) {
            "Ошибка исполнения: ${e.message}"
        }
    }

    fun translateX64(code: ByteArray): Result<IntArray> {
        if (!libraryLoaded) {
            return Result.failure(IllegalStateException("Нативная библиотека не загружена"))
        }
        if (code.isEmpty()) {
            return Result.failure(IllegalArgumentException("Входной код пустой"))
        }
        if (code.size > 1024 * 1024) {
            return Result.failure(IllegalArgumentException("Размер кода превышает 1 МБ"))
        }

        return try {
            val translated = nativeTranslateX64(code)
            if (translated == null || translated.isEmpty()) {
                Result.failure(IllegalArgumentException("Rust JIT не смог перевести инструкции"))
            } else {
                Result.success(translated)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun runJitArithmeticTest(): String {
        if (!libraryLoaded) return "Нативная библиотека не загружена"

        // x86-64: mov eax, 42; add eax, 8; ret
        val testCode = byteArrayOf(
            0xB8.toByte(), 0x2A, 0x00, 0x00, 0x00,
            0x05, 0x08, 0x00, 0x00, 0x00,
            0xC3.toByte()
        )

        return try {
            nativeTranslateAndRunX64(testCode)
        } catch (e: UnsatisfiedLinkError) {
            "Ошибка связи с JNI: ${e.message}"
        } catch (e: Exception) {
            "Ошибка JIT: ${e.message}"
        }
    }
}
