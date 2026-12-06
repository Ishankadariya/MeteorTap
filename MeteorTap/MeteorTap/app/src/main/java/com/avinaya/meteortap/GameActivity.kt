package com.avinaya.meteortap

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

/** The game screen: HUD + GameView. Launches the results screen when the game ends. */
class GameActivity : AppCompatActivity(), GameView.Listener {

    private val viewModel: GameViewModel by viewModels()

    private lateinit var gameView: GameView
    private lateinit var scoreText: TextView
    private lateinit var livesText: TextView
    private lateinit var bestText: TextView
    private lateinit var db: ScoreDatabase

    private var playerName = ""
    private var difficulty = 1
    private var cheat = false
    private var bestScore = 0

    // Results screen passes back what the player chose: play again or go to the menu.
    private val resultLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val action = result.data?.getStringExtra(ResultActivity.EXTRA_ACTION)
            if (result.resultCode == RESULT_OK && action == ResultActivity.ACTION_PLAY_AGAIN) {
                startNewGame()
            } else {
                finish()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_game)

        gameView = findViewById(R.id.game_view)
        scoreText = findViewById(R.id.score_text)
        livesText = findViewById(R.id.lives_text)
        bestText = findViewById(R.id.best_text)
        db = ScoreDatabase(this)

        playerName = intent.getStringExtra(EXTRA_NAME) ?: getString(R.string.default_player)
        difficulty = intent.getIntExtra(EXTRA_DIFFICULTY, 1).coerceIn(0, 2)
        cheat = intent.getBooleanExtra(EXTRA_CHEAT, false)

        val difficultyNames = resources.getStringArray(R.array.difficulties)
        supportActionBar?.title =
            getString(R.string.game_title_format, playerName, difficultyNames[difficulty])

        AvatarStore.applyTo(findViewById<ImageView>(R.id.hud_avatar))

        if (viewModel.state == null) {
            viewModel.newGame(difficulty, cheat)
            if (cheat) Toast.makeText(this, R.string.cheat_on, Toast.LENGTH_LONG).show()
        }

        gameView.listener = this
        gameView.state = viewModel.state
        bestScore = db.bestScore(difficulty)
        updateHud()
    }

    override fun onResume() {
        super.onResume()
        // If the game ended while the screen was rotating, show the results now.
        val s = viewModel.state
        if (s != null && s.over && !viewModel.resultShown) handleGameOver()
    }

    override fun onPause() {
        super.onPause()
        // Pause when the app goes to the background or the screen rotates.
        viewModel.state?.let { if (!it.over) it.paused = true }
        invalidateOptionsMenu()
    }

    override fun onDestroy() {
        gameView.listener = null
        db.close()
        super.onDestroy()
    }

    // ---- App bar -----------------------------------------------------------------------

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_game, menu)
        return true
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        val paused = viewModel.state?.paused == true
        menu.findItem(R.id.action_pause)?.setTitle(
            if (paused) R.string.menu_resume else R.string.menu_pause
        )
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_pause -> {
                viewModel.state?.let { if (!it.over) it.paused = !it.paused }
                invalidateOptionsMenu()
                true
            }
            R.id.action_quit -> {
                confirmQuit()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun confirmQuit() {
        viewModel.state?.let { if (!it.over) it.paused = true }
        invalidateOptionsMenu()
        AlertDialog.Builder(this)
            .setTitle(R.string.quit_title)
            .setMessage(R.string.quit_message)
            .setPositiveButton(R.string.yes) { _, _ -> finish() }
            .setNegativeButton(R.string.no, null)
            .show()
    }

    // ---- GameView callbacks ------------------------------------------------------------

    override fun onMeteorHit(points: Int, golden: Boolean) {
        updateHud()
        pulse(scoreText, if (golden) 1.5f else 1.3f)
    }

    override fun onLifeLost() {
        // Called during drawing, so update the views right after the frame.
        gameView.post {
            updateHud()
            shake(livesText)
        }
    }

    override fun onGameOver() {
        gameView.post { handleGameOver() }
    }

    override fun onMoonMagic() {
        Toast.makeText(this, R.string.moon_magic, Toast.LENGTH_SHORT).show()
    }

    override fun onPauseChanged() {
        invalidateOptionsMenu()
    }

    // ---- Helpers -----------------------------------------------------------------------

    private fun startNewGame() {
        viewModel.newGame(difficulty, cheat)
        gameView.state = viewModel.state
        bestScore = db.bestScore(difficulty)
        updateHud()
        invalidateOptionsMenu()
    }

    private fun updateHud() {
        val s = viewModel.state ?: return
        scoreText.text = getString(R.string.score_format, s.score)
        livesText.text = getString(R.string.lives_format, s.lives)
        bestText.text = getString(R.string.best_format, maxOf(bestScore, if (s.cheatMode) 0 else s.score))
    }

    private fun handleGameOver() {
        val s = viewModel.state ?: return
        if (!s.over || viewModel.resultShown || isFinishing) return
        viewModel.resultShown = true
        updateHud()

        val previousBest = db.bestScore(difficulty)
        db.addScore(playerName, s.score, difficulty, s.cheatMode)
        val newBest = !s.cheatMode && s.score > 0 && s.score > previousBest

        val intent = Intent(this, ResultActivity::class.java)
            .putExtra(ResultActivity.EXTRA_NAME, playerName)
            .putExtra(ResultActivity.EXTRA_SCORE, s.score)
            .putExtra(ResultActivity.EXTRA_DIFFICULTY, difficulty)
            .putExtra(ResultActivity.EXTRA_HITS, s.hits)
            .putExtra(ResultActivity.EXTRA_COMBO, s.bestCombo)
            .putExtra(ResultActivity.EXTRA_TIME, s.elapsed.toInt())
            .putExtra(ResultActivity.EXTRA_CHEATED, s.cheatMode)
            .putExtra(ResultActivity.EXTRA_NEW_BEST, newBest)
        resultLauncher.launch(intent)
    }

    private fun pulse(view: View, scale: Float) {
        ObjectAnimator.ofPropertyValuesHolder(
            view,
            PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, scale, 1f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, scale, 1f)
        ).setDuration(250).start()
    }

    private fun shake(view: View) {
        ObjectAnimator.ofFloat(view, View.TRANSLATION_X, 0f, 14f, -14f, 8f, -8f, 0f)
            .setDuration(350).start()
    }

    companion object {
        const val EXTRA_NAME = "extra_name"
        const val EXTRA_DIFFICULTY = "extra_difficulty"
        const val EXTRA_CHEAT = "extra_cheat"
    }
}
