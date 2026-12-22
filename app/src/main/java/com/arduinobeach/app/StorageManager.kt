package com.arduinobeach.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

class StorageManager(context: Context) {
    private val prefs = context.getSharedPreferences("arduino_beach_prefs", Context.MODE_PRIVATE)

    private fun hash(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun getUsers(): List<OperatorUser> {
        val raw = prefs.getString("users", "[]") ?: "[]"
        val arr = JSONArray(raw)
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            OperatorUser(
                name = o.optString("name"),
                email = o.optString("email"),
                passwordHash = o.optString("passwordHash")
            )
        }
    }

    fun registerUser(name: String, email: String, password: String): OperatorUser? {
        val cleanName = name.trim()
        val cleanEmail = email.trim().lowercase()
        if (cleanName.isEmpty() || cleanEmail.isEmpty() || password.length < 4) return null

        val users = getUsers().toMutableList()
        if (users.any { it.email.equals(cleanEmail, ignoreCase = true) }) return null

        val user = OperatorUser(cleanName, cleanEmail, hash(password))
        users.add(user)
        val arr = JSONArray()
        users.forEach { u ->
            arr.put(JSONObject().apply {
                put("name", u.name)
                put("email", u.email)
                put("passwordHash", u.passwordHash)
            })
        }
        prefs.edit().putString("users", arr.toString()).apply()
        return user
    }

    fun login(email: String, password: String): OperatorUser? {
        val cleanEmail = email.trim().lowercase()
        val pHash = hash(password)
        return getUsers().firstOrNull { it.email == cleanEmail && it.passwordHash == pHash }
    }

    fun isSoundEnabled(): Boolean = prefs.getBoolean("sound_enabled", true)
    fun setSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("sound_enabled", enabled).apply()
    }

    fun savePreset(name: String, user: OperatorUser, cfg: DeviceConfig) {
        val presets = getPresets().filterNot { it.presetName.equals(name.trim(), true) }.toMutableList()
        presets.add(0, ConfigPreset(name.trim(), user.name, cfg))
        val arr = JSONArray()
        presets.forEach { p ->
            arr.put(JSONObject().apply {
                put("presetName", p.presetName)
                put("createdBy", p.createdBy)
                put("config", JSONObject().apply {
                    put("threshold", p.config.threshold)
                    put("windFactor", p.config.windFactor)
                    put("cycle", p.config.cycle)
                    put("maxOpen", p.config.maxOpen)
                    put("daily", p.config.daily)
                    put("from", p.config.from)
                    put("to", p.config.to)
                    put("first", p.config.first)
                    put("last", p.config.last)
                    put("automatic", p.config.automatic)
                })
            })
        }
        prefs.edit().putString("presets", arr.toString()).apply()
    }

    fun getPresets(): List<ConfigPreset> {
        val raw = prefs.getString("presets", "[]") ?: "[]"
        val arr = JSONArray(raw)
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val c = o.optJSONObject("config") ?: JSONObject()
            ConfigPreset(
                presetName = o.optString("presetName"),
                createdBy = o.optString("createdBy"),
                config = DeviceConfig(
                    threshold = c.optDouble("threshold", 20.0).toFloat(),
                    windFactor = c.optDouble("windFactor", 2.4).toFloat(),
                    cycle = c.optInt("cycle", 15),
                    maxOpen = c.optInt("maxOpen", 30),
                    daily = c.optInt("daily", 240),
                    from = c.optInt("from", 0),
                    to = c.optInt("to", 0),
                    first = c.optInt("first", 101),
                    last = c.optInt("last", 1231),
                    automatic = c.optBoolean("automatic", true)
                )
            )
        }
    }

    fun addLog(user: OperatorUser, mode: String, action: String, details: String, status: DeviceStatus) {
        val logs = getLogs().toMutableList()
        logs.add(0, AuditLogEntry(System.currentTimeMillis(), user.name, mode, action, details, status.state))
        val trimmed = logs.take(500)
        val arr = JSONArray()
        trimmed.forEach { l ->
            arr.put(JSONObject().apply {
                put("timestamp", l.timestamp)
                put("operator", l.operator)
                put("mode", l.mode)
                put("action", l.action)
                put("details", l.details)
                put("state", l.state)
            })
        }
        prefs.edit().putString("logs", arr.toString()).apply()
    }

    fun getLogs(): List<AuditLogEntry> {
        val raw = prefs.getString("logs", "[]") ?: "[]"
        val arr = JSONArray(raw)
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            AuditLogEntry(
                timestamp = o.optLong("timestamp"),
                operator = o.optString("operator"),
                mode = o.optString("mode"),
                action = o.optString("action"),
                details = o.optString("details"),
                state = o.optString("state")
            )
        }
    }
}
