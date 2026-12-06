package com.avinaya.meteortap

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.SystemClock
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Custom View that draws the night-city scene with shapes (onDraw) and handles
 * taps on meteors and on the moon (onTouchEvent). It also runs the game loop:
 * every frame it updates the GameState and asks to be drawn again.
 */
class GameView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    interface Listener {
        fun onMeteorHit(points: Int, golden: Boolean)
        fun onLifeLost()
        fun onGameOver()
        fun onMoonMagic()
        fun onPauseChanged()
    }

    var state: GameState? = null
        set(value) {
            field = value
            lastFrameNs = 0L
            invalidate()
        }

    var listener: Listener? = null

    private var lastFrameNs = 0L
    private var clock = 0f
    private val density = resources.displayMetrics.density

    // ---- Paints -------------------------------------------------------------------------
    private val skyPaint = Paint()
    private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val moonGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val moonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFF4C2.toInt() }
    private val craterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE6D58F.toInt() }
    private val farMountainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2E2358.toInt() }
    private val nearMountainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF221A44.toInt() }
    private val buildingPaint = Paint().apply { color = 0xFF14112B.toInt() }
    private val windowPaint = Paint().apply { color = 0xFFFFD86B.toInt() }
    private val groundPaint = Paint().apply { color = 0xFF0C0A1C.toInt() }
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val overlayPaint = Paint().apply { color = 0xAA000000.toInt() }
    private val flashPaint = Paint()

    // ---- Scenery (generated once with fixed seeds so it looks the same after rotation) --
    private val stars = ArrayList<FloatArray>()      // x, y, size(dp), twinkle phase
    private val buildings = ArrayList<RectF>()       // normalized
    private val windows = ArrayList<RectF>()         // normalized
    private val farMountains = Path()
    private val nearMountains = Path()
    private val trailPath = Path()

    private val pausedLabel = context.getString(R.string.paused)
    private val resumeLabel = context.getString(R.string.tap_to_resume)
    private val slowMoLabel = context.getString(R.string.moon_magic_short)

    init {
        val starRandom = Random(42)
        repeat(80) {
            stars.add(
                floatArrayOf(
                    starRandom.nextFloat(),
                    starRandom.nextFloat() * 0.7f,
                    0.6f + starRandom.nextFloat() * 1.6f,
                    starRandom.nextFloat() * 6.28f
                )
            )
        }

        val cityRandom = Random(7)
        var left = -0.02f
        while (left < 1f) {
            val w = 0.06f + cityRandom.nextFloat() * 0.07f
            val top = 0.74f + cityRandom.nextFloat() * 0.1f
            buildings.add(RectF(left, top, left + w, 1f))
            var wy = top + 0.02f
            while (wy < 0.94f) {
                var wx = left + 0.012f
                while (wx < left + w - 0.015f) {
                    if (cityRandom.nextFloat() < 0.35f) {
                        windows.add(RectF(wx, wy, wx + 0.01f, wy + 0.014f))
                    }
                    wx += 0.022f
                }
                wy += 0.03f
            }
            left += w + 0.005f
        }

        contentDescription = context.getString(R.string.game_view_desc)
        isClickable = true
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        skyPaint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(0xFF070B24.toInt(), 0xFF1E1A4D.toInt(), 0xFF4A2A6B.toInt()),
            floatArrayOf(0f, 0.6f, 1f),
            Shader.TileMode.CLAMP
        )
        buildMountains(
            farMountains, w, h,
            floatArrayOf(0f, 0.70f, 0.1f, 0.6f, 0.22f, 0.68f, 0.36f, 0.55f, 0.5f, 0.66f,
                0.64f, 0.57f, 0.8f, 0.67f, 0.92f, 0.58f, 1f, 0.64f)
        )
        buildMountains(
            nearMountains, w, h,
            floatArrayOf(0f, 0.76f, 0.15f, 0.68f, 0.3f, 0.75f, 0.45f, 0.66f, 0.6f, 0.74f,
                0.75f, 0.65f, 0.9f, 0.73f, 1f, 0.69f)
        )
    }

    private fun buildMountains(path: Path, w: Int, h: Int, points: FloatArray) {
        path.reset()
        path.moveTo(0f, h.toFloat())
        var i = 0
        while (i < points.size - 1) {
            path.lineTo(points[i] * w, points[i + 1] * h)
            i += 2
        }
        path.lineTo(w.toFloat(), h.toFloat())
        path.close()
    }

    // ---- Game loop + drawing ------------------------------------------------------------

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val now = System.nanoTime()
        val dt = if (lastFrameNs == 0L) 0f
        else ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
        lastFrameNs = now
        clock += dt

        val s = state
        if (s != null && !s.paused && !s.over) {
            val lost = s.update(dt)
            if (lost > 0) listener?.onLifeLost()
            if (s.over) listener?.onGameOver()
        }

        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val unit = min(w, h)

        drawScenery(canvas, w, h, unit, s)

        if (s != null) {
            drawMeteors(canvas, s, w, h, unit)
            drawEffects(canvas, s, w, h, unit)

            if (s.damageFlash > 0f) {
                val alpha = (s.damageFlash / GameState.FLASH_TIME * 110).toInt().coerceIn(0, 255)
                flashPaint.color = Color.argb(alpha, 255, 40, 40)
                canvas.drawRect(0f, 0f, w, h, flashPaint)
            }

            if (s.slowMoTimer > 0f) {
                textPaint.color = 0xFF9EE7FF.toInt()
                textPaint.textSize = unit * 0.055f
                canvas.drawText(slowMoLabel, w / 2f, h * 0.08f, textPaint)
            }

            if (s.paused && !s.over) {
                canvas.drawRect(0f, 0f, w, h, overlayPaint)
                textPaint.color = Color.WHITE
                textPaint.textSize = unit * 0.11f
                canvas.drawText(pausedLabel, w / 2f, h / 2f, textPaint)
                textPaint.textSize = unit * 0.045f
                canvas.drawText(resumeLabel, w / 2f, h / 2f + unit * 0.09f, textPaint)
            }
        }

        // Keep the loop running (stars twinkle even while paused).
        postInvalidateOnAnimation()
    }

    private fun drawScenery(canvas: Canvas, w: Float, h: Float, unit: Float, s: GameState?) {
        canvas.drawRect(0f, 0f, w, h, skyPaint)

        for (star in stars) {
            val twinkle = 0.55f + 0.45f * sin(clock * 2f + star[3])
            starPaint.alpha = (twinkle * 255).toInt().coerceIn(0, 255)
            canvas.drawCircle(star[0] * w, star[1] * h, star[2] * density, starPaint)
        }

        // Moon (tap it 5 times fast for the easter egg)
        val mx = MOON_X * w
        val my = MOON_Y * h
        val mr = MOON_R * unit
        val magic = s != null && s.slowMoTimer > 0f
        moonGlowPaint.color = if (magic) 0x6066CCFF else 0x30FFF4C2
        canvas.drawCircle(mx, my, mr * (if (magic) 2.3f else 1.6f), moonGlowPaint)
        canvas.drawCircle(mx, my, mr, moonPaint)
        canvas.drawCircle(mx - mr * 0.35f, my - mr * 0.2f, mr * 0.2f, craterPaint)
        canvas.drawCircle(mx + mr * 0.3f, my + mr * 0.25f, mr * 0.14f, craterPaint)
        canvas.drawCircle(mx + mr * 0.05f, my - mr * 0.45f, mr * 0.1f, craterPaint)

        canvas.drawPath(farMountains, farMountainPaint)
        canvas.drawPath(nearMountains, nearMountainPaint)

        for (b in buildings) {
            canvas.drawRect(b.left * w, b.top * h, b.right * w, b.bottom * h, buildingPaint)
        }
        for (win in windows) {
            canvas.drawRect(win.left * w, win.top * h, win.right * w, win.bottom * h, windowPaint)
        }
        canvas.drawRect(0f, 0.96f * h, w, h, groundPaint)
    }

    private fun drawMeteors(canvas: Canvas, s: GameState, w: Float, h: Float, unit: Float) {
        for (m in s.meteors) {
            val cx = m.x * w
            val cy = m.y * h
            val r = m.radius * unit

            // Direction the meteor is travelling, in pixels.
            var dx = m.drift * w
            var dy = m.speed * h
            val len = hypot(dx, dy).coerceAtLeast(0.001f)
            dx /= len
            dy /= len
            val tailX = cx - dx * r * 6f
            val tailY = cy - dy * r * 6f
            val px = -dy
            val py = dx

            val headColor = if (m.golden) GameState.GOLD_COLOR else GameState.METEOR_COLOR

            trailPath.reset()
            trailPath.moveTo(tailX, tailY)
            trailPath.lineTo(cx + px * r * 0.9f, cy + py * r * 0.9f)
            trailPath.lineTo(cx - px * r * 0.9f, cy - py * r * 0.9f)
            trailPath.close()
            trailPaint.shader = LinearGradient(
                tailX, tailY, cx, cy,
                Color.TRANSPARENT,
                (headColor and 0x00FFFFFF) or (0xCC shl 24),
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(trailPath, trailPaint)

            glowPaint.color = headColor
            glowPaint.alpha = 70
            canvas.drawCircle(cx, cy, r * 1.6f, glowPaint)

            corePaint.color = if (m.golden) headColor else 0xFF8A4A2E.toInt()
            canvas.drawCircle(cx, cy, r, corePaint)
            corePaint.color = if (m.golden) 0xFFFFF8E1.toInt() else 0xFFFFA866.toInt()
            canvas.drawCircle(cx - r * 0.25f, cy - r * 0.25f, r * 0.45f, corePaint)
        }
    }

    private fun drawEffects(canvas: Canvas, s: GameState, w: Float, h: Float, unit: Float) {
        for (p in s.particles) {
            particlePaint.color = p.color
            particlePaint.alpha = (p.life.coerceIn(0f, 1f) * 255).toInt()
            canvas.drawCircle(p.x * w, p.y * h, unit * 0.008f * (0.5f + p.life), particlePaint)
        }
        textPaint.textSize = unit * 0.06f
        for (t in s.floatingTexts) {
            textPaint.color = t.color
            textPaint.alpha = (t.life.coerceIn(0f, 1f) * 255).toInt()
            canvas.drawText(t.text, t.x * w, t.y * h, textPaint)
        }
        textPaint.alpha = 255
    }

    // ---- Touch ------------------------------------------------------------------------

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val s = state ?: return super.onTouchEvent(event)
        val action = event.actionMasked
        if (action != MotionEvent.ACTION_DOWN && action != MotionEvent.ACTION_POINTER_DOWN) {
            return true
        }
        if (action == MotionEvent.ACTION_DOWN) performClick()
        if (s.over) return true

        if (s.paused) {
            s.paused = false
            lastFrameNs = 0L
            listener?.onPauseChanged()
            return true
        }

        val index = event.actionIndex
        handleTap(s, event.getX(index), event.getY(index))
        return true
    }

    override fun performClick(): Boolean = super.performClick()

    private fun handleTap(s: GameState, x: Float, y: Float) {
        val w = width.toFloat()
        val h = height.toFloat()
        val unit = min(w, h)

        var target: Meteor? = null
        var closest = Float.MAX_VALUE
        for (m in s.meteors) {
            val distance = hypot(m.x * w - x, m.y * h - y)
            val reach = m.radius * unit * TOUCH_SLOP
            if (distance <= reach && distance < closest) {
                target = m
                closest = distance
            }
        }

        val hit = target
        if (hit != null) {
            val points = s.hitMeteor(hit)
            listener?.onMeteorHit(points, hit.golden)
            return
        }

        val moonDistance = hypot(MOON_X * w - x, MOON_Y * h - y)
        if (moonDistance <= MOON_R * unit * 1.4f) {
            if (s.tapMoon(SystemClock.uptimeMillis())) listener?.onMoonMagic()
        }
    }

    companion object {
        private const val MOON_X = 0.8f
        private const val MOON_Y = 0.14f
        private const val MOON_R = 0.07f
        private const val TOUCH_SLOP = 1.5f
    }
}
