package com.arduinobeach.app

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothSocket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

class DeviceClient {
    var mode: ConnectionMode = ConnectionMode.WIFI
    var wifiIp: String = "192.168.4.1"
    var btPin: String = "1234"

    private var btSocket: BluetoothSocket? = null
    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    @SuppressLint("MissingPermission")
    suspend fun connectBluetooth(): Boolean = withContext(Dispatchers.IO) {
        try {
            btSocket?.close()
            @Suppress("DEPRECATION")
            val adapter = BluetoothAdapter.getDefaultAdapter() ?: return@withContext false
            val device = adapter.bondedDevices?.firstOrNull() ?: return@withContext false
            val socket = device.createRfcommSocketToServiceRecord(sppUuid)
            adapter.cancelDiscovery()
            socket.connect()
            btSocket = socket
            true
        } catch (_: Exception) {
            btSocket = null
            false
        }
    }

    suspend fun sendCommand(payload: Map<String, Any>): DeviceStatus = withContext(Dispatchers.IO) {
        val jsonBody = JSONObject(payload).toString()
        return@withContext when (mode) {
            ConnectionMode.WIFI -> sendHttp(jsonBody)
            ConnectionMode.BLUETOOTH -> sendBt(jsonBody)
        }
    }

    private fun sendHttp(jsonBody: String): DeviceStatus {
        return try {
            val url = URL("http://$wifiIp/api")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 3000
                readTimeout = 3000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            conn.outputStream.use { it.write(jsonBody.toByteArray()) }
            val response = conn.inputStream.bufferedReader().use { it.readText() }
            parseStatus(response)
        } catch (e: Exception) {
            DeviceStatus(ok = false, state = "OFFLINE", error = e.message ?: "Errore Wi-Fi")
        }
    }

    private fun sendBt(jsonBody: String): DeviceStatus {
        return try {
            val socket = btSocket ?: return DeviceStatus(ok = false, state = "OFFLINE", error = "Bluetooth non connesso")
            val writer = OutputStreamWriter(socket.outputStream)
            writer.write(jsonBody + "\n")
            writer.flush()
            val line = BufferedReader(InputStreamReader(socket.inputStream)).readLine()
                ?: return DeviceStatus(ok = false, state = "OFFLINE", error = "Nessuna risposta BT")
            parseStatus(line)
        } catch (e: Exception) {
            DeviceStatus(ok = false, state = "OFFLINE", error = e.message ?: "Errore BT")
        }
    }

    suspend fun downloadCsv(fileName: String): String = withContext(Dispatchers.IO) {
        try {
            val url = URL("http://$wifiIp/$fileName")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 3000
                readTimeout = 3000
            }
            conn.inputStream.bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            ""
        }
    }

    private fun parseStatus(raw: String): DeviceStatus {
        val o = JSONObject(raw)
        val c = o.optJSONObject("config") ?: JSONObject()
        return DeviceStatus(
            ok = o.optBoolean("ok", true),
            state = o.optString("state", "PRONTO"),
            seconds = o.optInt("seconds", 0),
            reason = o.optString("reason", "Pronto"),
            clockOK = o.optBoolean("clockOK", true),
            wind = o.optDouble("wind", 0.0).toFloat(),
            gust = o.optDouble("gust", 0.0).toFloat(),
            minutesToday = o.optDouble("minutesToday", 0.0).toFloat(),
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
