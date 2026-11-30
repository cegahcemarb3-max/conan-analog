package com.kokang.kamera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/**
 * The camera seen from the front, for selfies: no viewfinder, only the lens, the flash
 * and a tiny convex mirror next to the lens that shows the front camera feed as a reflection.
 */
class CameraFrontView(ctx: Context) : View(ctx) {

    interface Listener {
        fun onFrontShutter()
        fun onTurnBack()
    }

    var listener: Listener? = null
    var st: CamState? = null

    /** Latest front camera frame (sensor orientation) and how far to rotate it upright. */
    @Volatile var frame: Bitmap? = null
    @Volatile var frameRot = 0
    var flashGlow = 0f

    private var u = 10f
    private var lensX = 0f; private var lensY = 0f; private var lensR = 0f
    private var mirX = 0f; private var mirY = 0f; private var mirR = 0f
    private var shX = 0f; private var shY = 0f; private var shR = 0f
    private val flashWin = RectF()
    private val vfWin = RectF()
    private val turn = RectF()
    private val grip = RectF()
    private var shutterDown = false
    private var target = 0

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bp = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val path = Path()
    private var mirBmp: Bitmap? = null
    private var mirVerts = FloatArray(0)
    private val MESH = 14

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val W = w.toFloat()
        u = h / 100f
        grip.set(3 * u, 19 * u, 52 * u, 97 * u)
        lensR = 29 * u
        lensX = max(W * 0.57f, grip.right + lensR + 10 * u); lensY = 58 * u
        mirR = 6.5f * u
        mirX = lensX + lensR + 11 * u; mirY = lensY - lensR * 0.62f
        shR = 8f * u
        shX = (mirX + mirR + 12 * u).coerceAtMost(W - shR - 4 * u); shY = mirY + 3 * u
        flashWin.set(W - 32 * u, 3.5f * u, W - 7 * u, 14.5f * u)
        vfWin.set(lensX - 17 * u, 5 * u, lensX - 4 * u, 13 * u)
        turn.set(W - 46 * u, 80 * u, W - 6 * u, 93 * u)
        val d = (mirR * 2).toInt().coerceAtLeast(8)
        mirBmp = Bitmap.createBitmap(d, d, Bitmap.Config.ARGB_8888)
        // convex mirror: centre slightly enlarged, edges squeezed
        mirVerts = FloatArray((MESH + 1) * (MESH + 1) * 2)
        for (j in 0..MESH) for (i in 0..MESH) {
            val nx = i * 2f / MESH - 1f; val ny = j * 2f / MESH - 1f
            val r = hypot(nx, ny)
            val k = if (r > 0.001f && r < 1f) r.pow(0.72f) / r else 1f
            mirVerts[(j * (MESH + 1) + i) * 2] = (nx * k + 1f) * d / 2f
            mirVerts[(j * (MESH + 1) + i) * 2 + 1] = (ny * k + 1f) * d / 2f
        }
    }

    private fun text(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, tf: Typeface = Typeface.DEFAULT_BOLD, al: Paint.Align = Paint.Align.LEFT) {
        tp.shader = null; tp.typeface = tf; tp.textSize = size; tp.color = color; tp.textAlign = al
        c.drawText(s, x, y, tp)
    }

    override fun onDraw(c: Canvas) {
        val W = width.toFloat(); val H = height.toFloat()
        c.drawColor(Color.BLACK)
        // body
        p.alpha = 255; p.shader = LinearGradient(0f, 0f, 0f, H,
            intArrayOf(0xFFDAD7CE.toInt(), 0xFFC6C3B9.toInt(), 0xFFA8A59B.toInt()), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawRoundRect(0f, 0f, W, H, 7 * u, 7 * u, p)
        p.alpha = 255; p.shader = LinearGradient(0f, 0f, 0f, 16 * u, intArrayOf(0xFFE9E7E0.toInt(), 0xFFBDBAB0.toInt()), null, Shader.TileMode.CLAMP)
        c.save(); c.clipRect(0f, 0f, W, 16 * u); c.drawRoundRect(0f, 0f, W, 30 * u, 7 * u, 7 * u, p); c.restore()
        p.shader = null
        p.color = 0x55000000; c.drawRect(0f, 16 * u, W, 16.4f * u, p)
        p.color = 0x66FFFFFF; c.drawRect(0f, 16.4f * u, W, 16.8f * u, p)

        drawShutter(c)
        drawGrip(c)

        // red script wordmark, debossed
        val script = Typeface.create("cursive", Typeface.BOLD)
        val lx = grip.right + 5 * u; val ly = 31 * u; val ls = 9 * u
        text(c, "Conan", lx + 0.26f * u, ly + 0.28f * u, ls, 0xD0FFFFFF.toInt(), script)
        text(c, "Conan", lx - 0.2f * u, ly - 0.22f * u, ls, 0xB0000000.toInt(), script)
        tp.typeface = script; tp.textSize = ls
        tp.shader = LinearGradient(0f, ly - 6 * u, 0f, ly + 2 * u, intArrayOf(0xFF6E0E0B.toInt(), 0xFFB81F18.toInt(), 0xFFD9342A.toInt()), null, Shader.TileMode.CLAMP)
        tp.textAlign = Paint.Align.LEFT; c.drawText("Conan", lx, ly, tp); tp.shader = null
        text(c, "AF-35  DATE", lx + 1 * u, ly + 5 * u, 2.6f * u, 0xFF4A4840.toInt(), Typeface.create(Typeface.SERIF, Typeface.BOLD))

        drawWindows(c)
        drawLens(c)
        drawMirror(c)
        drawStickers(c)

        // self-timer lamp
        val tx = lensX - lensR - 7 * u; val ty = lensY - lensR * 0.55f
        p.color = 0xFF1A1A1A.toInt(); c.drawCircle(tx, ty, 2.4f * u, p)
        p.alpha = 255; p.shader = RadialGradient(tx - 0.4f * u, ty - 0.4f * u, 1.8f * u, intArrayOf(0xFFE0A090.toInt(), 0xFF6A1A14.toInt()), null, Shader.TileMode.CLAMP)
        c.drawCircle(tx, ty, 1.7f * u, p); p.shader = null

        // masking tape label to turn the camera back around
        c.save(); c.rotate(-3f, turn.centerX(), turn.centerY())
        p.color = 0xE6E9DDB8.toInt(); c.drawRect(turn, p)
        p.color = 0x22000000
        for (k in 0..6) c.drawRect(turn.left + k * turn.width() / 7f, turn.top, turn.left + k * turn.width() / 7f + 0.15f * u, turn.top + 0.8f * u, p)
        text(c, "turn me around  ↺", turn.centerX(), turn.centerY() + 1.3f * u, 3.4f * u, 0xFF1E2A6A.toInt(), Typeface.create("casual", Typeface.BOLD), Paint.Align.CENTER)
        c.restore()

        if (flashGlow > 0f) {
            p.color = (((flashGlow * 255).toInt().coerceIn(0, 255)) shl 24) or 0xFFFFFF
            c.drawRect(0f, 0f, W, H, p)
        }
        if (visibility == VISIBLE && isAttachedToWindow) postInvalidateDelayed(40)
    }

    /** Round shutter button on the right, beside the mirror and under the flash. */
    private fun drawShutter(c: Canvas) {
        val dy = if (shutterDown) 0.8f * u else 0f
        p.color = 0x55000000; c.drawCircle(shX, shY + 1f * u, shR + 1.4f * u, p)
        p.alpha = 255; p.shader = SweepGradient(shX, shY, intArrayOf(0xFFF4F2EC.toInt(), 0xFF6A675F.toInt(), 0xFFE8E6DE.toInt(), 0xFF8A877F.toInt(), 0xFFF4F2EC.toInt()), null)
        c.drawCircle(shX, shY, shR + 1.2f * u, p)
        p.alpha = 255; p.shader = RadialGradient(shX - shR * 0.3f, shY - shR * 0.3f + dy, shR * 1.3f, intArrayOf(0xFFF08A78.toInt(), 0xFFD94B3A.toInt(), 0xFF8E2418.toInt()), null, Shader.TileMode.CLAMP)
        c.drawCircle(shX, shY + dy * 0.5f, shR * 0.86f, p); p.shader = null
        p.color = 0x66FFFFFF; c.drawCircle(shX - shR * 0.3f, shY - shR * 0.32f + dy, shR * 0.2f, p)
        text(c, "PUSH", shX, shY + shR + 4.6f * u, 2.4f * u, 0xFF55534B.toInt(), Typeface.DEFAULT_BOLD, Paint.Align.CENTER)
    }

    private fun drawGrip(c: Canvas) {
        p.alpha = 255; p.shader = LinearGradient(grip.left, 0f, grip.right, 0f,
            intArrayOf(0xFF1E1D1C.toInt(), 0xFF2B2A28.toInt(), 0xFF3A3936.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(grip, 5 * u, 5 * u, p); p.shader = null
        var x = grip.left + 3.5f * u
        while (x < grip.right - 3 * u) {
            p.color = 0x50000000; c.drawRect(x, grip.top + 3 * u, x + 0.55f * u, grip.bottom - 3 * u, p)
            p.color = 0x16FFFFFF; c.drawRect(x + 0.55f * u, grip.top + 3 * u, x + 0.8f * u, grip.bottom - 3 * u, p)
            x += 2.2f * u
        }
    }

    private fun drawWindows(c: Canvas) {
        // viewfinder front window and the two autofocus eyes
        p.color = 0xFF151515.toInt(); c.drawRoundRect(vfWin.left - 1 * u, vfWin.top - 1 * u, vfWin.right + 1 * u, vfWin.bottom + 1 * u, 1.6f * u, 1.6f * u, p)
        p.alpha = 255; p.shader = LinearGradient(vfWin.left, vfWin.top, vfWin.right, vfWin.bottom, intArrayOf(0xFF2E3A48.toInt(), 0xFF0A0E14.toInt(), 0xFF3A4656.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRect(vfWin, p); p.shader = null
        p.color = 0x50FFFFFF; c.drawRect(vfWin.left, vfWin.top, vfWin.left + vfWin.width() * 0.3f, vfWin.top + 1 * u, p)
        for (k in 0..1) {
            val ax = lensX + 3 * u + k * 7 * u
            p.color = 0xFF151515.toInt(); c.drawRoundRect(ax - 0.6f * u, 6 * u, ax + 5 * u, 12.6f * u, 1 * u, 1 * u, p)
            p.color = if (k == 0) 0xFF4A1A22.toInt() else 0xFF101418.toInt(); c.drawRect(ax, 6.6f * u, ax + 4.4f * u, 12 * u, p)
        }
        // flash: fresnel ridges behind a frosted window
        val f = flashWin
        p.color = 0xFF151515.toInt(); c.drawRoundRect(f.left - 1 * u, f.top - 1 * u, f.right + 1 * u, f.bottom + 1 * u, 1.6f * u, 1.6f * u, p)
        p.alpha = 255; p.shader = LinearGradient(0f, f.top, 0f, f.bottom, intArrayOf(0xFFF6F4EE.toInt(), 0xFFD6D3CA.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRect(f, p); p.shader = null
        p.color = 0x22000000
        var x = f.left + 1.4f * u
        while (x < f.right) { c.drawRect(x, f.top, x + 0.3f * u, f.bottom, p); x += 1.4f * u }
        if (st?.flash == true) {
            p.alpha = 255; p.shader = RadialGradient(f.centerX(), f.centerY(), f.width() * 0.6f, intArrayOf(0x40FFD27A, 0x00FFD27A), null, Shader.TileMode.CLAMP)
            c.drawRect(f.left - 4 * u, f.top - 3 * u, f.right + 4 * u, f.bottom + 3 * u, p); p.shader = null
        }
        text(c, if (st?.flash == true) "FLASH ON" else "FLASH OFF", f.centerX(), f.bottom + 4.2f * u, 2.3f * u,
            if (st?.flash == true) 0xFFB5372A.toInt() else 0xFF7A776E.toInt(), Typeface.DEFAULT_BOLD, Paint.Align.CENTER)
    }

    private fun drawLens(c: Canvas) {
        val x = lensX; val y = lensY; val R = lensR
        p.color = 0x55000000; c.drawCircle(x, y + 1.2f * u, R + 1.5f * u, p)
        // chrome ring
        p.alpha = 255; p.shader = SweepGradient(x, y, intArrayOf(0xFFE8E6DE.toInt(), 0xFF7A776F.toInt(), 0xFFF4F2EC.toInt(), 0xFF6A675F.toInt(), 0xFFE8E6DE.toInt()), null)
        c.drawCircle(x, y, R, p)
        // black barrel with knurling
        p.shader = null; p.color = 0xFF1A1A1A.toInt(); c.drawCircle(x, y, R - 2.4f * u, p)
        p.color = 0xFF333333.toInt(); p.strokeWidth = 0.3f * u
        for (k in 0 until 120) {
            val a = k * Math.PI * 2 / 120
            val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            c.drawLine(x + ca * (R - 4.6f * u), y + sa * (R - 4.6f * u), x + ca * (R - 2.6f * u), y + sa * (R - 2.6f * u), p)
        }
        p.color = 0xFF0E0E0E.toInt(); c.drawCircle(x, y, R - 5 * u, p)
        // lettering around the front ring
        tp.typeface = Typeface.DEFAULT_BOLD; tp.textSize = 2.1f * u; tp.color = 0xFFD8D4C8.toInt(); tp.textAlign = Paint.Align.CENTER
        val tr = R - 7.2f * u
        path.reset(); path.addArc(x - tr, y - tr, x + tr, y + tr, 200f, 140f)
        c.drawTextOnPath("CONAN LENS  35mm  1:4.5", path, 0f, 0f, tp)
        // the glass: deep coated blue with green/purple reflections
        val g = R - 9.5f * u
        p.alpha = 255; p.shader = RadialGradient(x, y, g, intArrayOf(0xFF1A1F3A.toInt(), 0xFF0A0C18.toInt(), 0xFF000000.toInt()), floatArrayOf(0f, 0.75f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(x, y, g, p)
        p.alpha = 255; p.shader = RadialGradient(x - g * 0.35f, y - g * 0.38f, g * 0.45f, intArrayOf(0x8879E0B0.toInt(), 0x0079E0B0), null, Shader.TileMode.CLAMP)
        c.drawCircle(x - g * 0.35f, y - g * 0.38f, g * 0.45f, p)
        p.alpha = 255; p.shader = RadialGradient(x + g * 0.3f, y + g * 0.34f, g * 0.35f, intArrayOf(0x70B070E8, 0x00B070E8), null, Shader.TileMode.CLAMP)
        c.drawCircle(x + g * 0.3f, y + g * 0.34f, g * 0.35f, p)
        p.shader = null
        p.color = 0x18FFFFFF; c.drawCircle(x, y, g * 0.45f, p)
        p.color = 0xC0FFFFFF.toInt()
        c.save(); c.rotate(-35f, x - g * 0.45f, y - g * 0.45f)
        c.drawOval(x - g * 0.58f, y - g * 0.52f, x - g * 0.3f, y - g * 0.4f, p)
        c.restore()
        p.color = 0x70FFFFFF; c.drawCircle(x + g * 0.42f, y + g * 0.4f, 0.8f * u, p)
    }

    private fun drawMirror(c: Canvas) {
        val x = mirX; val y = mirY; val R = mirR
        // little chrome cup holding the mirror
        p.color = 0x55000000; c.drawCircle(x, y + 0.6f * u, R + 1.6f * u, p)
        p.alpha = 255; p.shader = SweepGradient(x, y, intArrayOf(0xFFF4F2EC.toInt(), 0xFF6A675F.toInt(), 0xFFE8E6DE.toInt(), 0xFF8A877F.toInt(), 0xFFF4F2EC.toInt()), null)
        c.drawCircle(x, y, R + 1.3f * u, p); p.shader = null
        val bmp = mirBmp ?: return
        val d = bmp.width.toFloat()
        val mc = Canvas(bmp)
        val fr = frame
        if (fr != null && !fr.isRecycled) {
            mc.drawColor(Color.BLACK)
            mc.save()
            mc.translate(d / 2, d / 2)
            mc.scale(-1f, 1f)                    // a mirror shows you flipped
            mc.rotate(frameRot.toFloat())
            val sw = fr.width.toFloat(); val sh = fr.height.toFloat()
            val s = d / minOf(sw, sh) * 0.95f   // zoomed out a little: convex mirrors see wide
            mc.scale(s, s)
            mc.drawBitmap(fr, -sw / 2, -sh / 2, bp)
            mc.restore()
        } else {
            // no feed yet: what a mirror reflects in a dim room
            mc.drawColor(0xFF39414A.toInt())
            p.alpha = 255; p.shader = LinearGradient(0f, 0f, 0f, d, intArrayOf(0xFF8A96A2.toInt(), 0xFF39414A.toInt(), 0xFF1E2228.toInt()), null, Shader.TileMode.CLAMP)
            mc.drawRect(0f, 0f, d, d, p); p.shader = null
        }
        c.save()
        path.reset(); path.addCircle(x, y, R, Path.Direction.CW)
        c.clipPath(path)
        c.translate(x - d / 2, y - d / 2)
        c.drawBitmapMesh(bmp, MESH, MESH, mirVerts, 0, null, 0, null)
        c.restore()
        // silvered glass: cool tint, darker towards the rim, a bright window reflection
        p.alpha = 255; p.shader = RadialGradient(x, y, R, intArrayOf(0x10A0C8FF, 0x18486080, 0x90000000.toInt()), floatArrayOf(0f, 0.7f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(x, y, R, p)
        p.alpha = 255; p.shader = RadialGradient(x - R * 0.4f, y - R * 0.45f, R * 0.5f, intArrayOf(0xB0FFFFFF.toInt(), 0x30FFFFFF, 0x00FFFFFF), floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP)
        c.save(); c.rotate(-40f, x - R * 0.4f, y - R * 0.45f); c.scale(1f, 0.5f, x - R * 0.4f, y - R * 0.45f)
        c.drawCircle(x - R * 0.4f, y - R * 0.45f, R * 0.5f, p); c.restore()
        p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = 0.25f * u; p.color = 0x50FFFFFF
        c.drawArc(x - R * 0.82f, y - R * 0.82f, x + R * 0.82f, y + R * 0.82f, 20f, 70f, false, p)
        p.style = Paint.Style.FILL
        text(c, "SELF", x, y + R + 4.6f * u, 2.1f * u, 0xFF55534B.toInt(), Typeface.DEFAULT_BOLD, Paint.Align.CENTER)
    }

    private fun drawStickers(c: Canvas) {
        // a small DX / ISO range sticker under the lens
        val sx = lensX + lensR + 5 * u; val sy = lensY + lensR * 0.55f
        c.save(); c.rotate(5f, sx, sy)
        p.color = 0xFF1E1E1E.toInt(); c.drawRoundRect(sx, sy - 3.4f * u, sx + 22 * u, sy + 3.4f * u, 0.8f * u, 0.8f * u, p)
        p.color = 0xFFF1D23B.toInt(); c.drawRect(sx, sy - 3.4f * u, sx + 5 * u, sy + 3.4f * u, p)
        text(c, "DX", sx + 2.5f * u, sy + 1 * u, 2.6f * u, 0xFF1E1E1E.toInt(), Typeface.DEFAULT_BOLD, Paint.Align.CENTER)
        text(c, "ISO 100 to 800", sx + 6.4f * u, sy + 0.9f * u, 2.3f * u, 0xFFF2F2F2.toInt(), Typeface.DEFAULT_BOLD)
        c.restore()
        // handwritten hint on the plate
        if (!Settings.newCamera) text(c, "smile at the little mirror :)", grip.right + 5 * u, 92 * u, 3 * u, 0x991E3A8A.toInt(), Typeface.create("casual", Typeface.NORMAL))
        // scratches
        val rnd = java.util.Random(17)
        p.style = Paint.Style.STROKE
        for (i in 0 until (if (Settings.newCamera) 0 else 30)) {
            val x = rnd.nextFloat() * width; val y = rnd.nextFloat() * height
            val a = rnd.nextFloat() * 3.14f; val len = (3 + rnd.nextFloat() * 20) * u
            p.strokeWidth = (0.08f + rnd.nextFloat() * 0.14f) * u
            p.color = if (i % 3 == 0) 0x30000000 else 0x40FFFFFF
            c.drawLine(x, y, x + cos(a) * len, y + sin(a) * len, p)
        }
        p.style = Paint.Style.FILL
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val x = e.x; val y = e.y
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                target = when {
                    hypot(x - shX, y - shY) < shR + 4 * u -> 1
                    turn.contains(x, y) -> 2
                    else -> 0
                }
                if (target == 1) { shutterDown = true; performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); invalidate() }
                return target != 0
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val up = e.actionMasked == MotionEvent.ACTION_UP
                if (target == 1) { shutterDown = false; invalidate(); if (up) listener?.onFrontShutter() }
                if (target == 2 && up && turn.contains(x, y)) listener?.onTurnBack()
                target = 0
            }
        }
        return true
    }
}
