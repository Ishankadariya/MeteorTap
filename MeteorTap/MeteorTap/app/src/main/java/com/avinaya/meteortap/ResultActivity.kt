package com.avinaya.meteortap

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/** Second screen: receives the score from the game and sends back "play again" or "menu". */
class ResultActivity : AppCompatActivity() {

    private var score = 0
    private var playerName = ""
    private var difficultyName = ""
    private var countUp: ValueAnimator? = null
    private var bestPulse: ObjectAnimator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_result)

        score = intent.getIntExtra(EXTRA_SCORE, 0)
        playerName = intent.getStringExtra(EXTRA_NAME) ?: getString(R.string.default_player)
        val difficulty = intent.getIntExtra(EXTRA_DIFFICULTY, 1).coerceIn(0, 2)
        val hits = intent.getIntExtra(EXTRA_HITS, 0)
        val combo = intent.getIntExtra(EXTRA_COMBO, 0)
        val time = intent.getIntExtra(EXTRA_TIME, 0)
        val cheated = intent.getBooleanExtra(EXTRA_CHEATED, false)
        val newBest = intent.getBooleanExtra(EXTRA_NEW_BEST, false)
        difficultyName = resources.getStringArray(R.array.difficulties)[difficulty]

        supportActionBar?.title = getString(R.string.game_over)

        AvatarStore.applyTo(findViewById<ImageView>(R.id.result_avatar))
        findViewById<TextView>(R.id.player_text).text =
            getString(R.string.result_player_format, playerName)
        findViewById<TextView>(R.id.stats_text).text =
            getString(R.string.result_stats_format, hits, combo, time, difficultyName)
        findViewById<View>(R.id.cheat_note).visibility = if (cheated) View.VISIBLE else View.GONE

        // Score counts up from 0.
        val scoreText = findViewById<TextView>(R.id.final_score_text)
        countUp = ValueAnimator.ofInt(0, score).apply {
            duration = 1200
            addUpdateListener { scoreText.text = (it.animatedValue as Int).toString() }
            start()
        }

        val bestText = findViewById<TextView>(R.id.new_best_text)
        if (newBest) {
            bestText.visibility = View.VISIBLE
            bestPulse = ObjectAnimator.ofPropertyValuesHolder(
                bestText,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.15f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.15f)
            ).apply {
                duration = 500
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                start()
            }
        } else {
            bestText.visibility = View.GONE
        }

        findViewById<Button>(R.id.play_again_button).setOnClickListener {
            finishWith(ACTION_PLAY_AGAIN)
        }
        findViewById<Button>(R.id.menu_button).setOnClickListener {
            finishWith(ACTION_MENU)
        }
        findViewById<Button>(R.id.leaderboard_button).setOnClickListener {
            startActivity(
                Intent(this, LeaderboardActivity::class.java)
                    .putExtra(LeaderboardActivity.EXTRA_FILTER, difficulty + 1)
            )
        }
    }

    override fun onDestroy() {
        countUp?.cancel()
        bestPulse?.cancel()
        super.onDestroy()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_result, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.action_share) {
            shareScore()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    /** Implicit intent: lets the player send their score through any app. */
    private fun shareScore() {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, getString(R.string.share_text_format, score, difficultyName))
        }
        try {
            startActivity(Intent.createChooser(send, getString(R.string.share_chooser)))
        } catch (e: ActivityNotFoundException) {
            // Nothing to share with; ignore.
        }
    }

    private fun finishWith(action: String) {
        setResult(RESULT_OK, Intent().putExtra(EXTRA_ACTION, action))
        finish()
    }

    companion object {
        const val EXTRA_NAME = "result_name"
        const val EXTRA_SCORE = "result_score"
        const val EXTRA_DIFFICULTY = "result_difficulty"
        const val EXTRA_HITS = "result_hits"
        const val EXTRA_COMBO = "result_combo"
        const val EXTRA_TIME = "result_time"
        const val EXTRA_CHEATED = "result_cheated"
        const val EXTRA_NEW_BEST = "result_new_best"

        const val EXTRA_ACTION = "result_action"
        const val ACTION_PLAY_AGAIN = "play_again"
        const val ACTION_MENU = "menu"
    }
}
