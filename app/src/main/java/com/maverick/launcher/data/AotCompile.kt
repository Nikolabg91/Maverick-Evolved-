package com.maverick.launcher.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Brzi start i glatko listanje: APK nosi baseline profil, ali ga Android primeni tek u "idle" odrzavanju, koje se na
 * mnogim TV kutijama nikad ne desi. Zato Maverick posle svake instalacije sam trazi AOT prevod preko lokalnog ADB-a.
 * Kljuc je vreme instalacije, ne verzija: i ponovna instalacija iste verzije brise prevedeni kod.
 * Bez ADB-a ostaje sistemu. Proces radi dalje, prevedeni kod vazi od sledeceg starta.
 */
object AotCompile {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun start(context: Context) {
        val app = context.applicationContext
        val installed = runCatching { app.packageManager.getPackageInfo(app.packageName, 0).lastUpdateTime }.getOrNull() ?: return
        val prefs = app.getSharedPreferences("aot", Context.MODE_PRIVATE)
        if (prefs.getLong("installed", 0) == installed) return
        scope.launch {
            delay(20_000) // prvo ekran i sadrzaj
            val adb = LocalAdb.get(app)
            if (!adb.portOpen()) return@launch
            val out = adb.shellOrNull("cmd package compile -m $MODE -f ${app.packageName}")
            DebugLog.log("aot", "$MODE compile: ${out?.trim() ?: "failed"}")
            if (out?.contains("Success") == true) prefs.edit().putLong("installed", installed).apply()
        }
    }

    /** Po baseline profilu. Pun "speed" nema svrhe: Android ga za aktivni launcher sam spusti na speed-profile. */
    private const val MODE = "speed-profile"
}
