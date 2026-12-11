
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
}
