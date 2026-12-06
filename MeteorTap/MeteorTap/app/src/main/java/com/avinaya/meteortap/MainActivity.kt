package com.avinaya.meteortap

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.animation.AccelerateInterpolator
import android.widget.AdapterView
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

/** Start screen: name entry, camera avatar, difficulty picker and an intro animation. */
class MainActivity : AppCompatActivity() {

    private lateinit var header: View
    private lateinit var titleText: TextView
    private lateinit var introMeteor: ImageView
    private lateinit var avatarImage: ImageView
    private lateinit var nameInput: EditText
    private lateinit var difficultySpinner: Spinner
    private lateinit var difficultyDesc: TextView

    private var introAnimator: AnimatorSet? = null
    private var introStopped = true

    // Camera intent: returns a small preview bitmap that we use as the player's avatar.
    private val takePhoto =
        registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
            if (bitmap != null) {
                AvatarStore.save(this, bitmap)
                AvatarStore.applyTo(avatarImage)
                Toast.makeText(this, R.string.photo_saved, Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        header = findViewById(R.id.header)
        titleText = findViewById(R.id.title_text)
        introMeteor = findViewById(R.id.intro_meteor)
        avatarImage = findViewById(R.id.avatar_image)
        nameInput = findViewById(R.id.name_input)
        difficultySpinner = findViewById(R.id.difficulty_spinner)
        difficultyDesc = findViewById(R.id.difficulty_desc)

        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        if (savedInstanceState == null) {
            nameInput.setText(prefs.getString(KEY_NAME, ""))
            difficultySpinner.setSelection(prefs.getInt(KEY_DIFFICULTY, 1).coerceIn(0, 2))
        }

        // The description text comes from a string array and changes with the spinner.
        val descriptions = resources.getStringArray(R.array.difficulty_descriptions)
        difficultySpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                difficultyDesc.text = descriptions.getOrElse(position) { "" }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        findViewById<Button>(R.id.photo_button).setOnClickListener {
            try {
                takePhoto.launch(null)
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(this, R.string.camera_unavailable, Toast.LENGTH_LONG).show()
            }
        }

        findViewById<Button>(R.id.start_button).setOnClickListener { startGame() }

        // Tapping the title spins it.
        titleText.setOnClickListener {
            ObjectAnimator.ofFloat(titleText, View.ROTATION, 0f, 360f).setDuration(600).start()
        }

        AvatarStore.applyTo(avatarImage)
    }

    override fun onStart() {
        super.onStart()
        startIntroAnimation()
    }

    override fun onStop() {
        super.onStop()
        introStopped = true
        introAnimator?.cancel()
        introAnimator = null
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.action_leaderboard) {
            startActivity(Intent(this, LeaderboardActivity::class.java))
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun startGame() {
        val typed = nameInput.text.toString().trim()
        val name = typed.ifEmpty { getString(R.string.default_player) }
        val difficulty = difficultySpinner.selectedItemPosition.coerceIn(0, 2)
        val cheat = typed.equals(GameState.CHEAT_CODE, ignoreCase = true)

        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putString(KEY_NAME, typed)
            .putInt(KEY_DIFFICULTY, difficulty)
            .apply()

        val intent = Intent(this, GameActivity::class.java)
            .putExtra(GameActivity.EXTRA_NAME, name)
            .putExtra(GameActivity.EXTRA_DIFFICULTY, difficulty)
            .putExtra(GameActivity.EXTRA_CHEAT, cheat)
        startActivity(intent)
    }

    /**
     * Two animations joined with an AnimatorSet: a meteor flies into the title,
     * then the title bounces while the meteor fades out. It repeats while visible.
     */
    private fun startIntroAnimation() {
        introStopped = false
        header.post {
            if (introStopped) return@post
            val startX = -introMeteor.width.toFloat()
            val startY = -introMeteor.height.toFloat()
            val endX = header.width / 2f - introMeteor.width / 2f
            val endY = header.height / 2f - introMeteor.height / 2f

            val fly = AnimatorSet().apply {
                playTogether(
                    ObjectAnimator.ofFloat(introMeteor, View.TRANSLATION_X, startX, endX),
                    ObjectAnimator.ofFloat(introMeteor, View.TRANSLATION_Y, startY, endY)
                )
                duration = 1100
                interpolator = AccelerateInterpolator()
            }
            val bounce = ObjectAnimator.ofPropertyValuesHolder(
                titleText,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.2f, 0.95f, 1f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.2f, 0.95f, 1f)
            ).setDuration(600)
            val fade = ObjectAnimator.ofFloat(introMeteor, View.ALPHA, 1f, 0f).setDuration(300)

            introAnimator = AnimatorSet().apply {
                play(fly).before(bounce)
                play(bounce).with(fade)
                startDelay = 500
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationStart(animation: Animator) {
                        introMeteor.translationX = startX
                        introMeteor.translationY = startY
                        introMeteor.alpha = 1f
                    }

                    override fun onAnimationEnd(animation: Animator) {
                        if (!introStopped) animation.start()
                    }
                })
                start()
            }
        }
    }

    companion object {
        const val PREFS = "meteor_tap_prefs"
        private const val KEY_NAME = "player_name"
        private const val KEY_DIFFICULTY = "difficulty"
    }
}
