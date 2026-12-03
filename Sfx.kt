package com.snake.two

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Звуки и вибрация. Всё синтезируется кодом — файлов не нужно. */
class Sfx(private val context: Context) {

    private var tone: ToneGenerator? = null

    init {
        try {
            tone = ToneGenerator(AudioManager.STREAM_MUSIC, 90)
        } catch (_: Exception) {
            tone = null
        }
    }

    /** Съели яблоко — короткий приятный писк */
    fun eat() {
        tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 60)
    }

    /** Потеряли сердечко — низкий короткий сигнал */
    fun hurt() {
        tone?.startTone(ToneGenerator.TONE_PROP_NACK, 120)
    }

    /** Купили скин — двойной восходящий писк */
    fun buy() {
        tone?.startTone(ToneGenerator.TONE_PROP_ACK, 90)
    }

    /** Проигрыш: серия нисходящих нот, змейка «сползает» */
    fun lose() {
        val notes = intArrayOf(
            ToneGenerator.TONE_PROP_BEEP,
            ToneGenerator.TONE_PROP_BEEP2,
            ToneGenerator.TONE_PROP_NACK
        )
        notes.forEachIndexed { i, n ->
            Thread {
                Thread.sleep(i * 220L)
                tone?.startTone(n, 180)
            }.start()
        }
        buzz(350)
    }

    /** Уровень пройден — победный сигнал */
    fun win() {
        tone?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 300)
    }

    fun buzz(ms: Long) {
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

    fun release() {
        try { tone?.release() } catch (_: Exception) {}
        tone = null
    }
}
