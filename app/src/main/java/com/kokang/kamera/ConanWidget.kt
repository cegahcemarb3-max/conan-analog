package com.kokang.kamera

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Bundle
import android.widget.RemoteViews

/** Home screen widget: a shrunken camera back with the loaded roll, frames left, and a button into the camera. */
class ConanWidget : AppWidgetProvider() {

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(ctx, mgr, it) }
    }

    override fun onAppWidgetOptionsChanged(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle) {
        update(ctx, mgr, id)
    }

    companion object {
        /** Redraw every placed widget; call whenever the roll or the frame count changes. */
        fun refresh(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx) ?: return
            val ids = try { mgr.getAppWidgetIds(ComponentName(ctx, ConanWidget::class.java)) } catch (_: Exception) { return }
            ids.forEach { update(ctx, mgr, it) }
        }

        private fun update(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val o = mgr.getAppWidgetOptions(id)
            val dens = ctx.resources.displayMetrics.density
            val wDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 300).coerceAtLeast(200)
            val hDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 120).coerceAtLeast(70)
            // the layout gives the art everything except padding and the 72dp grip
            var aw = (wDp - 16 - 72 - 6) * dens; var ah = (hDp - 16) * dens
            val cap = 1000f / maxOf(aw, ah)
            if (cap < 1f) { aw *= cap; ah *= cap }
            val gh = ((hDp - 16) * dens).coerceAtMost(1000f)
            val st = CamState(ctx)
            val rv = RemoteViews(ctx.packageName, R.layout.widget)
            rv.setImageViewBitmap(R.id.widget_art, render(st, aw.toInt().coerceAtLeast(120), ah.toInt().coerceAtLeast(60)))
            rv.setImageViewBitmap(R.id.widget_grip, grip((72 * dens).toInt(), gh.toInt().coerceAtLeast(60), dens))
            val pi = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            rv.setOnClickPendingIntent(R.id.widget_button, pi)
            rv.setOnClickPendingIntent(R.id.widget_art, pi)
            mgr.updateAppWidget(id, rv)
        }

        /** Rubber grip panel with moulded ribs, drawn at the size the layout gives it. */
        fun grip(w: Int, h: Int, dens: Float): Bitmap {
            val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            val r = 12 * dens
            p.shader = LinearGradient(0f, 0f, w.toFloat(), 0f, intArrayOf(0xFF3A3936.toInt(), 0xFF2B2A28.toInt(), 0xFF1E1D1C.toInt()), null, Shader.TileMode.CLAMP)
            c.drawRoundRect(0f, 0f, w.toFloat(), h.toFloat(), r, r, p)
            p.shader = null
            var x = 6 * dens
            while (x < w - 5 * dens) {
                p.color = 0x55000000; c.drawRect(x, 5 * dens, x + 1.2f * dens, h - 5 * dens, p)
                p.color = 0x18FFFFFF; c.drawRect(x + 1.2f * dens, 5 * dens, x + 1.8f * dens, h - 5 * dens, p)
                x += 4.6f * dens
            }
            return b
        }

        /**
         * Widget artwork on a transparent background (the body colour comes from the layout).
         * Laid out on a 66 x 30 grid that scales to whichever side is tighter, so nothing is cut off.
         */
        fun render(st: CamState, w: Int, h: Int): Bitmap {
            val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            val u = minOf(w / 66f, h / 30f)
            c.translate((w - 66 * u) / 2f, (h - 30 * u) / 2f)
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            val tp = Paint(Paint.ANTI_ALIAS_FLAG)
            val f = st.film

            // film window
            val win = RectF(1 * u, 1.5f * u, 14.5f * u, 28.5f * u)
            p.color = 0x66FFFFFF; c.drawRoundRect(win.left - 0.9f * u, win.top - 0.6f * u, win.right + 0.9f * u, win.bottom + 1.2f * u, 2.6f * u, 2.6f * u, p)
            p.color = 0xFF0B0B0B.toInt(); c.drawRoundRect(win.left - 0.7f * u, win.top - 0.7f * u, win.right + 0.7f * u, win.bottom + 0.7f * u, 2.4f * u, 2.4f * u, p)
            p.color = 0xFF141414.toInt(); c.drawRoundRect(win, 1.8f * u, 1.8f * u, p)
            c.save(); c.clipRect(win)
            if (f != null) Canister.draw(c, f, win.centerX(), win.centerY() + 0.6f * u, win.height() * (if (f.instant) 0.9f else 0.95f), 1.8f)
            else {
                tp.typeface = Typeface.DEFAULT_BOLD; tp.textSize = 2f * u; tp.color = 0xFF4A4844.toInt(); tp.textAlign = Paint.Align.CENTER
                c.drawText("EMPTY", win.centerX(), win.centerY() + 0.7f * u, tp)
            }
            p.alpha = 255; p.shader = LinearGradient(win.left, win.top, win.right, win.bottom,
                intArrayOf(0x50FFFFFF, 0x00FFFFFF, 0x00FFFFFF, 0x30FFFFFF), floatArrayOf(0f, 0.3f, 0.7f, 1f), Shader.TileMode.CLAMP)
            c.drawRect(win, p); p.shader = null
            c.restore()

            // debossed red script wordmark
            val script = Typeface.create("cursive", Typeface.BOLD)
            tp.textAlign = Paint.Align.LEFT; tp.typeface = script; tp.textSize = 8.2f * u
            val lx = 18.5f * u; val ly = 9.8f * u
            tp.color = 0xD0FFFFFF.toInt(); c.drawText("Conan", lx + 0.22f * u, ly + 0.24f * u, tp)
            tp.color = 0xA0000000.toInt(); c.drawText("Conan", lx - 0.16f * u, ly - 0.18f * u, tp)
            tp.shader = LinearGradient(0f, ly - 6 * u, 0f, ly + 1 * u, intArrayOf(0xFF6E0E0B.toInt(), 0xFFB81F18.toInt(), 0xFFD9342A.toInt()), null, Shader.TileMode.CLAMP)
            c.drawText("Conan", lx, ly, tp); tp.shader = null
            tp.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD); tp.textSize = 2.6f * u; tp.color = 0xFF4A4840.toInt()
            c.drawText(if (st.instantMode) "AF-35  INSTANT" else "AF-35", lx + 0.6f * u, 13.6f * u, tp)

            // AF and FLASH lamps, top right
            fun lamp(y: Float, on: Boolean, col: Int, label: String) {
                val x = 50f * u
                if (on) { p.alpha = 255; p.shader = android.graphics.RadialGradient(x, y, 2.6f * u, intArrayOf(col and 0x90FFFFFF.toInt(), col and 0x00FFFFFF), null, Shader.TileMode.CLAMP); c.drawCircle(x, y, 2.6f * u, p); p.shader = null }
                p.color = 0xFF1A1A1A.toInt(); c.drawCircle(x, y, 1.5f * u, p)
                p.color = if (on) col else (col and 0x00FFFFFF) or 0x50000000; c.drawCircle(x, y, 1.05f * u, p)
                p.color = 0x90FFFFFF.toInt(); c.drawCircle(x - 0.35f * u, y - 0.35f * u, 0.35f * u, p)
                tp.typeface = Typeface.DEFAULT_BOLD; tp.textSize = 2.2f * u; tp.color = 0xFF55534B.toInt()
                c.drawText(label, x + 2.6f * u, y + 0.8f * u, tp)
            }
            lamp(4.6f * u, f != null && !st.rewound && st.remaining > 0, 0xFFFF3B2A.toInt(), "AF")
            lamp(10f * u, st.flash, 0xFFFFB13B.toInt(), "FLASH")

            // dot matrix: frames left
            val mat = RectF(19f * u, 17f * u, 29.5f * u, 27.5f * u)
            val grid = when {
                f == null || f.instant -> DotMatrix.text("--")
                st.rewound -> DotMatrix.text("OP")
                st.remaining <= 0 -> DotMatrix.text("RW")
                else -> DotMatrix.text(st.remaining.toString())
            }
            DotMatrix.draw(c, mat, grid, p, u * 0.8f)

            // memo holder with the end flap of the film box
            val m = RectF(33f * u, 16.6f * u, 65f * u, 25.6f * u)
            p.color = 0x55000000; c.drawRoundRect(m.left, m.top + 0.4f * u, m.right, m.bottom + 0.4f * u, 1.1f * u, 1.1f * u, p)
            p.alpha = 255; p.shader = LinearGradient(0f, m.top, 0f, m.bottom, intArrayOf(0xFFEDEBE4.toInt(), 0xFF8E8B83.toInt(), 0xFFCFCCC3.toInt()), null, Shader.TileMode.CLAMP)
            c.drawRoundRect(m, 1.1f * u, 1.1f * u, p); p.shader = null
            val inn = RectF(m.left + 0.8f * u, m.top + 0.8f * u, m.right - 0.8f * u, m.bottom - 0.8f * u)
            p.color = 0xFF2A2927.toInt(); c.drawRect(inn, p)
            c.save(); c.clipRect(inn)
            if (f == null) {
                tp.typeface = Typeface.DEFAULT_BOLD; tp.textSize = 2.2f * u; tp.color = 0xFF55524C.toInt(); tp.textAlign = Paint.Align.CENTER
                c.drawText(if (st.instantMode) "INSTANT PACK" else "FILM MEMO", inn.centerX(), inn.centerY() + 0.8f * u, tp)
                tp.textAlign = Paint.Align.LEFT
            } else {
                c.rotate(-1f, inn.centerX(), inn.centerY())
                val fl = RectF(inn.left + 0.2f * u, inn.top + 0.1f * u, inn.right - 0.1f * u, inn.bottom + 0.4f * u)
                p.color = f.c1 or (0xFF shl 24); c.drawRect(fl, p)
                p.color = f.c2 or (0xFF shl 24)
                c.drawRect(fl.left, fl.top, fl.right, fl.top + 1.3f * u, p)
                c.drawRect(fl.right - 7.5f * u, fl.top, fl.right, fl.bottom, p)
                val ink = f.c3 or (0xFF shl 24)
                tp.color = ink; tp.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC); tp.textSize = 1.7f * u
                c.drawText(f.maker.uppercase(), fl.left + 1f * u, fl.top + 3.6f * u, tp)
                tp.typeface = Typeface.DEFAULT_BOLD; tp.textSize = 2.8f * u
                val nw = fl.width() - 9.5f * u
                if (tp.measureText(f.name) > nw) tp.textSize *= nw / tp.measureText(f.name)
                c.drawText(f.name, fl.left + 1f * u, fl.top + 6.9f * u, tp)
                tp.color = f.c1 or (0xFF shl 24); tp.textAlign = Paint.Align.CENTER
                val bx = fl.right - 3.75f * u
                tp.textSize = 2.3f * u; c.drawText(f.iso.toString(), bx, fl.top + 4.6f * u, tp)
                tp.textSize = 1.2f * u; c.drawText(if (f.instant) "INSTANT" else "${f.frames} EXP", bx, fl.top + 7f * u, tp)
                tp.textAlign = Paint.Align.LEFT
            }
            c.restore()
            p.color = 0xFFD9D6CD.toInt()
            c.drawRect(m.left + 2.6f * u, m.top - 0.2f * u, m.left + 5.2f * u, m.top + 1.3f * u, p)
            c.drawRect(m.right - 5.2f * u, m.top - 0.2f * u, m.right - 2.6f * u, m.top + 1.3f * u, p)

            // status line, handwritten like a note to self
            tp.typeface = Typeface.create("casual", Typeface.NORMAL); tp.textSize = 2.5f * u; tp.color = 0xFF1E3A8A.toInt()
            val note = when {
                f == null -> "open the back, load a roll"
                f.instant -> "instant, no frame limit"
                st.rewound -> "all done, open the door"
                st.remaining <= 0 -> "roll finished, rewind it!"
                st.remaining == 1 -> "1 frame left"
                else -> "${st.remaining} frames left"
            }
            c.drawText(note, m.left + 0.4f * u, 29.2f * u, tp)
            return b
        }
    }
}
