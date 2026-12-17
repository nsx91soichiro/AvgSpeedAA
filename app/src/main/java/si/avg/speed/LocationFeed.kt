package si.avg.speed

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat

/**
 * Eden sam GPS poslušalec. Vklopljen je, dokler ga potrebuje vsaj en "lastnik"
 * (storitev merjenja, zaslon telefona, zaslon v avtu).
 */
object LocationFeed {
    private val owners = mutableSetOf<String>()
    private var registered = false
    private var lm: LocationManager? = null
    private val listener = LocationListener { TrackerState.onLocation(it) }

    @Synchronized
    fun acquire(ctx: Context, owner: String) {
        owners.add(owner)
        register(ctx.applicationContext)
    }

    @Synchronized
    fun release(owner: String) {
        owners.remove(owner)
        if (owners.isEmpty()) unregister()
    }

    @SuppressLint("MissingPermission")
    private fun register(app: Context) {
        if (registered) return
        if (ContextCompat.checkSelfPermission(app, Manifest.permission.ACCESS_FINE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        val m = app.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        try {
            m.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0L, 0f, listener, Looper.getMainLooper())
            lm = m
            registered = true
        } catch (e: SecurityException) {
            // ni dovoljenja
        } catch (e: IllegalArgumentException) {
            // GPS ni na voljo
        }
    }

    private fun unregister() {
        lm?.removeUpdates(listener)
        lm = null
        registered = false
    }
}
