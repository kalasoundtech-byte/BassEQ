package com.basseq.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {

    private val bars = ArrayList<SeekBar>()
    private var building = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.load(this)
        if (Build.VERSION.SDK_INT >= 33) {
            try { requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1) } catch (e: Throwable) { }
        }

        val dp = resources.displayMetrics.density
        val pad = (32 * dp).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        root.addView(text("BassEQ", 30f))
        root.addView(text("by A.Ginting", 16f))

        root.addView(Switch(this).apply {
            text = "Aktif"; textSize = 22f; setTextColor(Color.WHITE)
            isChecked = Prefs.enabled
            setOnCheckedChangeListener { _, c ->
                Prefs.enabled = c
                push(rebuild = false)
            }
        })

        root.addView(Switch(this).apply {
            text = "Mode global (session 0, semua aplikasi)"; textSize = 18f; setTextColor(Color.WHITE)
            isChecked = Prefs.global
            setOnCheckedChangeListener { _, c ->
                Prefs.global = c
                push(rebuild = true)
            }
        })

        val bassLabel = text("", 20f)
        root.addView(bassLabel)
        fun bassText() { bassLabel.text = "Bass Boost: ${Prefs.bass / 10}%" }
        bassText()
        root.addView(bar(10, Prefs.bass / 100) { p ->
            Prefs.bass = p * 100
            bassText()
            push(rebuild = false)
        })

        for (i in Prefs.FREQS.indices) {
            val label = text("", 20f)
            root.addView(label)
            fun t() {
                val g = Prefs.gains[i].toInt()
                label.text = "${fmt(Prefs.FREQS[i])}   ${if (g > 0) "+" else ""}$g dB"
            }
            t()
            val b = bar(Prefs.MAX_DB * 2, Prefs.gains[i].toInt() + Prefs.MAX_DB) { p ->
                Prefs.gains[i] = (p - Prefs.MAX_DB).toFloat()
                t()
                push(rebuild = false)
            }
            bars.add(b)
            root.addView(b)
        }

        root.addView(Button(this).apply {
            text = "Preset Bass"
            setOnClickListener {
                val preset = floatArrayOf(8f, 6f, 3f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
                for (i in bars.indices) bars[i].progress = preset[i].toInt() + Prefs.MAX_DB
            }
        })
        root.addView(Button(this).apply {
            text = "Reset"
            setOnClickListener { for (b in bars) b.progress = Prefs.MAX_DB }
        })

        setContentView(ScrollView(this).apply {
            setBackgroundColor(0xFF111111.toInt())
            addView(root)
        })
        building = false
    }

    private fun push(rebuild: Boolean) {
        if (building) return
        Prefs.save(this)
        if (Prefs.enabled) {
            startForegroundService(Intent(this, EqService::class.java))
            val s = EqService.instance
            if (rebuild) s?.rebuild()
            s?.applyAll()
        } else {
            EqService.instance?.applyAll()
            stopService(Intent(this, EqService::class.java))
        }
    }

    private fun fmt(f: Float): String =
        if (f >= 1000f) (f / 1000f).toString().removeSuffix(".0") + " kHz" else f.toInt().toString() + " Hz"

    private fun text(s: String, size: Float) = TextView(this).apply {
        text = s; textSize = size; setTextColor(Color.WHITE)
        setPadding(0, (12 * resources.displayMetrics.density).toInt(), 0, 0)
    }

    private fun bar(max: Int, prog: Int, onChange: (Int) -> Unit) = SeekBar(this).apply {
        this.max = max
        progress = prog
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) { onChange(p) }
            override fun onStartTrackingTouch(s: SeekBar) {}
            override fun onStopTrackingTouch(s: SeekBar) {}
        })
    }
}
