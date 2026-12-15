package com.basseq.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.audiofx.AudioEffect
import android.os.Build
import android.os.IBinder

class EqService : Service() {

    companion object {
        @Volatile var instance: EqService? = null
        private const val CH = "basseq"
    }

    private val fx = HashMap<Int, Fx>()

    private val sessionReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (Prefs.global) return
            val s = i.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1)
            if (s <= 0) return
            if (i.action == AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION) {
                attach(s)
            } else {
                fx.remove(s)?.release()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        Prefs.load(this)
        startFg()
        val f = IntentFilter().apply {
            addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
            addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(sessionReceiver, f, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(sessionReceiver, f)
        }
        rebuild()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        try { unregisterReceiver(sessionReceiver) } catch (e: Throwable) { }
        fx.values.forEach { it.release() }
        fx.clear()
        instance = null
        super.onDestroy()
    }

    /** Dipanggil saat mode global berubah. */
    fun rebuild() {
        fx.values.forEach { it.release() }
        fx.clear()
        if (Prefs.global) attach(0)
    }

    fun applyAll() {
        fx.values.forEach { it.apply() }
    }

    private fun attach(s: Int) {
        if (fx.containsKey(s)) return
        val f = Fx(s)
        if (f.ok) {
            fx[s] = f
            f.apply()
        } else {
            f.release()
        }
    }

    private fun startFg() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH, "BassEQ", NotificationManager.IMPORTANCE_LOW)
        )
        val n = Notification.Builder(this, CH)
            .setContentTitle("BassEQ aktif")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(1, n)
        }
    }
}
