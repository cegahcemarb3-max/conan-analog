package com.kokang.kamera

import android.content.Context

/** Keadaan kamera yang bertahan walau aplikasi ditutup: roll terpasang tetap terpasang. */
class CamState(ctx: Context) {
    private val p = ctx.getSharedPreferences("cam", Context.MODE_PRIVATE)

    /** Instant mode swaps in a second back with its own pack; the 35mm roll waits where it was. */
    var instantMode: Boolean = p.getBoolean("instantMode", false)
    var filmId: String? = null
    var frames: Int = 0              // jumlah frame yang sudah dijepret
    var cocked: Boolean = false
    var rewinding: Boolean = false
    var rewound: Boolean = false
    var rollId: Long = 0L
    var grain: Int = 1               // grain level of the loaded roll (see Settings.grainMul)
    var flash: Boolean = p.getBoolean("flash", false)
    var date: Boolean = p.getBoolean("date", true)

    // sementara (tidak disimpan)
    var windProgress = 0f       // 0..1
    var rewindShown = -1f       // angka counter selama rewind
    var crankAngle = 0f
    var focused = false
    var slow = false            // shutter slower than 1/30 s
    var batteryLow = false

    init { read() }

    private fun k(s: String) = if (instantMode) "i_$s" else s

    private fun read() {
        filmId = p.getString(k("film"), null); frames = p.getInt(k("frames"), 0)
        cocked = p.getBoolean(k("cocked"), false); rewinding = p.getBoolean(k("rewinding"), false)
        rewound = p.getBoolean(k("rewound"), false); rollId = p.getLong(k("roll"), 0L)
        grain = p.getInt(k("grain"), 2)
        // instant packs have no frame limit and nothing to rewind
        if (Films.byId(filmId)?.instant == true) { rewound = false; rewinding = false }
    }

    /** Park the current back and bring in the other one. */
    fun switchMode() {
        save()
        instantMode = !instantMode
        windProgress = 0f; rewindShown = -1f; crankAngle = 0f
        read()
        save()
    }

    val film: Film? get() = Films.byId(filmId)
    val remaining: Int get() = (film?.frames ?: 0) - frames

    fun load(f: Film) {
        filmId = f.id; frames = 0; cocked = false; rewinding = false; rewound = false
        rollId = System.currentTimeMillis(); windProgress = 0f; rewindShown = -1f
        save()
    }

    fun eject() {
        filmId = null; frames = 0; cocked = false; rewinding = false; rewound = false
        windProgress = 0f; rewindShown = -1f
        save()
    }

    fun save() {
        p.edit().putString(k("film"), filmId).putInt(k("frames"), frames).putBoolean(k("cocked"), cocked)
            .putBoolean(k("rewinding"), rewinding).putBoolean(k("rewound"), rewound).putLong(k("roll"), rollId).putInt(k("grain"), grain)
            .putBoolean("flash", flash).putBoolean("date", date).putBoolean("instantMode", instantMode).apply()
    }
}
