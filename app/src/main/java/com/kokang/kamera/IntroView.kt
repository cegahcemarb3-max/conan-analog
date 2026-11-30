package com.kokang.kamera

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs

/** Short pocket manual shown on first launch (and from Settings). */
class IntroView(ctx: Context) : View(ctx) {

    var onDone: (() -> Unit)? = null
    var page = 0
        set(v) { field = v.coerceIn(0, pages.size - 1); invalidate() }

    private class Page(val title: String, val kicker: String, val steps: List<String>)

    private val pages = listOf(
        Page("Meet the Conan AF-35", "read me first", listOf(
            "A cheap point-and-shoot film camera, rebuilt for your phone.",
            "Every picture is a real exposure. You cannot preview it, and you cannot undo it.",
            "Photos only appear after you finish a roll and develop it on the shelf.")),
        Page("Taking a picture", "wind, aim, press", listOf(
            "Slide the wind wheel on the top plate to the right until it clicks.",
            "Aim through the small viewfinder. The AF lamp lights when focus is set.",
            "Press the round shutter button. Wind again before the next shot.",
            "FLASH and DATE are the two switches on the left. The dot matrix shows frames left.")),
        Page("Loading and finishing a roll", "the back door", listOf(
            "Pull the OPEN latch down to open the back door and pick a film.",
            "Pick a grain level too (LOW is the default), then press LOAD THIS ROLL. Rolls hold 4 to 12 frames, so choose with care.",
            "When the roll is full, turn the rewind crank clockwise until it stops.",
            "Open the latch again. The finished roll goes to the shelf.")),
        Page("The shelf and the lab", "get your photos", listOf(
            "Press SHELF to see every roll you have taken out of the camera.",
            "Tap a roll, then DEVELOP NOW. The lab gives it that film's colour and grain.",
            "Prints are saved to your gallery. You can rename a roll, or delete it for good.")),
        Page("Selfie and instant film", "two extras", listOf(
            "SELFIE turns the camera around. Wind first, then use the shutter on the front.",
            "There is no screen. Check yourself in the tiny convex mirror.",
            "INSTANT swaps in a second back with instant film. There is no frame limit, and each print lands on the shelf once it has developed.")),
        Page("Widget and settings", "last page", listOf(
            "Add the Conan widget to your home screen to see the roll and the frames left.",
            "SETTINGS sits on the grip, above SHELF.",
            "There you can unlock the back door, switch to a brand-new camera body, and pick the folder for your photos.",
            "SHOW TUTORIAL in Settings brings this guide back.")))

    private var u = 10f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val hand = Typeface.create("casual", Typeface.NORMAL)
    private val card = RectF()
    private val art = RectF()
    private val btnNext = RectF()
    private val btnSkip = RectF()
    private val btnBack = RectF()
    private var downX = 0f; private var downY = 0f

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val W = w.toFloat(); u = h / 100f
        val cw = minOf(W - 16 * u, 190 * u)
        card.set((W - cw) / 2, 5 * u, (W + cw) / 2, 96 * u)
        art.set(card.left + 5 * u, card.top + 17 * u, card.left + 5 * u + 52 * u, card.bottom - 15 * u)
        btnNext.set(card.right - 38 * u, card.bottom - 11.5f * u, card.right - 5 * u, card.bottom - 3 * u)
        btnBack.set(card.right - 62 * u, card.bottom - 11.5f * u, card.right - 40 * u, card.bottom - 3 * u)
        btnSkip.set(card.right - 24 * u, card.top + 2.5f * u, card.right - 4 * u, card.top + 10 * u)
    }

    private fun t(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, tf: Typeface = Typeface.DEFAULT, al: Paint.Align = Paint.Align.LEFT) {
        tp.typeface = tf; tp.textSize = size; tp.color = color; tp.textAlign = al; tp.shader = null
        c.drawText(s, x, y, tp); tp.textAlign = Paint.Align.LEFT
    }

    private fun button(c: Canvas, r: RectF, label: String, bg: Int, fg: Int, size: Float = 3.3f) {
        p.shader = null
        p.color = 0x55000000; c.drawRoundRect(r.left, r.top + 0.6f * u, r.right, r.bottom + 0.6f * u, 1.8f * u, 1.8f * u, p)
        p.color = bg; c.drawRoundRect(r, 1.8f * u, 1.8f * u, p)
        t(c, label, r.centerX(), r.centerY() + size * 0.36f * u, size * u, fg, Typeface.DEFAULT_BOLD, Paint.Align.CENTER)
    }

    override fun onDraw(c: Canvas) {
        val W = width.toFloat(); val H = height.toFloat()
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

        val pg = pages[page]
        p.color = 0x66000000; c.drawRoundRect(card.left + 0.8f * u, card.top + 1.2f * u, card.right + 0.8f * u, card.bottom + 1.2f * u, 1.6f * u, 1.6f * u, p)
        p.color = 0xFFF1EBDA.toInt(); c.drawRoundRect(card, 1.6f * u, 1.6f * u, p)
        // header strip
        p.color = 0xFF2A2927.toInt(); c.drawRoundRect(card.left, card.top, card.right, card.top + 12.5f * u, 1.6f * u, 1.6f * u, p)
        c.drawRect(card.left, card.top + 6 * u, card.right, card.top + 12.5f * u, p)
        t(c, "USER'S MANUAL", card.left + 6 * u, card.top + 8.7f * u, 4.6f * u, 0xFFE8D9A8.toInt(), Typeface.DEFAULT_BOLD)
        t(c, "${page + 1} of ${pages.size}", card.left + 6 * u + 43 * u, card.top + 8.5f * u, 3.4f * u, 0xFFB8A878.toInt(), hand)
        button(c, btnSkip, if (page == pages.size - 1) "CLOSE" else "SKIP", 0xFF3C3B38.toInt(), 0xFFE8D9A8.toInt(), 3f)

        // illustration on a little plate
        p.color = 0xFF34322E.toInt(); c.drawRoundRect(art, 1.4f * u, 1.4f * u, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 0.25f * u; p.color = 0x44FFFFFF; c.drawRoundRect(art, 1.4f * u, 1.4f * u, p); p.style = Paint.Style.FILL
        c.save(); c.clipRect(art); drawArt(c, page); c.restore()

        // text column
        val tx = art.right + 6 * u; val tw = card.right - 6 * u - tx
        t(c, pg.kicker, tx, card.top + 21 * u, 3.6f * u, 0xFF1E3A8A.toInt(), hand)
        tp.typeface = Typeface.DEFAULT_BOLD; tp.textSize = 5.2f * u; tp.color = 0xFF2B2A28.toInt()
        val head = StaticLayout.Builder.obtain(pg.title, 0, pg.title.length, tp, tw.toInt()).build()
        c.save(); c.translate(tx, card.top + 22.5f * u); head.draw(c); c.restore()
        var y = card.top + 22.5f * u + head.height + 2.5f * u
        for ((i, s) in pg.steps.withIndex()) {
            t(c, "${i + 1}.", tx, y + 3f * u, 3.4f * u, 0xFFB5372A.toInt(), Typeface.DEFAULT_BOLD)
            tp.typeface = Typeface.DEFAULT; tp.textSize = 3.1f * u; tp.color = 0xFF3B3A36.toInt()
            val l = StaticLayout.Builder.obtain(s, 0, s.length, tp, (tw - 5 * u).toInt()).setLineSpacing(0f, 1.05f).build()
            c.save(); c.translate(tx + 5 * u, y); l.draw(c); c.restore()
            y += l.height + 1.8f * u
        }

        if (page > 0) button(c, btnBack, "BACK", 0xFFCFCABB.toInt(), 0xFF2A2927.toInt())
        button(c, btnNext, if (page == pages.size - 1) "START" else "NEXT  ▸", 0xFF2A2927.toInt(), 0xFFE8D9A8.toInt())
    }

    // ------------------------------------------------------------------ small drawings

    private fun drawArt(c: Canvas, i: Int) {
        val cx = art.centerX(); val cy = art.centerY()
        when (i) {
            0 -> { // the camera, front-ish
                body(c, cx, cy, 40 * u, 24 * u)
                lens(c, cx - 6 * u, cy + 2 * u, 8.5f * u)
                p.color = 0xFF151515.toInt(); c.drawRoundRect(cx + 5 * u, cy - 10 * u, cx + 15 * u, cy - 5 * u, 1 * u, 1 * u, p)
                t(c, "Conan", cx - 17 * u, cy - 6 * u, 6f * u, 0xFFB81F18.toInt(), Typeface.create("cursive", Typeface.BOLD))
            }
            1 -> { // wheel + shutter
                body(c, cx, cy, 44 * u, 22 * u)
                p.color = 0xFF2A2927.toInt(); c.drawRoundRect(cx - 18 * u, cy - 8 * u, cx + 2 * u, cy - 2 * u, 1 * u, 1 * u, p)
                p.color = 0xFF8F8C83.toInt()
                for (k in 0..6) c.drawRect(cx - 17 * u + k * 2.6f * u, cy - 8 * u, cx - 16.2f * u + k * 2.6f * u, cy - 2 * u, p)
                arrow(c, cx - 18 * u, cy - 11 * u, cx + 2 * u, cy - 11 * u)
                p.color = 0xFFD94B3A.toInt(); c.drawCircle(cx + 13 * u, cy + 3 * u, 6 * u, p)
                p.color = 0x55FFFFFF; c.drawCircle(cx + 11.5f * u, cy + 1.5f * u, 2.2f * u, p)
            }
            2 -> { // canister + rewind
                Canister.draw(c, Films.all.first(), cx - 8 * u, cy, 34 * u, 0f)
                p.style = Paint.Style.STROKE; p.strokeWidth = 1.1f * u; p.color = 0xFFD9D4C4.toInt(); p.strokeCap = Paint.Cap.ROUND
                c.drawArc(cx + 6 * u, cy - 9 * u, cx + 24 * u, cy + 9 * u, -60f, 270f, false, p)
                p.style = Paint.Style.FILL
                val ax = cx + 15 * u; val ay = cy - 9 * u
                p.color = 0xFFD9D4C4.toInt(); p.style = Paint.Style.FILL
                val path = android.graphics.Path(); path.moveTo(ax + 3 * u, ay - 2 * u); path.lineTo(ax - 1 * u, ay - 3.4f * u); path.lineTo(ax - 1 * u, ay + 1.2f * u); path.close(); c.drawPath(path, p)
            }
            3 -> { // shelf with three rolls
                p.color = 0xFF7A5230.toInt(); c.drawRect(art.left, cy + 11 * u, art.right, cy + 15 * u, p)
                val fs = Films.all
                for (k in 0..2) Canister.draw(c, fs[(k * 3) % fs.size], cx + (k - 1) * 15 * u, cy - 1 * u, 21 * u, 0f)
            }
            4 -> { // mirror and an instant pack
                p.color = 0xFF2A2927.toInt(); c.drawCircle(cx - 12 * u, cy - 3 * u, 8.5f * u, p)
                p.shader = RadialGradient(cx - 14 * u, cy - 5 * u, 9 * u, intArrayOf(0xFFEFF3F6.toInt(), 0xFF7E8A94.toInt()), null, Shader.TileMode.CLAMP)
                c.drawCircle(cx - 12 * u, cy - 3 * u, 7.2f * u, p); p.shader = null
                t(c, "you", cx - 12 * u, cy - 1.4f * u, 4f * u, 0xCC0F1A44.toInt(), hand, Paint.Align.CENTER)
                Films.byId("instamini")?.let { Canister.drawPack(c, it, cx + 14 * u, cy + 1 * u, 26 * u, 0f) }
            }
            else -> { // widget
                val r = RectF(cx - 20 * u, cy - 9 * u, cx + 20 * u, cy + 9 * u)
                p.color = 0xFFC9C6BC.toInt(); c.drawRoundRect(r, 2.5f * u, 2.5f * u, p)
                val m = RectF(r.left + 3 * u, r.top + 3 * u, r.left + 21 * u, r.top + 11 * u)
                p.color = 0xFF111111.toInt(); c.drawRoundRect(m, 1 * u, 1 * u, p)
                DotMatrix.draw(c, m, DotMatrix.text("07"), p, u * 0.55f)
                p.color = 0xFFD94B3A.toInt(); c.drawCircle(r.right - 8 * u, cy, 4.8f * u, p)
                t(c, "Conan", r.left + 4 * u, r.bottom - 3.2f * u, 4.2f * u, 0xFFB81F18.toInt(), Typeface.create("cursive", Typeface.BOLD))
            }
        }
    }

    private fun body(c: Canvas, cx: Float, cy: Float, w: Float, h: Float) {
        val r = RectF(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2)
        p.shader = LinearGradient(0f, r.top, 0f, r.bottom, intArrayOf(0xFFDAD7CE.toInt(), 0xFFA8A59B.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(r, 3 * u, 3 * u, p); p.shader = null
    }

    private fun lens(c: Canvas, x: Float, y: Float, r: Float) {
        p.color = 0xFF1E1E1E.toInt(); c.drawCircle(x, y, r, p)
        p.shader = RadialGradient(x - r * 0.3f, y - r * 0.3f, r, intArrayOf(0xFF5B6C86.toInt(), 0xFF0E1018.toInt()), null, Shader.TileMode.CLAMP)
        c.drawCircle(x, y, r * 0.72f, p); p.shader = null
    }

    private fun arrow(c: Canvas, x0: Float, y: Float, x1: Float, y1: Float) {
        p.style = Paint.Style.STROKE; p.strokeWidth = 0.9f * u; p.color = 0xFFB5372A.toInt(); p.strokeCap = Paint.Cap.ROUND
        c.drawLine(x0, y, x1, y1, p)
        c.drawLine(x1, y1, x1 - 2.2f * u, y1 - 1.6f * u, p); c.drawLine(x1, y1, x1 - 2.2f * u, y1 + 1.6f * u, p)
        p.style = Paint.Style.FILL
    }

    // ------------------------------------------------------------------ input

    private fun inRect(r: RectF, x: Float, y: Float, pad: Float = 1.5f * u) = x > r.left - pad && x < r.right + pad && y > r.top - pad && y < r.bottom + pad

    private fun next() { if (page == pages.size - 1) onDone?.invoke() else page += 1 }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = e.x; downY = e.y }
            MotionEvent.ACTION_UP -> {
                val dx = e.x - downX; val dy = e.y - downY
                when {
                    abs(dx) > 8 * u && abs(dx) > abs(dy) -> if (dx < 0) next() else page -= 1
                    abs(dx) < 2 * u && abs(dy) < 2 * u -> when {
                        inRect(btnSkip, e.x, e.y, 2 * u) -> onDone?.invoke()
                        inRect(btnNext, e.x, e.y, 2 * u) -> next()
                        page > 0 && inRect(btnBack, e.x, e.y, 2 * u) -> page -= 1
                    }
                }
            }
        }
        return true
    }
}
