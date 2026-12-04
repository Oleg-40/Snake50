package com.example.snake

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator

/** Звуки игры. Объект живёт, пока активно окно. */
class Sfx(context: Context) {

    private var tone: ToneGenerator? = runCatching {
        ToneGenerator(AudioManager.STREAM_MUSIC, 70)
    }.getOrNull()

    fun eat() = play(ToneGenerator.TONE_PROP_BEEP, 40)

    fun die() = play(ToneGenerator.TONE_PROP_NACK, 240)

    fun levelUp() = play(ToneGenerator.TONE_PROP_ACK, 140)

    fun bossHit() = play(ToneGenerator.TONE_PROP_BEEP2, 60)

    private fun play(type: Int, durationMs: Int) {
        runCatching { tone?.startTone(type, durationMs) }
    }

    fun release() {
        runCatching { tone?.release() }
        tone = null
    }
}
