package com.maverick.launcher.data

import android.content.Context
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

/**
 * Izbor profila pri ulasku u EON ("Izaberite profil"). EON taj ekran prikaze pri svakom hladnom startu i pritom
 * zaboravi trazeni kanal, pa se ovde izabere profil iz podesavanja, a kanal se posle posalje ponovo.
 * Ekran se cita kroz lokalni ADB ([ScreenReader]), a bira tasterima kao sa daljinskog.
 */
class TvProfiles(context: Context) {
    private val prefs = context.getSharedPreferences("tv_profiles", Context.MODE_PRIVATE)
    private val adb = LocalAdb.get(context)
    private val _names = MutableStateFlow(
        runCatching { JSONArray(prefs.getString("names", "[]")).let { a -> List(a.length()) { a.getString(it) } } }.getOrDefault(emptyList()),
    )
    /** Profili poslednji put vidjeni u TV aplikaciji (za izbor u podesavanjima). */
    val names: StateFlow<List<String>> = _names.asStateFlow()

    /** Profil na ekranu; [width] slike je najveca kod onog koji je u fokusu. */
    data class Entry(val name: String, val width: Int)

    enum class Result { /** Vec je otvoren kanal. */ PLAYING, /** Pocetni ekran aplikacije (posle izbora profila ili bez njega). */ MENU, /** Nije uspelo na vreme. */ FAILED }

    private val reader = ScreenReader(context.applicationContext)

    /**
     * Aplikacija krece od nule: nema otvoren ekran, ili ga ima u spisku ali joj je proces ugasen. Samo proces nije
     * merilo (pozadinski posao ga probudi). false i kad ADB nije dostupan.
     */
    suspend fun cold(pkg: String): Boolean =
        adb.shellOrNull("pidof $pkg >/dev/null && dumpsys activity activities | grep -c 'Hist.*$pkg/' || echo 0")?.trim()?.lines()?.last() == "0"

    /**
     * Novi kanal u vec upaljenoj aplikaciji (ona je upravo dovedena na ekran, bez kanala). Dok je neki kanal preko celog
     * ekrana, EON odbija zahtev za drugi ("Uncaught (in promise)") i ostaje na starom; prihvata ga samo iz svog menija.
     * Zato: "Nazad" do menija, pa tek onda [send]. Bez ADB-a ostaje samo obican zahtev.
     */
    suspend fun switchChannel(pkg: String, want: String?, onAsk: () -> Unit, send: () -> Unit) {
        try {
            if (reader.read() == null) return send()
            val start = System.currentTimeMillis()
            var backs = 0
            var other = 0
            while (System.currentTimeMillis() - start < SWITCH_MS) {
                when (read(pkg)) {
                    Screen.None -> other = 0
                    Screen.Menu -> {
                        DebugLog.log("tvprofile", "menu after ${System.currentTimeMillis() - start} ms, back x$backs")
                        return openFromMenu(pkg, send)
                    }
                    is Screen.Profiles -> {
                        if (pass(pkg, want, cold = true, onAsk) == Result.MENU) openFromMenu(pkg, send)
                        return
                    }
                    // Dva citanja zaredom: odmah po dolasku na ekran slika ume da bude prazna i kad je meni otvoren.
                    else -> if (++other >= 2 && backs < 4) {
                        reader.key(KEY_BACK)
                        backs++
                        other = 0
                        val end = System.currentTimeMillis() + BACK_MS
                        while (System.currentTimeMillis() < end && read(pkg).let { it != Screen.Menu && it !is Screen.Profiles }) delay(50)
                    }
                }
                delay(60)
            }
            DebugLog.log("tvprofile", "menu not reached")
            send()
        } finally {
            reader.close()
        }
    }

    /** Udje u aplikaciju sa profilom [want]; [send] (kanal) se salje ponovo ako je aplikacija stala na svom pocetnom ekranu. */
    suspend fun enter(pkg: String, want: String?, cold: Boolean, onAsk: () -> Unit, send: (() -> Unit)? = null) {
        try {
            if (pass(pkg, want, cold, onAsk) == Result.MENU && send != null) openFromMenu(pkg, send)
        } finally {
            reader.close()
        }
    }

    /**
     * Ceka izbor profila i bira [want]. Ako profil nije podesen ili ne postoji, javi [onAsk] (korisnik bira sam)
     * i saceka da to uradi. Uvodni ekran i slika kanala izgledaju isto (bez menija), pa odlucuje koliko to traje.
     */
    private suspend fun pass(pkg: String, want: String?, cold: Boolean, onAsk: () -> Unit): Result {
        val start = System.currentTimeMillis()
        var same: Screen? = null
        var since = start
        while (System.currentTimeMillis() - start < START_MS) {
            val screen = read(pkg)
            val kind = if (screen == Screen.Video) Screen.Other else screen
            val now = System.currentTimeMillis()
            if (kind != same) { same = kind; since = now }
            when (kind) {
                Screen.Other -> if (now - since > if (cold) SPLASH_MS else SETTLE_MS) return Result.PLAYING
                // Vec upaljena aplikacija: kanal je poslat, meni se vidi samo dok se ekran menja.
                Screen.Menu -> if (cold || now - since > SETTLE_MS) return Result.MENU
                is Screen.Profiles -> {
                    remember(kind.list)
                    DebugLog.log("tvprofile", "picker after ${now - start} ms")
                    if (kind.list.none { it.name.equals(want, true) }) onAsk()
                    else if (!choose(pkg, want!!, kind.list)) onAsk()
                    return if (waitGone(pkg)) Result.MENU else Result.FAILED
                }
                else -> Unit
            }
            delay(POLL_MS)
        }
        return Result.FAILED
    }

    /** Procita profile iz sveze pokrenute aplikacije; null ako izbor nije prikazan. */
    suspend fun learn(pkg: String): List<String>? = try {
        val end = System.currentTimeMillis() + START_MS
        var found: List<String>? = null
        while (found == null && System.currentTimeMillis() < end) {
            found = (read(pkg) as? Screen.Profiles)?.let { remember(it.list) }
            if (found == null) delay(300)
        }
        found
    } finally {
        reader.close()
    }

    /**
     * Posle izbora profila aplikacija ode na svoj pocetni ekran. [send] salje kanal; ponavlja se dok je meni jos na
     * ekranu, jer dok se aplikacija prebacuje zahtev ume da propadne.
     */
    private suspend fun openFromMenu(pkg: String, send: () -> Unit) {
        repeat(6) { n ->
            send()
            val end = System.currentTimeMillis() + RESEND_MS
            var gone = 0
            while (System.currentTimeMillis() < end) {
                delay(POLL_MS)
                val now = read(pkg)
                gone = if (now == Screen.Other || now == Screen.Video) gone + 1 else 0
                if (gone >= 2) { DebugLog.log("tvprofile", "channel opened, try ${n + 1}"); return }
            }
        }
        DebugLog.log("tvprofile", "channel not opened")
    }

    private suspend fun choose(pkg: String, want: String, seen: List<Entry>): Boolean {
        repeat(4) { n ->
            val list = if (n == 0) seen else (read(pkg) as? Screen.Profiles)?.list ?: return false
            val moves = moves(list, want) ?: return false
            if (moves == 0) {
                adb.shellOrNull("input keyevent $KEY_OK")
                DebugLog.log("tvprofile", "profile chosen")
                return true
            }
            // Posle pomeranja se ponovo cita: OK ide tek kad je fokus sigurno na trazenom profilu.
            adb.shellOrNull("input keyevent" + " ${if (moves > 0) KEY_RIGHT else KEY_LEFT}".repeat(kotlin.math.abs(moves)))
            delay(250)
        }
        return false
    }

    private suspend fun waitGone(pkg: String): Boolean {
        val end = System.currentTimeMillis() + USER_MS
        while (System.currentTimeMillis() < end) {
            if (read(pkg) == Screen.Menu) return true
            delay(POLL_MS)
        }
        return false
    }

    private fun remember(list: List<Entry>): List<String> {
        val n = list.map { it.name }
        if (n != _names.value) {
            _names.value = n
            prefs.edit().putString("names", JSONArray(n).toString()).apply()
        }
        return n
    }

    private suspend fun read(pkg: String): Screen = reader.read()?.let { parse(it, pkg) } ?: Screen.None

    internal sealed interface Screen {
        /** Aplikacija jos nije na ekranu (ili se jos ucitava). */
        data object None : Screen
        data object Other : Screen
        /** Samo slika, bez ijednog teksta. */
        data object Video : Screen
        /** Pocetni ekran aplikacije: meni sa (jednim) izabranim profilom. */
        data object Menu : Screen
        data class Profiles(val list: List<Entry>) : Screen
    }

    companion object {
        private const val START_MS = 30_000L
        private const val USER_MS = 60_000L
        private const val POLL_MS = 120L
        private const val SETTLE_MS = 1_500L
        private const val SPLASH_MS = 10_000L
        private const val RESEND_MS = 1_600L
        private const val SWITCH_MS = 8_000L
        private const val BACK_MS = 900L
        private const val KEY_BACK = 4
        private const val KEY_LEFT = 21
        private const val KEY_RIGHT = 22
        private const val KEY_OK = 23
        private val NODE = Regex("<node [^>]*>")
        private val BOUNDS = Regex("\\[(-?\\d+),-?\\d+]\\[(-?\\d+),-?\\d+]")
        /** Plocica za dodavanje profila nije profil. */
        private val ADD = setOf("novi profil", "new profile", "nov profil", "нов профил")

        private fun attr(node: String, key: String) =
            Regex(" $key=\"([^\"]*)\"").find(node)?.groupValues?.get(1).orEmpty()
                .replace("&quot;", "\"").replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")

        /** Koliko mesta desno (+) / levo (-) do trazenog profila; null ako ga nema. */
        internal fun moves(list: List<Entry>, want: String): Int? {
            val to = list.indexOfFirst { it.name.equals(want, true) }.takeIf { it >= 0 } ?: return null
            return to - list.indices.maxBy { list[it].width }
        }

        /** Na ekranu za izbor je bar dve slike "avatar" (svaka sa imenom odmah posle nje); u meniju aplikacije samo jedna. */
        internal fun parse(xml: String, pkg: String): Screen {
            val nodes = NODE.findAll(xml).map { it.value }.filter { attr(it, "package") == pkg }.toList()
            if (nodes.isEmpty()) return Screen.None
            if (nodes.none { attr(it, "text").isNotBlank() }) return Screen.Video
            val avatars = nodes.indices.filter { attr(nodes[it], "content-desc") == "avatar" }
            if (avatars.size < 2) return if (avatars.size == 1) Screen.Menu else Screen.Other
            val all = avatars.mapNotNull { i ->
                val name = nodes.drop(i + 1).firstOrNull { attr(it, "text").isNotBlank() }?.let { attr(it, "text").trim() } ?: return@mapNotNull null
                val b = BOUNDS.find(attr(nodes[i], "bounds"))?.groupValues
                Entry(name, b?.let { it[2].toInt() - it[1].toInt() } ?: 0)
            }
            return Screen.Profiles(all.filter { it.name.lowercase() !in ADD })
        }
    }
}
