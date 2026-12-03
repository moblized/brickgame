package app.brickgame.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.io.File

/** Plays the synthesized sounds through a SoundPool (low latency, overlapping hits are fine). */
class Sfx(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(8)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val ids = IntArray(Sound.entries.size)

    init {
        val dir = File(context.cacheDir, "sfx").apply { mkdirs() }
        for (s in Sound.entries) {
            val file = File(dir, "${s.name.lowercase()}_v1.wav")
            runCatching {
                if (!file.exists()) file.writeBytes(Synth.wav(Synth.samples(s)))
                ids[s.ordinal] = pool.load(file.path, 1)
            }
        }
    }

    fun play(sound: Sound, rate: Float = 1f, volume: Float = 0.8f) {
        val id = ids[sound.ordinal]
        if (id != 0) pool.play(id, volume, volume, 1, 0, rate.coerceIn(0.5f, 2f))
    }

    fun release() = pool.release()
}

/** Short taps of vibration, rate-limited so a busy multi-ball moment doesn't turn into a buzz. */
class Haptics(context: Context) {
    private val vibrator: Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }
    private var last = 0L

    fun tick() = vibrate(predefined(VibrationEffect.EFFECT_TICK) ?: VibrationEffect.createOneShot(8, 70), 40)
    fun click() = vibrate(predefined(VibrationEffect.EFFECT_CLICK) ?: VibrationEffect.createOneShot(15, 150), 60)
    fun heavy() = vibrate(predefined(VibrationEffect.EFFECT_HEAVY_CLICK) ?: VibrationEffect.createOneShot(45, 255), 0)
    fun double() = vibrate(
        predefined(VibrationEffect.EFFECT_DOUBLE_CLICK)
            ?: VibrationEffect.createWaveform(longArrayOf(0, 20, 80, 20), -1),
        0,
    )

    private fun predefined(id: Int): VibrationEffect? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) VibrationEffect.createPredefined(id) else null

    private fun vibrate(effect: VibrationEffect, minGapMs: Long) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val now = SystemClock.uptimeMillis()
        if (now - last < minGapMs) return
        last = now
        runCatching { v.vibrate(effect) }
    }
}
