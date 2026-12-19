package com.maverick.launcher.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID

enum class Language(val label: String, val locale: Locale) {
    SR("Srpski", Locale.forLanguageTag("sr-Latn-RS")),
    EN("English", Locale.US),
    // Zabavni jezici (zasnovani na engleskom).
    PIRATE("Pirate English · Gusarski", Locale.US),
    YODA("Yoda Speak · Star Wars", Locale.US),
    KLINGON("Klingon · Star Trek", Locale.US),
    MEDIEVAL("Medieval / Fantasy · Srednji vek", Locale.US),
    ROBOT("Robot Speak · Robotski", Locale.US),
    CAVEMAN("Caveman · Pećinski čovek", Locale.US),
    CHEF("Swedish Chef · Muppet stil", Locale.US),
    LEET("Leetspeak · Hakerski", Locale.US),
    VALLEY("Valley Girl · Američki sleng", Locale.US),
    SHAKESPEARE("Shakespeare · Starinski engleski", Locale.US),
}

/** Traka: na zahtev ili uvek otvorena (iskljucivanje je uklonjeno; stara vrednost OFF se cita kao ON_DEMAND). */
enum class DockMode { ON_DEMAND, ALWAYS }

/** Dugmici u traci (pored aplikacija). REMOTE = QR za daljinski na telefonu. */
enum class DockButton { MUSIC, SETTINGS, OPTIMIZE, ALL_APPS, REMOTE }

/** Izgled pocetnog ekrana. */
/** NEON = tema "cyber neon": zakoseni paneli, neonski uglovi, neonska traka. */
enum class HomeLayout { BUBBLES, SLIDER, NEON }

/** Animacija otvaranja trake: balon (naduvavanje) ili vrtlog (portal iz strelice). */
enum class DockAnimation { INFLATE, SWIRL }

/** Velicina mehura u traci (dp). */
enum class DockSize(val bubble: Int) { SMALL(52), MEDIUM(62), LARGE(74) }

data class DockSettings(
    val mode: DockMode = DockMode.ON_DEMAND,
    val animated: Boolean = true,
    /** Paketi aplikacija u traci, redom. Prazno = automatski izbor (prve TV aplikacije). */
    val apps: List<String> = emptyList(),
    val buttons: Set<DockButton> = setOf(DockButton.MUSIC, DockButton.SETTINGS, DockButton.ALL_APPS, DockButton.REMOTE),
    val size: DockSize = DockSize.MEDIUM,
    val animation: DockAnimation = DockAnimation.INFLATE,
) {
    companion object {
        const val MAX_APPS = 8
    }
}

/** Pozadina: samo izbor tamnog gradijenta (staticna, ne trosi resurse). */
enum class GradientPreset(val top: Long, val bottom: Long) {
    GRAPHITE(0xFF1C1E21, 0xFF0E0F11),
    MIDNIGHT(0xFF141B2B, 0xFF080B12),
    PLUM(0xFF221829, 0xFF0E0A12),
    FOREST(0xFF15211C, 0xFF09100D),
    EMBER(0xFF2A1A16, 0xFF110B0A),
    OCEAN(0xFF0E2C36, 0xFF061118),
    /** Uz temu Neon: grafit sa blagom mrezom i cyan/magenta sjajem. */
    CYBER(0xFF1E2126, 0xFF0B0C0E),
    /** Topla tamno braon (podrazumevana). */
    COCOA(0xFF1C140D, 0xFF0B0806),
}

/** Sta se vidi u gornjoj traci. */
data class StatusBarSettings(
    val network: Boolean = true,
    val bluetooth: Boolean = true,
    val battery: Boolean = true,
    val clock: Boolean = true,
    val date: Boolean = true,
    val weather: Boolean = true,
    val location: Boolean = true,
    /** QR dugme za daljinski na telefonu (pocetni ekran). */
    val qr: Boolean = true,
    val clockStyle: ClockStyle = ClockStyle.GLASS,
    val clockSize: ClockSize = ClockSize.MEDIUM,
)

/** Izgled sata (Izgled -> Sat). */
enum class ClockStyle { GLASS, DOTS, THIN, OUTLINE, BOLD, SEGMENT }

/** Velicina sata: mnozilac osnovne velicine. */
enum class ClockSize(val scale: Float) { SMALL(0.8f), MEDIUM(1f), LARGE(1.25f), XLARGE(1.5f) }

/** Podesavanja jednog profila (svaki profil ima svoja). */
data class LauncherSettings(
    val language: Language = Language.SR,
    val dock: DockSettings = DockSettings(),
    val gradient: GradientPreset = GradientPreset.COCOA,
    val homeLayout: HomeLayout = HomeLayout.BUBBLES,
    val status: StatusBarSettings = StatusBarSettings(),
    /** Paket icon pack-a ili null za originalne ikonice. */
    val iconPack: String? = null,
    /** Ikonica po aplikaciji: "banner" ili "pack:<paket icon pack-a>". */
    val customIcons: Map<String, String> = emptyMap(),
    /** Aplikacija koju otvara mehur "TV" (bira se pri prvom otvaranju). */
    val tvApp: String? = null,
    /** Profil kojim se ulazi u TV aplikaciju (EON); null = aplikacija pita. */
    val tvProfile: String? = null,
    /** Aplikacija za muziku (otvara se kad nema muzickog feed-a). */
    val musicApp: String? = null,
    /** Aplikacije cije kanale prikazuje ekran Muzika; null = jos nije izabrano (prvi pritisak na Muziku pita). */
    val musicFeedApps: Set<String>? = null,
    /** Aplikacija za YouTube (null = automatski SmartTube). */
    val youtubeApp: String? = null,
    /** "Nastavi da gledas": Android Watch Next + kanali tipa Continue Watching / History. */
    val feedWatchNext: Boolean = true,
    /** Aplikacije iskljucene iz feed-a (podrazumevano su sve ukljucene). */
    val feedExcluded: Set<String> = emptySet(),
    /** Izvori iskljuceni iz pretrage. */
    val searchExcluded: Set<String> = emptySet(),
    /** Accessibility servis: Home dugme uvek vodi na Maverick. */
    val overrideHome: Boolean = false,
    /** Accessibility servis: ako se pojavi sistemski launcher, odmah prebaci na Maverick. */
    val skipStockLauncher: Boolean = false,
    /** Blaga automatska optimizacija memorije (samo pozadinski procesi, uz pritisak na memoriju). */
    val autoOptimize: Boolean = true,
)

data class Profile(val id: String, val name: String, val birthYear: Int? = null)

/** Podaci uredjaja (zajednicki za sve profile). */
data class DeviceState(
    /** Launcher koji je bio podrazumevani pre Mavericka (za vracanje). */
    val previousHome: String? = null,
    /** Servisi pristupacnosti pre Mavericka. */
    val previousAccessibility: String? = null,
    /** Sistemski launcheri koje je iskljucio Maverick (samo njih vraca). */
    val disabledByUs: Set<String> = emptySet(),
    /** Launcheri kojima je Maverick oduzeo WRITE_SECURE_SETTINGS (inace posle restarta sami vrate svoj servis pristupacnosti). */
    val revokedByUs: Set<String> = emptySet(),
    /** Izlaz zvuka koji Maverick postavlja pri svakom pokretanju (null = ne dira, "auto", ili "PCH#3"). */
    val audioOutput: String? = null,
    /** Uz izlaz: ALSA mikser (Master/PCM/IEC958) ukljucen i na maksimumu. */
    val audioMixer: Boolean = true,
    /** Verzija (versionCode) za koju je korisnik rekao "Kasnije" – ne nudi se ponovo na pocetnom ekranu. */
    val skippedUpdate: Long = 0,
    /** Prvo pokretanje: pitanje za automatsko podesavanje je vec postavljeno. */
    val setupPromptShown: Boolean = false,
    /** SHA-256 PIN-a za zakljucane aplikacije (null = nema PIN-a). */
    val pinHash: String? = null,
    val lockedApps: Set<String> = emptySet(),
)

/** Jedno mesto za sva podesavanja (deli ga i accessibility servis). */
class SettingsRepository private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("launcher", Context.MODE_PRIVATE)

    private val _profiles = MutableStateFlow(readProfiles())
    /** Definisani profili; prazno = nema profila (koristi se podrazumevani). */
    val profiles: StateFlow<List<Profile>> = _profiles.asStateFlow()

    private val _activeId = MutableStateFlow(prefs.getString(KEY_ACTIVE, DEFAULT_ID) ?: DEFAULT_ID)
    val activeId: StateFlow<String> = _activeId.asStateFlow()

    private val _settings = MutableStateFlow(readSettings(_activeId.value))
    val settings: StateFlow<LauncherSettings> = _settings.asStateFlow()

    private val _device = MutableStateFlow(readDevice())
    val device: StateFlow<DeviceState> = _device.asStateFlow()

    fun update(transform: (LauncherSettings) -> LauncherSettings) {
        val new = transform(_settings.value)
        _settings.value = new
        prefs.edit().putString(KEY_SETTINGS + _activeId.value, writeSettings(new).toString()).apply()
    }

    fun updateDevice(transform: (DeviceState) -> DeviceState) {
        val new = transform(_device.value)
        _device.value = new
        prefs.edit().putString(KEY_DEVICE, writeDevice(new).toString()).apply()
    }

    /** Novi profil krece od kopije trenutnih podesavanja i odmah postaje aktivan. */
    fun addProfile(name: String, birthYear: Int?) {
        val p = Profile(UUID.randomUUID().toString().take(8), name.trim().ifBlank { "Profil ${_profiles.value.size + 1}" }, birthYear)
        prefs.edit().putString(KEY_SETTINGS + p.id, writeSettings(_settings.value).toString()).apply()
        saveProfiles(_profiles.value + p)
        switchProfile(p.id)
    }

    fun editProfile(id: String, name: String, birthYear: Int?) =
        saveProfiles(_profiles.value.map { if (it.id == id) it.copy(name = name, birthYear = birthYear) else it })

    fun deleteProfile(id: String) {
        val rest = _profiles.value.filter { it.id != id }
        saveProfiles(rest)
        prefs.edit().remove(KEY_SETTINGS + id).apply()
        if (_activeId.value == id) switchProfile(rest.firstOrNull()?.id ?: DEFAULT_ID)
    }

    fun switchProfile(id: String) {
        _activeId.value = id
        prefs.edit().putString(KEY_ACTIVE, id).apply()
        _settings.value = readSettings(id)
    }

    private fun saveProfiles(list: List<Profile>) {
        _profiles.value = list
        prefs.edit().putString(KEY_PROFILES, JSONArray(list.map { p ->
            JSONObject().put("id", p.id).put("name", p.name).apply { p.birthYear?.let { put("birthYear", it) } }
        }).toString()).apply()
    }

    private fun readProfiles(): List<Profile> = runCatching {
        val a = JSONArray(prefs.getString(KEY_PROFILES, null) ?: return emptyList())
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            Profile(o.getString("id"), o.getString("name"), if (o.has("birthYear")) o.getInt("birthYear") else null)
        }
    }.getOrDefault(emptyList())

    private fun readSettings(id: String): LauncherSettings {
        // Stara verzija je imala jedan kljuc "settings" (prenosi se u podrazumevani profil).
        val raw = prefs.getString(KEY_SETTINGS + id, null) ?: (if (id == DEFAULT_ID) prefs.getString(LEGACY_KEY, null) else null)
        return SettingsJson.parseSettings(raw)
    }

    private fun writeSettings(s: LauncherSettings) = SettingsJson.settingsJson(s)

    private fun readDevice(): DeviceState = SettingsJson.parseDevice(prefs.getString(KEY_DEVICE, null) ?: prefs.getString(LEGACY_KEY, null))

    private fun writeDevice(d: DeviceState) = SettingsJson.deviceJson(d)

    companion object {
        const val DEFAULT_ID = "default"
        private const val LEGACY_KEY = "settings"
        private const val KEY_SETTINGS = "settings_"
        private const val KEY_DEVICE = "device"
        private const val KEY_PROFILES = "profiles"
        private const val KEY_ACTIVE = "active_profile"

        fun hashPin(pin: String): String =
            MessageDigest.getInstance("SHA-256").digest("maverick:$pin".toByteArray()).joinToString("") { "%02x".format(it) }

        @Volatile private var instance: SettingsRepository? = null

        fun get(context: Context): SettingsRepository =
            instance ?: synchronized(this) {
                instance ?: SettingsRepository(context.applicationContext).also { instance = it }
            }
    }
}

/** Podesavanja <-> JSON (SharedPreferences). Odvojeno od repozitorijuma da bi se testiralo bez uredjaja. */
internal object SettingsJson {
    /** null / pokvaren JSON = podrazumevana podesavanja; nepoznate vrednosti = podrazumevane. */
    fun parseSettings(raw: String?): LauncherSettings = runCatching {
        val o = JSONObject(raw ?: return LauncherSettings())
        val d = o.optJSONObject("dock") ?: JSONObject()
        val st = o.optJSONObject("status") ?: JSONObject()
        LauncherSettings(
            language = enumOr(o.optString("language"), Language.SR),
            dock = DockSettings(
                mode = enumOr(d.optString("mode"), DockMode.ON_DEMAND),
                animated = d.optBoolean("animated", true),
                apps = d.optJSONArray("apps").strings(),
                buttons = if (d.has("buttons")) d.optJSONArray("buttons").strings().mapNotNull { n -> runCatching { DockButton.valueOf(n) }.getOrNull() }.toSet()
                else DockSettings().buttons,
                size = enumOr(d.optString("size"), DockSize.MEDIUM),
                animation = enumOr(d.optString("animation"), DockAnimation.INFLATE),
            ),
            gradient = enumOr(o.optString("gradient"), GradientPreset.COCOA),
            homeLayout = enumOr(o.optString("homeLayout"), HomeLayout.BUBBLES),
            status = StatusBarSettings(
                network = st.optBoolean("network", true),
                bluetooth = st.optBoolean("bluetooth", true),
                battery = st.optBoolean("battery", true),
                clock = st.optBoolean("clock", true),
                date = st.optBoolean("date", true),
                weather = st.optBoolean("weather", true),
                location = st.optBoolean("location", true),
                qr = st.optBoolean("qr", true),
                clockStyle = enumOr(st.optString("clockStyle"), ClockStyle.GLASS),
                clockSize = enumOr(st.optString("clockSize"), ClockSize.MEDIUM),
            ),
            iconPack = o.optString("iconPack").ifBlank { null },
            tvApp = o.optString("tvApp").ifBlank { null },
            tvProfile = o.optString("tvProfile").ifBlank { null },
            musicApp = o.optString("musicApp").ifBlank { null },
            musicFeedApps = if (o.has("musicFeedApps")) o.optJSONArray("musicFeedApps").strings().toSet() else null,
            youtubeApp = o.optString("youtubeApp").ifBlank { null },
            customIcons = o.optJSONObject("customIcons")?.let { c -> c.keys().asSequence().associateWith { c.getString(it) } }.orEmpty(),
            feedWatchNext = o.optBoolean("feedWatchNext", true),
            feedExcluded = o.optJSONArray("feedExcluded").strings().toSet(),
            searchExcluded = o.optJSONArray("searchExcluded").strings().toSet(),
            overrideHome = o.optBoolean("overrideHome", false),
            skipStockLauncher = o.optBoolean("skipStockLauncher", false),
            autoOptimize = o.optBoolean("autoOptimize", true),
        )
    }.getOrDefault(LauncherSettings())

    fun settingsJson(s: LauncherSettings): JSONObject = JSONObject().apply {
        put("language", s.language.name)
        put("dock", JSONObject().apply {
            put("mode", s.dock.mode.name)
            put("animated", s.dock.animated)
            put("apps", JSONArray(s.dock.apps))
            put("buttons", JSONArray(s.dock.buttons.map { it.name }))
            put("size", s.dock.size.name)
            put("animation", s.dock.animation.name)
        })
        put("gradient", s.gradient.name)
        put("homeLayout", s.homeLayout.name)
        put("status", JSONObject().apply {
            put("network", s.status.network); put("bluetooth", s.status.bluetooth); put("battery", s.status.battery)
            put("clock", s.status.clock); put("date", s.status.date); put("weather", s.status.weather); put("location", s.status.location)
            put("qr", s.status.qr); put("clockStyle", s.status.clockStyle.name); put("clockSize", s.status.clockSize.name)
        })
        put("iconPack", s.iconPack ?: "")
        put("customIcons", JSONObject(s.customIcons))
        put("tvApp", s.tvApp ?: "")
        put("tvProfile", s.tvProfile ?: "")
        put("musicApp", s.musicApp ?: "")
        s.musicFeedApps?.let { put("musicFeedApps", JSONArray(it.toList())) }
        put("youtubeApp", s.youtubeApp ?: "")
        put("feedWatchNext", s.feedWatchNext)
        put("feedExcluded", JSONArray(s.feedExcluded.toList()))
        put("searchExcluded", JSONArray(s.searchExcluded.toList()))
        put("overrideHome", s.overrideHome)
        put("skipStockLauncher", s.skipStockLauncher)
        put("autoOptimize", s.autoOptimize)
    }

    fun parseDevice(raw: String?): DeviceState = runCatching {
        val o = JSONObject(raw ?: return DeviceState())
        DeviceState(
            previousHome = o.optString("previousHome").ifBlank { null },
            previousAccessibility = if (o.has("previousAccessibility")) o.optString("previousAccessibility") else null,
            disabledByUs = o.optJSONArray("disabledByUs").strings().toSet(),
            revokedByUs = o.optJSONArray("revokedByUs").strings().toSet(),
            audioOutput = o.optString("audioOutput").ifBlank { null },
            audioMixer = o.optBoolean("audioMixer", true),
            skippedUpdate = o.optLong("skippedUpdate", 0),
            setupPromptShown = o.optBoolean("setupPromptShown", false),
            pinHash = o.optString("pinHash").ifBlank { null },
            lockedApps = o.optJSONArray("lockedApps").strings().toSet(),
        )
    }.getOrDefault(DeviceState())

    fun deviceJson(d: DeviceState): JSONObject = JSONObject().apply {
        put("previousHome", d.previousHome ?: "")
        d.previousAccessibility?.let { put("previousAccessibility", it) }
        put("disabledByUs", JSONArray(d.disabledByUs.toList()))
        put("revokedByUs", JSONArray(d.revokedByUs.toList()))
        put("audioOutput", d.audioOutput ?: "")
        put("audioMixer", d.audioMixer)
        put("skippedUpdate", d.skippedUpdate)
        put("setupPromptShown", d.setupPromptShown)
        put("pinHash", d.pinHash ?: "")
        put("lockedApps", JSONArray(d.lockedApps.toList()))
    }
}

private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
    runCatching { enumValueOf<E>(name!!) }.getOrDefault(default)

private fun JSONArray?.strings(): List<String> =
    if (this == null) emptyList() else (0 until length()).map { getString(it) }.filter { it.isNotBlank() }
