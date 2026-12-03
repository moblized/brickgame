package app.brickgame.game

/**
 * Brick layouts, one string per row, [World.COLS] characters wide.
 * '.' = empty, '1'..'4' = how many hits the brick takes.
 * After the last layout the levels repeat with tougher bricks (see [extraHp]).
 */
object Levels {

    val layouts: List<List<String>> = listOf(
        // 1 — Classic wall
        listOf(
            "1111111",
            "1111111",
            "1111111",
            "1111111",
            "1111111",
        ),
        // 2 — Pyramid
        listOf(
            "...2...",
            "..121..",
            ".11211.",
            "1112111",
            "1111111",
            "1111111",
        ),
        // 3 — Checkerboard
        listOf(
            "2.2.2.2",
            ".1.1.1.",
            "2.2.2.2",
            ".1.1.1.",
            "2.2.2.2",
            ".1.1.1.",
        ),
        // 4 — Diamond
        listOf(
            "...3...",
            "..212..",
            ".21112.",
            "2111112",
            ".21112.",
            "..212..",
            "...2...",
        ),
        // 5 — Stripes
        listOf(
            "3333333",
            ".......",
            "2222222",
            "1111111",
            ".......",
            "2222222",
            "1111111",
        ),
        // 6 — Invader
        listOf(
            ".2...2.",
            "..2.2..",
            ".22222.",
            "22.2.22",
            "2222222",
            "2.222.2",
            "2.2.2.2",
        ),
        // 7 — Fortress
        listOf(
            "3311133",
            "3.....3",
            "3.222.3",
            "3.242.3",
            "3.222.3",
            "3.....3",
            "3333333",
        ),
        // 8 — Rainbow wall
        listOf(
            "2222222",
            "2222222",
            "3333333",
            "2222222",
            "2222222",
            "1111111",
            "1111111",
            "1111111",
        ),
    )

    fun layout(level: Int): List<String> = layouts[(level - 1).coerceAtLeast(0) % layouts.size]

    /**
     * Extra hits added to every brick once the layouts start repeating:
     * +1 from level 9, then one more every 4 levels (bricks top out at 4 hits).
     */
    fun extraHp(level: Int): Int =
        if (level <= layouts.size) 0 else 1 + (level - layouts.size - 1) / 4
}
