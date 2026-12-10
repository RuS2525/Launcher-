
package dev.directexe.launcher

object NativeEngine {

    init {
        System.loadLibrary("directexe")
    }

    external fun nativeGetEngineStatus(): String

    fun getStatus(): String {
        return try {
            nativeGetEngineStatus()
        } catch (e: Exception) {
            "Ошибка нативного движка: ${e.message}"
        } catch (e: UnsatisfiedLinkError) {
            "Нативная библиотека не найдена: ${e.message}"
        }
    }
}
