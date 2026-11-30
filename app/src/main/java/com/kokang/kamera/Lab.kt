package com.kokang.kamera

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

/**
 * "Lab cuci film". Jepretan mentah disimpan tersembunyi di rollDir dan baru diproses
 * (diberi tampilan film) saat roll dikeluarkan dari kamera.
 */
object Lab {

    fun rawFile(ctx: Context, rollId: Long, frame: Int, date: Boolean, pad: Int = 2) =
        File(File(Rolls.dir(ctx, rollId), "raw").apply { mkdirs() }, String.format(Locale.US, "%0${pad}d_d%d.jpg", frame, if (date) 1 else 0))

    /** The film's own grain scaled by the level picked at the shelf. */
    private fun grained(film: Film, level: Int) = film.copy(grain = (film.grain * Settings.grainMul[level.coerceIn(0, 3)]).toInt())

    fun develop(ctx: Context, roll: Roll, onProgress: (Int, Int) -> Unit, onDone: (Int) -> Unit) {
        val film = grained(roll.film ?: Films.all[0], roll.grain)
        val rollId = roll.id
        val main = Handler(Looper.getMainLooper())
        Thread {
            val raws = roll.rawDir.listFiles { f -> f.extension == "jpg" }?.sortedBy { it.name } ?: emptyList()
            var ok = 0
            var held: Bitmap? = null          // first half of a diptych
            var heldName = ""
            var heldTime = 0L; var heldDate = false
            fun save(bmp: Bitmap, frame: String, time: Long, date: Boolean) {
                if (date) dateStamp(bmp, time, film.bw)
                val name = "$frame.jpg"
                val out = File(roll.printsDir, name)
                FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                export(ctx, roll, out, roll.name.replace(Regex("[^A-Za-z0-9]+"), "-").trim('-') + "_" + name)
                bmp.recycle()
                ok++
            }
            raws.forEachIndexed { i, raw ->
                main.post { onProgress(i, raws.size) }
                try {
                    val bmp = load(raw, film)
                    val w = bmp.width; val h = bmp.height
                    val px = IntArray(w * h)
                    bmp.getPixels(px, 0, w, 0, 0, w, h)
                    FilmLook.process(px, w, h, film, rollId + i)
                    bmp.setPixels(px, 0, w, 0, 0, w, h)
                    val frame = raw.name.substring(0, 2)
                    val date = raw.name.contains("_d1")
                    val h0 = held
                    if (!film.diptych) save(bmp, frame, raw.lastModified(), date)
                    else if (h0 == null) { held = bmp; heldName = frame; heldTime = raw.lastModified(); heldDate = date }
                    else if (h0.height == bmp.height) {
                        val gap = h0.height / 60
                        val both = Bitmap.createBitmap(h0.width + gap + bmp.width, h0.height, Bitmap.Config.ARGB_8888)
                        val c = Canvas(both)
                        c.drawColor(0xFF0A0A0A.toInt())
                        c.drawBitmap(h0, 0f, 0f, null); c.drawBitmap(bmp, (h0.width + gap).toFloat(), 0f, null)
                        h0.recycle(); bmp.recycle(); held = null
                        save(both, heldName, raw.lastModified(), date || heldDate)
                    } else {
                        save(h0, heldName, heldTime, heldDate); held = null
                        save(bmp, frame, raw.lastModified(), date)
                    }
                } catch (e: Throwable) {
                    e.printStackTrace()
                }
                raw.delete()
            }
            held?.let { try { save(it, heldName, heldTime, heldDate) } catch (e: Throwable) { e.printStackTrace() } }
            roll.developed = true; roll.save()
            main.post { onDone(ok) }
        }.start()
    }

    /**
     * Instant film: one frame is developed right after it is taken and framed in a white card.
     * Calls back on the main thread with the finished print (or null on failure).
     */
    fun developInstant(ctx: Context, rollId: Long, raw: File, film0: Film, grain: Int, onDone: (File?) -> Unit) {
        val film = grained(film0, grain)
        val main = Handler(Looper.getMainLooper())
        Thread {
            var out: File? = null
            try {
                val bmp = load(raw, film)
                val w = bmp.width; val h = bmp.height
                val px = IntArray(w * h)
                bmp.getPixels(px, 0, w, 0, 0, w, h)
                FilmLook.process(px, w, h, film, rollId + raw.name.hashCode())
                bmp.setPixels(px, 0, w, 0, 0, w, h)
                if (raw.name.contains("_d1")) dateStamp(bmp, raw.lastModified(), false)
                val card = instantCard(bmp, film)
                bmp.recycle()
                val f: File
                synchronized(instantLock) {
                    // the pack shows up on the shelf with its first print and grows with every shot
                    var roll = Roll(Rolls.dir(ctx, rollId))
                    if (!roll.hasMeta) roll = Rolls.create(ctx, rollId, film0, 0, grain) else roll.load()
                    f = File(roll.printsDir, raw.name.substringBefore('_') + ".jpg")
                    FileOutputStream(f).use { card.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                    card.recycle()
                    export(ctx, roll, f, "Instant_${rollId}_${f.name}")
                    roll.shots = roll.prints().size; roll.developed = true; roll.save()
                }
                raw.delete()
                out = f
            } catch (e: Throwable) { e.printStackTrace() }
            main.post { onDone(out) }
        }.start()
    }

    /** White instant-film card around the image; the thick strip sits below the image in the card's natural orientation. */
    fun instantCard(img: Bitmap, film: Film): Bitmap {
        val wide = film.id == "instawide"
        val natural = if (wide) img.width >= img.height else img.height >= img.width
        val src = if (natural) img else Bitmap.createBitmap(img, 0, 0, img.width, img.height, Matrix().apply { postRotate(90f) }, true)
        // millimetres: image width, side margin, top margin, bottom strip
        val imgW = if (wide) 99f else 46f
        val side = if (wide) 4.5f else 4f
        val top = 6.5f; val bottom = 17.5f
        val k = src.width / imgW
        val cw = (src.width + 2 * side * k).toInt(); val ch = (src.height + (top + bottom) * k).toInt()
        val card = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888)
        val c = Canvas(card)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = android.graphics.LinearGradient(0f, 0f, cw.toFloat(), ch.toFloat(), 0xFFF8F6F0.toInt(), 0xFFEDEAE2.toInt(), android.graphics.Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, cw.toFloat(), ch.toFloat(), p)
        p.shader = null
        c.drawBitmap(src, side * k, top * k, null)
        // the image sits a hair below the paper surface
        p.style = Paint.Style.STROKE; p.strokeWidth = k * 0.25f; p.color = 0x22000000
        c.drawRect(side * k, top * k, side * k + src.width, top * k + src.height, p)
        if (src !== img) src.recycle()
        if (natural) return card
        val r = Bitmap.createBitmap(card, 0, 0, cw, ch, Matrix().apply { postRotate(-90f) }, true)
        card.recycle()
        return r
    }

    /** Decode, rotate per EXIF, crop to the film's frame ratio. */
    private fun load(f: File, film: Film): Bitmap {
        val LONG_SIDE = if (film.ratio > 2.4f) 3000 else if (film.diptych || film.instant) 1500 else 2000
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        var s = 1
        while (max(o.outWidth, o.outHeight) / (s * 2) >= LONG_SIDE) s *= 2
        val src = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply {
            inSampleSize = s; inMutable = false
        }) ?: throw IllegalStateException("gagal decode ${f.name}")
        val deg = when (ExifInterface(f.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        // crop in sensor orientation; rotating afterwards swaps the sides for us
        val want = if (src.width >= src.height) film.ratio else 1f / film.ratio
        var cw = src.width; var ch = src.height
        if (cw.toFloat() / ch > want) cw = (ch * want).toInt() else ch = (cw / want).toInt()
        val scale = LONG_SIDE.toFloat() / max(cw, ch)
        val m = Matrix()
        if (scale < 1f) m.postScale(scale, scale)
        m.postRotate(deg)
        val out = Bitmap.createBitmap(src, (src.width - cw) / 2, (src.height - ch) / 2, cw, ch, m, true)
        val res = if (out.isMutable) out else out.copy(Bitmap.Config.ARGB_8888, true)
        if (res !== src) src.recycle()
        if (res !== out) out.recycle()
        return res
    }

    private fun dateStamp(b: Bitmap, time: Long, bw: Boolean) {
        val c = Canvas(b)
        val s = max(b.width, b.height) * 0.028f
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = s
            textAlign = Paint.Align.RIGHT
            color = if (bw) 0xFFF2F2F2.toInt() else 0xFFFF9A2E.toInt()
            setShadowLayer(s * 0.35f, 0f, 0f, if (bw) 0xAAFFFFFF.toInt() else 0xCCFF5A00.toInt())
        }
        val txt = SimpleDateFormat("''yy MM dd", Locale.US).format(Date(time))
        c.drawText(txt, b.width - s * 1.6f, b.height - s * 1.4f, p)
    }

    private val instantLock = Any()

    private fun export(ctx: Context, roll: Roll, f: File, name: String) {
        val display = "Conan35_$name"
        var uri: android.net.Uri? = null
        // chosen folder first; if it vanished or lost permission, fall back to Pictures/Conan35
        Settings.saveTree?.let { tree ->
            try {
                val parent = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, android.provider.DocumentsContract.getTreeDocumentId(tree))
                uri = android.provider.DocumentsContract.createDocument(ctx.contentResolver, parent, "image/jpeg", display)
            } catch (_: Exception) { uri = null }
        }
        if (uri == null) {
            val cv = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, display)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Conan35")
            }
            uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv)
        }
        val u = uri ?: return
        try {
            ctx.contentResolver.openOutputStream(u)?.use { os -> f.inputStream().use { it.copyTo(os) } }
            File(roll.dir, "exported.txt").appendText(u.toString() + "\n")
        } catch (_: Exception) {}
    }
}
