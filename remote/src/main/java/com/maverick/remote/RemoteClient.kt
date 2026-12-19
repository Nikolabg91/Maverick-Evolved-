package com.maverick.remote

import android.content.Context
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URLEncoder

/** TV sa kojim je telefon uparen (iz QR koda). */
data class Tv(val host: String, val port: Int, val token: String, val name: String, val wifi: String?) {
    companion object {
        /** `maverick://connect?h=..&p=..&k=..&n=..&w=..` */
        fun parse(text: String): Tv? = runCatching {
            val u = Uri.parse(text)
            if (u.scheme != "maverick") return null
            Tv(
                host = u.getQueryParameter("h") ?: return null,
                port = u.getQueryParameter("p")?.toInt() ?: 8642,
                token = u.getQueryParameter("k") ?: return null,
                name = u.getQueryParameter("n") ?: "TV",
                wifi = u.getQueryParameter("w")?.takeIf { it.isNotBlank() },
            )
        }.getOrNull()
    }
}

enum class Link { IDLE, CONNECTING, CONNECTED, DENIED }

/** Jedan rezultat pretrage sa TV-a. [key] se vraca TV-u (`SO key`) da ga pusti. */
data class TvResult(val key: String, val title: String, val subtitle: String, val source: String, val image: String?, /** Izbor otvara prozor sa linkovima. */ val links: Boolean = false)

/** Rezultati za upit [query]; [busy] = TV jos trazi. */
data class Results(val query: String = "", val busy: Boolean = false, val items: List<TvResult> = emptyList(), /** Tab za koji su: f / s / t. */ val kind: String = "") {
    companion object {
        fun parse(json: String): Results? = runCatching {
            val o = org.json.JSONObject(json)
            val arr = o.optJSONArray("items") ?: org.json.JSONArray()
            Results(
                query = o.optString("q"),
                kind = o.optString("m"),
                busy = o.optBoolean("busy"),
                items = (0 until arr.length()).map { i ->
                    val r = arr.getJSONObject(i)
                    TvResult(r.optString("k"), r.optString("t"), r.optString("s"), r.optString("b"), r.optString("i").takeIf { it.isNotBlank() }, r.optBoolean("l"))
                },
            )
        }.getOrNull()
    }
}

/** Sta je izabrano na TV-u: [tab] = live / movies / series / tube, [service] = oznaka servisa ili `all`. Prazno = TV jos nije javio. */
data class TvShelf(val tab: String = "", val service: String = "all") {
    /** Koju sekciju telefon treba da prikaze posle promene na TV-u, ako je sada na [shown]. Sam nikad ne ulazi u filtere. */
    fun follow(shown: String?): String? = when {
        shown == null || tab.isEmpty() || tab == shown -> shown
        shown in FILTERED && tab in FILTERED -> tab
        else -> null
    }

    companion object {
        /** Sekcije koje imaju filtere servisa. */
        val FILTERED = setOf("movies", "series")

        fun parse(text: String): TvShelf? = text.trim().split(' ').takeIf { it[0].isNotEmpty() }?.let { TvShelf(it[0], it.getOrNull(1) ?: "all") }
    }
}

data class StreamAddon(val key: Int, val name: String)
data class StreamLink(val title: String, val quality: String, val size: String, val seeds: String)
data class StreamEpisode(val id: String, val number: Int, val title: String)

/** Prozor sa dodacima i linkovima koji je otvoren na TV-u (`ST <json>`). */
data class Streams(
    val open: Boolean = false,
    val title: String = "",
    val subtitle: String = "",
    val image: String? = null,
    val series: Boolean = false,
    val seasons: List<Int> = emptyList(),
    val season: Int = 1,
    val episodes: List<StreamEpisode> = emptyList(),
    val episode: String = "",
    val addons: List<StreamAddon> = emptyList(),
    val addon: Int = -1,
    val links: List<StreamLink> = emptyList(),
    val busy: Boolean = false,
    val error: String = "",
) {
    companion object {
        fun parse(json: String): Streams? = runCatching {
            val o = org.json.JSONObject(json)
            fun <T> list(name: String, read: (org.json.JSONObject) -> T): List<T> =
                o.optJSONArray(name)?.let { a -> List(a.length()) { read(a.getJSONObject(it)) } }.orEmpty()
            Streams(
                open = o.optBoolean("open"), title = o.optString("t"), subtitle = o.optString("s"),
                image = o.optString("i").takeIf { it.startsWith("http") }, series = o.optBoolean("series"),
                seasons = o.optJSONArray("seasons")?.let { a -> List(a.length()) { a.getInt(it) } }.orEmpty(), season = o.optInt("season", 1),
                episodes = list("eps") { StreamEpisode(it.optString("k"), it.optInt("n"), it.optString("t")) }, episode = o.optString("ep"),
                addons = list("addons") { StreamAddon(it.optInt("k"), it.optString("n")) }, addon = o.optInt("addon", -1),
                links = list("links") { StreamLink(it.optString("t"), it.optString("q"), it.optString("z"), it.optString("p")) },
                busy = o.optBoolean("busy"), error = o.optString("err"),
            )
        }.getOrNull()
    }
}

/**
 * Veza sa launcherom na TV-u: jedan TCP socket (bez Nagle kasnjenja), komande se salju
 * redom iz reda cekanja. Ako veza pukne, sama se ponovo uspostavlja.
 */
class RemoteClient(context: Context) {
    // Device-protected storage: daljinski je pocetni ekran i pokrece se pre otkljucavanja (direct boot).
    private val prefs = context.createDeviceProtectedStorageContext().run {
        moveSharedPreferencesFrom(context, "tv")
        getSharedPreferences("tv", Context.MODE_PRIVATE)
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val outbox = Channel<String>(Channel.UNLIMITED)
    private var job: Job? = null
    @Volatile private var socket: Socket? = null

    private val _link = MutableStateFlow(Link.IDLE)
    val link: StateFlow<Link> = _link.asStateFlow()
    private val _tv = MutableStateFlow(load())
    val tv: StateFlow<Tv?> = _tv.asStateFlow()
    /** Jacina 0..1 kako je TV javio pri povezivanju. */
    private val _volume = MutableStateFlow(0.5f)
    val volume: StateFlow<Float> = _volume.asStateFlow()
    /** Jezik launchera na TV-u ("sr" / "en"); natpisi na telefonu ga prate. */
    private val _lang = MutableStateFlow(prefs.getString("lang", "sr") ?: "sr")
    val lang: StateFlow<String> = _lang.asStateFlow()
    private val _results = MutableStateFlow(Results())
    val results: StateFlow<Results> = _results.asStateFlow()

    private val _streams = MutableStateFlow(Streams())
    val streams: StateFlow<Streams> = _streams.asStateFlow()

    /** Sekcija i servis izabrani na TV-u (`M movies nfx`). */
    private val _shelf = MutableStateFlow(TvShelf())
    val shelf: StateFlow<TvShelf> = _shelf.asStateFlow()

    /** Otvori servis u sekciji; izbor se na telefonu vidi odmah, TV ga posle potvrdi. */
    fun openService(tab: String, service: String) {
        send("O $tab $service")
        _shelf.value = TvShelf(tab, service)
    }

    /** Odmah po dodiru na film: strana sa linkovima, dok TV ne javi svoj prozor. */
    fun expectStreams(r: TvResult) {
        _streams.value = Streams(open = true, title = r.title, subtitle = r.subtitle, image = r.image, busy = true)
    }

    /** Zatvori prozor sa linkovima i na TV-u. */
    fun closeStreams() {
        send("LX")
        _streams.value = Streams()
    }

    private fun setLang(code: String) {
        if (code != "sr" && code != "en") return
        _lang.value = code
        prefs.edit().putString("lang", code).apply()
    }

    private fun onLine(line: String) {
        when {
            line.startsWith("L ") -> setLang(line.drop(2).trim())
            line.startsWith("RS ") -> Results.parse(line.drop(3))?.let { _results.value = it }
            line.startsWith("M ") -> TvShelf.parse(line.drop(2))?.let { _shelf.value = it }
            line.startsWith("ST ") -> Streams.parse(line.drop(3))?.let { _streams.value = it }
        }
    }

    fun pair(tv: Tv) {
        save(tv)
        _tv.value = tv
        connect()
    }

    /** true kad je korisnik sam prekinuo vezu (tada se po povratku u aplikaciju ne povezuje sam). */
    @Volatile var userOffline = false
        private set

    fun connect() {
        userOffline = false
        val tv = _tv.value ?: return
        val old = job
        job = scope.launch {
            old?.cancelAndJoin()
            while (isActive) {
                _link.value = Link.CONNECTING
                try {
                    session(tv)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    // Prekid (zakljucan telefon / izlazak): ne diraj stanje, ono je vec IDLE.
                    throw e
                } catch (_: Exception) {
                }
                if (_link.value == Link.DENIED) break
                _link.value = Link.CONNECTING
                delay(800)
            }
        }
    }

    /** Privremeno bez veze (aplikacija u pozadini / zakljucan telefon). */
    fun pause() {
        val j = job
        job = null
        j?.cancel()
        runCatching { socket?.close() }
        _link.value = Link.IDLE
    }

    /** Korisnik je izabrao "Prekini vezu". */
    fun disconnect() {
        pause()
        userOffline = true
    }

    fun forget() {
        disconnect()
        prefs.edit().clear().putString("lang", _lang.value).apply()
        _tv.value = null
    }

    fun send(line: String) {
        if (_link.value == Link.CONNECTED) outbox.trySend(line)
    }

    private suspend fun session(tv: Tv) = coroutineScope {
        val s = Socket()
        socket = s
        try {
            sessionOn(s, tv)
        } finally {
            runCatching { s.close() }
        }
    }

    private suspend fun sessionOn(s: Socket, tv: Tv) = coroutineScope {
        s.tcpNoDelay = true
        runInterruptible { s.connect(InetSocketAddress(tv.host, tv.port), 3000) }
        val out = OutputStreamWriter(s.getOutputStream(), Charsets.UTF_8)
        val reader = BufferedReader(InputStreamReader(s.getInputStream(), Charsets.UTF_8))
        out.write("HELLO ${tv.token} ${URLEncoder.encode(Build.MODEL, "UTF-8")}\n")
        out.flush()
        val hello = runInterruptible { reader.readLine() } ?: return@coroutineScope
        if (hello == "DENIED") { _link.value = Link.DENIED; return@coroutineScope }
        if (!hello.startsWith("OK ")) return@coroutineScope
        val parts = hello.removePrefix("OK ").split('|')
        val name = parts.getOrNull(0)?.takeIf { it.isNotBlank() } ?: tv.name
        val wifi = parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: tv.wifi
        if (name != tv.name || wifi != tv.wifi) tv.copy(name = name, wifi = wifi).also { _tv.value = it; save(it) }
        val vol = parts.getOrNull(2)?.toFloatOrNull()
        val max = parts.getOrNull(3)?.toFloatOrNull()
        if (vol != null && max != null && max > 0f) _volume.value = (vol / max).coerceIn(0f, 1f)
        parts.getOrNull(4)?.let { setLang(it) }
        // Stare komande (iz vremena bez veze) se ne salju.
        while (outbox.tryReceive().isSuccess) Unit
        _link.value = Link.CONNECTED
        val readerJob = launch {
            runInterruptible { while (true) onLine(reader.readLine() ?: break) }
            throw java.io.IOException("closed")
        }
        val pinger = launch {
            while (isActive) { delay(4000); outbox.trySend("P") }
        }
        try {
            for (line in outbox) {
                out.write(line)
                out.write("\n")
                out.flush()
            }
        } finally {
            readerJob.cancel(); pinger.cancel()
        }
    }

    /** Prazni rezultate (nova pretraga na telefonu). */
    fun clearResults() { _results.value = Results() }

    private fun save(tv: Tv) = prefs.edit()
        .putString("h", tv.host).putInt("p", tv.port).putString("k", tv.token)
        .putString("n", tv.name).putString("w", tv.wifi).apply()

    private fun load(): Tv? {
        val h = prefs.getString("h", null) ?: return null
        val k = prefs.getString("k", null) ?: return null
        return Tv(h, prefs.getInt("p", 8642), k, prefs.getString("n", null) ?: "TV", prefs.getString("w", null))
    }
}
