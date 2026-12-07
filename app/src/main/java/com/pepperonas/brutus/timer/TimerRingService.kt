package com.pepperonas.brutus.timer

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import com.pepperonas.brutus.BrutusApplication
import com.pepperonas.brutus.R
import com.pepperonas.brutus.util.SoundPreviewPlayer
import com.pepperonas.brutus.util.TimerSoundStore

/**
 * Rings the finished timer until "Stop" — in the app, on the notification or with a volume key
 * while the app is open — like a kitchen timer, not like a Brutus alarm: the chosen gentle tone,
 * no volume lock, no challenge. Nobody there: it goes quiet after [RING_LIMIT_MS].
 */
class TimerRingService : Service() {

    private var player: SoundPreviewPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val handler = Handler(Looper.getMainLooper())
    private val giveUp = Runnable { TimerController.silenced(applicationContext) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val stop = PendingIntent.getBroadcast(
            this, 0x71000001,
            Intent(this, TimerReceiver::class.java).setAction(TimerReceiver.ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(this, BrutusApplication.CHANNEL_ALARM)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(getString(R.string.notification_timer_done))
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(TimerController.openApp(this))
            .addAction(Notification.Action.Builder(null, getString(R.string.timer_stop), stop).build())
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(TimerController.NOTIFICATION_ID + 1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(TimerController.NOTIFICATION_ID + 1, notification)
        }
        if (player == null) {
            wakeLock = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "brutus:timer")
                .apply { acquire(RING_LIMIT_MS + 60_000L) }
            player = SoundPreviewPlayer(this).also { it.play(TimerSoundStore.get(this)) }
            handler.postDelayed(giveUp, RING_LIMIT_MS)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(giveUp)
        player?.stop()
        player = null
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        super.onDestroy()
    }

    companion object {
        /** How long an unanswered finish tone rings before it gives up. */
        const val RING_LIMIT_MS = 10 * 60 * 1000L
    }
}
