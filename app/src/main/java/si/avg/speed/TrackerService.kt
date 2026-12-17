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
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

class TrackerService : Service() {

    private val handler = Handler(Looper.getMainLooper())

    // dokler merjenje teče, osvežuje widget na namizju vsako sekundo
    private val widgetTick = object : Runnable {
        override fun run() {
            SpeedWidget.updateAll(this@TrackerService)
            handler.postDelayed(this, 1000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Settings.init(this)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            failStart()
            return START_NOT_STICKY
        }
        try {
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
        } catch (e: Exception) {
            // Android je zavrnil zagon lokacijske storitve (npr. iz ozadja)
            failStart()
            return START_NOT_STICKY
        }
        LocationFeed.acquire(this, "service")
        handler.removeCallbacks(widgetTick)
        handler.post(widgetTick)
        return START_NOT_STICKY
    }

    private fun failStart() {
        TrackerState.stop()
        SpeedWidget.updateAll(this)
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacks(widgetTick)
        LocationFeed.release("service")
        SpeedWidget.updateAll(this)
        super.onDestroy()
    }

    companion object {
        fun start(ctx: Context) {
            TrackerState.start()
            try {
                ContextCompat.startForegroundService(ctx, Intent(ctx, TrackerService::class.java))
            } catch (e: Exception) {
                TrackerState.stop()
            }
            SpeedWidget.updateAll(ctx)
        }

        fun stop(ctx: Context) {
            TrackerState.stop()
            ctx.stopService(Intent(ctx, TrackerService::class.java))
            SpeedWidget.updateAll(ctx)
        }

        /** Če teče, ponastavi in nadaljuje; če stoji, samo ponastavi. */
        fun reset(ctx: Context) {
            TrackerState.reset()
            SpeedWidget.updateAll(ctx)
        }
    }
}
