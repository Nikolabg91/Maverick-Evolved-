package com.maverick.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings

data class HomeApp(val packageName: String, val label: String, val component: ComponentName)

/** [guarded] = must never be disabled (Google TV: SetupWraith loops on Home without LauncherX). */
data class StockLauncher(val packageName: String, val label: String, val enabled: Boolean, val guarded: Boolean = false)

data class SystemState(
    val isDefaultLauncher: Boolean = false,
    val accessibilityEnabled: Boolean = false,
    val launchers: List<HomeApp> = emptyList(),
    val tvPermission: Boolean = false,
    /** Instalirani sistemski (fabricki) launcheri i da li su ukljuceni. */
    val stockLaunchers: List<StockLauncher> = emptyList(),
    /** Ime launchera koji je bio podrazumevani pre Mavericka. */
    val previousHomeLabel: String? = null,
    /** Ime trenutnog podrazumevanog launchera. */
    val currentHomeLabel: String? = null,
    /** null = nije provereno, true = radi, false = nije dostupan. */
    val adbAvailable: Boolean? = null,
    /** Imena drugih launchera ciji je servis pristupacnosti ukljucen (oni ih vracaju na ekran). */
    val otherLauncherServices: List<String> = emptyList(),
    /** TV je u prodajnom (demo / retail) rezimu: to moze da blokira debug i promenu launchera. */
    val demoMode: Boolean = false,
    /** Politika uredjaja zabranjuje debug (ADB nije moguc). */
    val debugBlocked: Boolean = false,
    /** Stanje je stvarno procitano (ne podrazumevane vrednosti pre prve provere). */
    val loaded: Boolean = false,
    /** false = probni APK bez HOME prijave (-PtestInstall): ne nudi se kao pocetni ekran. */
    val homeCapable: Boolean = true,
)

/** Stanje launchera u sistemu (podrazumevani, accessibility servis, drugi i sistemski launcheri). */
object LauncherSystem {

    /** Poznati sistemski launcheri, redom po vaznosti. */
    val STOCK_LAUNCHERS = listOf(
        "com.google.android.apps.tv.launcherx",
        "com.google.android.tvlauncher",
        "com.google.android.leanbacklauncher",
        "com.amazon.tv.launcher",
        "com.android.tv.launcher",
    )

    fun state(context: Context, tvPermission: Boolean, previousHome: String?, adbAvailable: Boolean?) = SystemState(
        isDefaultLauncher = isDefault(context),
        homeCapable = isHomeCapable(context),
        accessibilityEnabled = isAccessibilityEnabled(context),
        launchers = launchers(context),
        tvPermission = tvPermission,
        stockLaunchers = stockLaunchers(context),
        previousHomeLabel = restorableHome(context, previousHome)?.let { label(context, it) },
        adbAvailable = adbAvailable,
        currentHomeLabel = defaultHome(context)?.let { label(context, it) },
        otherLauncherServices = otherLauncherServices(context).map { label(context, it) },
        demoMode = isDemoMode(context),
        debugBlocked = isDebugBlocked(context),
        loaded = true,
    )

    /** Prodajni / demo rezim (Settings.Global device_demo_mode, demo korisnik ili retail aplikacija kao vlasnik uredjaja). */
    fun isDemoMode(context: Context): Boolean = runCatching {
        android.provider.Settings.Global.getInt(context.contentResolver, "device_demo_mode", 0) != 0 ||
            (android.os.Build.VERSION.SDK_INT >= 25 && context.getSystemService(android.os.UserManager::class.java)?.isDemoUser == true) ||
            android.provider.Settings.Global.getInt(context.contentResolver, "retail_mode", 0) != 0
    }.getOrDefault(false)

    /** Debug je zabranjen politikom uredjaja (npr. retail / MDM): ADB se ne moze ukljuciti. */
    fun isDebugBlocked(context: Context): Boolean = runCatching {
        context.getSystemService(android.os.UserManager::class.java)?.hasUserRestriction("no_debugging_features") == true
    }.getOrDefault(false)


    /** Paketi drugih launchera koji imaju ukljucen servis pristupacnosti. */
    fun otherLauncherServices(context: Context): List<String> {
        val homes = launchers(context).map { it.packageName }.toSet()
        return accessibilityServices(context).split(':').map { it.substringBefore('/') }
            .filter { it.isNotBlank() && it in homes }.distinct()
    }

    fun isDefault(context: Context): Boolean = defaultHome(context) == context.packageName

    /** Paket trenutnog podrazumevanog launchera ili null (bira se svaki put). */
    fun defaultHome(context: Context): String? =
        context.packageManager.resolveActivity(homeIntent(), PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName
            ?.takeIf { it != "android" && it != "com.android.tv.settings" && it != "com.android.settings" }

    /** Probni APK se ne prijavljuje kao launcher, pa radi uporedo sa starim Maverickom. */
    fun isHomeCapable(context: Context): Boolean =
        context.packageManager.queryIntentActivities(homeIntent().setPackage(context.packageName), 0).isNotEmpty()

    fun launchers(context: Context): List<HomeApp> {
        val pm = context.packageManager
        return pm.queryIntentActivities(homeIntent(), 0)
            .filter { it.activityInfo.packageName != context.packageName && it.activityInfo.packageName !in SETTINGS_PACKAGES }
            .map { HomeApp(it.activityInfo.packageName, it.loadLabel(pm).toString(), ComponentName(it.activityInfo.packageName, it.activityInfo.name)) }
    }

    /**
     * Google TV: when LauncherX is disabled, SetupWraith's RecoveryActivity takes Home, fails to re-enable
     * LauncherX ("HomeActivity not found") and is restarted ~20x a second -> black screen, CPU at 100%.
     * (A disabled SetupWraith can't do that.) So LauncherX stays enabled there; Maverick wins Home through the HOME role anyway.
     */
    private const val SETUP_WRAITH = "com.google.android.tungsten.setupwraith"

    fun stockLaunchers(context: Context): List<StockLauncher> {
        val pm = context.packageManager
        val wraith = runCatching { pm.getApplicationInfo(SETUP_WRAITH, 0).enabled }.getOrDefault(false)
        return STOCK_LAUNCHERS.mapNotNull { pkg ->
            val info = runCatching { pm.getApplicationInfo(pkg, PackageManager.MATCH_DISABLED_COMPONENTS) }.getOrNull() ?: return@mapNotNull null
            val state = runCatching { pm.getApplicationEnabledSetting(pkg) }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            val enabled = when (state) {
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> info.enabled
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                else -> false
            }
            StockLauncher(pkg, info.loadLabel(pm).toString(), enabled, guarded = wraith && pkg == STOCK_LAUNCHERS.first())
        }
    }

    /** Launcher na koji se vraca: zapamceni ako jos postoji, inace prvi fabricki. */
    fun restorableHome(context: Context, saved: String?): String? = (listOfNotNull(saved) + STOCK_LAUNCHERS).firstOrNull { pkg ->
        runCatching { context.packageManager.getApplicationInfo(pkg, PackageManager.MATCH_DISABLED_COMPONENTS) }.isSuccess
    }

    fun label(context: Context, pkg: String): String = runCatching {
        val pm = context.packageManager
        pm.getApplicationInfo(pkg, PackageManager.MATCH_DISABLED_COMPONENTS).loadLabel(pm).toString()
    }.getOrDefault(pkg)

    fun accessibilityServices(context: Context): String =
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()

    fun isAccessibilityEnabled(context: Context): Boolean =
        accessibilityServices(context).split(':').any { it.startsWith(context.packageName + "/") }

    fun homeIntent() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)

    private val SETTINGS_PACKAGES = setOf("com.android.settings", "com.android.tv.settings")
}
