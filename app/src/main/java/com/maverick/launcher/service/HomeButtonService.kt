package com.maverick.launcher.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.maverick.launcher.MainActivity
import com.maverick.launcher.data.LauncherSystem
import com.maverick.launcher.data.SettingsRepository

/**
 * Servis pristupacnosti koji Home dugme vodi na Maverick (i preskace svaki drugi launcher)
 * na uredjajima gde se podrazumevani launcher ne moze promeniti (npr. Google TV).
 * Radi samo ako ga korisnik ukljuci u Podesavanja -> Opste.
 */
class HomeButtonService : AccessibilityService() {
    companion object {
        /** Do ovog trenutka se drugi launcheri ne preskacu (korisnik je sam izabrao drugi launcher u Maverick-u). */
        @Volatile var allowOthersUntil = 0L

        /** Carobnjaci za podesavanje uredjaja imaju HOME ekran, ali se nikad ne preskacu. */
        private val SETUP_APPS = setOf(
            "com.google.android.tungsten.setupwraith",
            "com.google.android.setupwizard",
            "com.android.provision",
            "com.android.managedprovisioning",
        )
    }


    private val settings get() = SettingsRepository.get(this).settings.value

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_HOME || !settings.overrideHome) return false
        if (event.action == KeyEvent.ACTION_UP) {
            com.maverick.launcher.data.DebugLog.log("homesvc", "Home key caught -> Maverick")
            openLauncher()
        }
        return true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || !settings.skipStockLauncher) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || System.currentTimeMillis() < allowOthersUntil) return
        if (pkg in otherHomes()) {
            com.maverick.launcher.data.DebugLog.log("homesvc", "other launcher on screen ($pkg) -> Maverick")
            openLauncher()
        }
    }

    private var homes: Set<String> = emptySet()
    private var homesAt = 0L

    /**
     * Svaki drugi launcher na uredjaju (svaka aplikacija sa HOME ekranom), ne samo poznati fabricki:
     * TV-i proizvodjaca (TCL, Xiaomi, Philips...) i retail rezim imaju svoje. Carobnjaci za podesavanje se ne diraju.
     */
    private fun otherHomes(): Set<String> {
        val now = System.currentTimeMillis()
        if (now - homesAt > 60_000L) {
            homes = (LauncherSystem.launchers(this).map { it.packageName } + LauncherSystem.STOCK_LAUNCHERS).toSet() - SETUP_APPS - packageName
            homesAt = now
        }
        return homes
    }

    override fun onInterrupt() = Unit

    private fun openLauncher() {
        startActivity(
            Intent(this, MainActivity::class.java)
                .setAction(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
        )
    }
}
