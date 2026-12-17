package si.avg.speed

import android.location.Location
import android.os.SystemClock

/** Skupno stanje meritve (telefon in avto uporabljata isto). */
object TrackerState {
    private val lock = Any()
    private var running = false
    private var distanceM = 0.0
    private var accumulatedMs = 0L
    private var startedAt = 0L
    private var last: Location? = null
    private var currentMps = 0f
    private var lastFixAt = 0L

    data class Snapshot(
        val running: Boolean,
        val distanceKm: Double,
        val elapsedMs: Long,
        val avgKmh: Double,
        val currentKmh: Double
    )

    fun start() {
        synchronized(lock) {
            if (!running) {
                running = true
                startedAt = SystemClock.elapsedRealtime()
                last = null
            }
        }
    }

    fun stop() {
        synchronized(lock) {
            if (running) {
                accumulatedMs += SystemClock.elapsedRealtime() - startedAt
                running = false
                last = null
            }
        }
    }

    /** Če meritev teče: ponastavi in nadaljuje. Če stoji: samo ponastavi. */
    fun reset() {
        synchronized(lock) {
            distanceM = 0.0
            accumulatedMs = 0L
            last = null
            startedAt = if (running) SystemClock.elapsedRealtime() else 0L
        }
    }

    fun isRunning(): Boolean = synchronized(lock) { running }

    fun onLocation(loc: Location) {
        synchronized(lock) {
            if (loc.hasAccuracy() && loc.accuracy > 30f) return
            val p = last
            var mps = if (loc.hasSpeed()) loc.speed else -1f
            if (p != null) {
                val d = p.distanceTo(loc)
                if (mps < 0f) {
                    val dt = (loc.elapsedRealtimeNanos - p.elapsedRealtimeNanos) / 1e9f
                    mps = if (dt > 0f) d / dt else 0f
                }
                // razdaljo štejemo samo med merjenjem in ko se res premikaš (GPS "šumi" na mestu)
                if (running && mps >= 0.8f) distanceM += d
            }
            currentMps = if (mps < 0f) 0f else mps
            lastFixAt = SystemClock.elapsedRealtime()
            last = loc
        }
    }

    fun snapshot(): Snapshot = synchronized(lock) {
        val now = SystemClock.elapsedRealtime()
        val elapsed = accumulatedMs + (if (running) now - startedAt else 0L)
        val km = distanceM / 1000.0
        val hours = elapsed / 3_600_000.0
        val showCurrent = running || Settings.speedMode == "always"
        val fresh = showCurrent && now - lastFixAt <= 3000
        val cur = if (fresh && currentMps >= 0.5f) currentMps * 3.6 else 0.0
        Snapshot(running, km, elapsed, if (hours > 0) km / hours else 0.0, cur)
    }
}
