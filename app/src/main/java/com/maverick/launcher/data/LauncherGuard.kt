package com.maverick.launcher.data

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Keeps other launchers from taking Home back while Maverick is the default launcher.
 *
 * Some launchers (tvOS Launcher) run an accessibility service that reopens them whenever another Home app
 * shows up, and hold WRITE_SECURE_SETTINGS, so they switch that service back on at boot even after the user
 * turned it off. While Maverick holds Home, any such service that appears is switched off again through
 * local ADB, its launcher loses WRITE_SECURE_SETTINGS, and right after boot Maverick is brought back to front.
 */
object LauncherGuard {

    private const val WRITE_SECURE = "android.permission.WRITE_SECURE_SETTINGS"
    private const val BOOT_WINDOW_MS = 3 * 60_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun start(context: Context) {
        val app = context.applicationContext
        app.contentResolver.registerContentObserver(
            Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES), false,
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) { scope.launch { check(app) } }
            },
        )
        // At boot the other launcher may switch its service on a bit after Maverick starts.
        scope.launch {
            check(app)
            if (SystemClock.elapsedRealtime() < BOOT_WINDOW_MS) {
                repeat(6) { delay(10_000); check(app) }
            }
        }
    }

    private suspend fun check(app: Context) {
        runCatching {
            if (!LauncherSystem.isDefault(app)) return
            val homes = LauncherSystem.launchers(app).map { it.packageName }.toSet() - app.packageName
            val current = LauncherSystem.accessibilityServices(app)
            val services = current.split(':').filter { it.isNotBlank() }
            val foreign = services.filter { it.substringBefore('/') in homes }
            if (foreign.isEmpty()) return
            DebugLog.log("guard", "other launcher services back on: ${foreign.joinToString()}; turning them off")
            val adb = LocalAdb.get(app)
            val kept = (services - foreign.toSet()).joinToString(":")
            adb.shell("settings put secure enabled_accessibility_services '$kept'")
            if (kept.isEmpty()) adb.shell("settings put secure accessibility_enabled 0")
            val pkgs = foreign.map { it.substringBefore('/') }.distinct()
            val revoked = pkgs.filter { pkg ->
                app.packageManager.checkPermission(WRITE_SECURE, pkg) == android.content.pm.PackageManager.PERMISSION_GRANTED &&
                    adb.shellOrNull("pm revoke $pkg $WRITE_SECURE") != null
            }
            val repo = SettingsRepository.get(app)
            if (revoked.isNotEmpty()) repo.updateDevice { it.copy(revokedByUs = it.revokedByUs + revoked) }
            if (SystemClock.elapsedRealtime() < BOOT_WINDOW_MS) {
                pkgs.forEach { adb.shellOrNull("am force-stop $it") }
                adb.shellOrNull("am start -a android.intent.action.MAIN -c android.intent.category.HOME -n ${app.packageName}/com.maverick.launcher.MainActivity")
            }
        }
    }
}
