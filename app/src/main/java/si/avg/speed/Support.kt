package si.avg.speed

import android.content.Context
import android.content.SharedPreferences
import java.util.Locale

object Settings {
    private var sp: SharedPreferences? = null

    fun init(ctx: Context) {
        if (sp == null) {
            sp = ctx.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
        }
    }

    private fun p(): SharedPreferences = sp ?: error("Settings not initialised")

    var theme: String
        get() = p().getString("theme", "system") ?: "system"
        set(v) { p().edit().putString("theme", v).apply() }

    var lang: String
        get() {
            val saved = p().getString("lang", null)
            if (saved != null) return saved
            val d = Locale.getDefault().language
            return if (Tr.langs.any { it.first == d }) d else "en"
        }
        set(v) { p().edit().putString("lang", v).apply() }

    var units: String
        get() {
            val saved = p().getString("units", null)
            if (saved != null) return saved
            return if (Locale.getDefault().country in setOf("US", "GB", "LR", "MM")) "imperial" else "metric"
        }
        set(v) { p().edit().putString("units", v).apply() }

    /** "measuring" = trenutna hitrost samo ko meritev teče, "always" = ves čas (ko je zaslon odprt) */
    var speedMode: String
        get() = p().getString("speed_mode", "measuring") ?: "measuring"
        set(v) { p().edit().putString("speed_mode", v).apply() }

    /** Storitev ostane "pripravljena" v ozadju, da widget deluje tudi na zaklenjenem telefonu. */
    var bgControl: Boolean
        get() = p().getBoolean("bg_control", true)
        set(v) { p().edit().putBoolean("bg_control", v).apply() }

    val imperial: Boolean get() = units == "imperial"
}

object Tr {
    val langs = listOf(
        "en" to "English",
        "de" to "Deutsch",
        "sl" to "Slovenščina",
        "fr" to "Français",
        "es" to "Español",
        "it" to "Italiano"
    )
    private val order = listOf("en", "de", "sl", "fr", "es", "it")

    // vrstni red: en, de, sl, fr, es, it
    private val table: Map<String, Array<String>> = mapOf(
        "title" to arrayOf("AvgSpeedAA", "AvgSpeedAA", "AvgSpeedAA", "AvgSpeedAA", "AvgSpeedAA", "AvgSpeedAA"),
        "current" to arrayOf("Current speed", "Aktuelle Geschwindigkeit", "Trenutna hitrost", "Vitesse actuelle", "Velocidad actual", "Velocità attuale"),
        "average" to arrayOf("Average", "Durchschnitt", "Povprečje", "Moyenne", "Media", "Media"),
        "distance" to arrayOf("Distance", "Strecke", "Razdalja", "Distance", "Distancia", "Distanza"),
        "time" to arrayOf("Time", "Zeit", "Čas", "Temps", "Tiempo", "Tempo"),
        "start" to arrayOf("START", "START", "START", "DÉMARRER", "INICIAR", "AVVIA"),
        "stop" to arrayOf("STOP", "STOPP", "STOP", "ARRÊTER", "DETENER", "FERMA"),
        "reset" to arrayOf("RESET", "ZURÜCKSETZEN", "RESET", "RÉINITIALISER", "REINICIAR", "AZZERA"),
        "measuring" to arrayOf("Measuring", "Messung läuft", "Merim", "Mesure en cours", "Midiendo", "Misurazione in corso"),
        "stopped" to arrayOf("Stopped", "Gestoppt", "Ustavljeno", "Arrêté", "Detenido", "Fermo"),
        "settings" to arrayOf("Settings", "Einstellungen", "Nastavitve", "Paramètres", "Ajustes", "Impostazioni"),
        "theme" to arrayOf("Theme", "Design", "Videz", "Thème", "Tema", "Tema"),
        "theme_system" to arrayOf("Device theme", "Gerätedesign", "Tema naprave", "Thème de l'appareil", "Tema del dispositivo", "Tema del dispositivo"),
        "theme_light" to arrayOf("Light mode", "Heller Modus", "Svetli način", "Mode clair", "Modo claro", "Modalità chiara"),
        "theme_dark" to arrayOf("Dark mode", "Dunkler Modus", "Temni način", "Mode sombre", "Modo oscuro", "Modalità scura"),
        "language" to arrayOf("Language", "Sprache", "Jezik", "Langue", "Idioma", "Lingua"),
        "units" to arrayOf("Units", "Einheiten", "Enote", "Unités", "Unidades", "Unità"),
        "units_metric" to arrayOf("Metric (km/h, km)", "Metrisch (km/h, km)", "Metrične (km/h, km)", "Métrique (km/h, km)", "Métrico (km/h, km)", "Metrico (km/h, km)"),
        "units_imperial" to arrayOf("Imperial (mph, mi)", "Imperial (mph, mi)", "Imperialne (mph, mi)", "Impérial (mph, mi)", "Imperial (mph, mi)", "Imperiale (mph, mi)"),
        "speed_mode" to arrayOf("Current speed display", "Anzeige der aktuellen Geschwindigkeit", "Prikaz trenutne hitrosti", "Affichage de la vitesse actuelle", "Mostrar velocidad actual", "Visualizzazione velocità attuale"),
        "mode_always" to arrayOf("Always (while the app is open)", "Immer (solange die App geöffnet ist)", "Vedno (ko je aplikacija odprta)", "Toujours (tant que l'application est ouverte)", "Siempre (con la app abierta)", "Sempre (con l'app aperta)"),
        "mode_measuring" to arrayOf("Only while measuring", "Nur während der Messung", "Samo ko meritev teče", "Seulement pendant la mesure", "Solo mientras se mide", "Solo durante la misurazione"),
        "bg_title" to arrayOf("Background control (widget)", "Hintergrundsteuerung (Widget)", "Upravljanje v ozadju (widget)", "Contrôle en arrière-plan (widget)", "Control en segundo plano (widget)", "Controllo in background (widget)"),
        "bg_on" to arrayOf("On – keeps a notification so the widget works with a locked phone", "Ein – hält eine Benachrichtigung, damit das Widget bei gesperrtem Handy funktioniert", "Vklopljeno – ohrani obvestilo, da widget deluje tudi na zaklenjenem telefonu", "Activé – garde une notification pour que le widget fonctionne téléphone verrouillé", "Activado – mantiene una notificación para que el widget funcione con el teléfono bloqueado", "Attivo – mantiene una notifica così il widget funziona a telefono bloccato"),
        "bg_off" to arrayOf("Off", "Aus", "Izklopljeno", "Désactivé", "Desactivado", "Disattivato"),
        "ready" to arrayOf("Ready", "Bereit", "Pripravljen", "Prêt", "Listo", "Pronto"),
        "exit" to arrayOf("Exit", "Beenden", "Izhod", "Quitter", "Salir", "Esci"),
        "notif" to arrayOf("Measuring speed", "Geschwindigkeit wird gemessen", "Merim hitrost", "Mesure de la vitesse", "Midiendo la velocidad", "Misurazione della velocità"),
        "car_permission" to arrayOf(
            "Open the app on your phone and allow location access.",
            "Öffne die App auf dem Handy und erlaube den Standortzugriff.",
            "Odpri aplikacijo na telefonu in dovoli lokacijo.",
            "Ouvrez l'application sur le téléphone et autorisez la localisation.",
            "Abre la app en el teléfono y permite el acceso a la ubicación.",
            "Apri l'app sul telefono e consenti l'accesso alla posizione."
        )
    )

    fun t(key: String): String {
        val i = order.indexOf(Settings.lang).let { if (it < 0) 0 else it }
        return table[key]?.get(i) ?: key
    }
}

object Fmt {
    private fun loc(): Locale = Locale.forLanguageTag(Settings.lang)
    private fun sp(kmh: Double) = if (Settings.imperial) kmh * 0.621371 else kmh
    private fun di(km: Double) = if (Settings.imperial) km * 0.621371 else km

    fun speedUnit() = if (Settings.imperial) "mph" else "km/h"
    fun distUnit() = if (Settings.imperial) "mi" else "km"

    fun speedInt(kmh: Double): String = String.format(loc(), "%d", Math.round(sp(kmh)).toInt())
    fun speed1(kmh: Double): String = String.format(loc(), "%.1f", sp(kmh))
    fun dist(km: Double): String = String.format(loc(), "%.2f", di(km))

    fun time(ms: Long): String {
        val s = ms / 1000
        return String.format(Locale.US, "%d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60)
    }
}
