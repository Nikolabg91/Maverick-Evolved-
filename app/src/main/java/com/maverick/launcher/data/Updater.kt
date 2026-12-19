package com.maverick.launcher.data

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** A newer release from `releases/latest.json` in the public GitHub repo. */
data class UpdateInfo(val versionCode: Long, val versionName: String, val url: String, val notes: String)

data class UpdateState(
    val currentName: String = "",
    val available: UpdateInfo? = null,
    val checking: Boolean = false,
    /** 0..100 while downloading, null otherwise. */
    val progress: Int? = null,
    val error: String? = null,
    /** Last check found nothing newer. */
    val upToDate: Boolean = false,
)

/**
 * Updates: the newest release is described by `releases/latest.json` on GitHub (main branch), with one entry for
 * the launcher and one for the phone remote. The launcher downloads its APK and installs it through local ADB
 * (silent, the system restarts the Home app); without ADB the system installer asks for confirmation.
 */
object Updater {
    private const val GITHUB = "https://raw.githubusercontent.com/Nikolabg91/Maverick-Evolved-/main/releases/"

    /** Testing a release before it is pushed: `setprop debug.maverick.update_base http://pc:8000/` (gone after reboot). */
    private val BASE: String
        get() = runCatching {
            Class.forName("android.os.SystemProperties").getMethod("get", String::class.java).invoke(null, "debug.maverick.update_base") as String
        }.getOrNull()?.takeIf { it.startsWith("http") }?.let { if (it.endsWith("/")) it else "$it/" } ?: GITHUB
    private val MANIFEST get() = BASE + "latest.json"

    fun currentVersion(context: Context): Pair<Long, String> {
        val p = context.packageManager.getPackageInfo(context.packageName, 0)
        val code = if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else @Suppress("DEPRECATION") p.versionCode.toLong()
        return code to (p.versionName ?: "")
    }

    /** [key] = "launcher" or "remote"; [lang] = "sr" / "en". Null = nothing newer than [currentCode]. */
    suspend fun check(key: String, currentCode: Long, lang: String): UpdateInfo? = withContext(Dispatchers.IO) {
        val conn = (URL(MANIFEST + "?t=" + System.currentTimeMillis() / 600_000).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000; readTimeout = 8_000; useCaches = false
        }
        val json = try { conn.inputStream.bufferedReader().use { it.readText() } } finally { conn.disconnect() }
        // Izdanje za ovaj launcher jos ne postoji u latest.json: nema nista novo.
        val o = JSONObject(json).optJSONObject(key) ?: return@withContext null
        val code = o.getLong("versionCode")
        DebugLog.log("update", "$key: latest $code, installed $currentCode")
        if (code <= currentCode) return@withContext null
        val apk = o.getString("apk")
        val notes = o.optJSONObject("notes")?.let { it.optString(lang).ifBlank { it.optString("en") } }.orEmpty()
        UpdateInfo(code, o.optString("versionName", code.toString()), if (apk.startsWith("http")) apk else BASE + apk, notes)
    }

    suspend fun download(context: Context, info: UpdateInfo, progress: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "update").apply { deleteRecursively(); mkdirs() }
        val file = File(dir, "maverick-${info.versionCode}.apk")
        val conn = (URL(info.url).openConnection() as HttpURLConnection).apply { connectTimeout = 10_000; readTimeout = 30_000 }
        try {
            if (conn.responseCode != 200) throw IllegalStateException("HTTP ${conn.responseCode}")
            val total = conn.contentLengthLong
            conn.inputStream.use { input ->
                file.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    var last = -1
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (total > 0) { val pct = (done * 100 / total).toInt(); if (pct != last) { last = pct; progress(pct) } }
                    }
                }
            }
        } finally { conn.disconnect() }
        // Must be a real APK of this app, signed like the installed one (the system checks the signature too).
        val pm = context.packageManager
        val archive = pm.getPackageArchiveInfo(file.path, 0) ?: throw IllegalStateException("APK?")
        if (archive.packageName != context.packageName) throw IllegalStateException("APK: ${archive.packageName}")
        file
    }

    /** Silent install through local ADB, else the system installer (asks the user). */
    suspend fun install(context: Context, file: File) {
        val viaAdb = runCatching { LocalAdb.get(context).install(file) }
        if (viaAdb.isSuccess) return
        sessionInstall(context, file)
    }

    fun sessionInstall(context: Context, file: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0, file.length()).use { out -> file.inputStream().use { it.copyTo(out) }; session.fsync(out) }
            val intent = Intent(context, UpdateReceiver::class.java)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            session.commit(PendingIntent.getBroadcast(context, id, intent, flags).intentSender)
        }
    }
}

/** The installer needs the user's OK -> show its confirmation screen. */
class UpdateReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1) == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            @Suppress("DEPRECATION") val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
            context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
