package app.brickgame.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import app.brickgame.game.PowerUp

object Palette {
    val Background = Color(0xFF1C1C1F)
    val Card = Color(0x14FFFFFF)
    val Decor = Color(0x0BFFFFFF)
    val Label = Color(0xFFC4C4CC)
    val Value = Color(0xFFE9E9EF)
    val Board = Color(0xFF111827)
    val Hint = Color(0xF2090D16)
    val Paddle = Color(0xFF00ACC1)
    val Ball = Color(0xFFF1F3F8)
    val Fire = Color(0xFFFF7043)
    val Button = Color(0xFF3D4562)
    val ButtonDisabled = Color(0x12FFFFFF)
    val Dialog = Color(0xFF26262B)
    val Accent = Paddle

    private val rows = listOf(
        Color(0xFFEF5350), // red
        Color(0xFFFFA726), // orange
        Color(0xFFFDD835), // yellow
        Color(0xFF66BB6A), // green
        Color(0xFF42A5F5), // blue
        Color(0xFF5C6BC0), // indigo
        Color(0xFFAB47BC), // purple
        Color(0xFFEC407A), // pink
    )

    fun row(i: Int): Color = rows[i % rows.size]

    fun powerUp(p: PowerUp): Color = when (p) {
        PowerUp.WIDE -> Color(0xFF26A69A)
        PowerUp.MULTI -> Color(0xFFAB47BC)
        PowerUp.SLOW -> Color(0xFF42A5F5)
        PowerUp.FIRE -> Fire
        PowerUp.LIFE -> Color(0xFFEC407A)
    }

    fun letter(p: PowerUp): String = when (p) {
        PowerUp.WIDE -> "W"
        PowerUp.MULTI -> "M"
        PowerUp.SLOW -> "S"
        PowerUp.FIRE -> "F"
        PowerUp.LIFE -> "+"
    }
}

@Composable
fun BricksTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Palette.Accent,
            onPrimary = Color.White,
            background = Palette.Background,
            surface = Palette.Dialog,
            onSurface = Palette.Value,
            onSurfaceVariant = Palette.Label,
        ),
        content = content,
    )
}
