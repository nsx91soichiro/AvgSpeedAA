package si.avg.speed

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

/**
 * Storitev ostane živa tudi, ko meritev stoji ("pripravljen" način). GPS teče samo med merjenjem.
 * Ker je storitev že živa, START/STOP/RESET z widgeta delujejo tudi iz ozadja / na zaklenjenem telefonu.
 */
class TrackerService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastRunning: Boolean? = null

    private val tick = object : Runnable {
        override fun run() {
            val r = TrackerState.isRunning()
            if (r) SpeedWidget.updateAll(this@TrackerService)
            if (lastRunning != r) {
                lastRunning = r
                getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification(r))
                if (!r) SpeedWidget.updateAll(this@TrackerService)
            }
            handler.postDelayed(this, 1000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Settings.init(this)
        if (intent?.action == ACTION_EXIT) {
            TrackerState.stop()
            stopSelf()
            return START_NOT_STICKY
        }
        if (!hasPerm(this)) {
            failStart()
            return START_NOT_STICKY
        }
        try {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, Tr.t("title"), NotificationManager.IMPORTANCE_LOW)
            )
            ServiceCompat.startForeground(
                this, NOTIF_ID, buildNotification(TrackerState.isRunning()),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } catch (e: Exception) {
            // Android je zavrnil zagon lokacijske storitve (npr. iz ozadja)
            failStart()
            return START_NOT_STICKY
        }
        alive = true
        lastRunning = TrackerState.isRunning()
        if (TrackerState.isRunning()) LocationFeed.acquire(this, "service")
        SpeedWidget.updateAll(this)
        handler.removeCallbacks(tick)
        handler.post(tick)
        return START_NOT_STICKY
    }

    private fun buildNotification(running: Boolean): Notification {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(this, 10, Intent(this, MainActivity::class.java), flags)
        val exitPi = PendingIntent.getService(
            this, 11, Intent(this, TrackerService::class.java).setAction(ACTION_EXIT), flags
        )
        val action = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel),
            Tr.t("exit"), exitPi
        ).build()
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle(Tr.t("title"))
            .setContentText(Tr.t(if (running) "notif" else "ready"))
            .setContentIntent(open)
            .addAction(action)
            .setOngoing(true)
            .build()
    }

    private fun failStart() {
        TrackerState.stop()
        LocationFeed.release("service")
        SpeedWidget.updateAll(this)
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        alive = false
        TrackerState.stop()
        LocationFeed.release("service")
        SpeedWidget.updateAll(this)
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "avg"
        private const val NOTIF_ID = 1
        private const val ACTION_EXIT = "si.avg.speed.EXIT"

        /** Ali storitev trenutno teče (pripravljena ali meri). */
        @Volatile
        var alive: Boolean = false

        private fun hasPerm(ctx: Context) =
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED

        private fun launch(ctx: Context): Boolean = try {
            ContextCompat.startForegroundService(ctx, Intent(ctx, TrackerService::class.java))
            true
        } catch (e: Exception) {
            false
        }

        /** Pokliči, ko je aplikacija na zaslonu: zažene "pripravljen" način. */
        fun arm(ctx: Context) {
            if (alive || !Settings.bgControl || !hasPerm(ctx)) return
            launch(ctx)
        }

        /** Po spremembi nastavitve "upravljanje v ozadju". */
        fun applyBg(ctx: Context) {
            if (Settings.bgControl) arm(ctx)
            else if (!TrackerState.isRunning()) ctx.stopService(Intent(ctx, TrackerService::class.java))
        }

        fun start(ctx: Context) {
            TrackerState.start()
            if (alive) {
                LocationFeed.acquire(ctx, "service")
            } else if (!hasPerm(ctx) || !launch(ctx)) {
                TrackerState.stop()
            }
            SpeedWidget.updateAll(ctx)
        }

        fun stop(ctx: Context) {
            TrackerState.stop()
            LocationFeed.release("service")
            if (!Settings.bgControl) ctx.stopService(Intent(ctx, TrackerService::class.java))
            SpeedWidget.updateAll(ctx)
        }

        /** Če teče, ponastavi in nadaljuje; če stoji, samo ponastavi. */
        fun reset(ctx: Context) {
            TrackerState.reset()
            SpeedWidget.updateAll(ctx)
        }
    }
}
