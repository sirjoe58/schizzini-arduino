package com.arduinobeach.app

enum class ConnectionMode {
    WIFI,
    BLUETOOTH
}

data class OperatorUser(
    val name: String,
    val email: String,
    val passwordHash: String
)

data class DeviceConfig(
    val threshold: Float = 20f,
    val windFactor: Float = 2.4f,
    val cycle: Int = 15,
    val maxOpen: Int = 30,
    val daily: Int = 240,
    val from: Int = 0,
    val to: Int = 0,
    val first: Int = 101,
    val last: Int = 1231,
    val automatic: Boolean = true
)

data class DeviceStatus(
    val ok: Boolean = false,
    val state: String = "OFFLINE",
    val seconds: Int = 0,
    val reason: String? = null,
    val clockOK: Boolean = false,
    val wind: Float = 0f,
    val gust: Float = 0f,
    val minutesToday: Float = 0f,
    val config: DeviceConfig = DeviceConfig(),
    val error: String? = null
)

data class ConfigPreset(
    val presetName: String,
    val createdBy: String,
    val config: DeviceConfig
)

data class AuditLogEntry(
    val timestamp: Long,
    val operator: String,
    val mode: String,
    val action: String,
    val details: String,
    val state: String
)
