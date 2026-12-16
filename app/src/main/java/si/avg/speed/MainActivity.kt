package si.avg.speed

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat

class MainActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var info: TextView

    private val tick = object : Runnable {
        override fun run() {
            val s = TrackerState.snapshot()
            info.text = "Povprečna hitrost\n${s.avgText()}\n\n${s.distText()}\n${s.timeText()}\n\n" +
                if (s.running) "● MERIM" else "■ USTAVLJENO"
            handler.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 3, pad, pad)
        }
        info = TextView(this).apply {
            textSize = 26f
            gravity = Gravity.CENTER
        }
        root.addView(info)
        fun btn(title: String, action: () -> Unit) {
            root.addView(Button(this).apply {
                text = title
                setOnClickListener { action() }
            })
        }
        btn("START") {
            if (hasLocationPermission()) TrackerService.start(this) else requestPerms()
        }
        btn("STOP") { TrackerService.stop(this) }
        btn("RESET") { TrackerService.reset(this) }
        setContentView(root)
        requestPerms()
    }

    override fun onResume() {
        super.onResume()
        handler.post(tick)
    }

    override fun onPause() {
        handler.removeCallbacks(tick)
        super.onPause()
    }

    private fun hasLocationPermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    private fun requestPerms() {
        val p = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= 33) p += Manifest.permission.POST_NOTIFICATIONS
        requestPermissions(p.toTypedArray(), 1)
    }
}
