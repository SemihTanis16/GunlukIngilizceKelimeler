package com.oxford3000.daily.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.oxford3000.daily.R

class QuizFeedbackHelper(context: Context) {

    private val appContext = context.applicationContext
    private var soundPool: SoundPool? = null
    private var correctSoundId: Int = 0
    private var wrongSoundId: Int = 0
    private val loadedIds = mutableSetOf<Int>()

    init {
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            soundPool = SoundPool.Builder()
                .setMaxStreams(2)
                .setAudioAttributes(attrs)
                .build()
                .apply {
                    setOnLoadCompleteListener { _, sampleId, status ->
                        if (status == 0) {
                            loadedIds.add(sampleId)
                        }
                    }
                    correctSoundId = load(appContext, R.raw.sound_correct, 1)
                    wrongSoundId = load(appContext, R.raw.sound_wrong, 1)
                }
        }
    }

    fun playFeedback(isCorrect: Boolean) {
        val pool = soundPool
        val soundId = if (isCorrect) correctSoundId else wrongSoundId
        if (pool != null && soundId != 0 && soundId in loadedIds) {
            runCatching {
                pool.play(soundId, 1.0f, 1.0f, 1, 0, 1.0f)
            }
        }
        if (!isCorrect) {
            triggerErrorVibration()
        }
    }

    private fun triggerErrorVibration() {
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                val pattern = longArrayOf(0L, 75L, 55L, 110L)
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            }
        }
    }

    fun release() {
        runCatching {
            soundPool?.release()
        }
        soundPool = null
        loadedIds.clear()
        correctSoundId = 0
        wrongSoundId = 0
    }
}
