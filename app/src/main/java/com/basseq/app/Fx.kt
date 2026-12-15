package com.basseq.app

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sqrt

/** Efek untuk satu audio session (0 = global mix). */
class Fx(private val session: Int) {
    private var dp: DynamicsProcessing? = null
    private var eq: Equalizer? = null
    private var bb: BassBoost? = null

    // batas atas tiap band untuk DynamicsProcessing
    private val cut = FloatArray(Prefs.FREQS.size) { i ->
        if (i < Prefs.FREQS.size - 1) sqrt(Prefs.FREQS[i] * Prefs.FREQS[i + 1]) else 20000f
    }

    init {
        try {
            val cfg = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2, true, Prefs.FREQS.size, false, 0, false, 0, false
            ).build()
            dp = DynamicsProcessing(0, session, cfg)
        } catch (e: Throwable) {
            dp = null
        }
        if (dp == null) {
            try { eq = Equalizer(0, session) } catch (e: Throwable) { eq = null }
        }
        try { bb = BassBoost(0, session) } catch (e: Throwable) { bb = null }
    }

    val ok: Boolean get() = dp != null || eq != null || bb != null

    fun apply() {
        val on = Prefs.enabled
        val g = Prefs.gains

        dp?.let { d ->
            try {
                for (i in g.indices) {
                    d.setPreEqBandAllChannelsTo(i, DynamicsProcessing.EqBand(true, cut[i], g[i]))
                }
                // sedikit headroom supaya tidak pecah saat boost besar
                d.setInputGainAllChannelsTo(-0.5f * (g.maxOrNull() ?: 0f).coerceAtLeast(0f))
                d.setEnabled(on)
            } catch (e: Throwable) { }
        }

        eq?.let { e ->
            try {
                val range = e.bandLevelRange
                for (b in 0 until e.numberOfBands) {
                    val hz = e.getCenterFreq(b.toShort()) / 1000f
                    var best = 0
                    var bestDist = Float.MAX_VALUE
                    for (i in Prefs.FREQS.indices) {
                        val dist = abs(ln(hz / Prefs.FREQS[i]))
                        if (dist < bestDist) { bestDist = dist; best = i }
                    }
                    val lvl = (g[best] * 100).toInt().coerceIn(range[0].toInt(), range[1].toInt())
                    e.setBandLevel(b.toShort(), lvl.toShort())
                }
                e.setEnabled(on)
            } catch (ex: Throwable) { }
        }

        bb?.let { b ->
            try {
                if (b.strengthSupported) b.setStrength(Prefs.bass.toShort())
                b.setEnabled(on && Prefs.bass > 0)
            } catch (e: Throwable) { }
        }
    }

    fun release() {
        try { dp?.release() } catch (e: Throwable) { }
        try { eq?.release() } catch (e: Throwable) { }
        try { bb?.release() } catch (e: Throwable) { }
        dp = null; eq = null; bb = null
    }
}
