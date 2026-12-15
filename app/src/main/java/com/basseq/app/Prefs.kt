package com.basseq.app

import android.content.Context

object Prefs {
    // 10 band, per oktaf, 40 Hz sampai 16 kHz
    val FREQS = floatArrayOf(40f, 80f, 160f, 315f, 630f, 1250f, 2500f, 5000f, 10000f, 16000f)
    const val MAX_DB = 12

    @Volatile var enabled = false
    @Volatile var global = true     // true = session 0 (semua aplikasi), false = per session dari pemutar
    @Volatile var bass = 0          // 0..1000
    val gains = FloatArray(FREQS.size)

    fun load(c: Context) {
        val p = c.getSharedPreferences("eq", Context.MODE_PRIVATE)
        enabled = p.getBoolean("enabled", false)
        global = p.getBoolean("global", true)
        bass = p.getInt("bass", 0)
        val parts = p.getString("gains", null)?.split(",")
        for (i in gains.indices) gains[i] = parts?.getOrNull(i)?.toFloatOrNull() ?: 0f
    }

    fun save(c: Context) {
        c.getSharedPreferences("eq", Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", enabled)
            .putBoolean("global", global)
            .putInt("bass", bass)
            .putString("gains", gains.joinToString(","))
            .apply()
    }
}
