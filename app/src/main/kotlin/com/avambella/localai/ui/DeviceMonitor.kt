package com.avambella.localai.ui

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import java.io.File
import java.util.concurrent.atomic.AtomicLong

internal data class DeviceSnapshot(
    val totalRamMb: Long,
    val availableRamMb: Long,
    val appPssMb: Long,
    val cpuPercent: Int?,
    val batteryTempC: Float?,
    val thermalLabel: String,
    val gpuLabel: String = "No disponible en Android estándar"
)

internal object DeviceMonitor {
    private var previousCpu: Pair<Long, Long>? = null
    private val generatedTokens = AtomicLong(0)
    @Volatile private var generationStartedAt = 0L
    @Volatile private var generationRate = 0f

    fun beginGeneration() {
        generatedTokens.set(0)
        generationRate = 0f
        generationStartedAt = android.os.SystemClock.elapsedRealtime()
    }

    fun recordGeneratedToken() {
        if (generationStartedAt != 0L) generatedTokens.incrementAndGet()
    }

    fun endGeneration() {
        val started = generationStartedAt
        if (started != 0L) {
            val elapsed = (android.os.SystemClock.elapsedRealtime() - started).coerceAtLeast(1L)
            generationRate = generatedTokens.get() * 1000f / elapsed
        }
        generationStartedAt = 0L
    }

    fun tokensPerSecond(): Float = generationRate

    fun read(context: Context): DeviceSnapshot {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memory = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memory)
        val pssMb = Debug.getPss().toLong() / 1024L
        val cpu = readCpuPercent()
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val batteryTemp = battery?.getIntExtra("temperature", -1)?.takeIf { it > 0 }?.div(10f)
        val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            when (power.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "Normal"
                PowerManager.THERMAL_STATUS_LIGHT -> "Leve"
                PowerManager.THERMAL_STATUS_MODERATE -> "Moderada"
                PowerManager.THERMAL_STATUS_SEVERE -> "Alta"
                PowerManager.THERMAL_STATUS_CRITICAL -> "Crítica"
                PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergencia"
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "Apagado térmico"
                else -> "Desconocido"
            }
        } else "No compatible con esta versión"
        val started = generationStartedAt
        if (started != 0L) {
            val elapsed = (android.os.SystemClock.elapsedRealtime() - started).coerceAtLeast(1L)
            generationRate = generatedTokens.get() * 1000f / elapsed
        }
        return DeviceSnapshot(
            totalRamMb = memory.totalMem / (1024L * 1024L),
            availableRamMb = memory.availMem / (1024L * 1024L),
            appPssMb = pssMb,
            cpuPercent = cpu,
            batteryTempC = batteryTemp,
            thermalLabel = thermal
        )
    }

    private fun readCpuPercent(): Int? = try {
        val values = File("/proc/stat").useLines { lines ->
            val fields = lines.first().trim().split(Regex("\\s+")).drop(1).map(String::toLong)
            val idle = fields.getOrElse(3) { 0L } + fields.getOrElse(4) { 0L }
            idle to fields.take(8).sum()
        }
        val previous = previousCpu
        previousCpu = values
        if (previous == null) null else {
            val totalDelta = values.second - previous.second
            val idleDelta = values.first - previous.first
            if (totalDelta <= 0L) null else (((totalDelta - idleDelta).toDouble() / totalDelta) * 100).toInt().coerceIn(0, 100)
        }
    } catch (_: Exception) {
        null
    }
}
