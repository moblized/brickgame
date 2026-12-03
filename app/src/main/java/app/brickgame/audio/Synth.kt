package app.brickgame.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.min
import kotlin.math.sin

enum class Sound { LAUNCH, WALL, PADDLE, BRICK_HIT, BRICK_BREAK, POWER_UP, LOSE_LIFE, LEVEL_CLEAR, GAME_OVER }

/** Makes the game's little bleeps in code, so there are no audio files to ship. */
object Synth {
    const val RATE = 22050

    enum class Wave { SINE, TRIANGLE, SQUARE }

    fun samples(sound: Sound): FloatArray = when (sound) {
        Sound.LAUNCH -> tone(500.0, 900.0, 80, Wave.SINE, 0.45)
        Sound.WALL -> tone(900.0, 900.0, 30, Wave.TRIANGLE, 0.3)
        Sound.PADDLE -> tone(420.0, 620.0, 70, Wave.TRIANGLE, 0.5)
        Sound.BRICK_HIT -> tone(300.0, 250.0, 60, Wave.SQUARE, 0.22)
        Sound.BRICK_BREAK -> tone(784.0, 1046.0, 90, Wave.TRIANGLE, 0.5)
        Sound.POWER_UP -> concat(
            tone(523.0, 523.0, 55, Wave.TRIANGLE, 0.45),
            tone(659.0, 659.0, 55, Wave.TRIANGLE, 0.45),
            tone(784.0, 784.0, 55, Wave.TRIANGLE, 0.45),
            tone(1047.0, 1047.0, 110, Wave.TRIANGLE, 0.45),
        )
        Sound.LOSE_LIFE -> tone(440.0, 110.0, 450, Wave.TRIANGLE, 0.5)
        Sound.LEVEL_CLEAR -> concat(
            tone(523.0, 523.0, 100, Wave.TRIANGLE, 0.45),
            tone(659.0, 659.0, 100, Wave.TRIANGLE, 0.45),
            tone(784.0, 784.0, 100, Wave.TRIANGLE, 0.45),
            tone(1047.0, 1047.0, 280, Wave.TRIANGLE, 0.45),
        )
        Sound.GAME_OVER -> concat(
            tone(392.0, 392.0, 180, Wave.TRIANGLE, 0.45),
            tone(330.0, 330.0, 180, Wave.TRIANGLE, 0.45),
            tone(262.0, 240.0, 380, Wave.TRIANGLE, 0.45),
        )
    }

    /** A pitch glide from [f0] to [f1] Hz with a quick fade-in and a smooth fade-out (no clicks). */
    fun tone(f0: Double, f1: Double, ms: Int, wave: Wave, volume: Double): FloatArray {
        val n = RATE * ms / 1000
        val out = FloatArray(n)
        val attack = (RATE * 0.003).toInt().coerceAtLeast(1)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / n
            val f = f0 + (f1 - f0) * t
            phase += 2.0 * PI * f / RATE
            if (phase > 2.0 * PI) phase -= 2.0 * PI
            val v = when (wave) {
                Wave.SINE -> sin(phase)
                Wave.TRIANGLE -> 2.0 / PI * asin(sin(phase))
                Wave.SQUARE -> if (phase < PI) 0.6 else -0.6
            }
            val env = min(1.0, i.toDouble() / attack) * (1.0 - t) * (1.0 - t)
            out[i] = (v * env * volume).toFloat()
        }
        return out
    }

    fun concat(vararg parts: FloatArray): FloatArray {
        val out = FloatArray(parts.sumOf { it.size })
        var at = 0
        for (p in parts) {
            p.copyInto(out, at)
            at += p.size
        }
        return out
    }

    /** 16-bit mono PCM WAV file bytes. */
    fun wav(samples: FloatArray): ByteArray {
        val dataLen = samples.size * 2
        val buf = ByteBuffer.allocate(44 + dataLen).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("RIFF".toByteArray(Charsets.US_ASCII))
        buf.putInt(36 + dataLen)
        buf.put("WAVE".toByteArray(Charsets.US_ASCII))
        buf.put("fmt ".toByteArray(Charsets.US_ASCII))
        buf.putInt(16)
        buf.putShort(1) // PCM
        buf.putShort(1) // mono
        buf.putInt(RATE)
        buf.putInt(RATE * 2)
        buf.putShort(2)
        buf.putShort(16)
        buf.put("data".toByteArray(Charsets.US_ASCII))
        buf.putInt(dataLen)
        for (s in samples) buf.putShort((s.coerceIn(-1f, 1f) * 32767f).toInt().toShort())
        return buf.array()
    }
}
