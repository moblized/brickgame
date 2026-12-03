package app.brickgame.game

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Board measurements in world units. The board is always [WIDTH] wide; its height follows the screen. */
object World {
    const val WIDTH = 1000f
    const val COLS = 7
    const val SIDE = 32f
    const val GAP = 8f
    const val TOP = 100f
    const val BRICK_H = 40f
    const val BRICK_W = (WIDTH - 2 * SIDE - (COLS - 1) * GAP) / COLS
    const val BALL_R = 15f
    const val PADDLE_W = 220f
    const val PADDLE_H = 22f
    /** The paddle sits this far above the bottom, leaving a strip below it for your thumb. */
    const val PADDLE_FROM_BOTTOM = 220f
    /** Top of the thumb strip, measured down from the paddle's centre. */
    const val THUMB_ZONE_GAP = 45f
    const val CAPSULE_W = 72f
    const val CAPSULE_H = 34f
    const val MAX_LIVES = 3
    const val MIN_HEIGHT = 1000f
    const val MAX_HEIGHT = 1800f
}

enum class Phase { READY, PLAYING, LEVEL_CLEAR, GAME_OVER }

enum class PowerUp(val label: String, val seconds: Float, val weight: Int) {
    WIDE("Wide", 15f, 30),
    MULTI("Multi", 0f, 25),
    SLOW("Slow", 10f, 18),
    FIRE("Fire", 8f, 15),
    LIFE("Life", 0f, 12),
}

/** Things that happened during a frame, for sounds and vibration. */
enum class GameEvent { LAUNCH, WALL, PADDLE, BRICK_HIT, BRICK_BREAK, POWER_UP, LOSE_LIFE, LEVEL_CLEAR, GAME_OVER }

class Brick(
    val row: Int,
    val col: Int,
    val x: Float,
    var y: Float, // moves down when the wall creeps
    val w: Float,
    val h: Float,
    val maxHp: Int,
) {
    /** Where the brick started; it sits [y] = this + how far the wall has crept. */
    val baseY = y
    var hp = maxHp
    var flash = 0f
    val alive: Boolean get() = hp > 0
}

class Ball(var x: Float, var y: Float, var vx: Float = 0f, var vy: Float = 0f)

class Capsule(val type: PowerUp, var x: Float, var y: Float)

class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float,
    val row: Int,
    val size: Float,
)

class FloatingText(var x: Float, var y: Float, val text: String, var life: Float) {
    val maxLife = life
}

/**
 * The whole game, with no Android code in it: the screen feeds it drags, taps and frame times,
 * then draws what's in here. Before launch a drag aims the shot; after launch it moves the paddle.
 */
class BrickEngine(private val random: Random = Random.Default) {

    var height = 1400f
        private set
    var phase = Phase.READY
        private set
    var paused = false
        private set
    var level = 1
        private set
    var score = 0
        private set
    var lives = World.MAX_LIVES
        private set
    /** Bricks broken since the ball last touched the paddle. */
    var combo = 0
        private set
    /** Bonus awarded for the level just cleared. */
    var levelBonus = 0
        private set

    val bricks = ArrayList<Brick>()
    val balls = ArrayList<Ball>()
    val capsules = ArrayList<Capsule>()
    val particles = ArrayList<Particle>()
    val texts = ArrayList<FloatingText>()
    val events = ArrayList<GameEvent>()

    var paddleX = World.WIDTH / 2
        private set
    var paddleWidth = World.PADDLE_W
        private set
    val paddleY: Float get() = height - World.PADDLE_FROM_BOTTOM

    /** Launch direction in radians from straight up (negative = left). */
    var aim = 0f
        private set

    var wideTime = 0f
        private set
    var slowTime = 0f
        private set
    var fireTime = 0f
        private set

    private var speedBonus = 0f
    internal var speedOverride = 0f

    /** How far the wall has crept down this level. */
    private var wallDrop = 0f

    /** From level 5 the wall creeps down; if a brick reaches this line you lose a life. */
    val creeping: Boolean get() = Difficulty.creepSpeed(level) > 0f
    val dangerY: Float get() = paddleY - DANGER_GAP

    val paddleShape: PaddleShape get() = Difficulty.paddleShape(level)

    /** Width of the hole in the middle of a Split paddle. */
    val splitGap: Float get() = paddleWidth * SPLIT_GAP

    /** Height of the paddle's top surface at [x] (Arc droops at the ends, Chevron peaks in the middle). */
    fun paddleSurfaceY(x: Float): Float {
        val top = paddleY - World.PADDLE_H / 2
        val o = ((x - paddleX) / (paddleWidth / 2)).coerceIn(-1f, 1f)
        return when (paddleShape) {
            PaddleShape.ARC -> top + ARC_SAG * o * o
            PaddleShape.CHEVRON -> top - CHEVRON_RISE * (1f - abs(o))
            PaddleShape.CLASSIC, PaddleShape.SPLIT -> top
        }
    }

    /** Bottom edge of the lowest brick still standing (0 if none). */
    fun lowestBrickBottom(): Float {
        var lowest = 0f
        for (b in bricks) if (b.alive && b.y + b.h > lowest) lowest = b.y + b.h
        return lowest
    }

    /** Dotted aim line: x,y pairs, [aimPointCount] of them. */
    val aimPoints = FloatArray(MAX_AIM_POINTS * 2)
    var aimPointCount = 0
        private set

    val currentSpeed: Float
        get() {
            if (speedOverride > 0f) return speedOverride
            val base = Difficulty.ballSpeed(level) + speedBonus
            return if (slowTime > 0f) base * SLOW_FACTOR else base
        }

    init {
        newGame()
    }

    // ---- Controls -------------------------------------------------------------------------

    fun newGame() {
        score = 0
        lives = World.MAX_LIVES
        particles.clear()
        texts.clear()
        loadLevel(1)
    }

    fun loadLevel(n: Int) {
        level = max(1, n)
        buildBricks(Levels.layout(level), Levels.extraHp(level))
        speedBonus = 0f
        resetRound()
    }

    /** For tests: play a custom layout on the current level. */
    internal fun loadLayout(rows: List<String>) {
        buildBricks(rows, 0)
        speedBonus = 0f
        resetRound()
    }

    internal fun forceAim(radians: Float) {
        aim = radians.coerceIn(-MAX_AIM, MAX_AIM)
        computeAimPath()
    }

    fun setBoardHeight(h: Float) {
        val newHeight = h.coerceIn(World.MIN_HEIGHT, World.MAX_HEIGHT)
        if (abs(newHeight - height) < 0.5f) return
        height = newHeight
        if (phase == Phase.READY) {
            seatBall()
            computeAimPath()
        }
    }

    /** A horizontal drag, in world units. */
    fun drag(dx: Float) {
        if (paused) return
        when (phase) {
            Phase.READY -> {
                aim = (aim + dx * AIM_PER_UNIT).coerceIn(-MAX_AIM, MAX_AIM)
                computeAimPath()
            }
            Phase.PLAYING -> paddleX = (paddleX + dx).coerceIn(paddleWidth / 2, World.WIDTH - paddleWidth / 2)
            else -> Unit
        }
    }

    fun tap() {
        if (paused) {
            resume()
            return
        }
        when (phase) {
            Phase.READY -> launch()
            Phase.LEVEL_CLEAR -> nextLevel()
            else -> Unit
        }
    }

    fun launch() {
        if (phase != Phase.READY || paused) return
        val speed = currentSpeed
        for (b in balls) {
            b.vx = speed * sin(aim)
            b.vy = -speed * cos(aim)
        }
        phase = Phase.PLAYING
        emit(GameEvent.LAUNCH)
    }

    fun nextLevel() {
        if (phase == Phase.LEVEL_CLEAR) loadLevel(level + 1)
    }

    fun pause() {
        if (phase == Phase.PLAYING) paused = true
    }

    fun resume() {
        paused = false
    }

    fun togglePause() {
        if (paused) resume() else pause()
    }

    // ---- Simulation -----------------------------------------------------------------------

    fun update(dtSeconds: Float) {
        if (paused) return
        val dt = dtSeconds.coerceIn(0f, MAX_DT)
        updateEffects(dt)
        when (phase) {
            Phase.READY -> {
                easePaddle(dt)
                seatBall()
                computeAimPath()
            }
            Phase.PLAYING -> {
                wideTime = max(0f, wideTime - dt)
                slowTime = max(0f, slowTime - dt)
                fireTime = max(0f, fireTime - dt)
                easePaddle(dt)
                updateCapsules(dt)
                if (creepWall(dt)) return
                stepBalls(dt)
                if (bricks.none { it.alive }) {
                    finishLevel()
                    return
                }
                balls.removeAll { it.y - World.BALL_R > height }
                if (balls.isEmpty()) loseLife()
            }
            else -> Unit
        }
    }

    fun applyPowerUp(type: PowerUp) {
        when (type) {
            PowerUp.WIDE -> wideTime = type.seconds
            PowerUp.SLOW -> slowTime = type.seconds
            PowerUp.FIRE -> fireTime = type.seconds
            PowerUp.LIFE -> lives = min(lives + 1, World.MAX_LIVES)
            PowerUp.MULTI -> {
                val sources = balls.toList()
                for (src in sources) {
                    for (angle in SPLIT_ANGLES) {
                        if (balls.size >= MAX_BALLS) break
                        val c = cos(angle)
                        val s = sin(angle)
                        balls += Ball(src.x, src.y, src.vx * c - src.vy * s, src.vx * s + src.vy * c)
                    }
                }
            }
        }
        score += POWER_UP_POINTS
        addText(paddleX, paddleY - 50f, type.label + "!")
        emit(GameEvent.POWER_UP)
    }

    private fun updateEffects(dt: Float) {
        for (b in bricks) if (b.flash > 0f) b.flash = max(0f, b.flash - dt)
        val pi = particles.iterator()
        while (pi.hasNext()) {
            val p = pi.next()
            p.life -= dt
            if (p.life <= 0f) {
                pi.remove()
                continue
            }
            p.vy += GRAVITY * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
        }
        val ti = texts.iterator()
        while (ti.hasNext()) {
            val t = ti.next()
            t.life -= dt
            t.y -= 70f * dt
            if (t.life <= 0f) ti.remove()
        }
    }

    /** Moves the wall down; returns true if it reached the red line (which costs a life). */
    private fun creepWall(dt: Float): Boolean {
        val speed = Difficulty.creepSpeed(level)
        if (speed <= 0f) return false
        wallDrop += speed * dt
        for (b in bricks) b.y = b.baseY + wallDrop
        if (lowestBrickBottom() < dangerY) return false
        // The wall got through: back up it goes, and a life is lost.
        wallDrop = 0f
        for (b in bricks) b.y = b.baseY
        addText(World.WIDTH / 2, dangerY - 40f, "The wall got you!")
        loseLife()
        return true
    }

    private fun easePaddle(dt: Float) {
        val base = Difficulty.paddleWidth(level)
        val target = if (wideTime > 0f) base * WIDE_FACTOR else base
        paddleWidth += (target - paddleWidth) * min(1f, dt * 10f)
        paddleX = paddleX.coerceIn(paddleWidth / 2, World.WIDTH - paddleWidth / 2)
    }

    private fun updateCapsules(dt: Float) {
        val top = paddleY - World.PADDLE_H / 2
        val bottom = paddleY + World.PADDLE_H / 2
        val left = paddleX - paddleWidth / 2
        val right = paddleX + paddleWidth / 2
        val it = capsules.iterator()
        while (it.hasNext()) {
            val c = it.next()
            c.y += CAPSULE_SPEED * dt
            val caught = c.y + World.CAPSULE_H / 2 >= top && c.y - World.CAPSULE_H / 2 <= bottom &&
                c.x + World.CAPSULE_W / 2 >= left && c.x - World.CAPSULE_W / 2 <= right
            if (caught) {
                it.remove()
                applyPowerUp(c.type)
            } else if (c.y - World.CAPSULE_H / 2 > height) {
                it.remove()
            }
        }
    }

    private fun stepBalls(dt: Float) {
        for (i in balls.indices) {
            val ball = balls[i]
            normalize(ball, currentSpeed)
            val steps = max(1, ceil(currentSpeed * dt / MAX_STEP).toInt())
            val sdt = dt / steps
            for (s in 0 until steps) {
                ball.x += ball.vx * sdt
                ball.y += ball.vy * sdt
                collideWalls(ball)
                collidePaddle(ball)
                collideBricks(ball)
                if (ball.y - World.BALL_R > height) break
            }
        }
    }

    /** Keeps every ball at the current speed and never too flat, so it can't bounce sideways forever. */
    private fun normalize(ball: Ball, speed: Float) {
        val len = hypot(ball.vx, ball.vy)
        if (len < 1e-3f) {
            ball.vx = 0f
            ball.vy = -speed
            return
        }
        ball.vx *= speed / len
        ball.vy *= speed / len
        val minVy = speed * MIN_VERTICAL
        if (abs(ball.vy) < minVy) {
            val sy = if (ball.vy < 0f) -1f else 1f
            val sx = if (ball.vx < 0f) -1f else 1f
            ball.vy = sy * minVy
            ball.vx = sx * sqrt(speed * speed - minVy * minVy)
        }
    }

    private fun collideWalls(ball: Ball) {
        val r = World.BALL_R
        if (ball.x < r) {
            ball.x = r
            if (ball.vx < 0f) {
                ball.vx = -ball.vx
                emit(GameEvent.WALL)
            }
        } else if (ball.x > World.WIDTH - r) {
            ball.x = World.WIDTH - r
            if (ball.vx > 0f) {
                ball.vx = -ball.vx
                emit(GameEvent.WALL)
            }
        }
        if (ball.y < r) {
            ball.y = r
            if (ball.vy < 0f) {
                ball.vy = -ball.vy
                emit(GameEvent.WALL)
            }
        }
    }

    private fun collidePaddle(ball: Ball) {
        if (ball.vy <= 0f) return
        val r = World.BALL_R
        val half = paddleWidth / 2
        if (ball.x + r < paddleX - half || ball.x - r > paddleX + half) return
        val surface = paddleSurfaceY(ball.x)
        if (ball.y + r < surface || ball.y > paddleY) return
        val shape = paddleShape
        if (shape == PaddleShape.SPLIT && abs(ball.x - paddleX) < splitGap / 2) return // straight through the gap
        speedBonus = min(speedBonus + SPEED_PER_PADDLE, MAX_SPEED_BONUS)
        val speed = currentSpeed
        if (shape == PaddleShape.CHEVRON) {
            // Each side is a tilted mirror: the bounce depends on how the ball came in, not just where it lands.
            val side = if (ball.x >= paddleX) 1f else -1f
            val nx = side * sin(CHEVRON_TILT)
            val ny = -cos(CHEVRON_TILT)
            val dot = ball.vx * nx + ball.vy * ny
            ball.vx -= 2f * dot * nx
            ball.vy -= 2f * dot * ny
            if (ball.vy > -speed * MIN_VERTICAL) ball.vy = -speed * MIN_VERTICAL
            val len = hypot(ball.vx, ball.vy)
            ball.vx *= speed / len
            ball.vy *= speed / len
        } else {
            // Where it lands sets the angle: centre = straight up, edges = up to 60° (Arc: sharper, up to ~72°).
            val offset = ((ball.x - paddleX) / (half + r)).coerceIn(-1f, 1f)
            val angle = if (shape == PaddleShape.ARC) {
                (if (offset < 0f) -1f else 1f) * abs(offset).pow(ARC_CURVE) * ARC_MAX_BOUNCE
            } else {
                offset * MAX_BOUNCE
            }
            ball.vx = speed * sin(angle)
            ball.vy = -speed * cos(angle)
        }
        ball.y = surface - r - 0.5f
        combo = 0
        emit(GameEvent.PADDLE)
    }

    private fun collideBricks(ball: Ball) {
        val r = World.BALL_R
        for (brick in bricks) {
            if (!brick.alive) continue
            val cx = ball.x.coerceIn(brick.x, brick.x + brick.w)
            val cy = ball.y.coerceIn(brick.y, brick.y + brick.h)
            var dx = ball.x - cx
            var dy = ball.y - cy
            val d2 = dx * dx + dy * dy
            if (d2 > r * r) continue
            if (fireTime > 0f) {
                // Fireball smashes straight through.
                hitBrick(brick, smash = true)
                continue
            }
            if (d2 == 0f) {
                // Centre ended up inside: leave by the nearest side.
                val l = ball.x - brick.x
                val rt = brick.x + brick.w - ball.x
                val t = ball.y - brick.y
                val b = brick.y + brick.h - ball.y
                val m = min(min(l, rt), min(t, b))
                dx = when (m) {
                    l -> -1f
                    rt -> 1f
                    else -> 0f
                }
                dy = if (dx != 0f) 0f else if (m == t) -1f else 1f
            }
            if (abs(dx) > abs(dy)) {
                ball.vx = if (dx > 0f) abs(ball.vx) else -abs(ball.vx)
                ball.x = if (dx > 0f) brick.x + brick.w + r else brick.x - r
            } else {
                ball.vy = if (dy > 0f) abs(ball.vy) else -abs(ball.vy)
                ball.y = if (dy > 0f) brick.y + brick.h + r else brick.y - r
            }
            hitBrick(brick, smash = false)
            return // one brick per step, so two touching bricks can't cancel each other's bounce
        }
    }

    private fun hitBrick(brick: Brick, smash: Boolean) {
        brick.hp = if (smash) 0 else brick.hp - 1
        brick.flash = FLASH_TIME
        if (brick.alive) {
            score += 5
            emit(GameEvent.BRICK_HIT)
            return
        }
        combo++
        val mult = min(combo, MAX_COMBO)
        val points = 10 * brick.maxHp * mult
        score += points
        val cx = brick.x + brick.w / 2
        val cy = brick.y + brick.h / 2
        addText(cx, cy, if (mult > 1) "+$points ×$mult" else "+$points")
        spawnParticles(brick)
        maybeDrop(cx, cy)
        emit(GameEvent.BRICK_BREAK)
    }

    private fun spawnParticles(brick: Brick) {
        if (particles.size > MAX_PARTICLES) return
        repeat(8) {
            val life = 0.45f + random.nextFloat() * 0.35f
            particles += Particle(
                x = brick.x + random.nextFloat() * brick.w,
                y = brick.y + random.nextFloat() * brick.h,
                vx = (random.nextFloat() - 0.5f) * 520f,
                vy = -random.nextFloat() * 320f + 60f,
                life = life,
                maxLife = life,
                row = brick.row,
                size = 5f + random.nextFloat() * 8f,
            )
        }
    }

    private fun maybeDrop(x: Float, y: Float) {
        if (capsules.size >= MAX_CAPSULES || random.nextFloat() >= Difficulty.dropChance(level)) return
        val options = PowerUp.entries.filter { it != PowerUp.LIFE || lives < World.MAX_LIVES }
        val weight = { p: PowerUp -> if (p == PowerUp.LIFE) Difficulty.lifeWeight(level) else p.weight }
        var roll = random.nextInt(options.sumOf { weight(it) })
        val type = options.first {
            roll -= weight(it)
            roll < 0
        }
        capsules += Capsule(type, x, y)
    }

    private fun loseLife() {
        lives -= 1
        combo = 0
        capsules.clear()
        if (lives <= 0) {
            lives = 0
            phase = Phase.GAME_OVER
            emit(GameEvent.GAME_OVER)
            return
        }
        emit(GameEvent.LOSE_LIFE)
        speedBonus *= 0.5f
        resetRound()
    }

    private fun finishLevel() {
        levelBonus = 100 * level + 50 * lives
        score += levelBonus
        capsules.clear()
        phase = Phase.LEVEL_CLEAR
        emit(GameEvent.LEVEL_CLEAR)
    }

    private fun resetRound() {
        balls.clear()
        capsules.clear()
        wideTime = 0f
        slowTime = 0f
        fireTime = 0f
        paddleWidth = Difficulty.paddleWidth(level)
        paddleX = World.WIDTH / 2
        combo = 0
        balls += Ball(paddleX, 0f)
        seatBall()
        aim = (if (random.nextBoolean()) 1f else -1f) * (0.25f + random.nextFloat() * 0.2f)
        phase = Phase.READY
        paused = false
        computeAimPath()
    }

    private fun seatBall() {
        val b = balls.firstOrNull() ?: return
        b.x = paddleX
        b.y = paddleSurfaceY(paddleX) - World.BALL_R - 1f
        b.vx = 0f
        b.vy = 0f
    }

    private fun buildBricks(rows: List<String>, extraHp: Int) {
        bricks.clear()
        wallDrop = 0f
        rows.forEachIndexed { r, line ->
            line.forEachIndexed { c, ch ->
                val hp = ch.digitToIntOrNull() ?: 0
                if (hp > 0 && c < World.COLS) {
                    bricks += Brick(
                        row = r,
                        col = c,
                        x = World.SIDE + c * (World.BRICK_W + World.GAP),
                        y = World.TOP + r * (World.BRICK_H + World.GAP),
                        w = World.BRICK_W,
                        h = World.BRICK_H,
                        maxHp = min(hp + extraHp, MAX_HP),
                    )
                }
            }
        }
    }

    /** Traces the shot from the ball: one wall bounce, stopping at the first brick. */
    private fun computeAimPath() {
        val start = balls.firstOrNull()
        if (start == null) {
            aimPointCount = 0
            return
        }
        val r = World.BALL_R
        var x = start.x
        var y = start.y
        var dx = sin(aim)
        var dy = -cos(aim)
        var travelled = 0f
        var nextDot = AIM_DOT_GAP
        var count = 0
        var bounces = 0
        while (travelled < AIM_LENGTH && count < MAX_AIM_POINTS) {
            x += dx * AIM_STEP
            y += dy * AIM_STEP
            travelled += AIM_STEP
            if (x < r) {
                x = r
                dx = -dx
                bounces++
            } else if (x > World.WIDTH - r) {
                x = World.WIDTH - r
                dx = -dx
                bounces++
            }
            if (y < r) {
                y = r
                dy = -dy
                bounces++
            }
            if (bounces > 1 || touchesBrick(x, y)) break
            if (travelled >= nextDot) {
                aimPoints[count * 2] = x
                aimPoints[count * 2 + 1] = y
                count++
                nextDot += AIM_DOT_GAP
            }
        }
        aimPointCount = count
    }

    private fun touchesBrick(x: Float, y: Float): Boolean {
        val r2 = World.BALL_R * World.BALL_R
        return bricks.any { b ->
            if (!b.alive) return@any false
            val dx = x - x.coerceIn(b.x, b.x + b.w)
            val dy = y - y.coerceIn(b.y, b.y + b.h)
            dx * dx + dy * dy <= r2
        }
    }

    private fun addText(x: Float, y: Float, text: String) {
        if (texts.size >= MAX_TEXTS) texts.removeAt(0)
        texts += FloatingText(x, y, text, 0.8f)
    }

    private fun emit(e: GameEvent) {
        if (events.size < 64) events += e
    }

    companion object {
        const val MAX_AIM = 1.13f // about 65° either side
        const val AIM_PER_UNIT = 0.0035f
        const val SPEED_PER_PADDLE = 5f
        const val MAX_SPEED_BONUS = 160f
        const val SLOW_FACTOR = 0.65f
        const val WIDE_FACTOR = 1.5f
        const val MAX_BOUNCE = 1.05f // about 60°
        const val MIN_VERTICAL = 0.22f
        const val MAX_DT = 1f / 30f
        const val MAX_STEP = 5f
        const val GRAVITY = 1400f
        const val CAPSULE_SPEED = 240f
        const val MAX_CAPSULES = 3
        const val MAX_BALLS = 8
        const val MAX_HP = 4
        const val MAX_COMBO = 5
        const val POWER_UP_POINTS = 25
        const val FLASH_TIME = 0.15f
        const val MAX_PARTICLES = 260
        const val MAX_TEXTS = 12
        const val DANGER_GAP = 150f
        const val ARC_SAG = 14f
        const val ARC_CURVE = 0.65f
        const val ARC_MAX_BOUNCE = 1.25f // about 72°
        const val CHEVRON_RISE = 16f
        const val CHEVRON_TILT = 0.35f // each face leans 20°
        const val SPLIT_GAP = 0.26f
        const val MAX_AIM_POINTS = 40
        const val AIM_LENGTH = 760f
        const val AIM_STEP = 4f
        const val AIM_DOT_GAP = 34f
        private val SPLIT_ANGLES = floatArrayOf(-0.45f, 0.45f)
    }
}
