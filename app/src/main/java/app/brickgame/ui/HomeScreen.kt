package app.brickgame.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.brickgame.GameViewModel
import app.brickgame.R
import app.brickgame.game.PowerUp

@Composable
fun HomeScreen(vm: GameViewModel, onPlay: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Palette.Background),
    ) {
        DecorCircles()
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(40.dp))
            BrickLogo(Modifier.size(width = 230.dp, height = 130.dp))
            Spacer(Modifier.height(20.dp))
            Text("Bricks", color = Palette.Value, fontSize = 46.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                "Break every brick. Catch the power-ups.",
                color = Palette.Label,
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(28.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Best", vm.best.toString(), Modifier.weight(1f), icon = R.drawable.ic_trophy)
                StatCard("Top level", vm.topLevel.toString(), Modifier.weight(1f))
            }
            Spacer(Modifier.height(24.dp))
            if (vm.canContinue) {
                PillButton(
                    "Continue · Level ${vm.hud.level}",
                    R.drawable.ic_play,
                    onClick = onPlay,
                    modifier = Modifier.fillMaxWidth(),
                    primary = true,
                )
                Spacer(Modifier.height(12.dp))
                PillButton(
                    "New game",
                    R.drawable.ic_restart,
                    onClick = {
                        vm.startNewGame()
                        onPlay()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                PillButton(
                    "Play",
                    R.drawable.ic_play,
                    onClick = {
                        vm.startNewGame()
                        onPlay()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    primary = true,
                )
            }
            Spacer(Modifier.height(28.dp))
            Section {
                SettingRow(R.drawable.ic_volume, "Sound", vm.soundOn, vm::setSound)
                SettingRow(R.drawable.ic_vibration, "Vibration", vm.vibrationOn, vm::setVibration)
                Spacer(Modifier.height(10.dp))
                SensitivitySetting(
                    value = vm.sensitivity,
                    onChange = vm::changeSensitivity,
                    onDone = vm::saveSensitivity,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(16.dp))
            Section {
                Text("How to play", color = Palette.Value, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Before each launch, drag left or right to aim — the dotted line shows the shot — then tap. " +
                        "Once the ball is moving, drag in the strip under the paddle (or anywhere on the board) to slide it. " +
                        "Where the ball hits the paddle sets its angle: the edges send it wide. " +
                        "Bricks with dots take one hit per dot. Break bricks without touching the paddle for a combo. " +
                        "Each level gets harder: a faster ball, a narrower paddle and fewer power-ups. " +
                        "From level 5 the wall creeps down — if it reaches the red line you lose a life. " +
                        "The paddle changes shape too: Arc from level 4 (sharper angles), Split from level 7 " +
                        "(a gap in the middle) and Chevron from level 10 (bounces like a mirror off each side).",
                    color = Palette.Label,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                )
                Spacer(Modifier.height(14.dp))
                PowerUpRow(PowerUp.WIDE, "Wide paddle for 15 seconds")
                PowerUpRow(PowerUp.MULTI, "Splits the ball into three")
                PowerUpRow(PowerUp.SLOW, "Slows the ball for 10 seconds")
                PowerUpRow(PowerUp.FIRE, "Fireball smashes through bricks for 8 seconds")
                PowerUpRow(PowerUp.LIFE, "Extra life (up to 3)")
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun Section(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Palette.Card)
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        content()
    }
}

@Composable
private fun SettingRow(@DrawableRes icon: Int, label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = Palette.Label, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, color = Palette.Value, fontSize = 17.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Palette.Accent,
                uncheckedThumbColor = Palette.Label,
                uncheckedTrackColor = Palette.ButtonDisabled,
                uncheckedBorderColor = Palette.Label.copy(alpha = 0.5f),
            ),
        )
    }
}

@Composable
private fun PowerUpRow(type: PowerUp, text: String) {
    Row(
        Modifier.padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(width = 40.dp, height = 22.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(Palette.powerUp(type)),
            contentAlignment = Alignment.Center,
        ) {
            Text(Palette.letter(type), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.width(12.dp))
        Text(text, color = Palette.Label, fontSize = 15.sp)
    }
}

/** A little wall, ball and paddle for the title screen. */
@Composable
private fun BrickLogo(modifier: Modifier) {
    Canvas(modifier) {
        val cols = 5
        val rows = 4
        val gap = size.width * 0.025f
        val bw = (size.width - gap * (cols - 1)) / cols
        val bh = size.height * 0.13f
        val corner = CornerRadius(bh * 0.25f)
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (r == 3 && (c == 1 || c == 3)) continue // a couple already broken
                drawRoundRect(
                    Palette.row(r),
                    Offset(c * (bw + gap), r * (bh + gap)),
                    Size(bw, bh),
                    corner,
                )
            }
        }
        val ph = size.height * 0.08f
        val pw = size.width * 0.3f
        drawRoundRect(
            Palette.Paddle,
            Offset(size.width * 0.38f, size.height - ph),
            Size(pw, ph),
            CornerRadius(ph / 2),
        )
        drawCircle(Palette.Ball, ph * 0.8f, Offset(size.width * 0.62f, size.height * 0.74f))
    }
}
