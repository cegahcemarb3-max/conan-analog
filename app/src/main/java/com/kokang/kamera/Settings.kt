package com.kokang.kamera

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.provider.DocumentsContract

/**
 * User options, kept apart from the camera state so they survive a roll change.
 * Safe to read before [init] (views in tests): defaults apply.
 */
object Settings {
    private var p: SharedPreferences? = null

    fun init(ctx: Context) { if (p == null) p = ctx.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE) }

    /** On: the door stays locked until the roll is finished and rewound. */
    var realisticRoll: Boolean
        get() = p?.getBoolean("realistic", true) ?: true
        set(v) { p?.edit()?.putBoolean("realistic", v)?.apply() }

    /** On: factory-fresh camera, with no scuffs, scratches or torn stickers. */
    var newCamera: Boolean
        get() = p?.getBoolean("newCamera", false) ?: false
        set(v) { p?.edit()?.putBoolean("newCamera", v)?.apply() }

    /** Grain level picked at the film shelf: 0 none, 1 low (default), 2 medium, 3 high. */
    var grain: Int
        get() = p?.getInt("grain", 1) ?: 1
        set(v) { p?.edit()?.putInt("grain", v.coerceIn(0, 3))?.apply() }

    val grainMul = floatArrayOf(0f, 0.45f, 1f, 1.7f)
    val grainName = arrayOf("NONE", "LOW", "MED", "HIGH")

    var introSeen: Boolean
        get() = p?.getBoolean("introSeen", false) ?: false
        set(v) { p?.edit()?.putBoolean("introSeen", v)?.apply() }

    /** Folder picked with the system folder picker, or null for Pictures/Conan35. */
    var saveTree: Uri?
        get() = p?.getString("saveTree", null)?.let { Uri.parse(it) }
        set(v) { p?.edit()?.putString("saveTree", v?.toString())?.apply() }

    /** Short readable name of the chosen folder, e.g. "DCIM/Conan". */
    fun saveLabel(): String {
        val t = saveTree ?: return "Pictures/Conan35 (default)"
        return try {
            val id = DocumentsContract.getTreeDocumentId(t)
            val path = id.substringAfter(':', id)
            val vol = id.substringBefore(':', "")
            val shown = if (path.isEmpty()) "(root)" else path
            if (vol.isNotEmpty() && vol != "primary" && vol != "home") "$vol: $shown" else shown
        } catch (_: Exception) { t.lastPathSegment ?: "custom folder" }
    }
}
