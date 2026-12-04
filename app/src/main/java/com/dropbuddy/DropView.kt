package com.dropbuddy

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.view.View
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * The DropBuddy character: a glass water drop with the same glossy blue eyes as WristEyes.
 * It fills with water as you drink, looks up thirstily when a glass is due and dozes at night.
 */
class DropView(context: Context) : View(context) {

    enum class Mood { NORMAL, THIRSTY, SLEEPY, DONE }

    var mood = Mood.NORMAL
    var progress = 0f
    var title = ""
    var subtitle = ""
    var subtitleAlert = false

    // Eased values.
    private var level = 0f
    private var lookX = 0f; private var lookY = 0f
    private var targetLookX = 0f; private var targetLookY = 0f
    private var openness = 1f
    private var happyUntil = 0L
    private var oopsUntil = 0L
    private var nextBlink = 0L
    private var blinkStart = -1L
    private var nextWander = 0L
    private var splashStart = -1L

    // Shared palette: amber for progress and alerts, sage for quiet text. The water stays blue.
    private val pale = Ui.PALE
    private val accent = Ui.ACCENT

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val water = Paint(Paint.ANTI_ALIAS_FLAG)
    private val waterBack = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glass = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sclera = Paint(Paint.ANTI_ALIAS_FLAG)
    private val iris = Paint(Paint.ANTI_ALIAS_FLAG)
    private val lidShade = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shaderMatrix = Matrix()
    private val rect = RectF()
    private val drop = Path()
    private val path = Path()
    private val lidPath = Path()

    private var s = 1f
    private var cx = 0f
    private var cy = 0f
    private var r = 1f
    private var tipY = 0f
    private var eyeW = 1f
    private var eyeH = 1f
    private var eyeDx = 1f
    private var eyeCy = 1f
    private var irisR = 1f

    private val bubbles = List(7) { floatArrayOf(Random.nextFloat(), Random.nextFloat(), 0.5f + Random.nextFloat()) }

    init {
        setBackgroundColor(Color.BLACK)
    }

    /** Just drank: smiling eyes and a splash. */
    fun celebrate() {
        happyUntil = SystemClock.uptimeMillis() + 1600
        splashStart = SystemClock.uptimeMillis()
    }

    /** Undid a glass. */
    fun oops() {
        oopsUntil = SystemClock.uptimeMillis() + 900
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        s = min(w, h).toFloat()
        cx = w / 2f
        r = s * 0.235f
        cy = h * 0.50f
        tipY = cy - r * 1.78f

        drop.reset()
        drop.moveTo(cx, tipY)
        drop.cubicTo(cx + r * 0.22f, cy - r * 1.25f, cx + r, cy - r * 0.62f, cx + r, cy)
        rect.set(cx - r, cy - r, cx + r, cy + r)
        drop.arcTo(rect, 0f, 180f)
        drop.cubicTo(cx - r, cy - r * 0.62f, cx - r * 0.22f, cy - r * 1.25f, cx, tipY)
        drop.close()

        eyeW = r * 0.56f
        eyeH = r * 0.66f
        eyeDx = r * 0.37f
        eyeCy = cy - r * 0.14f
        irisR = eyeW * 0.39f

        glass.shader = RadialGradient(cx - r * 0.3f, cy - r * 0.4f, r * 1.6f,
            Color.rgb(38, 42, 34), Color.rgb(8, 9, 7), Shader.TileMode.CLAMP)
        water.shader = LinearGradient(0f, tipY, 0f, cy + r,
            Color.rgb(120, 196, 250), Color.rgb(28, 78, 168), Shader.TileMode.CLAMP)
        waterBack.shader = LinearGradient(0f, tipY, 0f, cy + r,
            Color.rgb(70, 140, 215), Color.rgb(18, 50, 120), Shader.TileMode.CLAMP)
        sclera.shader = RadialGradient(-eyeW * 0.12f, -eyeH * 0.18f, eyeH * 0.62f,
            intArrayOf(Color.WHITE, Color.rgb(242, 239, 230), Color.rgb(204, 199, 182)),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        lidShade.shader = LinearGradient(0f, -eyeH / 2, 0f, -eyeH * 0.1f,
            Color.argb(90, 12, 12, 8), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        iris.shader = RadialGradient(0f, irisR * 0.1f, irisR,
            // Amber around the pupil fading into sage, like the author's own eyes.
            intArrayOf(Color.rgb(246, 196, 112), Color.rgb(222, 152, 62),
                Color.rgb(146, 156, 112), Color.rgb(52, 58, 40)),
            floatArrayOf(0f, 0.45f, 0.82f, 1f), Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        update(now)

        drawRing(canvas)

        // Glass body.
        canvas.drawPath(drop, glass)

        // Water inside, with two waves and rising bubbles.
        canvas.save()
        canvas.clipPath(drop)
        val bottom = cy + r
        val top = tipY + r * 0.35f
        val levelY = bottom - (bottom - top) * level
        if (level > 0.005f) {
            val t = now / 1000f
            val amp = s * 0.010f * (1f + if (splashStart > 0) 2f * splashLeft(now) else 0f)
            wave(path, levelY, amp, t * 2.2f + 1.3f, r * 1.3f)
            canvas.drawPath(path, waterBack)
            wave(path, levelY + s * 0.006f, amp, -t * 2.8f, r * 1.1f)
            canvas.drawPath(path, water)
            fill.color = pale
            for (b in bubbles) {
                val span = bottom - levelY
                if (span < s * 0.04f) break
                val ph = ((t * 0.25f * b[2] + b[1]) % 1f)
                val by = bottom - ph * span
                val bx = cx + (b[0] - 0.5f) * r * 1.3f + sin(t * 3 + b[1] * 9) * r * 0.05f
                fill.alpha = (110 * (1 - ph)).toInt()
                canvas.drawCircle(bx, by, s * 0.006f * b[2], fill)
            }
            fill.alpha = 255
        }
        canvas.restore()

        // Glass outline and shine.
        stroke.color = pale
        stroke.alpha = 200
        stroke.strokeWidth = s * 0.011f
        canvas.drawPath(drop, stroke)
        stroke.alpha = 255
        fill.color = Color.WHITE
        fill.alpha = 60
        canvas.save()
        canvas.rotate(-28f, cx - r * 0.58f, cy - r * 0.62f)
        rect.set(cx - r * 0.70f, cy - r * 0.92f, cx - r * 0.46f, cy - r * 0.32f)
        canvas.drawOval(rect, fill)
        canvas.restore()
        fill.alpha = 255

        drawEye(canvas, cx - eyeDx, eyeCy, now)
        drawEye(canvas, cx + eyeDx, eyeCy, now)
        drawMouth(canvas, now)
        drawSplash(canvas, now, levelY)

        // Text under the drop.
        text.color = pale
        text.textSize = s * 0.078f
        text.isFakeBoldText = true
        canvas.drawText(title, cx, height * 0.858f, text)
        text.isFakeBoldText = false
        text.textSize = s * 0.048f
        text.color = if (subtitleAlert) accent else Ui.DIM
        canvas.drawText(subtitle, cx, height * 0.915f, text)

        postInvalidateOnAnimation()
    }

    private fun splashLeft(now: Long): Float {
        val k = 1f - (now - splashStart) / 900f
        if (k <= 0f) { splashStart = -1L; return 0f }
        return k
    }

    private fun drawRing(c: Canvas) {
        val rr = s / 2 - s * 0.035f
        stroke.strokeWidth = s * 0.022f
        stroke.color = Ui.CARD
        c.drawCircle(cx, height / 2f, rr, stroke)
        if (progress > 0f) {
            stroke.color = accent
            rect.set(cx - rr, height / 2f - rr, cx + rr, height / 2f + rr)
            c.drawArc(rect, -90f, 360f * min(progress, 1f), false, stroke)
        }
    }

    private fun wave(p: Path, y: Float, amp: Float, phase: Float, len: Float) {
        val left = cx - r * 1.1f
        val right = cx + r * 1.1f
        p.reset()
        p.moveTo(left, cy + r * 1.2f)
        var x = left
        while (x <= right) {
            p.lineTo(x, y + amp * sin((x / len) * 2 * PI.toFloat() + phase))
            x += s * 0.01f
        }
        p.lineTo(right, cy + r * 1.2f)
        p.close()
    }

    private fun drawSplash(c: Canvas, now: Long, levelY: Float) {
        if (splashStart < 0) return
        val t = (now - splashStart) / 700f
        if (t > 1f) return
        fill.color = Color.rgb(140, 205, 250)
        fill.alpha = (255 * (1 - t)).toInt()
        for (i in 0 until 6) {
            val dir = (i - 2.5f) / 2.5f
            val x = cx + dir * r * (0.3f + 0.9f * t)
            val y = levelY - s * 0.22f * t * (1.2f - abs(dir) * 0.5f) + s * 0.30f * t * t
            c.drawCircle(x, y, s * 0.012f * (1 - t * 0.5f), fill)
        }
        fill.alpha = 255
    }

    private fun update(now: Long) {
        level += (progress.coerceIn(0f, 1f) - level) * 0.08f

        if (now > nextWander) {
            if (mood == Mood.THIRSTY) {
                targetLookX = (Random.nextFloat() - 0.5f) * 0.6f
                targetLookY = -0.9f
            } else {
                targetLookX = (Random.nextFloat() * 2 - 1) * 0.8f
                targetLookY = (Random.nextFloat() * 2 - 1) * 0.5f
            }
            nextWander = now + 1200 + Random.nextLong(2200)
        }
        lookX += (targetLookX - lookX) * 0.10f
        lookY += (targetLookY - lookY) * 0.10f

        if (nextBlink == 0L) nextBlink = now + 2000
        if (blinkStart < 0 && now > nextBlink) blinkStart = now
        var open = 1f
        if (blinkStart >= 0) {
            val k = (now - blinkStart) / 180f
            if (k >= 1f) {
                blinkStart = -1L
                nextBlink = now + 2200 + Random.nextLong(3500)
            } else {
                open = abs(1f - 2f * k)
            }
        }
        val cap = when (mood) {
            Mood.SLEEPY -> 0.12f + 0.08f * (sin(now / 900f) + 1f)
            Mood.THIRSTY -> 0.85f
            else -> 1f
        }
        openness += (min(open, cap) - openness) * 0.5f
    }

    private fun drawEye(c: Canvas, ex: Float, ey: Float, now: Long) {
        val happy = now < happyUntil || (mood == Mood.DONE && (now / 3000) % 3 == 0L)
        if (happy) {
            stroke.color = pale
            stroke.strokeWidth = eyeW * 0.15f
            path.reset()
            path.moveTo(ex - eyeW * 0.34f, ey + eyeH * 0.08f)
            path.quadTo(ex, ey - eyeH * 0.40f, ex + eyeW * 0.34f, ey + eyeH * 0.08f)
            c.drawPath(path, stroke)
            return
        }
        var open = openness
        if (now < oopsUntil) open = min(open, 0.55f)
        if (open < 0.18f) {
            drawClosed(c, ex, ey)
            return
        }
        val top = ey - eyeH / 2
        val bottom = ey + eyeH / 2
        rect.set(ex - eyeW / 2, top, ex + eyeW / 2, bottom)
        val lidY = top + eyeH * (1 - open)
        val sag = eyeH * 0.07f
        path.reset()
        path.addOval(rect, Path.Direction.CW)
        if (open < 0.98f) {
            lidPath.reset()
            lidPath.moveTo(ex - eyeW, lidY - sag)
            lidPath.quadTo(ex, lidY + sag, ex + eyeW, lidY - sag)
            lidPath.lineTo(ex + eyeW, bottom + eyeH)
            lidPath.lineTo(ex - eyeW, bottom + eyeH)
            lidPath.close()
            path.op(lidPath, Path.Op.INTERSECT)
        }
        shaderMatrix.setTranslate(ex, ey)
        sclera.shader.setLocalMatrix(shaderMatrix)
        c.drawPath(path, sclera)

        c.save()
        c.clipPath(path)
        val px = ex + lookX * eyeW * 0.2f
        val py = ey + eyeH * 0.04f + lookY * eyeH * 0.16f
        shaderMatrix.setTranslate(px, py)
        iris.shader.setLocalMatrix(shaderMatrix)
        c.drawCircle(px, py, irisR, iris)
        fill.color = Color.rgb(10, 10, 8)
        c.drawCircle(px, py, irisR * 0.44f, fill)
        fill.color = Color.WHITE
        c.drawCircle(px - irisR * 0.30f, py - irisR * 0.36f, irisR * 0.22f, fill)
        fill.alpha = 150
        c.drawCircle(px + irisR * 0.30f, py + irisR * 0.30f, irisR * 0.08f, fill)
        fill.alpha = 255
        shaderMatrix.setTranslate(ex, lidY + eyeH / 2)
        lidShade.shader.setLocalMatrix(shaderMatrix)
        c.drawRect(rect, lidShade)
        c.restore()

        if (open < 0.98f) {
            c.save()
            path.reset()
            path.addOval(rect, Path.Direction.CW)
            c.clipPath(path)
            stroke.color = pale
            stroke.strokeWidth = eyeW * 0.05f
            path.reset()
            path.moveTo(ex - eyeW, lidY - sag)
            path.quadTo(ex, lidY + sag, ex + eyeW, lidY - sag)
            c.drawPath(path, stroke)
            c.restore()
        }
    }

    private fun drawClosed(c: Canvas, ex: Float, ey: Float) {
        val y = ey + eyeH * 0.12f
        val hw = eyeW * 0.40f
        val dip = eyeH * 0.16f
        stroke.color = pale
        stroke.strokeWidth = eyeW * 0.09f
        path.reset()
        path.moveTo(ex - hw, y)
        path.quadTo(ex, y + dip * 2, ex + hw, y)
        c.drawPath(path, stroke)
        stroke.strokeWidth = eyeW * 0.06f
        for (i in -1..1) {
            val t = 0.5f + i * 0.3f
            val lx = ex - hw + 2 * hw * t
            val ly = y + dip * 2 * 2 * t * (1 - t)
            c.drawLine(lx, ly, lx + i * 0.5f * eyeW * 0.12f, ly + eyeW * 0.14f, stroke)
        }
    }

    private fun drawMouth(c: Canvas, now: Long) {
        val my = eyeCy + eyeH * 0.5f + r * 0.20f
        stroke.color = Color.WHITE
        stroke.alpha = 220
        stroke.strokeWidth = r * 0.07f
        when {
            mood == Mood.THIRSTY && now >= happyUntil -> {
                // Small open "o": asking for water.
                c.drawCircle(cx, my, r * 0.07f, stroke)
            }
            mood == Mood.SLEEPY && now >= happyUntil -> c.drawLine(cx - r * 0.08f, my, cx + r * 0.08f, my, stroke)
            else -> {
                val w = if (now < happyUntil || mood == Mood.DONE) r * 0.20f else r * 0.14f
                path.reset()
                path.moveTo(cx - w, my - r * 0.03f)
                path.quadTo(cx, my + w * 0.9f, cx + w, my - r * 0.03f)
                c.drawPath(path, stroke)
            }
        }
        stroke.alpha = 255
    }
}
