# Bricks

A brick-breaker game for Android. Aim your shot, launch the ball, and smash through eight walls of rainbow bricks — then do it again, faster and tougher.

**Get the game:** on your phone, open [the latest release](../../releases/latest), download the `.apk` and open it. New releases install over the old one and keep your best score and settings.

## How to play

- **Drag to aim, tap to launch.** Before each launch a dotted line shows where the shot will go (including one wall bounce).
- **Drag to move the paddle** once the ball is moving. The paddle sits above an empty strip marked *drag here* at the bottom of the board, so your thumb never covers it. Dragging anywhere else on the board works too — the paddle follows your finger's movement, not its position.
- **Where the ball hits the paddle sets its angle** — the middle sends it straight up, the edges send it wide.
- **Tough bricks** have dots: one hit per dot. They darken as they crack.
- **Combos:** break bricks one after another without the ball touching the paddle and each one is worth more (up to ×5), with rising pitch.
- **3 lives.** Clearing a level gives a bonus of 100 × level + 50 per life left.

### Power-ups

About one broken brick in seven drops a capsule. Catch it with the paddle:

| Capsule | Effect |
| --- | --- |
| **W** Wide | Paddle 50% wider for 15 seconds |
| **M** Multi | The ball splits into three |
| **S** Slow | Ball slows down for 10 seconds |
| **F** Fire | The ball smashes straight through bricks for 8 seconds |
| **+** Life | Extra life (up to 3) |

Active timers show above the board.

### Levels

1. Classic wall · 2. Pyramid · 3. Checkerboard · 4. Diamond · 5. Stripes · 6. Invader · 7. Fortress · 8. Rainbow wall

After level 8 the walls come round again with every brick one hit tougher, and the ball keeps getting faster (up to a cap). The ball also speeds up a little each time it hits the paddle within a level.

## Features

- Dark look with Score / Best / Lives cards. Pause and Start over are the round buttons at the top right (Start over asks first if you'd lose a game in progress), so nothing sits under the board.
- Best score and top level are saved.
- Sound effects synthesized in code (no audio files) and short vibration taps — both can be switched off on the home screen.
- Pauses itself when you leave the app; the screen stays on while you play.
- Leave mid-game and the home screen offers **Continue**.

## Building

Every push to `main` runs the unit tests, builds a signed release APK and publishes it under [Releases](../../releases) (see `.github/workflows/build.yml`).

To build yourself: open the project in Android Studio, or run `./gradlew assembleRelease` (JDK 17+ and the Android SDK needed). The APK is signed with the shared key in `keystore/` so any build installs over any other — fine for sideloading, not for the Play Store.

## Code map

- `game/BrickEngine.kt` — the whole game (physics, bricks, power-ups, scoring) in plain Kotlin, no Android code, covered by `BrickEngineTest`.
- `game/Levels.kt` — the brick layouts as text, easy to edit: `.` empty, `1`–`4` hits.
- `ui/GameScreen.kt`, `ui/BoardRenderer.kt` — the game screen and the canvas drawing.
- `ui/HomeScreen.kt` — title screen, settings and how-to.
- `audio/` — sound synthesis and vibration.
