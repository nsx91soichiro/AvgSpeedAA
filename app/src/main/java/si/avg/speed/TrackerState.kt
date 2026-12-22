package si.avg.speed

import android.location.Location
import android.os.SystemClock

/**
 * Skupno stanje meritve (telefon, avto in widget uporabljajo isto).
 *
 * Povprečna hitrost = prevožena pot / čas med GPS točkama, med katerima smo pot merili.
 * Tako pot in čas vedno ustrezata istemu obdobju (brez podcenjevanja ob zagonu).
 */
object TrackerState {
    private val lock = Any()
    private var running = false

    /** true = ura še ne teče, čakamo na prvo GPS točko po START */
    private var rebase = false

    private var distanceM = 0.0
    private var trackedS = 0.0
    private var accumulatedMs = 0L
    private var startedAt = 0L

    /** zadnja točka, od katere merimo pot (samo med merjenjem) */
    private var last: Location? = null

    /** zadnja veljavna točka sploh (tudi ko ne merimo) */
    private var latest: Location? = null
    private var currentMps = 0f
    private var lastFixAt = 0L

    data class Snapshot(
        val running: Boolean,
        val distanceKm: Double,
        val elapsedMs: Long,
        val avgKmh: Double,
        val currentKmh: Double
    )

    /** Začne nov odsek: če imamo svežo GPS točko, začnemo takoj z njo, sicer ob prvi novi. */
    private fun beginSegment(now: Long) {
        val l = latest
        if (l != null && now - lastFixAt <= 1500) {
            last = l
            rebase = false
            startedAt = lastFixAt
        } else {
            last = null
            rebase = true
            startedAt = now
        }
    }

    fun start() {
        synchronized(lock) {
            if (!running) {
                running = true
                beginSegment(SystemClock.elapsedRealtime())
            }
        }
    }

    fun stop() {
        synchronized(lock) {
            if (running) {
                if (!rebase) accumulatedMs += SystemClock.elapsedRealtime() - startedAt
                running = false
                rebase = false
                last = null
            }
        }
    }

    /** Če meritev teče: ponastavi in nadaljuje. Če stoji: samo ponastavi. */
    fun reset() {
        synchronized(lock) {
            distanceM = 0.0
            trackedS = 0.0
            accumulatedMs = 0L
            if (running) {
                beginSegment(SystemClock.elapsedRealtime())
            } else {
                last = null
                rebase = false
                startedAt = 0L
            }
        }
    }

    fun isRunning(): Boolean = synchronized(lock) { running }

    fun onLocation(loc: Location) {
        synchronized(lock) {
            if (loc.hasAccuracy() && loc.accuracy > 30f) return
            val now = SystemClock.elapsedRealtime()

            // trenutna hitrost (Doppler, sicer iz razdalje med točkama)
            val prev = latest
            var mps = if (loc.hasSpeed()) loc.speed else -1f
            if (mps < 0f) {
                mps = 0f
                if (prev != null) {
                    val dt = (loc.elapsedRealtimeNanos - prev.elapsedRealtimeNanos) / 1e9f
                    if (dt > 0f) mps = prev.distanceTo(loc) / dt
                }
            }
            currentMps = mps
            lastFixAt = now
            latest = loc

            if (!running) return

            val p = last
            if (p == null) {
                // prva točka po START: izhodišče, ura se začne tukaj
                last = loc
                if (rebase) {
                    rebase = false
                    startedAt = now
                }
                return
            }

            val dtS = (loc.elapsedRealtimeNanos - p.elapsedRealtimeNanos) / 1e9
            if (dtS <= 0.0) return
            // pot: trapez Dopplerjevih hitrosti; če ni hitrosti ali je bila vrzel, razdalja med točkama
            val d = if (p.hasSpeed() && loc.hasSpeed() && dtS <= 3.0) {
                0.5 * (p.speed + loc.speed) * dtS
            } else {
                p.distanceTo(loc).toDouble()
            }
            trackedS += dtS
            // ko stojiš, GPS "šumi" - takrat poti ne štejemo (čas se šteje)
            if (d / dtS >= 0.8) distanceM += d
            last = loc
        }
    }

    fun snapshot(): Snapshot = synchronized(lock) {
        val now = SystemClock.elapsedRealtime()
        val seg = if (running && !rebase) now - startedAt else 0L
        val elapsed = accumulatedMs + seg
        val km = distanceM / 1000.0
        val avg = if (trackedS > 0.0) km / (trackedS / 3600.0) else 0.0
        val showCurrent = running || Settings.speedMode == "always"
        val fresh = showCurrent && now - lastFixAt <= 3000
        val cur = if (fresh && currentMps >= 0.5f) currentMps * 3.6 else 0.0
        Snapshot(running, km, elapsed, avg, cur)
    }
}
