package app.brickgame.game

import kotlin.math.max
import kotlin.math.min

/**
 * How hard each level is. Everything ramps up with the level number:
 * - the ball starts faster (until level 10)
 * - the paddle gets narrower (until level 10)
 * - power-ups drop less often, and extra lives get rarer
 * - from level 5 the brick wall creeps down, faster each level; if it reaches the red line you lose a life
 * - after the 8 layouts the walls repeat with tougher bricks (see [Levels.extraHp])
 */
object Difficulty {
    const val BASE_SPEED = 720f
    const val SPEED_PER_LEVEL = 55f
    const val MAX_START_SPEED = 1215f
    const val PADDLE_SHRINK_PER_LEVEL = 8f
    const val MIN_PADDLE_W = 148f
    const val CREEP_START_LEVEL = 5
    const val MAX_CREEP = 12f

    /** Ball speed at the start of a level, in world units per second (paddle hits add a little more). */
    fun ballSpeed(level: Int): Float = min(BASE_SPEED + (level - 1) * SPEED_PER_LEVEL, MAX_START_SPEED)

    fun paddleWidth(level: Int): Float = max(World.PADDLE_W - (level - 1) * PADDLE_SHRINK_PER_LEVEL, MIN_PADDLE_W)

    /** Chance that a broken brick drops a power-up. */
    fun dropChance(level: Int): Float = max(0.14f - (level - 1) * 0.01f, 0.06f)

    /** How likely an extra life is among the power-ups (others keep their own weights). */
    fun lifeWeight(level: Int): Int = max(12 - (level - 1), 3)

    /** How fast the brick wall moves down, world units per second (0 = it stays put). */
    fun creepSpeed(level: Int): Float =
        if (level < CREEP_START_LEVEL) 0f else min(4f + (level - CREEP_START_LEVEL), MAX_CREEP)

    /** One line for the level-cleared card: what changes in [level]. */
    fun changes(level: Int): String {
        val prev = level - 1
        val notes = buildList {
            if (level == CREEP_START_LEVEL) {
                add("The wall starts creeping down. Don't let it reach the red line!")
            } else if (creepSpeed(level) > creepSpeed(prev)) {
                add("The wall creeps faster.")
            }
            if (Levels.extraHp(level) > Levels.extraHp(prev)) add("Every brick takes one more hit.")
            val faster = ballSpeed(level) > ballSpeed(prev)
            val narrower = paddleWidth(level) < paddleWidth(prev)
            when {
                faster && narrower -> add("Faster ball, narrower paddle.")
                faster -> add("Faster ball.")
                narrower -> add("Narrower paddle.")
            }
        }
        return notes.joinToString(" ")
    }
}
