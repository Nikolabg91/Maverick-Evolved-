package com.maverick.remote

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Updates of the phone remote: `releases/latest.json` on GitHub (entry "remote") names the newest APK.
 * Checked when the app starts; the APK is downloaded and handed to the system installer (the user confirms;
 * the first time Android asks to allow installs from mEvolved).
 */
object RemoteUpdater {
    private const val BASE = "https://raw.githubusercontent.com/Nikolabg91/Maverick-Evolved-/main/releases/"

    data class Info(val code: Long, val name: String, val url: String, val notes: String)

    fun currentCode(context: Context): Long {
        val p = context.packageManager.getPackageInfo(context.packageName, 0)
        return if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else @Suppress("DEPRECATION") p.versionCode.toLong()
    }

    /** Zahtev za proveru: (brojac, rucno). Automatski pri svakom povratku u aplikaciju, rucno iz ⋮ menija. */
    val requests = kotlinx.coroutines.flow.MutableStateFlow(0 to false)
    private var lastAuto = 0L

    fun request(manual: Boolean) {
        // Automatski najvise jednom na sat (daljinski moze danima da radi kao pocetni ekran telefona).
        if (!manual && System.currentTimeMillis() - lastAuto < 3_600_000L) return
        if (!manual) lastAuto = System.currentTimeMillis()
        requests.value = (requests.value.first + 1) to manual
    }

    /** null = nema nove verzije; izuzetak = nije moglo da se proveri (mreza). */
    suspend fun check(context: Context, lang: String): Info? = withContext(Dispatchers.IO) {
        run {
            val conn = (URL(BASE + "latest.json?t=" + System.currentTimeMillis() / 600_000).openConnection() as HttpURLConnection)
                .apply { connectTimeout = 8_000; readTimeout = 8_000; useCaches = false }
            val o = try { JSONObject(conn.inputStream.bufferedReader().use { it.readText() }) } finally { conn.disconnect() }
                .optJSONObject("remote") ?: return@run null
            val code = o.getLong("versionCode")
            if (code <= currentCode(context)) return@run null
            val apk = o.getString("apk")
            val notes = o.optJSONObject("notes")?.let { it.optString(lang).ifBlank { it.optString("en") } }.orEmpty()
            Info(code, o.optString("versionName", code.toString()), if (apk.startsWith("http")) apk else BASE + apk, notes)
        }
    }

    suspend fun downloadAndInstall(context: Context, info: Info, progress: (Int) -> Unit) = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "update").apply { deleteRecursively(); mkdirs() }
        val file = File(dir, "remote-${info.code}.apk")
        val conn = (URL(info.url).openConnection() as HttpURLConnection).apply { connectTimeout = 10_000; readTimeout = 30_000 }
        try {
            if (conn.responseCode != 200) throw IllegalStateException("HTTP ${conn.responseCode}")
            val total = conn.contentLengthLong
            conn.inputStream.use { input ->
                file.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (total > 0) progress((done * 100 / total).toInt())
                    }
                }
            }
        } finally { conn.disconnect() }
        val archive = context.packageManager.getPackageArchiveInfo(file.path, 0)
        if (archive?.packageName != context.packageName) throw IllegalStateException("APK?")
        val installer = context.packageManager.packageInstaller
        val id = installer.createSession(PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL))
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0, file.length()).use { out -> file.inputStream().use { it.copyTo(out) }; session.fsync(out) }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            session.commit(PendingIntent.getBroadcast(context, id, Intent(context, UpdateReceiver::class.java), flags).intentSender)
        }
    }
}

/** The installer needs the user's OK -> show its confirmation screen. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1) == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            @Suppress("DEPRECATION") val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
            context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

/** Calm pill at the top: "New version x · Update · ✕". "✕" hides it for that version. */
@Composable
fun UpdateBanner(lang: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val s = RStrings.of(lang)
    val prefs = remember {
        // Kao pocetni ekran krece pre otkljucavanja telefona: obicna podesavanja tada jos nisu dostupna (rusilo se pri paljenju).
        context.createDeviceProtectedStorageContext().getSharedPreferences("update", Context.MODE_PRIVATE)
    }
    var info by remember { mutableStateOf<RemoteUpdater.Info?>(null) }
    var progress by remember { mutableStateOf<Int?>(null) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val req by RemoteUpdater.requests.collectAsState()
    LaunchedEffect(lang, req) {
        val (n, manual) = req
        if (n == 0) return@LaunchedEffect
        val found = runCatching { RemoteUpdater.check(context, lang) }
        // Rucna provera prikazuje i preskocenu verziju i kaze kad nema nove.
        info = found.getOrNull()?.takeIf { manual || it.code != prefs.getLong("skipped", 0) } ?: info
        if (manual && found.getOrNull() == null) {
            android.widget.Toast.makeText(context, if (found.isFailure) s.updateCheckFailed else s.updateNone, android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    AnimatedVisibility(
        info != null,
        modifier = modifier.safeDrawingPadding(),
        enter = fadeIn() + slideInVertically { -it },
        exit = fadeOut() + slideOutVertically { -it },
    ) {
        val i = info ?: return@AnimatedVisibility
        val shape = RoundedCornerShape(22.dp)
        Row(
            Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .background(Color(0xF21C1E21), shape)
                .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
                .padding(start = 18.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                BasicText("${s.updateAvailable} ${i.name}", style = label(14f, FontWeight.SemiBold, alpha = 0.95f, spacing = 0.2f))
                val sub = when {
                    progress != null -> "${s.updateDownloading} $progress %"
                    failed -> s.updateFailed
                    else -> i.notes
                }
                if (sub.isNotBlank()) BasicText(sub, style = label(12f, alpha = 0.6f, spacing = 0.1f), maxLines = 2)
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .background(Color.White.copy(alpha = 0.92f), RoundedCornerShape(50))
                    .clickable {
                        if (progress != null) return@clickable
                        failed = false
                        progress = 0
                        scope.launch {
                            runCatching { RemoteUpdater.downloadAndInstall(context, i) { p -> progress = p } }
                                .onFailure { failed = true }
                            progress = null
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 9.dp),
            ) { BasicText(s.updateNow, style = label(13f, FontWeight.SemiBold, alpha = 1f).copy(color = Color(0xFF111214))) }
            Box(
                Modifier.clickable { prefs.edit().putLong("skipped", i.code).apply(); info = null }.padding(horizontal = 12.dp, vertical = 9.dp),
            ) { BasicText("✕", style = label(15f, alpha = 0.6f)) }
        }
    }
}
