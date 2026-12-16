package si.avg.speed

import android.location.Location
import android.os.SystemClock
import java.util.Locale

/** Skupno stanje meritve (telefon in avto uporabljata isto). */
object TrackerState {
    private val lock = Any()
    private var running = false
    private var distanceM = 0.0
    private var accumulatedMs = 0L
    private var startedAt = 0L
    private var last: Location? = null

    data class Snapshot(
        val running: Boolean,
        val distanceKm: Double,
        val elapsedMs: Long,
        val avgKmh: Double
    ) {
        fun avgText() = String.format(Locale.getDefault(), "%.1f km/h", avgKmh)
        fun distText() = String.format(Locale.getDefault(), "%.2f km", distanceKm)
        fun timeText(): String {
            val s = elapsedMs / 1000
            return String.format(Locale.getDefault(), "%d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60)
        }
    }

    fun start() = synchronized(lock) {
        if (!running) {
            running = true
            startedAt = SystemClock.elapsedRealtime()
            last = null
        }
    }

    fun stop() = synchronized(lock) {
        if (running) {
            accumulatedMs += SystemClock.elapsedRealtime() - startedAt
            running = false
            last = null
        }
    }

    fun reset() = synchronized(lock) {
        running = false
        distanceM = 0.0
        accumulatedMs = 0L
        startedAt = 0L
        last = null
    }

    fun onLocation(loc: Location) = synchronized(lock) {
        if (!running) return@synchronized
        if (loc.hasAccuracy() && loc.accuracy > 30f) return@synchronized
        val p = last
        if (p != null) {
            val d = p.distanceTo(loc)
            // ko stojiš, GPS "šumi" - takrat razdalje ne štejemo
            val moving = if (loc.hasSpeed()) loc.speed >= 0.8f else d >= 5f
            if (moving) distanceM += d
        }
        last = loc
    }

    fun isRunning(): Boolean = synchronized(lock) { running }

    fun snapshot(): Snapshot = synchronized(lock) {
        val elapsed = accumulatedMs +
            if (running) SystemClock.elapsedRealtime() - startedAt else 0L
        val km = distanceM / 1000.0
        val hours = elapsed / 3_600_000.0
        Snapshot(running, km, elapsed, if (hours > 0) km / hours else 0.0)
    }
}
