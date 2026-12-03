package app.brickgame

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import app.brickgame.ui.BricksTheme
import app.brickgame.ui.GameScreen
import app.brickgame.ui.HomeScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            BricksTheme {
                val vm: GameViewModel = viewModel()
                var inGame by rememberSaveable { mutableStateOf(false) }
                if (inGame) {
                    GameScreen(vm, onBack = {
                        vm.onAppPaused()
                        inGame = false
                    })
                } else {
                    HomeScreen(vm, onPlay = { inGame = true })
                }
            }
        }
    }
}
