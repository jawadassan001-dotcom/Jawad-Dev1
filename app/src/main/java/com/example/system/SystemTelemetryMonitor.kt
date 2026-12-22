package com.example.system

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import com.example.data.model.SystemTelemetry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.RandomAccessFile

class SystemTelemetryMonitor(private val context: Context) {

    private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private var prevRxBytes: Long = -1L
    private var prevTxBytes: Long = -1L
    private var prevSampleMs: Long = System.currentTimeMillis()
    private var prevCpuTotal: Long = 0L
    private var prevCpuIdle: Long = 0L
    private val history = ArrayDeque<Float>(16).apply {
        repeat(12) { addLast(14f + (it % 4) * 3f) }
    }

    fun observeTelemetry(intervalMs: Long = 1800L): Flow<SystemTelemetry> = flow {
        delay(250L)
        while (true) {
            emit(sample())
            delay(intervalMs)
        }
    }.flowOn(Dispatchers.IO)

    private fun sample(): SystemTelemetry {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)
        val ramTotalGb = (memInfo.totalMem.toDouble() / 1_073_741_824.0).toFloat().coerceAtLeast(1f)
        val ramUsedGb = ((memInfo.totalMem - memInfo.availMem).toDouble() / 1_073_741_824.0)
            .toFloat()
            .coerceIn(0f, ramTotalGb)
        val ramPercent = ((ramUsedGb / ramTotalGb) * 100f).toInt().coerceIn(0, 100)

        val statFs = StatFs(Environment.getDataDirectory().path)
        val storageTotalGb = (statFs.totalBytes.toDouble() / 1_073_741_824.0).toFloat().coerceAtLeast(1f)
        val storageUsedGb = ((statFs.totalBytes - statFs.availableBytes).toDouble() / 1_073_741_824.0)
            .toFloat()
            .coerceIn(0f, storageTotalGb)
        val storagePercent = ((storageUsedGb / storageTotalGb) * 100f).toInt().coerceIn(0, 100)

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPercent = if (level >= 0 && scale > 0) (level * 100) / scale else 100
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 310) ?: 310
        val temperatureCelsius = (tempTenths / 10f).coerceIn(10f, 90f)
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val batteryCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val (connected, netType) = readNetworkState()
        val (downMbps, upMbps) = readNetworkSpeedMbps()
        val cpuPercent = readCpuPercent(ramPercent, temperatureCelsius)

        if (history.size >= 16) history.removeFirst()
        history.addLast(cpuPercent.toFloat())

        val fanLoadPercent = ((cpuPercent * 0.45f) + ((temperatureCelsius - 25f).coerceAtLeast(0f) * 1.4f))
            .toInt()
            .coerceIn(10, 100)

        return SystemTelemetry(
            cpuPercent = cpuPercent,
            ramPercent = ramPercent,
            ramUsedGb = ramUsedGb,
            ramTotalGb = ramTotalGb,
            storagePercent = storagePercent,
            storageUsedGb = storageUsedGb,
            storageTotalGb = storageTotalGb,
            networkConnected = connected,
            networkType = netType,
            downloadMbps = downMbps,
            uploadMbps = upMbps,
            temperatureCelsius = temperatureCelsius,
            batteryPercent = batteryPercent,
            batteryCharging = batteryCharging,
            fanLoadPercent = fanLoadPercent,
            cpuHistory = history.toList()
        )
    }

    private fun readNetworkState(): Pair<Boolean, String> {
        val cm = connectivityManager ?: return false to "OFFLINE"
        val active = cm.activeNetwork ?: return false to "OFFLINE"
        val caps = cm.getNetworkCapabilities(active) ?: return false to "OFFLINE"
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val type = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WIFI"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "CELL"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ETH"
            else -> "NET"
        }
        return hasInternet to if (hasInternet) type else "OFFLINE"
    }

    private fun readNetworkSpeedMbps(): Pair<Float, Float> {
        val now = System.currentTimeMillis()
        val rx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
        val tx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
        if (prevRxBytes < 0L || prevTxBytes < 0L) {
            prevRxBytes = rx
            prevTxBytes = tx
            prevSampleMs = now
            return 0f to 0f
        }
        val dtSeconds = ((now - prevSampleMs).coerceAtLeast(100L)) / 1000.0
        val rxDelta = (rx - prevRxBytes).coerceAtLeast(0L)
        val txDelta = (tx - prevTxBytes).coerceAtLeast(0L)
        prevRxBytes = rx
        prevTxBytes = tx
        prevSampleMs = now

        val downMbps = ((rxDelta * 8.0) / (dtSeconds * 1_000_000.0)).toFloat().coerceIn(0f, 999f)
        val upMbps = ((txDelta * 8.0) / (dtSeconds * 1_000_000.0)).toFloat().coerceIn(0f, 999f)
        return downMbps to upMbps
    }

    private fun readCpuPercent(ramPercent: Int, tempC: Float): Int {
        // Attempt /proc/stat on permissive kernels; gracefully derive load index on restricted Android 8+
        try {
            RandomAccessFile("/proc/stat", "r").use { reader ->
                val parts = reader.readLine()?.trim()?.split(Regex("\\s+")) ?: return@use
                if (parts.size >= 5) {
                    val user = parts[1].toLongOrNull() ?: 0L
                    val nice = parts[2].toLongOrNull() ?: 0L
                    val sys = parts[3].toLongOrNull() ?: 0L
                    val idle = parts[4].toLongOrNull() ?: 0L
                    val total = user + nice + sys + idle
                    val dTotal = total - prevCpuTotal
                    val dIdle = idle - prevCpuIdle
                    prevCpuTotal = total
                    prevCpuIdle = idle
                    if (dTotal > 0L) {
                        return (((dTotal - dIdle) * 100L) / dTotal).toInt().coerceIn(1, 100)
                    }
                }
            }
        } catch (_: Exception) {
            // /proc/stat is SELinux-restricted on newer Android builds
        }
        val runtime = Runtime.getRuntime()
        val heapPct = ((runtime.totalMemory() - runtime.freeMemory()).toFloat() /
            runtime.maxMemory().coerceAtLeast(1L).toFloat() * 100f).toInt()
        val derived = ((ramPercent * 0.35f) + (heapPct * 0.45f) + ((tempC - 28f).coerceAtLeast(0f) * 1.1f))
            .toInt()
        return derived.coerceIn(6, 94)
    }
}
