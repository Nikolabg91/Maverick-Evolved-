package com.maverick.launcher.remote

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.view.KeyEvent
import com.maverick.launcher.data.LocalAdb
import com.maverick.launcher.data.SearchKind
import dadb.AdbKeyPair
import dadb.AdbShellStream
import dadb.Dadb
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import kotlin.concurrent.thread
import kotlin.math.roundToInt

/** Pretraga sa telefona: isti tabovi kao na TV-u (filmovi / serije / Tube). [go] = predji na rezultate. */
data class RemoteSearch(val kind: SearchKind, val query: String, val go: Boolean = false, val music: Boolean = false) {
    companion object {
        /** `S <slovo> <upit>`: f filmovi, s serije, t Tube; m (sve) i a (muzika) salje stari daljinski. */
        fun parse(line: String) = RemoteSearch(
            kind = when (line.getOrNull(2)) {
                'f' -> SearchKind.MOVIES
                's' -> SearchKind.SERIES
                't' -> SearchKind.TUBE
                else -> SearchKind.ALL
            },
            query = line.drop(4), music = line.getOrNull(2) == 'a',
        )
    }
}

/** Sekcija i servis za telefon, istim recima kao u komandi `O`: `movies nfx`, `live all`. */
fun remoteShelf(tab: com.maverick.launcher.data.MediaTab, service: com.maverick.launcher.data.StreamingService?): String = when (tab) {
    com.maverick.launcher.data.MediaTab.LIVE -> "live"
    com.maverick.launcher.data.MediaTab.MOVIES -> "movies"
    com.maverick.launcher.data.MediaTab.SERIES -> "series"
    com.maverick.launcher.data.MediaTab.YOUTUBE -> "tube"
} + " " + (service?.code ?: "all")

/** Ostale komande sa telefona koje izvrsava launcher (kad je napred). */
sealed interface RemoteAction {
    /** `O tv`: TV aplikacija na podesenom profilu; `O live|movies|series|tube`: sekcija launchera. */
    data class Open(val section: String) : RemoteAction {
        /** `O movies nfx`: i servis u sekciji (oznaka iz [com.maverick.launcher.data.StreamingService] ili `all`). */
        val service: String? get() = section.substringAfter(' ', "").ifEmpty { null }
    }
    /** `SO <kljuc>`: pusti rezultat pretrage (kljuc = "<id stavke>-<id izvora>"). */
    data class OpenResult(val key: String) : RemoteAction
    /**
     * Prozor sa linkovima: `LS <sezona>`, `LE <epizoda>`, `LA <dodatak>`, `LP <dodatak> <link>` (pusti), `LX` (zatvori).
     * Dodatak i link su redni brojevi iz `ST`.
     */
    data class Link(val command: Char, val args: List<String>) : RemoteAction
}

/** Stanje daljinskog za QR prozor. */
data class RemoteState(
    val running: Boolean = false,
    val host: String? = null,
    val port: Int = RemoteServer.PORT,
    val phones: List<String> = emptyList(),
    /** null = jos nije probano; false = ADB nije dozvoljen (tasteri ne mogu u druge aplikacije). */
    val injectorReady: Boolean? = null,
    val wifiName: String? = null,
)

/**
 * Server za aplikaciju mEvolved (daljinski) na telefonu (ista Wi-Fi mreza).
 * Protokol: TCP, tekstualne linije. Telefon: `HELLO <token> <ime>`; TV: `OK <ime TV-a>|<wifi>|<jacina>|<max>|<jezik sr/en>`.
 * Telefon → TV: `D/R/U/K <keycode>`, `T <tekst>`, `V <0..1000>`, `S f|s|t <upit>`, `SG`, `SO <kljuc>`,
 * `O tv|live|movies|series|tube|optimize`, `O movies|series <servis|all>`, `LS/LE/LA/LP/LX` (izbor linka, vidi [RemoteAction.Link]), `P` (ping).
 * TV → telefon: `P`, `L sr|en` (promena jezika), `RS <json>` (rezultati pretrage, [remoteResultsJson]),
 * `M <sekcija> <servis|all>` (sta je izabrano na TV-u, [remoteShelf]), `ST <json>` (prozor sa linkovima, [remoteStreamsJson]).
 */
object RemoteServer {
    const val PORT = 8642
    private val _state = MutableStateFlow(RemoteState())
    val state: StateFlow<RemoteState> = _state.asStateFlow()
    private lateinit var app: Context
    private var server: ServerSocket? = null
    private val clients = CopyOnWriteArrayList<Client>()
    private val injectorExec = Executors.newSingleThreadExecutor()
    @Volatile private var injector: AdbShellStream? = null
    @Volatile private var injectorDadb: Dadb? = null
    private var virtualVolume = 500
    private var lastSearch = RemoteSearch(SearchKind.ALL, "")

    /** The launcher already decided (once per process, i.e. per boot) whether to open the QR by itself. */
    @Volatile var autoQrDone = false

    /** Jezik launchera (sr/en) – telefon po njemu menja natpise. */
    @Volatile private var language = "sr"

    fun setLanguage(code: String) {
        if (code == language) return
        language = code
        broadcast("L $code")
    }

    /** Rezultati pretrage za telefon (JSON u jednom redu). */
    fun publishResults(json: String) = broadcast("RS $json")

    @Volatile private var streams = remoteStreamsJson(null)

    /** Prozor sa linkovima (i zatvoren); telefon koji se tek poveze dobija poslednje stanje. */
    fun publishStreams(json: String) {
        streams = json
        broadcast("ST $json")
    }

    @Volatile private var shelf = remoteShelf(com.maverick.launcher.data.MediaTab.LIVE, null)

    /** Izabrana sekcija i servis na TV-u. */
    fun publishShelf(value: String) {
        shelf = value
        broadcast("M $value")
    }

    private fun broadcast(line: String) {
        if (clients.isEmpty()) return
        injectorExec.execute { clients.forEach { send(it, line) } }
    }

    /** Komande sa telefona koje izvrsava launcher (otvori sekciju, pusti rezultat). */
    val actions = kotlinx.coroutines.flow.MutableSharedFlow<RemoteAction>(extraBufferCapacity = 16)

    /** Pretrage sa telefona (launcher ih prikazuje na ekranu Pretraga). */
    val searches = kotlinx.coroutines.flow.MutableSharedFlow<RemoteSearch>(extraBufferCapacity = 32)

    /** Dovedi launcher na ekran (Home), npr. kad telefon pokrene pretragu iz druge aplikacije. */
    fun pressHome() = injectorExec.execute { forward("K 3") }

    private class Client(val socket: Socket, val name: String, val out: OutputStreamWriter)

    val token: String by lazy {
        val prefs = app.getSharedPreferences("remote", Context.MODE_PRIVATE)
        prefs.getString("token", null) ?: ByteArray(12).also { SecureRandom().nextBytes(it) }
            .joinToString("") { "%02x".format(it) }.also { prefs.edit().putString("token", it).apply() }
    }

    val deviceName: String
        get() = runCatching { Settings.Global.getString(app.contentResolver, Settings.Global.DEVICE_NAME) }.getOrNull()
            ?.takeIf { it.isNotBlank() } ?: Build.MODEL

    fun start(context: Context) {
        if (server != null) return
        app = context.applicationContext
        thread(name = "remote-server", isDaemon = true) {
            val ss = runCatching { ServerSocket(PORT) }.getOrElse { runCatching { ServerSocket(PORT + 1) }.getOrNull() } ?: return@thread
            server = ss
            _state.value = _state.value.copy(running = true, port = ss.localPort, host = localIp())
            while (!ss.isClosed) {
                val s = runCatching { ss.accept() }.getOrNull() ?: continue
                thread(name = "remote-client", isDaemon = true) { serve(s) }
            }
        }
    }

    /** Osvezi IP/Wi-Fi (poziva QR prozor) i unapred pokreni ubacivanje tastera. */
    suspend fun refresh() {
        _state.value = _state.value.copy(host = localIp())
        refreshWifi()
        injectorExec.execute { ensureInjector() }
    }

    /** Ime Wi-Fi mreze (SSID) – shell ga vidi bez dozvole za lokaciju. */
    private suspend fun refreshWifi() {
        if (_state.value.wifiName != null) return
        val ssid = LocalAdb.get(app).shellOrNull("cmd wifi status")
            ?.let { Regex("connected to \"([^\"]+)\"").find(it)?.groupValues?.get(1) }
        if (ssid != null) _state.value = _state.value.copy(wifiName = ssid)
    }

    fun payload(s: RemoteState = _state.value): String? {
        val host = s.host ?: return null
        return connectUri(host, s.port, token, deviceName, s.wifiName)
    }

    /** Sadrzaj QR koda; telefon ga cita sa Uri.getQueryParameter (ime TV-a i Wi-Fi su URL-enkodovani). */
    fun connectUri(host: String, port: Int, token: String, name: String, wifi: String?): String {
        fun enc(v: String) = URLEncoder.encode(v, "UTF-8")
        return "maverick://connect?h=$host&p=$port&k=$token&n=${enc(name)}" + (wifi?.let { "&w=${enc(it)}" } ?: "")
    }

    private fun localIp(): String? = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .sortedBy { if (it.name.startsWith("wlan")) 0 else if (it.name.startsWith("eth")) 1 else 2 }
            .flatMap { it.inetAddresses.toList() }
            .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }?.hostAddress
    }.getOrNull()

    private fun serve(socket: Socket) {
        socket.tcpNoDelay = true
        val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
        val out = OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8)
        var client: Client? = null
        try {
            socket.soTimeout = 8_000
            val hello = reader.readLine()?.split(' ') ?: return
            if (hello.size < 2 || hello[0] != "HELLO" || hello[1] != token) {
                com.maverick.launcher.data.DebugLog.log("remote", "phone refused (wrong token)")
                out.write("DENIED\n"); out.flush(); return
            }
            socket.soTimeout = 0
            val name = hello.getOrNull(2)?.let { URLDecoder.decode(it, "UTF-8") } ?: "Telefon"
            client = Client(socket, name, out).also { clients += it }
            com.maverick.launcher.data.DebugLog.log("remote", "phone connected: $name")
            publishClients()
            if (_state.value.wifiName == null) runCatching { kotlinx.coroutines.runBlocking { refreshWifi() } }
            val (vol, max) = volume()
            send(client, "OK ${deviceName}|${_state.value.wifiName.orEmpty()}|$vol|$max|$language")
            send(client, "M $shelf")
            send(client, "ST $streams")
            injectorExec.execute { ensureInjector() }
            while (true) {
                val line = reader.readLine() ?: break
                handle(client, line)
            }
        } catch (_: Exception) {
        } finally {
            client?.let { clients -= it; com.maverick.launcher.data.DebugLog.log("remote", "phone disconnected: ${it.name}") }
            publishClients()
            runCatching { socket.close() }
        }
    }

    private fun publishClients() {
        _state.value = _state.value.copy(phones = clients.map { it.name })
    }

    private fun send(c: Client, line: String) {
        runCatching { synchronized(c.out) { c.out.write(line + "\n"); c.out.flush() } }
    }

    private fun handle(c: Client, line: String) {
        when (line.firstOrNull()) {
            'P' -> send(c, "P")
            'V' -> setVolume(line.drop(2).trim().toIntOrNull() ?: return)
            // "S f|s|t upit", "SG" = predji na rezultate.
            'S' -> {
                if (line.startsWith("SO ")) { actions.tryEmit(RemoteAction.OpenResult(line.drop(3).trim())); return }
                lastSearch = if (line.startsWith("SG")) lastSearch.copy(go = true)
                else RemoteSearch.parse(line)
                searches.tryEmit(lastSearch)
            }
            'O' -> actions.tryEmit(RemoteAction.Open(line.drop(2).trim()))
            'L' -> actions.tryEmit(RemoteAction.Link(line.getOrNull(1) ?: return, line.drop(3).split(' ').filter { it.isNotEmpty() }))
            'D', 'R', 'U', 'K', 'T' -> injectorExec.execute { forward(line) }
        }
    }

    private fun forward(line: String) {
        val s = ensureInjector()
        if (s != null) {
            val ok = runCatching { s.write(line + "\n") }.isSuccess
            if (ok) return
            closeInjector()
            ensureInjector()?.let { runCatching { it.write(line + "\n") } }
        }
    }

    /** Pokrece pomocni proces (jednom); vraca null ako ADB nije dozvoljen. */
    private fun ensureInjector(): AdbShellStream? {
        injector?.let { return it }
        return runCatching {
            val dir = File(app.filesDir, "adb")
            val priv = File(dir, "adbkey")
            val pub = File(dir, "adbkey.pub")
            if (!priv.exists() || !pub.exists()) { dir.mkdirs(); AdbKeyPair.generate(priv, pub) }
            val key = AdbKeyPair.read(priv, pub)
            val d = Dadb.create("127.0.0.1", 5555, key, 4_000, 0)
            val apk = app.applicationInfo.sourceDir
            val stream = d.openShell("CLASSPATH=$apk exec app_process /system/bin com.maverick.launcher.remote.Injector")
            injectorDadb = d
            injector = stream
            _state.value = _state.value.copy(injectorReady = true)
            // Citaj izlaz u pozadini (da se bafer ne napuni); kraj = proces je pao.
            thread(isDaemon = true) {
                runCatching { while (true) stream.read() }
                if (injector === stream) closeInjector()
            }
            stream
        }.getOrElse {
            _state.value = _state.value.copy(injectorReady = false)
            null
        }
    }

    private fun closeInjector() {
        runCatching { injector?.close() }
        runCatching { injectorDadb?.close() }
        injector = null
        injectorDadb = null
    }

    private fun volume(): Pair<Int, Int> {
        val am = app.getSystemService(AudioManager::class.java)
        if (am.isVolumeFixed) return virtualVolume to 1000
        return am.getStreamVolume(AudioManager.STREAM_MUSIC) to am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    }

    /** Jacina 0..1000. Ako TV kontrolise jacinu preko HDMI (fiksna), salje VOLUME +/- korake. */
    private fun setVolume(permille: Int) {
        val v = permille.coerceIn(0, 1000)
        val am = app.getSystemService(AudioManager::class.java)
        if (!am.isVolumeFixed) {
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val target = (v / 1000f * max).roundToInt()
            if (target != am.getStreamVolume(AudioManager.STREAM_MUSIC)) {
                runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI) }
            }
            return
        }
        val steps = ((v - virtualVolume) / 1000f * 15f).roundToInt()
        if (steps == 0) return
        virtualVolume += (steps * 1000f / 15f).roundToInt()
        val code = if (steps > 0) KeyEvent.KEYCODE_VOLUME_UP else KeyEvent.KEYCODE_VOLUME_DOWN
        repeat(kotlin.math.abs(steps)) { injectorExec.execute { forward("K $code") } }
    }
}
