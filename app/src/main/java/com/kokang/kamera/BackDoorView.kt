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
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs

/** Pintu belakang terbuka: ruang film kamera di kiri, rak film (tabung 3D) di kanan. */
class BackDoorView(ctx: Context) : View(ctx) {

    interface Listener {
        fun onLoad(f: Film)
        fun onCloseDoor()
        fun onLab()
    }

    var listener: Listener? = null
    var index = 0          // picker slot
    var variant = 0        // size within the slot (instant MINI / WIDE)
    /** Instant back takes instant packs only; the film back takes everything else. */
    var instantMode = false
    val slots: List<List<Film>> get() = Films.slots.filter { it[0].instant == instantMode }
    val current: Film get() = slots[index.coerceIn(0, slots.size - 1)].let { it[variant.coerceIn(0, it.size - 1)] }
    var developing = false
    var devDone = 0
    var devTotal = 0
    var note: String? = null
    /** Grain level for the next roll: 0 none, 1 low, 2 medium, 3 high. */
    var grain = Settings.grain
    private val btnG = Array(4) { RectF() }

    private var u = 10f
    private var rot = 0.6f
    private var spinning = true
    private val inner = RectF()
    private val card = RectF()
    private val btnPrev = RectF()
    private val btnNext = RectF()
    private val btnLoad = RectF()
    private val btnClose = RectF()
    private val btnLab = RectF()
    private val canArea = RectF()
    private val btnV0 = RectF()
    private val btnV1 = RectF()
    private val hand = Typeface.create("casual", Typeface.NORMAL)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private var target = 0
    private var lastX = 0f

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val W = w.toFloat(); val H = h.toFloat()
        u = H / 100f
        inner.set(4 * u, 7 * u, W * 0.44f, 78 * u)
        btnClose.set(4 * u, 84 * u, 4 * u + (inner.width() - 3 * u) * 0.55f, 96 * u)
        btnLab.set(btnClose.right + 3 * u, 84 * u, inner.right, 96 * u)
        card.set(W * 0.47f, 4 * u, W - 4 * u, 96 * u)
        canArea.set(card.left + 2 * u, card.top + 12 * u, card.left + 34 * u, card.bottom - 20 * u)
        btnPrev.set(card.left + 3 * u, card.bottom - 16 * u, card.left + 17 * u, card.bottom - 4 * u)
        btnNext.set(card.right - 17 * u, card.bottom - 16 * u, card.right - 3 * u, card.bottom - 4 * u)
        btnLoad.set(btnPrev.right + 3 * u, card.bottom - 16 * u, btnNext.left - 3 * u, card.bottom - 4 * u)
        val gx0 = canArea.right + 3 * u + 13 * u
        val gw = (card.right - 4 * u - gx0) / 4f
        for (k in 0..3) btnG[k].set(gx0 + k * gw + 0.4f * u, btnLoad.top - 9.5f * u, gx0 + (k + 1) * gw - 0.4f * u, btnLoad.top - 3f * u)
        btnV0.set(canArea.left + 3 * u, canArea.bottom - 4 * u, canArea.centerX() - 0.5f * u, canArea.bottom + 3 * u)
        btnV1.set(canArea.centerX() + 0.5f * u, canArea.bottom - 4 * u, canArea.right - 3 * u, canArea.bottom + 3 * u)
    }

    private fun t(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, tf: Typeface = Typeface.DEFAULT, al: Paint.Align = Paint.Align.LEFT) {
        tp.typeface = tf; tp.textSize = size; tp.color = color; tp.textAlign = al
        c.drawText(s, x, y, tp)
        tp.textAlign = Paint.Align.LEFT
    }

    private fun button(c: Canvas, r: RectF, label: String, bg: Int, fg: Int, size: Float = 3.6f) {
        p.shader = null
        p.color = 0x55000000; c.drawRoundRect(r.left, r.top + 0.8f * u, r.right, r.bottom + 0.8f * u, 2.5f * u, 2.5f * u, p)
        p.color = bg; c.drawRoundRect(r, 2.5f * u, 2.5f * u, p)
        t(c, label, r.centerX(), r.centerY() + size * 0.36f * u, size * u, fg, Typeface.DEFAULT_BOLD, Paint.Align.CENTER)
    }

    override fun onDraw(c: Canvas) {
        val W = width.toFloat(); val H = height.toFloat()
        // meja
        p.alpha = 255; p.shader = LinearGradient(0f, 0f, 0f, H, intArrayOf(0xFF4A3B2E.toInt(), 0xFF2C231B.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, W, H, p)

        // ---- badan kamera terbuka
        p.alpha = 255; p.shader = LinearGradient(0f, inner.top, 0f, inner.bottom, intArrayOf(0xFFD3D0C7.toInt(), 0xFFA8A59B.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(inner, 5 * u, 5 * u, p)
        p.shader = null
        p.color = 0xFF141414.toInt()
        val ir = RectF(inner.left + 3 * u, inner.top + 3 * u, inner.right - 3 * u, inner.bottom - 3 * u)
        c.drawRoundRect(ir, 3 * u, 3 * u, p)
        // ruang tabung (kiri)
        val ch = RectF(ir.left + 3 * u, ir.top + 5 * u, ir.left + 25 * u, ir.bottom - 5 * u)
        p.alpha = 255; p.shader = LinearGradient(ch.left, 0f, ch.right, 0f, intArrayOf(0xFF050505.toInt(), 0xFF2A2A2A.toInt(), 0xFF050505.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(ch, 3 * u, 3 * u, p)
        // spool penggulung (kanan)
        val sp = RectF(ir.right - 22 * u, ir.top + 5 * u, ir.right - 3 * u, ir.bottom - 5 * u)
        c.drawRoundRect(sp, 3 * u, 3 * u, p)
        p.alpha = 255; p.shader = LinearGradient(sp.left + 5 * u, 0f, sp.right - 5 * u, 0f, intArrayOf(0xFF2A2A2A.toInt(), 0xFF777777.toInt(), 0xFF2A2A2A.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRect(sp.left + 5 * u, sp.top + 4 * u, sp.right - 5 * u, sp.bottom - 4 * u, p)
        p.shader = null
        p.color = 0xFF0A0A0A.toInt()
        var yy = sp.top + 8 * u
        while (yy < sp.bottom - 8 * u) { c.drawRect(sp.centerX() - 0.6f * u, yy, sp.centerX() + 0.6f * u, yy + 5 * u, p); yy += 9 * u }
        // gerbang film 3:2 + rel
        val gw = (sp.left - ch.right - 10 * u).coerceAtLeast(12 * u)
        val gh = gw * 2f / 3f
        val gx = (ch.right + sp.left) / 2f; val gy = ir.centerY()
        p.color = 0xFF2E2E2E.toInt()
        c.drawRect(ch.right + 1 * u, gy - gh / 2 - 4 * u, sp.left - 1 * u, gy - gh / 2 - 3 * u, p)
        c.drawRect(ch.right + 1 * u, gy + gh / 2 + 3 * u, sp.left - 1 * u, gy + gh / 2 + 4 * u, p)
        p.color = 0xFF000000.toInt(); c.drawRect(gx - gw / 2, gy - gh / 2, gx + gw / 2, gy + gh / 2, p)
        p.color = 0xFF1B2430.toInt(); c.drawCircle(gx, gy, gh * 0.32f, p)
        p.color = 0xFF0D1218.toInt(); c.drawCircle(gx, gy, gh * 0.2f, p)
        // gigi sprocket
        p.color = 0xFF8A8A8A.toInt()
        for (i in 0..5) c.drawRect(sp.left - 3.5f * u, gy - gh / 2 + i * gh / 5.6f, sp.left - 2.2f * u, gy - gh / 2 + i * gh / 5.6f + 1.2f * u, p)
        t(c, "PREVIEW IN FILM CHAMBER", ch.centerX(), ch.bottom + 3.4f * u, 2.2f * u, 0xFF777777.toInt(), Typeface.DEFAULT_BOLD, Paint.Align.CENTER)

        val f = current
        val slot = slots[index]
        // pratinjau tabung di ruang film
        c.save(); c.clipRect(ch)
        p.color = 0x99000000.toInt()
        Canister.draw(c, f, ch.centerX(), ch.centerY(), ch.height() * 0.82f, rot)
        c.drawRect(ch, p)
        c.restore()

        button(c, btnClose, "◂  CLOSE DOOR", 0xFF2B2A28.toInt(), 0xFFE8D9A8.toInt())
        button(c, btnLab, "ROLL SHELF", 0xFF7A4B2A.toInt(), 0xFFFFF1CC.toInt())

        // ---- kartu rak film
        p.color = 0xFFEFE6D2.toInt(); c.drawRoundRect(card, 3 * u, 3 * u, p)
        p.color = 0xFFD9CDB2.toInt(); c.drawRect(card.left, card.top + 9 * u, card.right, card.top + 9.4f * u, p)
        t(c, "FILM SHELF", card.left + 4 * u, card.top + 6.6f * u, 3.6f * u, 0xFF7A4B2A.toInt(), Typeface.DEFAULT_BOLD)
        t(c, "no. ${index + 1} of ${slots.size}", card.right - 4 * u, card.top + 6.6f * u, 3.2f * u, 0xFF7A4B2A.toInt(), hand, Paint.Align.RIGHT)

        if (slot.size > 1) {
            Canister.draw(c, f, canArea.centerX(), canArea.centerY() - 4 * u, canArea.height() * 0.74f, rot)
            for ((k, r) in listOf(btnV0, btnV1).withIndex()) {
                val on = k == variant
                button(c, r, slot[k].variant, if (on) 0xFF1F1B14.toInt() else 0xFFD9CDB2.toInt(), if (on) 0xFFFFE9A8.toInt() else 0xFF5E5646.toInt(), 2.8f)
            }
        } else {
            Canister.draw(c, f, canArea.centerX(), canArea.centerY() - 1 * u, canArea.height() * 0.84f, rot)
            t(c, "drag to spin", canArea.centerX(), canArea.bottom + 1.5f * u, 2.4f * u, 0xFF9A8E72.toInt(), hand, Paint.Align.CENTER)
        }
        // ISO price-gun style sticker on the corner of the picture
        isoSticker(c, canArea.right - 4 * u, canArea.top + 4 * u, f.iso)

        val tx = canArea.right + 3 * u
        val tw = (card.right - 4 * u - tx).toInt().coerceAtLeast(10)
        var ty = card.top + 17 * u
        tp.typeface = Typeface.DEFAULT_BOLD; tp.textSize = 5.4f * u
        val nameSize = if (tp.measureText(f.fullName) > tw) 5.4f * u * tw / tp.measureText(f.fullName) else 5.4f * u
        t(c, f.fullName, tx, ty, nameSize, 0xFF1F1B14.toInt(), Typeface.DEFAULT_BOLD)
        ty += 2 * u
        stamp(c, f.type.uppercase(), tx + 0.6f * u, ty + 4.2f * u, 0xFFB5372A.toInt(), -2f)
        ty += 7 * u
        ty = para(c, f.vibe, tx, ty, tw, 3.3f * u, 0xFF2E2A22.toInt())
        ty = tape(c, f.formatNote, tx, ty + 2 * u, tw)
        ty = para(c, "good for: ${f.bestFor.lowercase()}", tx, ty + 1.2f * u, tw, 3f * u, 0xFF1E3A8A.toInt(), hand)
        // exposure count, scribbled and circled in marker
        val badge = if (f.instant) "no limit" else "${f.frames} shots"
        tp.typeface = hand; tp.textSize = 4f * u
        val bw = tp.measureText(badge)
        t(c, badge, tx + 2 * u, ty + 6.4f * u, 4f * u, 0xFFC8351F.toInt(), hand)
        p.style = Paint.Style.STROKE; p.strokeWidth = 0.4f * u; p.color = 0xCCC8351F.toInt()
        c.save(); c.rotate(-3f, tx + bw / 2, ty + 5 * u)
        c.drawOval(tx, ty + 1.6f * u, tx + bw + 4 * u, ty + 8.6f * u, p)
        c.restore(); p.style = Paint.Style.FILL

        // grain level, chosen together with the film
        t(c, "GRAIN", canArea.right + 3 * u, btnG[0].centerY() + 1.2f * u, 3f * u, 0xFF7A4B2A.toInt(), Typeface.DEFAULT_BOLD)
        for (k in 0..3) {
            val on = k == grain
            button(c, btnG[k], Settings.grainName[k], if (on) 0xFF1F1B14.toInt() else 0xFFD9CDB2.toInt(), if (on) 0xFFFFE9A8.toInt() else 0xFF5E5646.toInt(), 2.5f)
        }

        button(c, btnPrev, "◀", 0xFFD9CDB2.toInt(), 0xFF1F1B14.toInt(), 4.5f)
        button(c, btnNext, "▶", 0xFFD9CDB2.toInt(), 0xFF1F1B14.toInt(), 4.5f)
        button(c, btnLoad, "LOAD THIS ROLL", 0xFFC8351F.toInt(), 0xFFFFFFFF.toInt(), 3.8f)

        note?.let {
            t(c, it, inner.centerX(), 5 * u, 2.8f * u, 0xFFFFE9A8.toInt(), Typeface.DEFAULT_BOLD, Paint.Align.CENTER)
        }

        if (spinning && visibility == VISIBLE && isAttachedToWindow) {
            rot += 0.012f
            postInvalidateOnAnimation()
        }
    }

    /** Rubber stamp: outlined box, uneven red ink, slightly crooked. */
    private fun stamp(c: Canvas, s: String, x: Float, y: Float, color: Int, rot: Float) {
        tp.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); tp.textSize = 2.6f * u; tp.letterSpacing = 0.08f
        val w = tp.measureText(s)
        c.save(); c.rotate(rot, x, y)
        p.style = Paint.Style.STROKE; p.strokeWidth = 0.35f * u; p.color = color and 0xD0FFFFFF.toInt()
        c.drawRoundRect(x, y - 3.4f * u, x + w + 3 * u, y + 1.3f * u, 0.6f * u, 0.6f * u, p)
        p.style = Paint.Style.FILL
        tp.color = color and 0xC8FFFFFF.toInt(); tp.textAlign = Paint.Align.LEFT
        c.drawText(s, x + 1.5f * u, y, tp)
        tp.letterSpacing = 0f
        c.restore()
    }

    /** Strip of masking tape with a handwritten note; returns the y below it. */
    private fun tape(c: Canvas, s: String, x: Float, y: Float, maxW: Int): Float {
        tp.typeface = hand; tp.textSize = 2.9f * u
        val w = minOf(tp.measureText(s) + 4 * u, maxW.toFloat())
        c.save(); c.rotate(-1f, x, y)
        p.color = 0xD9E9DDB8.toInt(); c.drawRect(x, y, x + w, y + 5 * u, p)
        p.color = 0x18000000
        c.drawRect(x, y, x + 0.4f * u, y + 5 * u, p); c.drawRect(x + w - 0.4f * u, y, x + w, y + 5 * u, p)
        tp.color = 0xFF2E2A22.toInt(); tp.textAlign = Paint.Align.LEFT
        c.drawText(android.text.TextUtils.ellipsize(s, tp, w - 3 * u, android.text.TextUtils.TruncateAt.END).toString(), x + 2 * u, y + 3.5f * u, tp)
        c.restore()
        return y + 5 * u
    }

    private fun isoSticker(c: Canvas, x: Float, y: Float, iso: Int) {
        c.save(); c.rotate(12f, x, y)
        p.color = 0x40000000; c.drawCircle(x + 0.3f * u, y + 0.5f * u, 4.6f * u, p)
        p.color = 0xFFF1D23B.toInt(); c.drawCircle(x, y, 4.6f * u, p)
        t(c, "ISO", x, y - 0.8f * u, 1.8f * u, 0xFF3A2A00.toInt(), Typeface.DEFAULT_BOLD, Paint.Align.CENTER)
        t(c, iso.toString(), x, y + 2.4f * u, 3f * u, 0xFF1A1A1A.toInt(), Typeface.DEFAULT_BOLD, Paint.Align.CENTER)
        c.restore()
    }

    private fun para(c: Canvas, s: String, x: Float, y: Float, w: Int, size: Float, color: Int, tf: Typeface = Typeface.DEFAULT): Float {
        tp.typeface = tf; tp.textSize = size; tp.color = color; tp.textAlign = Paint.Align.LEFT
        val sl = StaticLayout.Builder.obtain(s, 0, s.length, tp, w)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0f, 1.12f).build()
        c.save(); c.translate(x, y); sl.draw(c); c.restore()
        return y + sl.height
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (developing) return true
        val x = e.x; val y = e.y
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                target = when {
                    btnPrev.contains(x, y) -> 1
                    btnNext.contains(x, y) -> 2
                    btnLoad.contains(x, y) -> 3
                    btnClose.contains(x, y) -> 4
                    btnLab.contains(x, y) -> 5
                    slots[index].size > 1 && btnV0.contains(x, y) -> 7
                    slots[index].size > 1 && btnV1.contains(x, y) -> 8
                    btnG[0].contains(x, y) -> 11
                    btnG[1].contains(x, y) -> 12
                    btnG[2].contains(x, y) -> 13
                    btnG[3].contains(x, y) -> 14
                    canArea.contains(x, y) -> 6
                    else -> 0
                }
                lastX = x
                if (target == 6) spinning = false
            }
            MotionEvent.ACTION_MOVE -> if (target == 6) {
                rot -= (x - lastX) / (canArea.width() * 0.25f)
                lastX = x; invalidate()
            }
            MotionEvent.ACTION_UP -> {
                val n = slots.size
                when (target) {
                    1 -> if (btnPrev.contains(x, y)) { index = (index + n - 1) % n; variant = 0; rot = 0.6f }
                    2 -> if (btnNext.contains(x, y)) { index = (index + 1) % n; variant = 0; rot = 0.6f }
                    7 -> variant = 0
                    8 -> variant = 1
                    3 -> if (btnLoad.contains(x, y)) listener?.onLoad(current)
                    4 -> if (btnClose.contains(x, y)) listener?.onCloseDoor()
                    5 -> if (btnLab.contains(x, y)) listener?.onLab()
                    6 -> spinning = true
                    in 11..14 -> if (btnG[target - 11].contains(x, y)) { grain = target - 11; Settings.grain = grain }
                }
                if (abs(x - lastX) >= 0f) invalidate()
                target = 0
            }
            MotionEvent.ACTION_CANCEL -> { target = 0; spinning = true; invalidate() }
        }
        return true
    }
}
