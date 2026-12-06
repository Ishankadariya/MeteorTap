# Meteor Tap

Meteors are falling on a city at night. Tap them before they land. A normal meteor is worth 10 points, a golden one is worth 50, and every 5 hits in a row adds a combo bonus. When meteors hit the city 3 times the game ends. Your score goes to a leaderboard, and you can play again right away.

## How to open and run it
1. Unzip the project. In Android Studio choose **File > Open** and pick the `MeteorTap` folder.
2. Wait for the Gradle sync to finish. If Android Studio offers to upgrade the Gradle plugin, it is safe to accept.
3. Run it on a device or emulator. It needs Android 8.0 (API 26) or newer.

## Challenges included (15 of 18)

| # | Challenge | Where it is |
|---|-----------|-------------|
| 1 | Restart without closing the app | **Play Again** on the results screen starts a new round (`ResultActivity.finishWith` → `GameActivity.startNewGame`) |
| 2 | Screen rotation handled | The game state lives in a `ViewModel` (`GameViewModel`). Positions are stored as fractions of the screen, so the round carries on after rotation. The game pauses on rotation, and you tap to resume. |
| 3 | Second screen that passes data both ways | `GameActivity` sends the score, name and stats to `ResultActivity`, which sends back "play again" or "menu" (`registerForActivityResult`) |
| 4 | Array/database display that changes with user interaction | SQLite leaderboard (`ScoreDatabase`) filtered with a spinner. The difficulty description on the start screen also comes from a string array and changes with the spinner. |
| 5 | Text entry that affects the app | The player name shows in the app bar, the results and the leaderboard |
| 6 | Easter egg / cheat | Enter the name **STARDUST** for 9 lives (the score is marked ★). Tap the **moon 5 times quickly** for slow motion. |
| 7 | App bar with a button | Leaderboard (start), Pause/Resume and Quit (game), Share (results), Clear Scores (leaderboard) |
| 8 | Implicit intent | **Share** uses `ACTION_SEND` to send your score |
| 9 | Camera intent | **Take Avatar Photo** uses the camera app. The photo becomes your avatar on the start screen, in the game header and on the results screen. |
| 10 | Second language | Spanish (`values-es`). Set the device language to Español to see it. |
| 12 | Custom View with onDraw / onTouchEvent | `GameView` draws everything and handles taps |
| 13 | UI that looks like a picture built from shapes | Night city scene: gradient sky, twinkling stars, a moon with craters, two mountain ranges, buildings with lit windows |
| 14 | One animation | The meteor flies into the title on the start screen |
| 15 | Second animation tied to the first with an AnimatorSet | The title bounces and the meteor fades after it lands: `play(fly).before(bounce)` and `play(bounce).with(fade)` in `MainActivity.startIntroAnimation` |
| 16 | Animation that reacts to touch | Tapped meteors burst into particles with a floating "+points". The score label pulses on every hit. Tapping the title spins it. |
| 17 | App icon | Adaptive icon (`ic_launcher_foreground.xml`) |
| 18 | Dynamic text | Score, lives and best score update live. The Pause button text switches to Resume. The final score counts up. |

Not attempted: #11 (TalkBack). Labels and content descriptions are included, but a tap-speed game is not fully playable with TalkBack.

## Files
- `GameState.kt`: game rules (spawning, speed, scoring, lives, easter eggs)
- `GameView.kt`: custom View (drawing, game loop, touch)
- `GameViewModel.kt`: keeps the round alive across rotation
- `MainActivity.kt`: start screen
- `GameActivity.kt`: game screen
- `ResultActivity.kt`: results screen
- `LeaderboardActivity.kt`: high scores
- `ScoreDatabase.kt`: SQLite storage
- `AvatarStore.kt`: saves the camera avatar
