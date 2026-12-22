package si.avg.speed

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat

private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

class MainActivity : Activity() {

    private class Pal(val bg: Int, val card: Int, val text: Int, val sub: Int, val accent: Int)

    private val darkPal = Pal(
        Color.parseColor("#0F1419"), Color.parseColor("#1B222B"),
        Color.parseColor("#EEF2F6"), Color.parseColor("#8B98A5"), Color.parseColor("#4DA3FF")
    )
    private val lightPal = Pal(
        Color.parseColor("#F3F5F8"), Color.parseColor("#FFFFFF"),
        Color.parseColor("#111820"), Color.parseColor("#5F6B77"), Color.parseColor("#1565C0")
    )
    private var pal = darkPal
    private val green = Color.parseColor("#2E9E5B")
    private val red = Color.parseColor("#D64545")

    private val handler = Handler(Looper.getMainLooper())
    private var inSettings = false
    private var settingsScroll: ScrollView? = null

    private var tvCurrent: TextView? = null
    private var tvAvg: TextView? = null
    private var tvDist: TextView? = null
    private var tvTime: TextView? = null
    private var tvStatus: TextView? = null
    private var btnStart: TextView? = null
    private var shownRunning: Boolean? = null

    // osvežuje se 2x na sekundo (GPS sam javi novo vrednost približno 1x na sekundo)
    private val tick = object : Runnable {
        override fun run() {
            syncFeed()
            updateMain()
            handler.postDelayed(this, 500)
        }
    }

    /** Če je izbrano "vedno", GPS teče, dokler je zaslon odprt. */
    private fun syncFeed() {
        if (Settings.speedMode == "always") LocationFeed.acquire(this, "phone")
        else LocationFeed.release("phone")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Settings.init(this)
        render()
        requestPerms()
    }

    override fun onResume() {
        super.onResume()
        TrackerService.arm(this)
        if (intent?.getBooleanExtra("autostart", false) == true) {
            intent.removeExtra("autostart")
            if (hasLocationPermission() && !TrackerState.isRunning()) TrackerService.start(this)
        }
        SpeedWidget.updateAll(this)
        handler.post(tick)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        TrackerService.arm(this)
    }

    override fun onPause() {
        handler.removeCallbacks(tick)
        LocationFeed.release("phone")
        super.onPause()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (inSettings) {
            inSettings = false
            render()
        } else {
            super.onBackPressed()
        }
    }

    // ---------------------------------------------------------------- pomočniki

    private fun dp(v: Int) = (v * resources.displayMetrics.density + 0.5f).toInt()

    private fun rounded(color: Int, radiusDp: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
    }

    private fun ripple(color: Int, radiusDp: Int) = RippleDrawable(
        ColorStateList.valueOf(Color.parseColor("#33FFFFFF")), rounded(color, radiusDp), null
    )

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false): TextView {
        val t = TextView(this)
        t.text = text
        t.textSize = size
        t.setTextColor(color)
        if (bold) t.typeface = Typeface.DEFAULT_BOLD
        t.includeFontPadding = false
        return t
    }

    private fun box(vertical: Boolean = true): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = if (vertical) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        return l
    }

    private fun card(): LinearLayout {
        val c = box()
        c.background = rounded(pal.card, 20)
        c.setPadding(dp(20), dp(16), dp(20), dp(16))
        return c
    }

    private fun params(w: Int, h: Int, weight: Float = 0f, top: Int = 0, start: Int = 0): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(w, h, weight)
        p.topMargin = dp(top)
        p.marginStart = dp(start)
        return p
    }

    private fun button(text: String, bg: Int, fg: Int, heightDp: Int, onClick: () -> Unit): TextView {
        val b = TextView(this)
        b.text = text
        b.textSize = 18f
        b.setTextColor(fg)
        b.typeface = Typeface.DEFAULT_BOLD
        b.gravity = Gravity.CENTER
        b.background = ripple(bg, 18)
        b.isClickable = true
        b.setOnClickListener { onClick() }
        b.layoutParams = params(MATCH, dp(heightDp), top = 12)
        return b
    }

    // ---------------------------------------------------------------- izris

    private fun render() {
        val isDark = when (Settings.theme) {
            "dark" -> true
            "light" -> false
            else -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }
        pal = if (isDark) darkPal else lightPal
        SpeedWidget.updateAll(this)
        window.statusBarColor = pal.bg
        window.navigationBarColor = pal.bg
        val lightBars = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        var f = window.decorView.systemUiVisibility
        f = if (isDark) f and lightBars.inv() else f or lightBars
        window.decorView.systemUiVisibility = f

        val keepScroll = settingsScroll?.scrollY ?: 0
        if (inSettings) {
            setContentView(buildSettings())
            val sv = settingsScroll
            sv?.post { sv.scrollTo(0, keepScroll) }
        } else {
            settingsScroll = null
            setContentView(buildMain())
        }
    }

    private fun buildMain(): View {
        val sv = ScrollView(this)
        sv.setBackgroundColor(pal.bg)
        sv.isFillViewport = true
        val root = box()
        root.setPadding(dp(16), dp(8), dp(16), dp(20))
        sv.addView(root, ViewGroup.LayoutParams(MATCH, MATCH))

        // glava + gumb za nastavitve
        val header = box(false)
        header.gravity = Gravity.CENTER_VERTICAL
        header.addView(label(Tr.t("title"), 22f, pal.text, true), params(0, WRAP, 1f))
        val gear = label("⚙", 28f, pal.sub)
        gear.setPadding(dp(14), dp(10), dp(4), dp(10))
        gear.isClickable = true
        gear.setOnClickListener {
            inSettings = true
            render()
        }
        header.addView(gear)
        root.addView(header, params(MATCH, WRAP, top = 4))

        // trenutna hitrost
        val c1 = card()
        c1.addView(label(Tr.t("current"), 14f, pal.sub))
        val row = box(false)
        row.gravity = Gravity.BOTTOM
        val cur = label("0", 76f, pal.text, true)
        tvCurrent = cur
        val unit = label(Fmt.speedUnit(), 20f, pal.sub)
        unit.setPadding(dp(10), 0, 0, dp(12))
        row.addView(cur)
        row.addView(unit)
        c1.addView(row, params(MATCH, WRAP, top = 4))
        root.addView(c1, params(MATCH, WRAP, top = 16))

        // povprečna hitrost
        val c2 = card()
        c2.addView(label(Tr.t("average"), 14f, pal.sub))
        val avg = label("0.0", 36f, pal.text, true)
        tvAvg = avg
        c2.addView(avg, params(MATCH, WRAP, top = 4))
        root.addView(c2, params(MATCH, WRAP, top = 12))

        // razdalja + čas
        val two = box(false)
        val c3 = card()
        c3.addView(label(Tr.t("distance"), 14f, pal.sub))
        val d = label("0.00", 24f, pal.text, true)
        tvDist = d
        c3.addView(d, params(MATCH, WRAP, top = 4))
        val c4 = card()
        c4.addView(label(Tr.t("time"), 14f, pal.sub))
        val t = label("0:00:00", 24f, pal.text, true)
        tvTime = t
        c4.addView(t, params(MATCH, WRAP, top = 4))
        two.addView(c3, params(0, WRAP, 1f))
        two.addView(c4, params(0, WRAP, 1f, start = 12))
        root.addView(two, params(MATCH, WRAP, top = 12))

        // stanje
        val st = label("", 15f, pal.sub, true)
        st.gravity = Gravity.CENTER
        tvStatus = st
        root.addView(st, params(MATCH, WRAP, top = 16))

        root.addView(View(this), params(MATCH, 0, 1f))

        // gumbi
        val b = button("", green, Color.WHITE, 68) { onStartStop() }
        btnStart = b
        root.addView(b)
        var resetBtn: TextView? = null
        resetBtn = button(Tr.t("reset"), pal.card, pal.text, 56) {
            TrackerService.reset(this)
            resetBtn?.background = ripple(Color.parseColor("#F5A524"), 18)
            handler.postDelayed({ resetBtn?.background = ripple(pal.card, 18) }, 600)
        }
        root.addView(resetBtn)

        shownRunning = null
        updateMain()
        return sv
    }

    private fun buildSettings(): View {
        tvCurrent = null
        tvAvg = null
        tvDist = null
        tvTime = null
        tvStatus = null
        btnStart = null

        val sv = ScrollView(this)
        sv.setBackgroundColor(pal.bg)
        sv.isFillViewport = true
        settingsScroll = sv
        val root = box()
        root.setPadding(dp(16), dp(8), dp(16), dp(24))
        sv.addView(root, ViewGroup.LayoutParams(MATCH, WRAP))

        val header = box(false)
        header.gravity = Gravity.CENTER_VERTICAL
        val back = label("←", 28f, pal.text)
        back.setPadding(dp(4), dp(10), dp(16), dp(10))
        back.isClickable = true
        back.setOnClickListener {
            inSettings = false
            render()
        }
        header.addView(back)
        header.addView(label(Tr.t("settings"), 22f, pal.text, true))
        root.addView(header, params(MATCH, WRAP, top = 4))

        root.addView(
            section(
                Tr.t("theme"),
                listOf(
                    "system" to Tr.t("theme_system"),
                    "light" to Tr.t("theme_light"),
                    "dark" to Tr.t("theme_dark")
                ),
                Settings.theme
            ) { Settings.theme = it; render() },
            params(MATCH, WRAP, top = 20)
        )
        root.addView(
            section(Tr.t("language"), Tr.langs, Settings.lang) { Settings.lang = it; render() },
            params(MATCH, WRAP, top = 20)
        )
        root.addView(
            section(
                Tr.t("units"),
                listOf("metric" to Tr.t("units_metric"), "imperial" to Tr.t("units_imperial")),
                Settings.units
            ) { Settings.units = it; render() },
            params(MATCH, WRAP, top = 20)
        )
        root.addView(
            section(
                Tr.t("speed_mode"),
                listOf("measuring" to Tr.t("mode_measuring"), "always" to Tr.t("mode_always")),
                Settings.speedMode
            ) { Settings.speedMode = it; render() },
            params(MATCH, WRAP, top = 20)
        )
        root.addView(
            section(
                Tr.t("bg_title"),
                listOf("on" to Tr.t("bg_on"), "off" to Tr.t("bg_off")),
                if (Settings.bgControl) "on" else "off"
            ) {
                Settings.bgControl = (it == "on")
                TrackerService.applyBg(this)
                render()
            },
            params(MATCH, WRAP, top = 20)
        )
        return sv
    }

    private fun section(
        title: String,
        opts: List<Pair<String, String>>,
        selected: String,
        onPick: (String) -> Unit
    ): View {
        val wrap = box()
        val head = label(title, 14f, pal.sub, true)
        head.setPadding(dp(8), 0, 0, dp(8))
        wrap.addView(head)
        val c = box()
        c.background = rounded(pal.card, 20)
        opts.forEachIndexed { i, opt ->
            val row = box(false)
            row.gravity = Gravity.CENTER_VERTICAL
            row.setPadding(dp(20), dp(16), dp(20), dp(16))
            row.isClickable = true
            row.setOnClickListener { onPick(opt.first) }
            row.addView(label(opt.second, 17f, pal.text), params(0, WRAP, 1f))
            if (opt.first == selected) row.addView(label("✓", 20f, pal.accent, true))
            c.addView(row)
            if (i < opts.size - 1) {
                val line = View(this)
                line.setBackgroundColor(pal.bg)
                c.addView(line, params(MATCH, dp(1)))
            }
        }
        wrap.addView(c)
        return wrap
    }

    private fun updateMain() {
        val cur = tvCurrent ?: return
        val s = TrackerState.snapshot()
        cur.text = Fmt.speedInt(s.currentKmh)
        tvAvg?.text = "${Fmt.speed1(s.avgKmh)} ${Fmt.speedUnit()}"
        tvDist?.text = "${Fmt.dist(s.distanceKm)} ${Fmt.distUnit()}"
        tvTime?.text = Fmt.time(s.elapsedMs)
        if (shownRunning != s.running) {
            shownRunning = s.running
            val b = btnStart
            b?.text = Tr.t(if (s.running) "stop" else "start")
            b?.background = ripple(if (s.running) red else green, 18)
            tvStatus?.text = if (s.running) "● ${Tr.t("measuring")}" else "■ ${Tr.t("stopped")}"
            tvStatus?.setTextColor(if (s.running) green else pal.sub)
        }
    }

    private fun onStartStop() {
        if (TrackerState.isRunning()) {
            TrackerService.stop(this)
        } else if (hasLocationPermission()) {
            TrackerService.start(this)
        } else {
            requestPerms()
        }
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
