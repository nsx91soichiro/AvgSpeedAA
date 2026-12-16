package si.avg.speed

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.LocationListener
import android.location.LocationManager
import android.os.IBinder
import android.os.Looper
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

class TrackerService : Service() {

    private lateinit var lm: LocationManager
    private val listener = LocationListener { TrackerState.onLocation(it) }

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("MissingPermission")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("avg", "Merjenje hitrosti", NotificationManager.IMPORTANCE_LOW)
        )
        val n: Notification = Notification.Builder(this, "avg")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Merim povprečno hitrost")
            .setOngoing(true)
            .build()
        ServiceCompat.startForeground(this, 1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)

        lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        try {
            lm.removeUpdates(listener)
            lm.requestLocationUpdates(
                LocationManager.GPS_PROVIDER, 1000L, 0f, listener, Looper.getMainLooper()
            )
        } catch (e: SecurityException) {
            stopSelf()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        if (::lm.isInitialized) lm.removeUpdates(listener)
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

        fun reset(ctx: Context) {
            stop(ctx)
            TrackerState.reset()
        }
    }
}
