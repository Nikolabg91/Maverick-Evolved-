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
 * Ekran se cita kroz lokalni ADB (uiautomator), a bira tasterima kao sa daljinskog.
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

    /**
     * Aplikacija nema otvoren ekran: krenuce od izbora profila. Sam proces nije merilo (pozadinski posao ga probudi).
     * false i kad ADB nije dostupan.
     */
    suspend fun cold(pkg: String): Boolean = adb.shellOrNull("dumpsys activity activities | grep -c 'Hist.*$pkg/'; true")?.trim() == "0"

    /**
     * Ceka izbor profila i bira [want]. Ako profil nije podesen ili ne postoji, javi [onAsk] (korisnik bira sam)
     * i saceka da to uradi.
     */
    suspend fun enter(pkg: String, want: String?, onAsk: () -> Unit): Result {
        val end = System.currentTimeMillis() + START_MS
        var other = 0
        while (System.currentTimeMillis() < end) {
            when (val screen = read(pkg)) {
                Screen.None -> delay(250)
                // Bez teksta: video preko celog ekrana ili uvodni ekran, pa se ceka duze.
                Screen.Video, Screen.Other -> if (++other >= 4) return Result.PLAYING else delay(300)
                Screen.Menu -> return Result.MENU
                is Screen.Profiles -> {
                    remember(screen.list)
                    if (screen.list.none { it.name.equals(want, true) }) onAsk()
                    else if (!choose(pkg, want!!, screen.list)) onAsk()
                    return if (waitGone(pkg)) Result.MENU else Result.FAILED
                }
            }
        }
        return Result.FAILED
    }

    /** Procita profile iz sveze pokrenute aplikacije; null ako izbor nije prikazan. */
    suspend fun learn(pkg: String): List<String>? {
        val end = System.currentTimeMillis() + START_MS
        while (System.currentTimeMillis() < end) {
            (read(pkg) as? Screen.Profiles)?.let { return remember(it.list) }
            delay(300)
        }
        return null
    }

    /**
     * Posle izbora profila aplikacija ode na svoj pocetni ekran. [send] salje kanal; ponavlja se dok je meni jos na
     * ekranu, jer dok se aplikacija prebacuje zahtev ume da propadne.
     */
    suspend fun openFromMenu(pkg: String, send: () -> Unit) {
        repeat(6) { n ->
            send()
            delay(1_200)
            val now = read(pkg)
            if (now == Screen.Other || now == Screen.Video) { DebugLog.log("tvprofile", "channel opened, try ${n + 1}"); return }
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
            delay(400)
        }
        return false
    }

    private suspend fun waitGone(pkg: String): Boolean {
        val end = System.currentTimeMillis() + USER_MS
        while (System.currentTimeMillis() < end) {
            if (read(pkg) == Screen.Menu) return true
            delay(250)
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

    private suspend fun read(pkg: String): Screen =
        adb.shellOrNull("uiautomator dump $DUMP >/dev/null 2>&1; cat $DUMP 2>/dev/null; rm -f $DUMP")?.let { parse(it, pkg) } ?: Screen.None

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
        private const val DUMP = "/data/local/tmp/maverick_ui.xml"
        private const val START_MS = 30_000L
        private const val USER_MS = 60_000L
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
