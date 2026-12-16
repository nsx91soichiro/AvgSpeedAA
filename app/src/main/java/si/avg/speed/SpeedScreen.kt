package si.avg.speed

import android.Manifest
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import androidx.car.app.CarContext
import androidx.car.app.Screen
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
            val s = TrackerState.snapshot()
            val key = "${s.avgText()}|${s.distText()}|${s.timeText()}|${s.running}"
            if (key != lastKey) {
                lastKey = key
                invalidate()
            }
            handler.postDelayed(this, 1000)
        }
    }

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                handler.post(tick)
            }

            override fun onStop(owner: LifecycleOwner) {
                handler.removeCallbacks(tick)
            }
        })
    }

    private fun hasPermission() =
        carContext.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    @Suppress("DEPRECATION")
    override fun onGetTemplate(): Template {
        if (!hasPermission()) {
            return MessageTemplate.Builder("Odpri aplikacijo na telefonu in dovoli lokacijo.")
                .setTitle("Povprečna hitrost")
                .setHeaderAction(Action.APP_ICON)
                .build()
        }
        val s = TrackerState.snapshot()
        val pane = Pane.Builder()
            .addRow(Row.Builder().setTitle(s.avgText()).addText("Povprečna hitrost").build())
            .addRow(Row.Builder().setTitle(s.distText()).addText("Prevoženo").build())
            .addRow(Row.Builder().setTitle(s.timeText()).addText("Čas").build())
            .addAction(
                Action.Builder()
                    .setTitle(if (s.running) "STOP" else "START")
                    .setOnClickListener {
                        if (TrackerState.isRunning()) TrackerService.stop(carContext)
                        else TrackerService.start(carContext)
                        invalidate()
                    }.build()
            )
            .addAction(
                Action.Builder()
                    .setTitle("RESET")
                    .setOnClickListener {
                        TrackerService.reset(carContext)
                        invalidate()
                    }.build()
            )
            .build()
        return PaneTemplate.Builder(pane)
            .setTitle("Povprečna hitrost")
            .setHeaderAction(Action.APP_ICON)
            .build()
    }
}
