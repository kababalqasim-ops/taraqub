package com.example.background

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.example.MainActivity
import com.example.R
import com.example.ui.state.LiveSessionViewModel

/** Process-owned session: independent from a particular activity, always scoped to the Auth UID. */
object LiveSessionHolder {
    private var uid: String? = null
    private var store: ViewModelStoreOwner? = null
    private var session: LiveSessionViewModel? = null
    fun owner(account: String): ViewModelStoreOwner {
        reconcile(account)
        if (store == null) {
            uid = account
            store = object : ViewModelStoreOwner { override val viewModelStore = ViewModelStore() }
        }
        return requireNotNull(store)
    }
    fun attach(account: String, value: LiveSessionViewModel) {
        if (uid == account) session = value
    }
    fun reconcile(account: String?) {
        if (uid != account) {
            val old = store
            store = null; session = null; uid = null
            old?.viewModelStore?.clear()
        }
    }
    fun stopConnection() { session?.stopLiveFromNotification() }
}

/** Explicit user-started, visible, long-running live competition session.
 * Never restarted silently after process death; no pretend recovery of missing comments.
 */
class LiveConnectionService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            LiveSessionHolder.stopConnection()
            stopSelf()
            return START_NOT_STICKY
        }
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, "اتصال ترقّب بالبث", NotificationManager.IMPORTANCE_LOW))
        }
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, Intent(this, LiveConnectionService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL) else Notification.Builder(this)
        val notification = builder.setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("ترقّب — جلسة البث")
            .setContentText("الاتصال أو إعادة الاتصال مستمران أثناء عملك")
            .setOngoing(true).setContentIntent(open)
            .addAction(Notification.Action.Builder(R.drawable.ic_launcher_foreground, "إيقاف الاتصال", stop).build()).build()
        try {
            if (Build.VERSION.SDK_INT >= 34) startForeground(ID, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            else startForeground(ID, notification)
        } catch (_: Exception) {
            LiveSessionHolder.stopConnection()
            stopSelf()
        }
        return START_NOT_STICKY
    }
    override fun onTaskRemoved(rootIntent: Intent?) {
        LiveSessionHolder.stopConnection()
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }
    companion object {
        private const val CHANNEL = "live_connection"
        private const val ID = 503
        private const val ACTION_STOP = "com.example.STOP_LIVE"
        fun start(context: Context): Boolean = runCatching {
            val intent = Intent(context, LiveConnectionService::class.java)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent) else context.startService(intent)
        }.isSuccess
        fun stop(context: Context) { context.stopService(Intent(context, LiveConnectionService::class.java)) }
    }
}
