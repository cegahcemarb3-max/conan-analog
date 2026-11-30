package com.kokang.kamera

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View

/** Settings card laid on the wooden shelf: two slide switches and the save folder. */
class SettingsView(ctx: Context) : View(ctx) {

    interface Listener {
        fun onSettingsClose()
        fun onChooseFolder()
        fun onDefaultFolder()
        fun onShowIntro()
        /** A switch moved; the host may need to redraw the camera. */
        fun onSettingChanged()
    }

    var listener: Listener? = null

    private var u = 10f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val hand = Typeface.create("casual", Typeface.NORMAL)

    private val card = RectF()
    private val btnClose = RectF()
    private val sw = Array(2) { RectF() }
    private val rowTop = FloatArray(3)
    private val btnChoose = RectF()
    private val btnDefault = RectF()
    private val btnIntro = RectF()
    private var target = -1

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val W = w.toFloat(); u = h / 100f
        val cw = minOf(W - 16 * u, 190 * u)
        card.set((W - cw) / 2, 5 * u, (W + cw) / 2, 96 * u)
        btnClose.set(card.right - 12 * u, card.top + 2.5f * u, card.right - 3 * u, card.top + 11 * u)
        for (i in 0..2) rowTop[i] = card.top + (15 + i * 24.5f) * u
        for (i in 0..1) sw[i].set(card.right - 26 * u, rowTop[i] + 2 * u, card.right - 6 * u, rowTop[i] + 10 * u)
        btnChoose.set(card.right - 52 * u, rowTop[2] + 10.5f * u, card.right - 28 * u, rowTop[2] + 18.5f * u)
        btnDefault.set(card.right - 26 * u, rowTop[2] + 10.5f * u, card.right - 6 * u, rowTop[2] + 18.5f * u)
        btnIntro.set(card.right - 49 * u, card.top + 2.5f * u, card.right - 14.5f * u, card.top + 10.5f * u)
    }

    private fun t(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, tf: Typeface = Typeface.DEFAULT, al: Paint.Align = Paint.Align.LEFT) {
        tp.typeface = tf; tp.textSize = size; tp.color = color; tp.textAlign = al; tp.shader = null
        c.drawText(s, x, y, tp)
        tp.textAlign = Paint.Align.LEFT
    }

    private fun para(c: Canvas, s: String, x: Float, y: Float, w: Float, size: Float, color: Int) {
        tp.typeface = Typeface.DEFAULT; tp.textSize = size; tp.color = color; tp.textAlign = Paint.Align.LEFT
        val l = StaticLayout.Builder.obtain(s, 0, s.length, tp, w.toInt()).setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0f, 1.05f).build()
        c.save(); c.translate(x, y); l.draw(c); c.restore()
    }

    private fun button(c: Canvas, r: RectF, label: String, bg: Int, fg: Int, size: Float = 3.1f) {
        p.shader = null
        p.color = 0x55000000; c.drawRoundRect(r.left, r.top + 0.6f * u, r.right, r.bottom + 0.6f * u, 1.8f * u, 1.8f * u, p)
        p.color = bg; c.drawRoundRect(r, 1.8f * u, 1.8f * u, p)
        t(c, label, r.centerX(), r.centerY() + size * 0.36f * u, size * u, fg, Typeface.DEFAULT_BOLD, Paint.Align.CENTER)
    }

    /** Same slide switch as FLASH/DATE on the camera. */
    private fun toggle(c: Canvas, r: RectF, on: Boolean) {
        p.shader = null; p.color = 0xFF1A1A1A.toInt(); c.drawRoundRect(r, 2.4f * u, 2.4f * u, p)
        val kw = r.width() * 0.5f
        val kx = if (on) r.right - kw - 0.9f * u else r.left + 0.9f * u
        p.shader = LinearGradient(0f, r.top, 0f, r.bottom, intArrayOf(0xFFEDEAE2.toInt(), 0xFF9C998F.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(kx, r.top + 0.9f * u, kx + kw, r.bottom - 0.9f * u, 1.6f * u, 1.6f * u, p)
        p.shader = null; p.color = 0x66000000
        for (i in 0..2) c.drawRect(kx + kw * (0.3f + i * 0.2f), r.top + 2.2f * u, kx + kw * (0.3f + i * 0.2f) + 0.45f * u, r.bottom - 2.2f * u, p)
        t(c, "OFF", r.left + 1.4f * u, r.bottom + 3.6f * u, 2.4f * u, if (!on) 0xFF2B2A28.toInt() else 0xFF9A978D.toInt(), Typeface.DEFAULT_BOLD)
        t(c, "ON", r.right - 1.4f * u, r.bottom + 3.6f * u, 2.4f * u, if (on) 0xFFB5372A.toInt() else 0xFF9A978D.toInt(), Typeface.DEFAULT_BOLD, Paint.Align.RIGHT)
    }

    override fun onDraw(c: Canvas) {
        val W = width.toFloat(); val H = height.toFloat()
        // dark planks, same board as the shelf
        p.alpha = 255; p.shader = LinearGradient(0f, 0f, 0f, H, intArrayOf(0xFF5A3A1F.toInt(), 0xFF3C2512.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, W, H, p); p.shader = null
        p.style = Paint.Style.STROKE
        val rnd = java.util.Random(7)
        for (i in 0 until 40) {
            val y = rnd.nextFloat() * H
            p.strokeWidth = (0.1f + rnd.nextFloat() * 0.25f) * u
            p.color = if (rnd.nextBoolean()) 0x22000000 else 0x18FFD9A0
            c.drawLine(0f, y, W, y + (rnd.nextFloat() - 0.5f) * 2 * u, p)
        }
        p.style = Paint.Style.FILL

        // paper card
        p.color = 0x66000000; c.drawRoundRect(card.left + 0.8f * u, card.top + 1.2f * u, card.right + 0.8f * u, card.bottom + 1.2f * u, 1.6f * u, 1.6f * u, p)
        p.color = 0xFFF1EBDA.toInt(); c.drawRoundRect(card, 1.6f * u, 1.6f * u, p)
        p.color = 0xFF2A2927.toInt(); c.drawRoundRect(card.left, card.top, card.right, card.top + 12.5f * u, 1.6f * u, 1.6f * u, p)
        c.drawRect(card.left, card.top + 6 * u, card.right, card.top + 12.5f * u, p)
        t(c, "SETTINGS", card.left + 6 * u, card.top + 8.7f * u, 5f * u, 0xFFE8D9A8.toInt(), Typeface.DEFAULT_BOLD)
        t(c, "camera menu", card.left + 6 * u + 28 * u, card.top + 8.5f * u, 3.4f * u, 0xFFB8A878.toInt(), hand)
        // close
        p.color = 0xFF3C3B38.toInt(); c.drawRoundRect(btnClose, 1.6f * u, 1.6f * u, p)
        t(c, "DONE", btnClose.centerX(), btnClose.centerY() + 1.1f * u, 3f * u, 0xFFE8D9A8.toInt(), Typeface.DEFAULT_BOLD, Paint.Align.CENTER)

        val tx = card.left + 6 * u
        val tw = card.right - 32 * u - tx
        val ink = 0xFF2B2A28.toInt(); val dim = 0xFF5B5850.toInt()

        // 1 realistic roll
        t(c, "Realistic roll mode", tx, rowTop[0] + 5.2f * u, 4.4f * u, ink, Typeface.DEFAULT_BOLD)
        para(c, if (Settings.realisticRoll) "On: the back door stays locked until the roll is finished and rewound, so you cannot swap rolls halfway."
                else "Off: you can open the back door at any time. A half-used roll goes to the shelf as it is.",
            tx, rowTop[0] + 7.6f * u, tw, 2.9f * u, dim)
        toggle(c, sw[0], Settings.realisticRoll)
        rule(c, rowTop[1] - 3 * u)

        // 2 new camera
        t(c, "New camera mode", tx, rowTop[1] + 5.2f * u, 4.4f * u, ink, Typeface.DEFAULT_BOLD)
        para(c, if (Settings.newCamera) "On: factory fresh. No scuffs, scratches or grime, and every sticker is smooth and whole."
                else "Off: a well-used camera, with scuffs, scratches and torn stickers.",
            tx, rowTop[1] + 7.6f * u, tw, 2.9f * u, dim)
        toggle(c, sw[1], Settings.newCamera)
        rule(c, rowTop[2] - 3 * u)

        // 3 folder
        t(c, "Save folder", tx, rowTop[2] + 5.2f * u, 4.4f * u, ink, Typeface.DEFAULT_BOLD)
        para(c, "Developed photos are copied here. Photos already saved stay where they are.", tx, rowTop[2] + 7.6f * u, tw, 2.9f * u, dim)
        // current folder as a handwritten label
        val lbl = android.text.TextUtils.ellipsize(Settings.saveLabel(), tp.also { it.typeface = hand; it.textSize = 3.6f * u }, btnChoose.left - tx - 3 * u, android.text.TextUtils.TruncateAt.MIDDLE).toString()
        t(c, lbl, tx, btnChoose.centerY() + 1.3f * u, 3.6f * u, 0xFF1E3A8A.toInt(), hand)
        p.color = 0x401E3A8A; c.drawRect(tx, btnChoose.centerY() + 2.4f * u, tx + tp.measureText(lbl), btnChoose.centerY() + 2.7f * u, p)
        button(c, btnChoose, "CHOOSE", 0xFF2A2927.toInt(), 0xFFE8D9A8.toInt())
        button(c, btnDefault, "DEFAULT", 0xFFCFCABB.toInt(), 0xFF2A2927.toInt())

        // intro
        button(c, btnIntro, "SHOW TUTORIAL", 0xFF3C3B38.toInt(), 0xFFE8D9A8.toInt(), 2.9f)
        t(c, "Conan AF-35  v" + version(), card.right - 6 * u, card.bottom - 4 * u, 2.6f * u, 0xFF8A8678.toInt(), Typeface.DEFAULT, Paint.Align.RIGHT)
    }

    private fun rule(c: Canvas, y: Float) {
        p.shader = null; p.color = 0x33000000
        c.drawRect(card.left + 6 * u, y, card.right - 6 * u, y + 0.25f * u, p)
    }

    private fun version(): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
    } catch (_: Exception) { "" }

    private fun inRect(r: RectF, x: Float, y: Float, pad: Float = 1.5f * u) = x > r.left - pad && x < r.right + pad && y > r.top - pad && y < r.bottom + pad

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val x = e.x; val y = e.y
        if (e.actionMasked == MotionEvent.ACTION_DOWN) {
            target = when {
                inRect(btnClose, x, y) -> 0
                inRect(sw[0], x, y, 3 * u) -> 1
                inRect(sw[1], x, y, 3 * u) -> 2
                inRect(btnChoose, x, y) -> 3
                inRect(btnDefault, x, y) -> 4
                inRect(btnIntro, x, y) -> 5
                else -> -1
            }
            return true
        }
        if (e.actionMasked == MotionEvent.ACTION_UP) {
            val hitNow = when (target) {
                0 -> inRect(btnClose, x, y, 3 * u)
                1 -> inRect(sw[0], x, y, 4 * u)
                2 -> inRect(sw[1], x, y, 4 * u)
                3 -> inRect(btnChoose, x, y, 3 * u)
                4 -> inRect(btnDefault, x, y, 3 * u)
                5 -> inRect(btnIntro, x, y, 3 * u)
                else -> false
            }
            if (hitNow) {
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                when (target) {
                    0 -> listener?.onSettingsClose()
                    1 -> { Settings.realisticRoll = !Settings.realisticRoll; invalidate(); listener?.onSettingChanged() }
                    2 -> { Settings.newCamera = !Settings.newCamera; invalidate(); listener?.onSettingChanged() }
                    3 -> listener?.onChooseFolder()
                    4 -> { listener?.onDefaultFolder(); invalidate() }
                    5 -> listener?.onShowIntro()
                }
            }
            target = -1
        }
        return true
    }
}
