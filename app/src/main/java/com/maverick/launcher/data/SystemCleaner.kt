package com.maverick.launcher.data

import android.app.ActivityManager
import android.content.Context
import android.provider.Settings
import kotlinx.coroutines.delay

data class CleanResult(val stoppedApps: Int, val freedMb: Long, val usedAdb: Boolean)

/**
 * Optimizacija: gasi aplikacije koje rade u pozadini i oslobadja RAM, bez diranja sistema.
 *  - force-stop samo za korisnicke (ne sistemske) aplikacije koje trenutno rade,
 *  - nikad: Maverick, podrazumevani launcher, tastatura, servisi pristupacnosti, aplikacija koja pusta zvuk/video,
 *  - zatim `am kill-all` (sistem sam gasi samo procese koje je bezbedno ugasiti).
 */
class SystemCleaner(private val context: Context, private val adb: LocalAdb) {

    suspend fun clean(): CleanResult {
        val before = availableMb()
        val output = runCatching {
            val third = adb.shell("pm list packages -3").lineSequence()
                .map { it.removePrefix("package:").trim() }.filter { it.isNotEmpty() }.toSet()
            val running = adb.shell("ps -A -o NAME").lineSequence()
                .map { it.trim().substringBefore(':') }.filter { it.isNotEmpty() }.toSet()
            val targets = (third intersect running) - protectedPackages()
            if (targets.isNotEmpty()) adb.shell(targets.joinToString("; ") { "am force-stop $it" })
            adb.shell("am kill-all")
            targets.size
        }
        if (output.isFailure) {
            // Bez ADB-a: samo ono sto Android dozvoljava obicnoj aplikaciji.
            val am = context.getSystemService(ActivityManager::class.java)
            val pm = context.packageManager
            pm.getInstalledApplications(0).forEach { runCatching { am.killBackgroundProcesses(it.packageName) } }
            return CleanResult(0, (availableMb() - before).coerceAtLeast(0), usedAdb = false)
        }
        delay(1200)
        return CleanResult(output.getOrDefault(0), (availableMb() - before).coerceAtLeast(0), usedAdb = true)
    }

    /** Memorija je tesna: sistem javlja lowMemory ili je slobodno manje od 20% RAM-a. */
    fun memoryTight(): Boolean {
        val info = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java).getMemoryInfo(info)
        return info.lowMemory || info.availMem < info.totalMem / 5
    }

    /**
     * Blago ciscenje (automatsko): samo kesirani pozadinski procesi, bez force-stop-a –
     * alarmi, poslovi, muzika i servisi u prvom planu ostaju netaknuti.
     */
    suspend fun gentle() {
        if (adb.shellOrNull("am kill-all") != null) return
        val am = context.getSystemService(ActivityManager::class.java)
        context.packageManager.getInstalledApplications(0)
            .filter { it.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM == 0 && it.packageName != context.packageName }
            .forEach { runCatching { am.killBackgroundProcesses(it.packageName) } }
    }

    private suspend fun protectedPackages(): Set<String> = buildSet {
        add(context.packageName)
        LauncherSystem.defaultHome(context)?.let(::add)
        LauncherSystem.accessibilityServices(context).split(':').filter { it.isNotBlank() }.forEach { add(it.substringBefore('/')) }
        Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.substringBefore('/')?.let(::add)
        addAll(playingMedia())
    }

    /** Paketi cija media sesija trenutno pusta (state=3) – muzika u pozadini se ne prekida. */
    private suspend fun playingMedia(): Set<String> {
        val dump = adb.shellOrNull("dumpsys media_session") ?: return emptySet()
        val playing = mutableSetOf<String>()
        var pkg: String? = null
        dump.lineSequence().forEach { line ->
            Regex("package=([\\w.]+)").find(line)?.let { pkg = it.groupValues[1] }
            if (line.contains("state=PlaybackState {state=3") || line.contains("state=PLAYING")) pkg?.let(playing::add)
        }
        return playing
    }

    private fun availableMb(): Long {
        val info = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java).getMemoryInfo(info)
        return info.availMem / (1024 * 1024)
    }
}
