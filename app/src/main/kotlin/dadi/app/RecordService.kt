package dadi.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager

/** Keeps the phone listening with the screen off, and says in the bar that it is. */
class RecordService : Service() {
    private var awake: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, id: Int): Int {
        val words = Store.words(this)
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL, words.recording, NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        val note = Notification.Builder(this, CHANNEL).setContentTitle(words.recording).setContentText(words.touchToSee)
            .setSmallIcon(icon())
            .setContentIntent(open).setOngoing(true).build()
        val ok = runCatching {
            if (Build.VERSION.SDK_INT >= 30) startForeground(1, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE) else startForeground(1, note)
        }.isSuccess
        if (!ok) stopSelf()
        else if (awake == null) awake = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "dadi:record").apply { acquire(6 * 3600_000L) }
        return START_NOT_STICKY
    }

    // Looked up by name, so that the build without Android's tools can compile this file too.
    private fun icon() = resources.getIdentifier("note", "drawable", packageName).takeIf { it != 0 } ?: android.R.drawable.ic_btn_speak_now

    override fun onDestroy() {
        awake?.takeIf { it.isHeld }?.release()
        awake = null
    }

    companion object {
        private const val CHANNEL = "recording"
        fun start(c: Context) { c.startForegroundService(Intent(c, RecordService::class.java)) }
        fun stop(c: Context) { c.stopService(Intent(c, RecordService::class.java)) }

        /** A line that stays in the bar until it is touched: for a story that ended while nobody was looking. */
        fun say(c: Context, text: String) {
            val manager = c.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(CHANNEL, Store.words(c).recording, NotificationManager.IMPORTANCE_LOW))
            val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
            val icon = c.resources.getIdentifier("note", "drawable", c.packageName).takeIf { it != 0 } ?: android.R.drawable.ic_btn_speak_now
            manager.notify(2, Notification.Builder(c, CHANNEL).setContentText(text).setStyle(Notification.BigTextStyle().bigText(text))
                .setSmallIcon(icon).setContentIntent(open).setAutoCancel(true).build())
        }
    }
}
