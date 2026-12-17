package si.avg.speed

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

class TrackerService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Settings.init(this)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            TrackerState.stop()
            stopSelf()
            return START_NOT_STICKY
        }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("avg", Tr.t("title"), NotificationManager.IMPORTANCE_LOW)
        )
        val n: Notification = Notification.Builder(this, "avg")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle(Tr.t("notif"))
            .setOngoing(true)
            .build()
        ServiceCompat.startForeground(this, 1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        LocationFeed.acquire(this, "service")
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        LocationFeed.release("service")
        super.onDestroy()
    }

    companion object {
        fun start(ctx: Context) {
            TrackerState.start()
            ContextCompat.startForegroundService(ctx, Intent(ctx, TrackerService::class.java))
        }

        fun stop(ctx: Context) {
            TrackerState.stop()
            ctx.stopService(Intent(ctx, TrackerService::class.java))
        }

        /** Če teče, ponastavi in nadaljuje; če stoji, samo ponastavi. */
        fun reset(@Suppress("UNUSED_PARAMETER") ctx: Context) {
            TrackerState.reset()
        }
    }
}
