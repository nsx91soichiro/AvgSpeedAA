package si.avg.speed

import android.Manifest
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

class SpeedScreen(carContext: CarContext) : Screen(carContext) {

    private val handler = Handler(Looper.getMainLooper())
    private var lastKey = ""

    private val tick = object : Runnable {
        override fun run() {
            syncFeed()
            val s = TrackerState.snapshot()
            val key = "${Fmt.speedInt(s.currentKmh)}|${Fmt.speed1(s.avgKmh)}|${Fmt.dist(s.distanceKm)}|" +
                "${Fmt.time(s.elapsedMs)}|${s.running}|${Settings.lang}|${Settings.units}|${Settings.speedMode}|${hasPermission()}"
            if (key != lastKey) {
                lastKey = key
                invalidate()
            }
            handler.postDelayed(this, 1000)
        }
    }

    init {
        Settings.init(carContext)
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                handler.post(tick)
            }

            override fun onStop(owner: LifecycleOwner) {
                handler.removeCallbacks(tick)
                LocationFeed.release("car")
            }
        })
    }

    /** Če je izbrano "vedno", GPS teče, dokler je zaslon v avtu prikazan. */
    private fun syncFeed() {
        if (Settings.speedMode == "always" && hasPermission()) LocationFeed.acquire(carContext, "car")
        else LocationFeed.release("car")
    }

    private fun hasPermission() =
        carContext.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    private fun rowLimit(): Int = try {
        carContext.getCarService(ConstraintManager::class.java)
            .getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_PANE)
    } catch (e: Exception) {
        2
    }

    @Suppress("DEPRECATION")
    override fun onGetTemplate(): Template {
        if (!hasPermission()) {
            return MessageTemplate.Builder(Tr.t("car_permission"))
                .setTitle(Tr.t("title"))
                .setHeaderAction(Action.APP_ICON)
                .build()
        }
        val s = TrackerState.snapshot()
        val u = Fmt.speedUnit()
        val rows = listOf(
            Row.Builder()
                .setTitle("${Fmt.speedInt(s.currentKmh)} $u")
                .addText(Tr.t("current"))
                .build(),
            Row.Builder()
                .setTitle("${Fmt.speed1(s.avgKmh)} $u")
                .addText(Tr.t("average"))
                .build(),
            Row.Builder()
                .setTitle("${Fmt.dist(s.distanceKm)} ${Fmt.distUnit()}  ·  ${Fmt.time(s.elapsedMs)}")
                .addText("${Tr.t("distance")}  ·  ${Tr.t("time")}")
                .build()
        )
        val pane = Pane.Builder()
        rows.take(rowLimit().coerceAtLeast(1)).forEach { pane.addRow(it) }
        pane.addAction(
            Action.Builder()
                .setTitle(Tr.t(if (s.running) "stop" else "start"))
                .setOnClickListener {
                    if (TrackerState.isRunning()) TrackerService.stop(carContext)
                    else TrackerService.start(carContext)
                    invalidate()
                }.build()
        )
        pane.addAction(
            Action.Builder()
                .setTitle(Tr.t("reset"))
                .setOnClickListener {
                    TrackerService.reset(carContext)
                    invalidate()
                }.build()
        )
        return PaneTemplate.Builder(pane.build())
            .setTitle(Tr.t("title"))
            .setHeaderAction(Action.APP_ICON)
            .build()
    }
}
