package com.example.snake

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator

class Sfx(context: Context) {

    private var tone: ToneGenerator? = null

    init {
        tone = runCatching {
            ToneGenerator(AudioManager.STREAM_MUSIC, 80)
        }.getOrNull()
    }

    fun eat() = play(ToneGenerator.TONE_PROP_BEEP)

    fun die() = play(ToneGenerator.TONE_PROP_NACK)

    private fun play(toneType: Int) {
        runCatching { tone?.startTone(toneType, 120) }
    }

    fun release() {
        runCatching { tone?.release() }
        tone = null
    }
}
