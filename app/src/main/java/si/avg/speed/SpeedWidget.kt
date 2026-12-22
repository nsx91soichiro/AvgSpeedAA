package si.avg.speed

import android.Manifest
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.core.content.ContextCompat

class SpeedWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        Settings.init(context)
        mgr.updateAppWidget(ids, build(context))
    }

    override fun onReceive(context: Context, intent: Intent) {
        Settings.init(context)
        when (intent.action) {
            ACTION_TOGGLE -> {
                if (TrackerState.isRunning()) TrackerService.stop(context)
                else if (hasPermission(context)) TrackerService.start(context)
            }
            ACTION_RESET -> {
                // gumb za 0,7 s utripne oranžno, da vidiš, da je bil pritisnjen
                flashUntil = SystemClock.elapsedRealtime() + FLASH_MS
                val pending = goAsync()
                TrackerService.reset(context)
                Handler(Looper.getMainLooper()).postDelayed({
                    updateAll(context)
                    pending.finish()
                }, FLASH_MS + 50)
            }
        }
        super.onReceive(context, intent)
    }

    companion object {
        const val ACTION_TOGGLE = "si.avg.speed.WIDGET_TOGGLE"
        const val ACTION_RESET = "si.avg.speed.WIDGET_RESET"
        private const val FLASH_MS = 700L

        @Volatile
        private var flashUntil = 0L

        private fun hasPermission(ctx: Context) =
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED

        /** Osveži vse widgete na namizju (kliče se iz storitve, aplikacije in gumbov). */
        fun updateAll(ctx: Context) {
            val app = ctx.applicationContext
            Settings.init(app)
            val mgr = AppWidgetManager.getInstance(app)
            val ids = mgr.getAppWidgetIds(ComponentName(app, SpeedWidget::class.java))
            if (ids.isEmpty()) return
            mgr.updateAppWidget(ids, build(app))
        }

        private fun isDark(ctx: Context): Boolean = when (Settings.theme) {
            "dark" -> true
            "light" -> false
            else -> (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }

        private fun broadcast(ctx: Context, action: String, req: Int): PendingIntent {
            val i = Intent(ctx, SpeedWidget::class.java).setAction(action)
            return PendingIntent.getBroadcast(
                ctx, req, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun openApp(ctx: Context, autostart: Boolean = false): PendingIntent {
            val i = Intent(ctx, MainActivity::class.java)
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (autostart) i.putExtra("autostart", true)
            return PendingIntent.getActivity(
                ctx, if (autostart) 3 else 0, i,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun build(ctx: Context): RemoteViews {
            val s = TrackerState.snapshot()
            val dark = isDark(ctx)
            val text = Color.parseColor(if (dark) "#EEF2F6" else "#111820")
            val sub = Color.parseColor(if (dark) "#8B98A5" else "#5F6B77")

            val rv = RemoteViews(ctx.packageName, R.layout.widget_speed)
            rv.setInt(
                R.id.w_root, "setBackgroundResource",
                if (dark) R.drawable.widget_bg_dark else R.drawable.widget_bg_light
            )

            rv.setTextViewText(R.id.w_cur_label, Tr.t("current"))
            rv.setTextColor(R.id.w_cur_label, sub)
            rv.setTextViewText(R.id.w_cur, "${Fmt.speedInt(s.currentKmh)} ${Fmt.speedUnit()}")
            rv.setTextColor(R.id.w_cur, text)

            rv.setTextViewText(R.id.w_avg_label, Tr.t("average"))
            rv.setTextColor(R.id.w_avg_label, sub)
            rv.setTextViewText(R.id.w_avg, "${Fmt.speed1(s.avgKmh)} ${Fmt.speedUnit()}")
            rv.setTextColor(R.id.w_avg, text)

            rv.setTextViewText(
                R.id.w_info,
                "${Fmt.dist(s.distanceKm)} ${Fmt.distUnit()}  ·  ${Fmt.time(s.elapsedMs)}"
            )
            rv.setTextColor(R.id.w_info, sub)

            rv.setTextViewText(R.id.w_btn_toggle, Tr.t(if (s.running) "stop" else "start"))
            rv.setInt(
                R.id.w_btn_toggle, "setBackgroundResource",
                if (s.running) R.drawable.btn_red else R.drawable.btn_green
            )
            rv.setTextViewText(R.id.w_btn_reset, Tr.t("reset"))
            val flashing = SystemClock.elapsedRealtime() < flashUntil
            rv.setTextColor(R.id.w_btn_reset, if (flashing) Color.parseColor("#1A1A1A") else text)
            rv.setInt(
                R.id.w_btn_reset, "setBackgroundResource",
                when {
                    flashing -> R.drawable.btn_flash
                    dark -> R.drawable.btn_grey_dark
                    else -> R.drawable.btn_grey_light
                }
            )

            // Če storitev ne teče (npr. po ponovnem zagonu telefona), START odpre aplikacijo
            // in meritev tam sama steče. Sicer deluje neposredno iz widgeta.
            rv.setOnClickPendingIntent(
                R.id.w_btn_toggle,
                if (s.running || TrackerService.alive) broadcast(ctx, ACTION_TOGGLE, 1)
                else openApp(ctx, autostart = true)
            )
            rv.setOnClickPendingIntent(R.id.w_btn_reset, broadcast(ctx, ACTION_RESET, 2))
            rv.setOnClickPendingIntent(R.id.w_top, openApp(ctx))
            return rv
        }
    }
}
