
package dev.directexe.launcher

import android.app.ActivityManager
import android.content.Context
import android.os.Build

data class DeviceInfo(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val sdkVersion: Int,
    val cpuArchitecture: List<String>,
    val cpuCores: Int,
    val totalRamGb: Double
)

object DeviceAnalyzer {

    fun analyze(context: Context): DeviceInfo {
        val activityManager =
            context.getSystemService(
                Context.ACTIVITY_SERVICE
            ) as ActivityManager

        val memoryInfo =
            ActivityManager.MemoryInfo()

        activityManager.getMemoryInfo(memoryInfo)

        val ramGb =
            memoryInfo.totalMem / (1024.0 * 1024.0 * 1024.0)

        return DeviceInfo(
            manufacturer = Build.MANUFACTURER,
            model = Build.MODEL,
            androidVersion = Build.VERSION.RELEASE,
            sdkVersion = Build.VERSION.SDK_INT,
            cpuArchitecture = Build.SUPPORTED_ABIS.toList(),
            cpuCores = Runtime.getRuntime().availableProcessors(),
            totalRamGb = ramGb
        )
    }
}
