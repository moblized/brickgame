package app.brickgame.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.brickgame.GameViewModel
import app.brickgame.R
import app.brickgame.game.Difficulty
import app.brickgame.game.Phase
import app.brickgame.game.PowerUp
import app.brickgame.game.World

@Composable
fun GameScreen(vm: GameViewModel, onBack: () -> Unit) {
    val hud = vm.hud
    var confirmRestart by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { vm.onAppPaused() }

    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    LaunchedEffect(vm) {
        vm.ensureStarted()
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0f else (now - last) / 1_000_000_000f
                last = now
                vm.frame(dt)
            }
        }
    }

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
                .padding(horizontal = 20.dp),
        ) {
            TopBar("Bricks", onBack) {
                // Pause and Start over live up here, out of the way of your thumb.
                CircleIconButton(
                    icon = if (hud.paused) R.drawable.ic_play else R.drawable.ic_pause,
                    description = if (hud.paused) "Resume" else "Pause",
                    onClick = vm::togglePause,
                    enabled = hud.phase == Phase.PLAYING,
                )
                Spacer(Modifier.width(10.dp))
                CircleIconButton(
                    icon = R.drawable.ic_restart,
                    description = "Start over",
                    onClick = {
                        if (vm.hasProgress()) {
                            if (hud.phase == Phase.PLAYING && !hud.paused) vm.togglePause()
                            confirmRestart = true
                        } else {
                            vm.startNewGame()
                        }
                    },
                )
            }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Score", hud.score.toString(), Modifier.weight(1f))
                StatCard("Best", vm.best.toString(), Modifier.weight(1f), icon = R.drawable.ic_trophy)
                StatCard("Lives", "${hud.lives}/${World.MAX_LIVES}", Modifier.weight(1f))
            }
            InfoRow(hud.level, hud.wide, hud.slow, hud.fire)
            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.BottomCenter,
            ) {
                // The board runs down to the bottom of the screen; never squatter than 1:1.05 or taller
                // than 1:1.8, so the game feels the same on every phone.
                val w = minOf(maxWidth, maxHeight / 1.05f)
                val h = minOf(maxHeight, w * 1.8f)
                GameBoard(vm, Modifier.size(w, h))
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (confirmRestart) {
        AlertDialog(
            onDismissRequest = { confirmRestart = false },
            containerColor = Palette.Dialog,
            title = { Text("Start over?", color = Palette.Value) },
            text = { Text("You'll lose this game's score and go back to level 1.", color = Palette.Label) },
            confirmButton = {
                TextButton(onClick = {
                    confirmRestart = false
                    vm.startNewGame()
                }) { Text("Start over", color = Palette.Accent, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestart = false }) { Text("Cancel", color = Palette.Label) }
            },
        )
    }
}

@Composable
private fun InfoRow(level: Int, wide: Int, slow: Int, fire: Int) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "Level $level · ${Difficulty.paddleShape(level).label} paddle",
            color = Palette.Label,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.weight(1f))
        if (wide > 0) EffectChip(PowerUp.WIDE, wide)
        if (slow > 0) EffectChip(PowerUp.SLOW, slow)
        if (fire > 0) EffectChip(PowerUp.FIRE, fire)
    }
}

@Composable
private fun EffectChip(type: PowerUp, seconds: Int) {
    Row(
        Modifier
            .padding(start = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Palette.Card)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(Palette.powerUp(type)),
        )
        Spacer(Modifier.width(6.dp))
        Text("${type.label} ${seconds}s", color = Palette.Value, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun GameBoard(vm: GameViewModel, modifier: Modifier) {
    val engine = vm.engine
    val hud = vm.hud
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val pointsStyle = remember { TextStyle(color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
    val capsuleStyle = remember { TextStyle(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold) }

    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Palette.Board)
            .onSizeChanged { if (it.width > 0) engine.setBoardHeight(World.WIDTH * it.height / it.width) }
            .pointerInput(vm) {
                boardGestures(
                    onDrag = { dxPx -> vm.drag(dxPx * World.WIDTH / size.width) },
                    onTap = vm::tap,
                )
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            vm.frameTick.longValue // redraw every frame
            drawGame(engine, measurer, pointsStyle, capsuleStyle)
        }

        if (hud.paused) {
            BoardOverlay {
                OverlayTitle("Paused")
                OverlayLine("Tap outside the card to resume")
                Spacer(Modifier.height(16.dp))
                SensitivitySetting(
                    value = vm.sensitivity,
                    onChange = vm::changeSensitivity,
                    onDone = vm::saveSensitivity,
                    modifier = Modifier.fillMaxWidth(),
                    showHint = false,
                )
                Spacer(Modifier.height(12.dp))
                PillButton("Resume", R.drawable.ic_play, onClick = vm::togglePause, primary = true)
            }
        } else {
            when (hud.phase) {
                Phase.READY -> Box(
                    Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Palette.Hint)
                        .padding(horizontal = 22.dp, vertical = 12.dp),
                ) {
                    Text("Drag to aim, tap to launch", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
                Phase.LEVEL_CLEAR -> BoardOverlay {
                    OverlayTitle("Level ${hud.level} cleared!")
                    OverlayLine("+${engine.levelBonus} bonus", Palette.Accent)
                    val next = Difficulty.changes(hud.level + 1)
                    if (next.isNotEmpty()) OverlayLine("Level ${hud.level + 1}: $next")
                    Spacer(Modifier.height(18.dp))
                    PillButton("Next level", R.drawable.ic_play, onClick = vm::nextLevel, primary = true)
                }
                Phase.GAME_OVER -> BoardOverlay {
                    OverlayTitle("Game over")
                    OverlayLine("Score ${hud.score}  ·  Level ${hud.level}")
                    if (vm.newBest) OverlayLine("New best!", Palette.row(2))
                    Spacer(Modifier.height(18.dp))
                    PillButton("Play again", R.drawable.ic_restart, onClick = vm::startNewGame, primary = true)
                }
                Phase.PLAYING -> Unit
            }
        }
    }
}

/** Any drag moves things sideways (aim before launch, paddle after); a touch that barely moves is a tap. */
private suspend fun PointerInputScope.boardGestures(onDrag: (Float) -> Unit, onTap: () -> Unit) {
    awaitEachGesture {
        val down = awaitFirstDown()
        val slop = viewConfiguration.touchSlop
        var last = down.position
        var travelled = 0f
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            val delta = change.position - last
            last = change.position
            travelled += delta.getDistance()
            if (delta.x != 0f) onDrag(delta.x)
            change.consume()
        }
        if (travelled < slop) onTap()
    }
}
