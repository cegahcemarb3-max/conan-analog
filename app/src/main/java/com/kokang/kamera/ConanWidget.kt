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
            val wDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 280).coerceAtLeast(180)
            val hDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 110).coerceAtLeast(70)
            var w = ((wDp - 92) * dens).toInt(); var h = ((hDp - 20) * dens).toInt()
            val cap = 900f / maxOf(w, h)
            if (cap < 1f) { w = (w * cap).toInt(); h = (h * cap).toInt() }
            val art = render(CamState(ctx), w.coerceAtLeast(120), h.coerceAtLeast(60))
            val rv = RemoteViews(ctx.packageName, R.layout.widget)
            rv.setImageViewBitmap(R.id.widget_art, art)
            val pi = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            rv.setOnClickPendingIntent(R.id.widget_button, pi)
            rv.setOnClickPendingIntent(R.id.widget_art, pi)
            mgr.updateAppWidget(id, rv)
        }

        /** Widget artwork on a transparent background (the body colour comes from the layout). */
        fun render(st: CamState, w: Int, h: Int): Bitmap {
            val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            val u = h / 30f
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            val f = st.film
            // film window
            val win = RectF(u, 2 * u, u + 15 * u, h - 2 * u)
            p.color = 0xFF0B0B0B.toInt(); c.drawRoundRect(win.left - 0.6f * u, win.top - 0.6f * u, win.right + 0.6f * u, win.bottom + 0.6f * u, 2.4f * u, 2.4f * u, p)
            p.color = 0xFF141414.toInt(); c.drawRoundRect(win, 2 * u, 2 * u, p)
            c.save(); c.clipRect(win)
            if (f != null) Canister.draw(c, f, win.centerX(), win.centerY() + 1 * u, win.height() * 0.95f, 1.8f)
            else { p.color = 0xFF2A2A2A.toInt(); c.drawRect(win.left, win.centerY() - 0.3f * u, win.right, win.centerY() + 0.3f * u, p) }
            p.alpha = 255; p.shader = LinearGradient(win.left, win.top, win.right, win.bottom,
                intArrayOf(0x50FFFFFF, 0x00FFFFFF, 0x00FFFFFF, 0x30FFFFFF), floatArrayOf(0f, 0.3f, 0.7f, 1f), Shader.TileMode.CLAMP)
            c.drawRect(win, p); p.shader = null
            c.restore()

            // red script wordmark
            val x0 = win.right + 3 * u
            val tp = Paint(Paint.ANTI_ALIAS_FLAG)
            tp.typeface = Typeface.create("cursive", Typeface.BOLD); tp.textSize = 7.5f * u
            tp.color = 0xB0FFFFFF.toInt(); c.drawText("Conan", x0 + 0.2f * u, 8.7f * u, tp)
            tp.color = 0xFFB81F18.toInt(); c.drawText("Conan", x0, 8.5f * u, tp)

            // dot matrix with the frames left
            val m = 11f * u
            val mat = RectF(x0 + 0.6f * u, h - 2.6f * u - m, x0 + 0.6f * u + m, h - 2.6f * u)
            val grid = when {
                f == null -> DotMatrix.text("--")
                st.rewound -> DotMatrix.text("OP")
                st.remaining <= 0 -> DotMatrix.text("RW")
                else -> DotMatrix.text(st.remaining.toString())
            }
            DotMatrix.draw(c, mat, grid, p, u * 0.9f)

            // what is loaded, handwritten on a scrap of masking tape
            val hand = Typeface.create("casual", Typeface.NORMAL)
            val note = f?.fullName ?: "no film loaded"
            tp.typeface = hand; tp.textSize = 3.4f * u
            val maxW = w - (mat.right + 2.4f * u) - u
            val nw = minOf(tp.measureText(note) + 2.4f * u, maxW)
            val tl = mat.right + 2.4f * u; val tt = mat.top + 0.4f * u
            c.save(); c.rotate(-2f, tl, tt)
            p.color = 0xE6E9DDB8.toInt(); c.drawRect(tl, tt, tl + nw, tt + 5.6f * u, p)
            tp.color = 0xFF2E2A22.toInt()
            c.drawText(android.text.TextUtils.ellipsize(note, android.text.TextPaint(tp), nw - 2.4f * u, android.text.TextUtils.TruncateAt.END).toString(), tl + 1.2f * u, tt + 4f * u, tp)
            c.restore()
            tp.typeface = Typeface.DEFAULT_BOLD; tp.textSize = 2.4f * u; tp.color = 0xFF55534B.toInt()
            val sub = when {
                f == null -> "open the back to load a roll"
                st.rewound -> "rewound, open the door"
                st.remaining <= 0 -> "roll finished, rewind it"
                else -> "FRAMES LEFT"
            }
            c.drawText(sub, tl, mat.bottom - 0.6f * u, tp)
            return b
        }
    }
}
