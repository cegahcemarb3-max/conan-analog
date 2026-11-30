package com.kokang.kamera

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import java.io.File

/** An instant print sliding out of the camera, blank at first, then slowly developing. */
class InstantPrintView(ctx: Context) : View(ctx) {
    private var film: Film? = null
    private var bmp: Bitmap? = null
    private var slide = 0f
    private var dev = 0f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val card = RectF()
    private val img = RectF()

    init { visibility = GONE }

    fun eject(f: Film) {
        film = f; bmp = null; dev = 0f; slide = 0f
        visibility = VISIBLE
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 900; interpolator = DecelerateInterpolator()
            addUpdateListener { slide = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    fun develop(file: File?) {
        if (file == null) { dismiss(); return }
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, o)
        var s = 1
        while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= 1100) s *= 2
        bmp = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = s })
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 6000
            addUpdateListener { dev = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    fun dismiss() {
        animate().alpha(0f).setDuration(220).withEndAction { visibility = GONE; alpha = 1f; bmp = null }.start()
    }

    override fun onDraw(c: Canvas) {
        val W = width.toFloat(); val H = height.toFloat()
        val f = film ?: return
        val b = bmp
        p.color = ((0x99 * slide).toInt() shl 24); c.drawRect(0f, 0f, W, H, p)
        // card size in mm, in the orientation it came out
        val wide = f.id == "instawide"
        var cw = if (wide) 108f else 54f; var ch = 86f
        var natural = true
        if (b != null) {
            natural = if (wide) b.width >= b.height else b.height >= b.width
            if (!natural) { val t = cw; cw = ch; ch = t }
        }
        val k = minOf(H * 0.82f / ch, W * 0.6f / cw)
        val pw = cw * k; val ph = ch * k
        val top = -ph + slide * (ph + H * 0.08f)
        card.set(W / 2 - pw / 2, top, W / 2 + pw / 2, top + ph)
        p.color = 0x55000000; c.drawRect(card.left + 0.6f * k, card.top + 1.2f * k, card.right + 0.6f * k, card.bottom + 1.2f * k, p)
        // image area: side, top and the thick bottom strip, turned with the card
        val side = (if (wide) 4.5f else 4f) * k; val tm = 6.5f * k; val bm = 17.5f * k
        if (natural) img.set(card.left + side, card.top + tm, card.right - side, card.bottom - bm)
        else img.set(card.left + tm, card.top + side, card.right - bm, card.bottom - side)
        if (b != null) { p.alpha = 255; c.drawBitmap(b, null, card, p) }
        else { p.color = 0xFFF4F1EA.toInt(); c.drawRect(card, p) }
        // undeveloped emulsion: murky blue-grey that clears as the picture comes up
        val cover = (1f - dev) * (1f - dev)
        if (cover > 0.002f) {
            p.color = ((cover * 255).toInt() shl 24) or 0x3A4450
            c.drawRect(img, p)
        }
        if (slide >= 1f) {
            p.color = 0xFFF2E6C4.toInt(); p.textSize = H * 0.032f; p.textAlign = Paint.Align.CENTER
            p.typeface = Typeface.create("casual", Typeface.NORMAL)
            c.drawText(if (b == null || dev < 1f) "developing... it goes to the shelf by itself, tap to hide" else "it is on the shelf now, tap to close", W / 2, H * 0.965f, p)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP && slide >= 1f) dismiss()
        return true
    }
}
