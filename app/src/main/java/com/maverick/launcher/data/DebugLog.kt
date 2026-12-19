package com.maverick.launcher.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileWriter
import java.net.ServerSocket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

/**
 * Dijagnostika (Podesavanja -> Opste -> Dijagnostika): kad je ukljucena, Maverick pise log u fajl
 * (Android/data/com.maverick.launcher/files/logs/maverick.log, najvise ~2 x 1,5 MB):
 *  - zaglavlje sa stanjem uredjaja (model, Android, podrazumevani launcher, ADB, retail rezim...),
 *  - sopstvene dogadjaje ([log]: podesavanje launchera, ADB komande, Home servis, azuriranje, daljinski...),
 *  - logcat sopstvenog procesa (greske, upozorenja sistema za Maverick) i padove (stack trace).
 * Log se moze otvoriti na telefonu (QR -> mali HTTP server na lokalnoj mrezi), sacuvati u Download ili povuci ADB-om.
 */
object DebugLog {
    data class State(val enabled: Boolean = false, val bytes: Long = 0)

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private const val TAG = "MaverickDbg"
    private const val MAX_BYTES = 1_500_000L
    private lateinit var app: Context
    private val lock = Any()
    private var writer: FileWriter? = null
    private var written = 0L
    private var reported = 0L
    private var logcat: Process? = null
    private val time = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)

    val enabled: Boolean get() = _state.value.enabled

    private val prefs get() = app.getSharedPreferences("debug", Context.MODE_PRIVATE)
    val dir: File get() = File(app.getExternalFilesDir(null) ?: app.filesDir, "logs")
    private val current: File get() = File(dir, "maverick.log")
    private val previous: File get() = File(dir, "maverick.1.log")

    /** Iz [com.maverick.launcher.MaverickApp.onCreate]: hvatanje padova i nastavak loga ako je bio ukljucen. */
    fun init(context: Context) {
        app = context.applicationContext
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            if (enabled) {
                log("CRASH", "Uncaught exception in thread ${t.name}", e)
                synchronized(lock) { runCatching { writer?.flush() } }
            }
            prev?.uncaughtException(t, e)
        }
        if (prefs.getBoolean("on", false)) start("process start") else refreshSize()
    }

    fun setEnabled(on: Boolean) {
        if (on == enabled) return
        prefs.edit().putBoolean("on", on).apply()
        if (on) start("turned on") else stop()
    }

    /** Dogadjaj u log (samo kad je dijagnostika ukljucena; uvek i u logcat). */
    fun log(tag: String, message: String, error: Throwable? = null) {
        android.util.Log.d(TAG, "$tag: $message", error)
        if (!enabled) return
        val line = buildString {
            append(time.format(Date())).append("  ").append(tag.padEnd(8)).append("  ").append(message)
            if (error != null) append('\n').append(android.util.Log.getStackTraceString(error).trimEnd())
            append('\n')
        }
        write(line)
    }

    private fun write(text: String) = synchronized(lock) {
        val w = writer ?: return
        runCatching {
            w.write(text)
            w.flush()
            written += text.length
            if (written > MAX_BYTES) rotate()
        }
        // velicina za prikaz u podesavanjima: na svakih ~4 KB
        if (written - reported > 4096 || written < reported) { reported = written; refreshSize() }
    }

    private fun rotate() {
        runCatching { writer?.close() }
        previous.delete()
        current.renameTo(previous)
        writer = FileWriter(current, true)
        written = 0
    }

    private fun start(reason: String) {
        synchronized(lock) {
            dir.mkdirs()
            if (current.length() > MAX_BYTES) { previous.delete(); current.renameTo(previous) }
            writer = runCatching { FileWriter(current, true) }.getOrNull()
            written = current.length()
        }
        _state.value = State(enabled = true, bytes = sizeBytes())
        // zaglavlje (upiti paketa, ADB port) nikad na glavnoj niti
        thread(name = "debuglog-start", isDaemon = true) {
            write("\n===== Maverick log ($reason) =====\n${header()}\n")
            startLogcat()
        }
    }

    private fun stop() {
        log("log", "Logging turned off")
        runCatching { logcat?.destroy() }
        logcat = null
        synchronized(lock) {
            runCatching { writer?.close() }
            writer = null
        }
        _state.value = State(enabled = false, bytes = sizeBytes())
    }

    /** Logcat ovog procesa, upozorenja i greske (bez nasih [log] linija, one su vec u fajlu); prvo poslednjih 300 linija. */
    private fun startLogcat() {
        runCatching { logcat?.destroy() }
        logcat = runCatching {
            Runtime.getRuntime().exec(arrayOf("logcat", "-v", "threadtime", "-T", "300", "--pid=${android.os.Process.myPid()}", "$TAG:S", "*:W"))
        }.getOrNull()
        val p = logcat ?: return
        thread(name = "debuglog-logcat", isDaemon = true) {
            runCatching {
                p.inputStream.bufferedReader().forEachLine { if (enabled) write("logcat    $it\n") }
            }
        }
    }

    /** Stanje uredjaja na pocetku loga (bez IP adresa i bez imena mreze). */
    private fun header(): String = runCatching {
        val (code, name) = Updater.currentVersion(app)
        val sys = LauncherSystem
        listOf(
            "Maverick" to "$name ($code)",
            "Device" to "${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE}, ${Build.HARDWARE})",
            "Android" to "${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}), ABIs ${Build.SUPPORTED_ABIS.joinToString()}",
            "Build" to Build.DISPLAY,
            "Default home" to (sys.defaultHome(app) ?: "none (chooser)"),
            "Maverick is default" to sys.isDefault(app).toString(),
            "Home button service on" to sys.isAccessibilityEnabled(app).toString(),
            "Other launchers" to sys.launchers(app).joinToString { it.packageName }.ifBlank { "none" },
            "Stock launchers" to sys.stockLaunchers(app).joinToString { "${it.packageName}=${if (it.enabled) "on" else "off"}${if (it.guarded) " (guarded)" else ""}" }.ifBlank { "none" },
            "Accessibility services" to sys.accessibilityServices(app).ifBlank { "none" },
            "Network ADB port open" to LocalAdb.get(app).portOpen().toString(),
            "Retail / demo mode" to sys.isDemoMode(app).toString(),
            "Debugging blocked by policy" to sys.isDebugBlocked(app).toString(),
            "Vulkan" to sysProp("ro.hardware.vulkan"),
        ).joinToString("\n") { (k, v) -> "  $k: $v" }
    }.getOrElse { "  (header failed: ${it.message})" }

    private fun sysProp(key: String): String = runCatching {
        Class.forName("android.os.SystemProperties").getMethod("get", String::class.java).invoke(null, key) as String
    }.getOrDefault("").ifBlank { "-" }

    private fun sizeBytes() = runCatching { current.length() + previous.length() }.getOrDefault(0L)

    private fun refreshSize() {
        _state.value = _state.value.copy(bytes = sizeBytes())
    }

    /** Ceo log (starije pa novije). */
    fun text(): String = synchronized(lock) {
        runCatching { writer?.flush() }
        listOf(previous, current).filter { it.exists() }.joinToString("") { it.readText() }
    }

    fun clear() {
        synchronized(lock) {
            previous.delete()
            runCatching { writer?.close() }
            current.delete()
            writer = if (enabled) runCatching { FileWriter(current, true) }.getOrNull() else null
            written = 0
        }
        if (enabled) write("===== Maverick log (cleared) =====\n${header()}\n")
        refreshSize()
    }

    /** Kopija u Download (Android 10+); vraca ime fajla ili null. */
    fun saveToDownloads(): String? {
        if (Build.VERSION.SDK_INT < 29) return null
        val name = "maverick-log-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())}.txt"
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "text/plain")
            }
            val uri = app.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            app.contentResolver.openOutputStream(uri)?.use { it.write(text().toByteArray()) }
            name
        }.getOrNull()
    }

    // ---------- Pregled na telefonu ----------

    private var server: ServerSocket? = null
    private var token = ""
    private val _viewer = MutableStateFlow<String?>(null)
    /** Adresa loga za telefon dok je pregled otvoren (QR na TV-u); null = zatvoren. */
    val viewer: StateFlow<String?> = _viewer.asStateFlow()

    /** Pokrene mali HTTP server (lokalna mreza) i vrati adresu loga, ili null ako TV nema IP adresu. */
    fun startViewer(host: String?): String? {
        host ?: return null
        stopViewer()
        token = java.util.UUID.randomUUID().toString().take(8)
        val ss = runCatching { ServerSocket(0) }.getOrNull() ?: return null
        server = ss
        thread(name = "debuglog-http", isDaemon = true) {
            while (!ss.isClosed) {
                val s = runCatching { ss.accept() }.getOrNull() ?: continue
                thread(isDaemon = true) {
                    runCatching {
                        s.soTimeout = 5_000
                        val request = s.getInputStream().bufferedReader().readLine().orEmpty()
                        val ok = request.startsWith("GET /$token")
                        val body = (if (ok) text().ifBlank { "(log is empty)" } else "Not found").toByteArray()
                        val head = "HTTP/1.1 ${if (ok) "200 OK" else "404 Not Found"}\r\n" +
                            "Content-Type: text/plain; charset=utf-8\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                        s.getOutputStream().apply { write(head.toByteArray()); write(body); flush() }
                    }
                    runCatching { s.close() }
                }
            }
        }
        log("log", "Phone viewer started")
        return "http://$host:${ss.localPort}/$token".also { _viewer.value = it }
    }

    fun stopViewer() {
        runCatching { server?.close() }
        server = null
        _viewer.value = null
    }
}
