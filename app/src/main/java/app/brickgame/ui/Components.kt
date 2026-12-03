package app.brickgame.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.brickgame.GameViewModel
import app.brickgame.R

/** The soft overlapping circles behind everything, like the original game's background. */
@Composable
fun DecorCircles(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawCircle(Palette.Decor, w * 0.34f, Offset(w * 0.28f, h * 0.25f))
        drawCircle(Palette.Decor, w * 0.25f, Offset(w * 0.89f, h * 0.21f))
        drawCircle(Palette.Decor, w * 0.16f, Offset(w * 0.28f, h * 0.79f))
        drawCircle(Palette.Decor, w * 0.27f, Offset(w * 0.97f, h * 0.82f))
        drawCircle(Palette.Decor, w * 0.19f, Offset(w * 0.55f, h * 0.94f))
    }
}

@Composable
fun TopBar(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
    ) {
        CircleIconButton(R.drawable.ic_back, "Back", onBack)
        Spacer(Modifier.width(16.dp))
        Text(title, color = Palette.Value, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        actions()
    }
}

@Composable
fun CircleIconButton(
    @DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Box(
        modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Palette.Card)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = description,
            tint = if (enabled) Palette.Value else Palette.Label.copy(alpha = 0.35f),
        )
    }
}

@Composable
fun StatCard(label: String, value: String, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Palette.Card)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(painterResource(icon), contentDescription = null, tint = Palette.Label, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(label, color = Palette.Label, fontSize = 15.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp, maxLines = 1)
        }
        Spacer(Modifier.height(12.dp))
        Text(value, color = Palette.Value, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** Rounded button like the Pause / Start over pair under the board. */
@Composable
fun PillButton(
    text: String,
    @DrawableRes icon: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
) {
    val bg = when {
        !enabled -> Palette.ButtonDisabled
        primary -> Palette.Accent
        else -> Palette.Button
    }
    val fg = if (enabled) Color.White else Palette.Label.copy(alpha = 0.4f)
    Row(
        modifier
            .height(54.dp)
            .clip(RoundedCornerShape(27.dp))
            .background(bg)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 26.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(text, color = fg, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** A dimmed card shown over the board (paused, level cleared, game over). */
@Composable
fun BoardOverlay(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .padding(28.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Palette.Hint)
                // Taps on the card itself stay here (so using its slider doesn't resume the game).
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            content()
        }
    }
}

@Composable
fun OverlayTitle(text: String) {
    Text(text, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
}

@Composable
fun OverlayLine(text: String, color: Color = Palette.Label) {
    Text(
        text,
        color = color,
        fontSize = 16.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 6.dp),
    )
}

/** Paddle/aim sensitivity slider, shared by the home screen and the pause card. */
@Composable
fun SensitivitySetting(
    value: Float,
    onChange: (Float) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    showHint: Boolean = true,
) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_tune), contentDescription = null, tint = Palette.Label, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            Text("Sensitivity", color = Palette.Value, fontSize = 17.sp, modifier = Modifier.weight(1f))
            Text(formatSensitivity(value), color = Palette.Accent, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            onValueChangeFinished = onDone,
            valueRange = GameViewModel.MIN_SENSITIVITY..GameViewModel.MAX_SENSITIVITY,
            steps = GameViewModel.SENSITIVITY_STEPS,
            colors = SliderDefaults.colors(
                thumbColor = Palette.Accent,
                activeTrackColor = Palette.Accent,
                inactiveTrackColor = Palette.ButtonDisabled,
                activeTickColor = Color.White.copy(alpha = 0.5f),
                inactiveTickColor = Palette.Label.copy(alpha = 0.4f),
            ),
            modifier = Modifier.semantics { contentDescription = "Sensitivity" },
        )
        if (showHint) {
            Text(
                "How far the paddle moves for each finger movement (and how fast the aim swings). " +
                    "1× follows your finger exactly; higher needs less thumb travel.",
                color = Palette.Label,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
        }
    }
}

/** 1 → "1×", 1.25 → "1.25×", 0.5 → "0.5×". */
fun formatSensitivity(value: Float): String {
    val rounded = Math.round(value * 4) / 4.0
    return if (rounded % 1.0 == 0.0) "${rounded.toInt()}×" else "$rounded×"
}
