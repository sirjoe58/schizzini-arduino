package com.arduinobeach.app

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class SoundAlertManager(private val context: Context) {
    var enabled: Boolean = true

    private fun tone(type: Int, durationMs: Int) {
        if (!enabled) return
        try {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
            tg.startTone(type, durationMs)
        } catch (_: Exception) {
        }
    }

    private fun vibrate(ms: Long) {
        if (!enabled) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                @Suppress("DEPRECATION")
                v.vibrate(ms)
            }
        } catch (_: Exception) {
        }
    }

    fun playCommandSuccess() { tone(ToneGenerator.TONE_PROP_ACK, 150) }
    fun playError() { tone(ToneGenerator.TONE_PROP_NACK, 300); vibrate(250) }
    fun playAlarmAlert() { tone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 600); vibrate(600) }
    fun playIrrigationStarted() { tone(ToneGenerator.TONE_PROP_BEEP, 200) }
    fun playWindWarning() { tone(ToneGenerator.TONE_CDMA_ABBR_ALERT, 400); vibrate(350) }
}
