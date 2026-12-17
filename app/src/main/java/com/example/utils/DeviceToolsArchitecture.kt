package com.example.utils

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager

/**
 * Modular Android Device Tools architecture prepared for Stage 5.
 * Stage 1 exposes read-only system battery telemetry for Admin Diagnostics
 * while keeping privileged device automation contracts strictly decoupled.
 */
enum class DeviceToolCapability(val label: String, val stageLabel: String) {
    OPEN_INSTALLED_APP("Open Installed Apps", "Stage 5"),
    SET_ALARM("Set Alarms & Timers", "Stage 5"),
    CONTROL_MEDIA("Media Session Control", "Stage 5"),
    READ_BATTERY_INFO("Battery Diagnostics", "Read-Only Active"),
    OPEN_ANDROID_SETTINGS("Open System Settings", "Stage 5"),
    AUTHORIZED_DEVICE_ACTIONS("Authorized Device Actions", "Stage 5")
}

data class BatterySnapshot(
    val levelPercent: Int,
    val isCharging: Boolean,
    val temperatureCelsius: Float
)

sealed interface DeviceToolResult {
    data class NotImplementedInStage1(val capability: DeviceToolCapability) : DeviceToolResult
    data class BatteryInfo(val snapshot: BatterySnapshot) : DeviceToolResult
}

interface DeviceToolPort {
    val capability: DeviceToolCapability
    suspend fun execute(params: Map<String, String> = emptyMap()): DeviceToolResult
}

class DeviceToolsRegistry(private val context: Context) {

    fun readBatterySnapshot(): BatterySnapshot {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return BatterySnapshot(
            levelPercent = pct,
            isCharging = charging,
            temperatureCelsius = tempTenths / 10f
        )
    }

    fun getDeclaredPorts(): List<DeviceToolPort> = listOf(
        Stage5StubPort(DeviceToolCapability.OPEN_INSTALLED_APP),
        Stage5StubPort(DeviceToolCapability.SET_ALARM),
        Stage5StubPort(DeviceToolCapability.CONTROL_MEDIA),
        object : DeviceToolPort {
            override val capability = DeviceToolCapability.READ_BATTERY_INFO
            override suspend fun execute(params: Map<String, String>): DeviceToolResult =
                DeviceToolResult.BatteryInfo(readBatterySnapshot())
        },
        Stage5StubPort(DeviceToolCapability.OPEN_ANDROID_SETTINGS),
        Stage5StubPort(DeviceToolCapability.AUTHORIZED_DEVICE_ACTIONS)
    )

    private class Stage5StubPort(
        override val capability: DeviceToolCapability
    ) : DeviceToolPort {
        override suspend fun execute(params: Map<String, String>): DeviceToolResult =
            DeviceToolResult.NotImplementedInStage1(capability)
    }
}
