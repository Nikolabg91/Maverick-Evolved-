package com.maverick.launcher.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Brzi start: APK nosi baseline profil (ProfileInstaller ga upise posle prvog pokretanja), ali Android ga
 * primeni tek u "idle" odrzavanju, koje se na mnogim TV kutijama nikad ne desi (na test TV-u ni posle 17 h).
 * Zato jednom po verziji, ~90 s posle starta, Maverick sam trazi AOT prevod preko lokalnog ADB-a
 * (`cmd package compile -m speed-profile`); bez ADB-a ostaje sistemu. Proces radi dalje, novi kod vazi od sledeceg starta.
 */
object AotCompile {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun start(context: Context) {
        val app = context.applicationContext
        val (code, _) = runCatching { Updater.currentVersion(app) }.getOrNull() ?: return
        val prefs = app.getSharedPreferences("aot", Context.MODE_PRIVATE)
        if (prefs.getLong("compiled", 0) == code) return
        scope.launch {
            delay(90_000)
            val adb = LocalAdb.get(app)
            if (!adb.portOpen()) return@launch
            val out = adb.shellOrNull("cmd package compile -m speed-profile ${app.packageName}")
            DebugLog.log("aot", "speed-profile compile for $code: ${out?.trim() ?: "failed"}")
            if (out?.contains("Success") == true) prefs.edit().putLong("compiled", code).apply()
        }
    }
}
