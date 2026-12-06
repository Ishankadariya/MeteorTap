package com.avinaya.meteortap

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/*
 * All positions are stored in "normalized" units (0..1 of the view's width/height).
 * That way the game keeps working after a screen rotation: the same state is simply
 * drawn on a view with a different size.
 */

class Meteor(
    var x: Float,
    var y: Float,
    val radius: Float,   // fraction of the smaller screen side
    val speed: Float,    // screen heights per second
    val drift: Float,    // screen widths per second (sideways)
    val golden: Boolean
)

class Particle(
    var x: Float,
    var y: Float,
    val vx: Float,
    var vy: Float,
    var life: Float,
    val color: Int
)

class FloatingText(
    val x: Float,
    var y: Float,
    var life: Float,
    val text: String,
    val color: Int
)

/** Holds everything about one round of the game. Kept in a ViewModel so it survives rotation. */
class GameState(val difficulty: Int, val cheatMode: Boolean) {

    val meteors = mutableListOf<Meteor>()
    val particles = mutableListOf<Particle>()
    val floatingTexts = mutableListOf<FloatingText>()

    var score = 0
    var lives = if (cheatMode) CHEAT_LIVES else START_LIVES
    var hits = 0
    var combo = 0
    var bestCombo = 0
    var elapsed = 0f
    var paused = false
    var over = false

    /** Seconds of "moon magic" slow motion left (easter egg). */
    var slowMoTimer = 0f
    /** Seconds of red damage flash left. */
    var damageFlash = 0f

    private var moonTapCount = 0
    private var lastMoonTapMs = 0L
    private var spawnTimer = 0.6f
    private val rng = Random(System.nanoTime())

    private val d = difficulty.coerceIn(0, 2)

    private val timeScale: Float
        get() = if (slowMoTimer > 0f) SLOW_MO_SCALE else 1f

    /**
     * Advances the game by [dt] seconds.
     * @return how many lives were lost during this step.
     */
    fun update(dt: Float): Int {
        if (paused || over) return 0
        elapsed += dt
        if (slowMoTimer > 0f) slowMoTimer = max(0f, slowMoTimer - dt)
        if (damageFlash > 0f) damageFlash = max(0f, damageFlash - dt)

        val gameDt = dt * timeScale

        spawnTimer -= gameDt
        if (spawnTimer <= 0f) {
            spawnMeteor()
            spawnTimer = currentSpawnInterval()
        }

        var lost = 0
        val iterator = meteors.iterator()
        while (iterator.hasNext()) {
            val m = iterator.next()
            m.y += m.speed * gameDt
            m.x += m.drift * gameDt
            if (m.x < 0.03f || m.x > 0.97f) m.x = m.x.coerceIn(0.03f, 0.97f)
            if (m.y >= GROUND_Y) {
                iterator.remove()
                // Golden meteors are a bonus; letting one land does not cost a life.
                if (!m.golden) lost++
                burst(m.x, GROUND_Y, if (m.golden) GOLD_COLOR else IMPACT_COLOR, 14)
            }
        }

        if (lost > 0) {
            lives = max(0, lives - lost)
            combo = 0
            damageFlash = FLASH_TIME
            if (lives == 0) over = true
        }

        updateEffects(dt)
        return lost
    }

    /** Destroys a meteor the player tapped and returns the points earned. */
    fun hitMeteor(m: Meteor): Int {
        meteors.remove(m)
        hits++
        combo++
        bestCombo = max(bestCombo, combo)
        val base = if (m.golden) GOLD_POINTS else METEOR_POINTS
        val comboBonus = (combo / COMBO_STEP) * 5
        val points = base + comboBonus
        score += points
        burst(m.x, m.y, if (m.golden) GOLD_COLOR else METEOR_COLOR, if (m.golden) 28 else 18)
        floatingTexts.add(FloatingText(m.x, m.y, 1f, "+$points", if (m.golden) GOLD_COLOR else WHITE))
        return points
    }

    /**
     * Easter egg: tapping the moon 5 times quickly gives a few seconds of slow motion.
     * @return true when the easter egg was triggered.
     */
    fun tapMoon(nowMs: Long): Boolean {
        if (nowMs - lastMoonTapMs > MOON_TAP_WINDOW_MS) moonTapCount = 0
        lastMoonTapMs = nowMs
        moonTapCount++
        if (moonTapCount >= MOON_TAPS_NEEDED) {
            moonTapCount = 0
            slowMoTimer = SLOW_MO_SECONDS
            return true
        }
        return false
    }

    private fun spawnMeteor() {
        val golden = rng.nextFloat() < GOLD_CHANCE
        val speedBoost = 1f + min(elapsed / 60f, 1.5f)
        val baseSpeed = BASE_SPEED[d] * speedBoost
        meteors.add(
            Meteor(
                x = 0.08f + rng.nextFloat() * 0.84f,
                y = -0.05f,
                radius = if (golden) 0.035f else 0.045f + rng.nextFloat() * 0.02f,
                speed = if (golden) baseSpeed * 1.35f else baseSpeed * (0.85f + rng.nextFloat() * 0.3f),
                drift = (rng.nextFloat() - 0.5f) * 0.12f,
                golden = golden
            )
        )
    }

    private fun currentSpawnInterval(): Float =
        max(MIN_SPAWN_INTERVAL, BASE_INTERVAL[d] / (1f + elapsed / 45f))

    private fun burst(x: Float, y: Float, color: Int, count: Int) {
        repeat(count) {
            val angle = rng.nextFloat() * 2f * PI.toFloat()
            val speed = 0.08f + rng.nextFloat() * 0.25f
            particles.add(Particle(x, y, cos(angle) * speed, sin(angle) * speed, 1f, color))
        }
    }

    private fun updateEffects(dt: Float) {
        val pIt = particles.iterator()
        while (pIt.hasNext()) {
            val p = pIt.next()
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vy += 0.4f * dt          // a little gravity
            p.life -= dt * 1.5f
            if (p.life <= 0f) pIt.remove()
        }
        val tIt = floatingTexts.iterator()
        while (tIt.hasNext()) {
            val t = tIt.next()
            t.y -= 0.1f * dt
            t.life -= dt
            if (t.life <= 0f) tIt.remove()
        }
    }

    companion object {
        const val CHEAT_CODE = "STARDUST"
        const val START_LIVES = 3
        const val CHEAT_LIVES = 9
        const val GROUND_Y = 0.86f

        const val METEOR_POINTS = 10
        const val GOLD_POINTS = 50
        const val COMBO_STEP = 5
        const val GOLD_CHANCE = 0.1f

        const val MIN_SPAWN_INTERVAL = 0.3f
        val BASE_INTERVAL = floatArrayOf(1.4f, 1.0f, 0.75f)   // Easy, Normal, Hard
        val BASE_SPEED = floatArrayOf(0.15f, 0.21f, 0.28f)

        const val MOON_TAPS_NEEDED = 5
        const val MOON_TAP_WINDOW_MS = 1500L
        const val SLOW_MO_SECONDS = 6f
        const val SLOW_MO_SCALE = 0.4f
        const val FLASH_TIME = 0.35f

        val METEOR_COLOR = 0xFFFF7A3D.toInt()
        val GOLD_COLOR = 0xFFFFD54F.toInt()
        val IMPACT_COLOR = 0xFFFF4D4D.toInt()
        val WHITE = 0xFFFFFFFF.toInt()
    }
}
