package com.maverick.launcher.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AppRepository(private val context: Context, private val iconPacks: IconPackRepository) {

    private val pm: PackageManager = context.packageManager

    /** Sve aplikacije koje se mogu pokrenuti (bez samog launchera), sortirane po imenu. */
    suspend fun loadApps(iconPack: String?, customIcons: Map<String, String> = emptyMap()): List<AppInfo> = withContext(Dispatchers.IO) {
        val result = LinkedHashMap<String, AppInfo>()
        for (ri in query(Intent.CATEGORY_LEANBACK_LAUNCHER) + query(Intent.CATEGORY_LAUNCHER)) {
            val pkg = ri.activityInfo.packageName
            if (pkg == context.packageName || result.containsKey(pkg)) continue
            toAppInfo(ri, iconPack, customIcons[pkg])?.let { result[pkg] = it }
        }
        result.values.sortedBy { it.label.lowercase() }
    }

    private fun query(category: String): List<ResolveInfo> =
        pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(category), 0)

    private fun toAppInfo(ri: ResolveInfo, iconPack: String?, custom: String?): AppInfo? = runCatching {
        val ai = ri.activityInfo
        val pkg = ai.packageName
        val launch = pm.getLeanbackLaunchIntentForPackage(pkg)
            ?: pm.getLaunchIntentForPackage(pkg)
            ?: return null
        val banner = ai.loadBanner(pm) ?: ai.applicationInfo.loadBanner(pm)
        // Ikonica: izbor korisnika za ovu aplikaciju > icon pack > originalna.
        val icon = when {
            custom == "banner" && banner != null -> banner
            custom?.startsWith("pack:") == true -> iconPacks.iconFor(custom.removePrefix("pack:"), pkg, ai.name)
            else -> null
        } ?: iconPack?.let { iconPacks.iconFor(it, pkg, ai.name) } ?: ai.loadIcon(pm)
        AppInfo(
            packageName = pkg,
            label = ri.loadLabel(pm).toString(),
            icon = icon.fitBitmap(144).asImageBitmap(),
            banner = banner?.toBitmap(width = 320, height = 180)?.asImageBitmap(),
            launchIntent = launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            activityName = ai.name,
            isAudio = Build.VERSION.SDK_INT >= 26 && ai.applicationInfo.category == ApplicationInfo.CATEGORY_AUDIO,
        )
    }.getOrNull()
}

/** Drawable u bitmapu zadate velicine BEZ razvlacenja (siroki baneri ostaju u svojim proporcijama). */
fun android.graphics.drawable.Drawable.fitBitmap(box: Int): android.graphics.Bitmap {
    val w = intrinsicWidth.takeIf { it > 0 } ?: box
    val h = intrinsicHeight.takeIf { it > 0 } ?: box
    val scale = minOf(box.toFloat() / w, box.toFloat() / h)
    return toBitmap((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
}
