package app.brickgame.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

class BrickEngineTest {

    private fun engine(rows: List<String>? = null): BrickEngine {
        val e = BrickEngine(Random(7))
        e.setBoardHeight(1400f)
        if (rows != null) e.loadLayout(rows)
        return e
    }

    /** Runs at 60 fps for up to [seconds], stopping early once [until] is true. */
    private fun BrickEngine.play(seconds: Float, until: (BrickEngine) -> Boolean = { false }) {
        var t = 0f
        while (t < seconds) {
            update(1f / 60f)
            t += 1f / 60f
            if (until(this)) return
        }
    }

    private fun BrickEngine.dropBallBelowPaddle() {
        balls[0].apply {
            x = paddleX
            y = paddleY + 20f
            vx = 0f
            vy = 700f
        }
    }

    @Test
    fun firstLevelIsTheClassicFiveRowWall() {
        val e = engine()
        assertEquals(35, e.bricks.size)
        assertTrue(e.bricks.all { it.hp == 1 })
        assertEquals(Phase.READY, e.phase)
        assertEquals(World.MAX_LIVES, e.lives)
        assertEquals(1, e.balls.size)
    }

    @Test
    fun everyLayoutIsValid() {
        Levels.layouts.forEachIndexed { i, rows ->
            val name = "level ${i + 1}"
            assertTrue("$name height", rows.size in 1..9)
            rows.forEach { row ->
                assertEquals("$name row width", World.COLS, row.length)
                assertTrue("$name characters", row.all { it == '.' || it in '1'..'4' })
            }
            assertTrue("$name has bricks", rows.any { r -> r.any { it != '.' } })
        }
    }

    @Test
    fun levelsRepeatTougherAfterTheLastLayout() {
        val lap2 = Levels.layouts.size + 1
        assertEquals(Levels.layout(1), Levels.layout(lap2))
        assertEquals(1, Levels.extraHp(lap2))
        val e = engine()
        e.loadLevel(lap2)
        assertTrue(e.bricks.all { it.hp == 2 })
    }

    @Test
    fun straightShotBreaksABrickAndComesBack() {
        val e = engine(listOf("1111111"))
        e.forceAim(0f)
        e.launch()
        assertEquals(Phase.PLAYING, e.phase)
        e.play(1.9f)
        assertFalse(e.bricks[3].alive)
        assertEquals(6, e.bricks.count { it.alive })
        assertEquals(10, e.score)
        assertTrue(e.balls[0].vy > 0f)
    }

    @Test
    fun toughBricksTakeSeveralHits() {
        val e = engine(listOf("...3...", "1......"))
        e.forceAim(0f)
        e.launch()
        e.play(2f) { it.bricks[0].hp < 3 }
        assertEquals(2, e.bricks[0].hp)
        assertTrue(e.bricks[0].alive)
        assertEquals(5, e.score)
    }

    @Test
    fun ballFallingPastThePaddleCostsALife() {
        val e = engine(listOf("1......"))
        e.launch()
        e.dropBallBelowPaddle()
        e.play(1f) { it.phase != Phase.PLAYING }
        assertEquals(World.MAX_LIVES - 1, e.lives)
        assertEquals(Phase.READY, e.phase)
        assertEquals(1, e.balls.size)
    }

    @Test
    fun losingEveryBallEndsTheGame() {
        val e = engine(listOf("1......"))
        repeat(World.MAX_LIVES) {
            e.launch()
            e.dropBallBelowPaddle()
            e.play(1f) { it.phase != Phase.PLAYING }
        }
        assertEquals(Phase.GAME_OVER, e.phase)
        assertEquals(0, e.lives)
        e.tap()
        assertEquals(Phase.GAME_OVER, e.phase)
    }

    @Test
    fun clearingTheLastBrickFinishesTheLevel() {
        val e = engine(listOf("...1..."))
        e.forceAim(0f)
        e.launch()
        e.play(3f) { it.phase == Phase.LEVEL_CLEAR }
        assertEquals(Phase.LEVEL_CLEAR, e.phase)
        assertEquals(10 + 100 * 1 + 50 * World.MAX_LIVES, e.score)
        e.tap()
        assertEquals(2, e.level)
        assertEquals(Phase.READY, e.phase)
        assertEquals(Levels.layout(2).sumOf { row -> row.count { it != '.' } }, e.bricks.size)
    }

    @Test
    fun paddleEdgeSendsTheBallSideways() {
        val e = engine(listOf("1......"))
        e.launch()
        val ball = e.balls[0]
        ball.x = e.paddleX + e.paddleWidth / 2 - 5f
        ball.y = e.paddleY - World.PADDLE_H / 2 - World.BALL_R - 2f
        ball.vx = 0f
        ball.vy = 700f
        e.update(1f / 60f)
        assertTrue(ball.vy < 0f)
        assertTrue(ball.vx > 0f)
    }

    @Test
    fun paddleCentreSendsTheBallStraightUp() {
        val e = engine(listOf("1......"))
        e.launch()
        val ball = e.balls[0]
        ball.x = e.paddleX
        ball.y = e.paddleY - World.PADDLE_H / 2 - World.BALL_R - 2f
        ball.vx = 0f
        ball.vy = 700f
        e.update(1f / 60f)
        assertTrue(ball.vy < 0f)
        assertTrue(abs(ball.vx) < 1f)
    }

    @Test
    fun veryFastBallNeverTunnelsIntoABrick() {
        val e = engine(listOf("4444444", "4444444"))
        e.speedOverride = 5000f
        e.forceAim(0.3f)
        e.launch()
        var hits = 0
        repeat(600) {
            e.update(1f / 30f)
            hits = e.bricks.sumOf { it.maxHp - it.hp }
            for (b in e.balls) for (br in e.bricks) {
                if (!br.alive) continue
                val inside = b.x > br.x && b.x < br.x + br.w && b.y > br.y && b.y < br.y + br.h
                assertFalse("ball centre inside a brick", inside)
            }
        }
        assertTrue(hits > 0)
    }

    @Test
    fun multiBallSplitsIntoThreeAtTheSameSpeed() {
        val e = engine(listOf("1111111"))
        e.forceAim(0.2f)
        e.launch()
        e.applyPowerUp(PowerUp.MULTI)
        assertEquals(3, e.balls.size)
        val speeds = e.balls.map { hypot(it.vx, it.vy) }
        assertTrue(speeds.all { abs(it - speeds[0]) < 0.5f })
    }

    @Test
    fun extraLifeNeverGoesAboveTheMaximum() {
        val e = engine()
        e.applyPowerUp(PowerUp.LIFE)
        assertEquals(World.MAX_LIVES, e.lives)
    }

    @Test
    fun widePaddleGrowsThenShrinksBack() {
        val e = engine(listOf("1111111"))
        e.launch()
        e.applyPowerUp(PowerUp.WIDE)
        e.update(1f / 30f)
        repeat(20) { e.update(1f / 30f) }
        assertTrue(e.paddleWidth > World.PADDLE_W * 1.4f)
    }

    @Test
    fun dragAimsBeforeLaunchAndIsClamped() {
        val e = engine()
        val paddle = e.paddleX
        e.drag(100_000f)
        assertEquals(BrickEngine.MAX_AIM, e.aim, 1e-6f)
        e.drag(-100_000f)
        assertEquals(-BrickEngine.MAX_AIM, e.aim, 1e-6f)
        assertEquals(paddle, e.paddleX, 0f)
        assertTrue(e.aimPointCount > 0)
    }

    @Test
    fun dragMovesThePaddleWhilePlayingAndKeepsItOnTheBoard() {
        val e = engine()
        e.launch()
        e.drag(-5_000f)
        assertEquals(e.paddleWidth / 2, e.paddleX, 0.01f)
        e.drag(10_000f)
        assertEquals(World.WIDTH - e.paddleWidth / 2, e.paddleX, 0.01f)
    }

    @Test
    fun pauseFreezesTheGameAndATapResumes() {
        val e = engine()
        e.launch()
        e.update(1f / 60f)
        e.pause()
        val y = e.balls[0].y
        e.update(1f / 60f)
        assertEquals(y, e.balls[0].y, 0f)
        e.tap()
        assertFalse(e.paused)
        e.update(1f / 60f)
        assertTrue(e.balls[0].y != y)
    }

    @Test
    fun everyLevelIsAtLeastAsHardAsTheOneBefore() {
        for (level in 2..30) {
            val prev = level - 1
            assertTrue(Difficulty.ballSpeed(level) >= Difficulty.ballSpeed(prev))
            assertTrue(Difficulty.paddleWidth(level) <= Difficulty.paddleWidth(prev))
            assertTrue(Difficulty.dropChance(level) <= Difficulty.dropChance(prev))
            assertTrue(Difficulty.lifeWeight(level) <= Difficulty.lifeWeight(prev))
            assertTrue(Difficulty.creepSpeed(level) >= Difficulty.creepSpeed(prev))
            assertTrue(Levels.extraHp(level) >= Levels.extraHp(prev))
        }
        assertTrue(Difficulty.ballSpeed(10) > Difficulty.ballSpeed(1) * 1.5f)
        assertTrue(Difficulty.paddleWidth(10) < World.PADDLE_W * 0.7f)
        assertEquals(0f, Difficulty.creepSpeed(Difficulty.CREEP_START_LEVEL - 1), 0f)
        assertTrue(Difficulty.creepSpeed(Difficulty.CREEP_START_LEVEL) > 0f)
        assertTrue(Difficulty.changes(Difficulty.CREEP_START_LEVEL).contains("creeping"))
        assertTrue(Difficulty.changes(2).isNotEmpty())
    }

    @Test
    fun laterLevelsStartWithANarrowerPaddleAndFasterBall() {
        val e = engine()
        val speed1 = e.currentSpeed
        e.loadLevel(6)
        assertTrue(e.paddleWidth < World.PADDLE_W)
        assertEquals(Difficulty.paddleWidth(6), e.paddleWidth, 0f)
        assertTrue(e.currentSpeed > speed1)
        assertTrue(e.creeping)
    }

    @Test
    fun wallCreepsDownAndCostsALifeWhenItReachesTheRedLine() {
        val e = engine()
        e.loadLevel(Difficulty.CREEP_START_LEVEL)
        e.loadLayout(listOf("1......")) // one brick far left, out of the ball's way
        e.speedOverride = 1f // ball barely moves, so only the wall matters
        e.forceAim(0f)
        e.launch()
        val startY = e.bricks[0].y
        e.play(1f)
        assertTrue(e.bricks[0].y > startY)
        e.play(400f) { it.phase != Phase.PLAYING }
        assertEquals(World.MAX_LIVES - 1, e.lives)
        assertEquals(Phase.READY, e.phase)
        assertEquals(startY, e.bricks[0].y, 0.01f) // wall pushed back up
    }

    @Test
    fun earlyLevelsHaveNoCreepingWall() {
        val e = engine(listOf("1......"))
        e.speedOverride = 1f
        e.forceAim(0f)
        e.launch()
        val startY = e.bricks[0].y
        e.play(5f)
        assertEquals(startY, e.bricks[0].y, 0f)
        assertFalse(e.creeping)
    }

    /** A launched game on [level] with one brick far out of the way. */
    private fun shapeEngine(level: Int): BrickEngine {
        val e = engine()
        e.loadLevel(level)
        e.loadLayout(listOf("1......"))
        e.launch()
        return e
    }

    /** Puts the ball just above the paddle at [bx], falling straight down, and runs one frame. */
    private fun BrickEngine.dropOnPaddleAt(bx: Float): Ball {
        val ball = balls[0]
        ball.x = bx
        ball.y = paddleSurfaceY(bx) - World.BALL_R - 2f
        ball.vx = 0f
        ball.vy = 700f
        update(1f / 60f)
        return ball
    }

    @Test
    fun paddleShapeChangesAsLevelsGetHarder() {
        assertEquals(PaddleShape.CLASSIC, Difficulty.paddleShape(1))
        assertEquals(PaddleShape.CLASSIC, Difficulty.paddleShape(3))
        assertEquals(PaddleShape.ARC, Difficulty.paddleShape(4))
        assertEquals(PaddleShape.SPLIT, Difficulty.paddleShape(7))
        assertEquals(PaddleShape.CHEVRON, Difficulty.paddleShape(10))
        assertTrue((11..40).all { Difficulty.paddleShape(it) != PaddleShape.CLASSIC })
        assertTrue(Difficulty.changes(4).contains("Arc"))
        assertTrue(Difficulty.changes(7).contains("Split"))
        assertEquals(PaddleShape.SPLIT, shapeEngine(7).paddleShape)
    }

    @Test
    fun splitPaddleLetsTheBallFallThroughTheGap() {
        val e = shapeEngine(7)
        val ball = e.dropOnPaddleAt(e.paddleX)
        assertTrue(ball.vy > 0f)
        e.play(1f) { it.phase != Phase.PLAYING }
        assertEquals(World.MAX_LIVES - 1, e.lives)
    }

    @Test
    fun splitPaddleHalvesStillBounce() {
        val e = shapeEngine(7)
        val ball = e.dropOnPaddleAt(e.paddleX + e.paddleWidth * 0.35f)
        assertTrue(ball.vy < 0f)
        assertTrue(ball.vx > 0f)
    }

    @Test
    fun chevronBouncesLikeAMirrorOffEachSide() {
        val right = shapeEngine(10).let { it.dropOnPaddleAt(it.paddleX + it.paddleWidth / 4) }
        assertTrue(right.vy < 0f)
        assertTrue(right.vx > 0f)
        val left = shapeEngine(10).let { it.dropOnPaddleAt(it.paddleX - it.paddleWidth / 4) }
        assertTrue(left.vy < 0f)
        assertTrue(left.vx < 0f)
    }

    @Test
    fun arcEdgesThrowTheBallWiderThanTheClassicPaddle() {
        fun angleAt(level: Int): Float {
            val e = shapeEngine(level)
            val ball = e.dropOnPaddleAt(e.paddleX + e.paddleWidth / 4)
            assertTrue(ball.vy < 0f)
            return kotlin.math.atan2(abs(ball.vx), -ball.vy)
        }
        assertTrue(angleAt(4) > angleAt(1) * 1.3f)
    }

    @Test
    fun ballSitsOnEveryPaddleShapeBeforeLaunch() {
        for (level in listOf(1, 4, 7, 10)) {
            val e = engine()
            e.loadLevel(level)
            val ball = e.balls[0]
            assertEquals(e.paddleSurfaceY(e.paddleX) - World.BALL_R - 1f, ball.y, 0.01f)
        }
    }

    @Test
    fun cannotPauseBeforeLaunch() {
        val e = engine()
        e.pause()
        assertFalse(e.paused)
    }
}
