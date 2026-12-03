package app.brickgame

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import app.brickgame.audio.Haptics
import app.brickgame.audio.Sfx
import app.brickgame.audio.Sound
import app.brickgame.game.BrickEngine
import app.brickgame.game.GameEvent
import app.brickgame.game.Phase
import app.brickgame.game.World
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** What the screen shows outside the board. Only changes when the numbers do, so it's cheap. */
class Hud {
    var score by mutableIntStateOf(0)
    var lives by mutableIntStateOf(World.MAX_LIVES)
    var level by mutableIntStateOf(1)
    var phase by mutableStateOf(Phase.READY)
    var paused by mutableStateOf(false)
    var wide by mutableIntStateOf(0)
    var slow by mutableIntStateOf(0)
    var fire by mutableIntStateOf(0)
}

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("bricks", Context.MODE_PRIVATE)
    var best: Int
        get() = sp.getInt("best", 0)
        set(v) = sp.edit().putInt("best", v).apply()
    var topLevel: Int
        get() = sp.getInt("top_level", 1)
        set(v) = sp.edit().putInt("top_level", v).apply()
    var sound: Boolean
        get() = sp.getBoolean("sound", true)
        set(v) = sp.edit().putBoolean("sound", v).apply()
    var vibration: Boolean
        get() = sp.getBoolean("vibration", true)
        set(v) = sp.edit().putBoolean("vibration", v).apply()
    var sensitivity: Float
        get() = sp.getFloat("sensitivity", 1f)
        set(v) = sp.edit().putFloat("sensitivity", v).apply()
}

class GameViewModel(app: Application) : AndroidViewModel(app) {
    val engine = BrickEngine()
    val hud = Hud()

    /** Bumped every frame; the board's canvas reads it so it redraws. */
    val frameTick = mutableLongStateOf(0L)

    private val prefs = Prefs(app)
    private val sfx = Sfx(app)
    private val haptics = Haptics(app)

    var best by mutableIntStateOf(prefs.best)
        private set
    var topLevel by mutableIntStateOf(max(1, prefs.topLevel))
        private set
    var soundOn by mutableStateOf(prefs.sound)
        private set
    var vibrationOn by mutableStateOf(prefs.vibration)
        private set

    /** How far the paddle (and aim) moves per finger movement: 1 = follows your finger exactly. */
    var sensitivity by mutableFloatStateOf(prefs.sensitivity.coerceIn(MIN_SENSITIVITY, MAX_SENSITIVITY))
        private set
    var gameStarted by mutableStateOf(false)
        private set
    var newBest by mutableStateOf(false)
        private set

    private var bestBeforeGame = best

    init {
        sync()
    }

    val canContinue: Boolean get() = gameStarted && hud.phase != Phase.GAME_OVER

    fun hasProgress(): Boolean =
        gameStarted && engine.phase != Phase.GAME_OVER && (engine.score > 0 || engine.level > 1)

    fun startNewGame() {
        save()
        engine.newGame()
        engine.events.clear()
        gameStarted = true
        newBest = false
        bestBeforeGame = best
        sync()
    }

    fun ensureStarted() {
        if (!gameStarted) startNewGame()
    }

    fun frame(dt: Float) {
        engine.update(dt)
        handleEvents()
        sync()
        frameTick.longValue = frameTick.longValue + 1
    }

    fun drag(dx: Float) = engine.drag(dx * sensitivity)

    fun tap() {
        engine.tap()
        sync()
    }

    fun nextLevel() {
        engine.nextLevel()
        sync()
    }

    fun togglePause() {
        engine.togglePause()
        sync()
    }

    fun onAppPaused() {
        engine.pause()
        save()
        sync()
    }

    fun setSound(on: Boolean) {
        soundOn = on
        prefs.sound = on
        if (on) sfx.play(Sound.POWER_UP)
    }

    /** Called while the slider moves; [saveSensitivity] stores it once you let go. */
    fun changeSensitivity(value: Float) {
        sensitivity = value.coerceIn(MIN_SENSITIVITY, MAX_SENSITIVITY)
    }

    fun saveSensitivity() {
        prefs.sensitivity = sensitivity
    }

    fun setVibration(on: Boolean) {
        vibrationOn = on
        prefs.vibration = on
        if (on) haptics.click()
    }

    fun save() {
        if (best > prefs.best) prefs.best = best
        if (topLevel > prefs.topLevel) prefs.topLevel = topLevel
    }

    private fun sync() {
        hud.score = engine.score
        hud.lives = engine.lives
        hud.level = engine.level
        hud.phase = engine.phase
        hud.paused = engine.paused
        hud.wide = ceil(engine.wideTime).toInt()
        hud.slow = ceil(engine.slowTime).toInt()
        hud.fire = ceil(engine.fireTime).toInt()
        if (engine.score > best) best = engine.score
        if (engine.level > topLevel) topLevel = engine.level
    }

    private fun handleEvents() {
        if (engine.events.isEmpty()) return
        var seen = 0
        for (e in engine.events) {
            val bit = 1 shl e.ordinal
            if ((seen and bit) != 0) continue // each kind of sound once per frame
            seen = seen or bit
            when (e) {
                GameEvent.LAUNCH -> {
                    play(Sound.LAUNCH)
                    buzz { haptics.tick() }
                }
                GameEvent.WALL -> play(Sound.WALL)
                GameEvent.PADDLE -> {
                    play(Sound.PADDLE)
                    buzz { haptics.tick() }
                }
                GameEvent.BRICK_HIT -> {
                    play(Sound.BRICK_HIT)
                    buzz { haptics.tick() }
                }
                GameEvent.BRICK_BREAK -> {
                    // Each brick in a combo rings a little higher.
                    play(Sound.BRICK_BREAK, 1f + 0.06f * (min(engine.combo, 12) - 1).coerceAtLeast(0))
                    buzz { haptics.tick() }
                }
                GameEvent.POWER_UP -> {
                    play(Sound.POWER_UP)
                    buzz { haptics.click() }
                }
                GameEvent.LOSE_LIFE -> {
                    play(Sound.LOSE_LIFE)
                    buzz { haptics.heavy() }
                }
                GameEvent.LEVEL_CLEAR -> {
                    play(Sound.LEVEL_CLEAR)
                    buzz { haptics.double() }
                    syncAndSave()
                }
                GameEvent.GAME_OVER -> {
                    play(Sound.GAME_OVER)
                    buzz { haptics.heavy() }
                    syncAndSave()
                    newBest = best > bestBeforeGame
                }
            }
        }
        engine.events.clear()
    }

    private fun syncAndSave() {
        sync()
        save()
    }

    private fun play(sound: Sound, rate: Float = 1f) {
        if (soundOn) sfx.play(sound, rate)
    }

    private inline fun buzz(block: () -> Unit) {
        if (vibrationOn) block()
    }

    override fun onCleared() {
        save()
        sfx.release()
    }

    companion object {
        const val MIN_SENSITIVITY = 0.5f
        const val MAX_SENSITIVITY = 2.5f
        /** Slider stops between min and max, in 0.25 steps (0.5, 0.75 … 2.5). */
        const val SENSITIVITY_STEPS = 7
    }
}
