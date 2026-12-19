package com.maverick.launcher.data

import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.zip.ZipFile

/**
 * Flutter apps crash at start on Intel Gen7/8 GPUs (Broadwell, Haswell…): Mesa's `intel_hasvk` driver
 * advertises Vulkan, Flutter's Impeller picks it, the swapchain fails (ErrorSurfaceLostKHR) and the raster
 * thread segfaults. Started with Impeller off they render fine with Skia / OpenGL ES.
 * Flutter reads the `enable-impeller` intent extra, so Maverick adds it when it opens such an app there.
 */
object FlutterCompat {

    /** Vulkan drivers whose swapchain breaks Impeller. */
    private val BROKEN_VULKAN = setOf("intel_hasvk")

    private val brokenVulkan: Boolean by lazy {
        runCatching {
            Runtime.getRuntime().exec(arrayOf("getprop", "ro.hardware.vulkan")).inputStream.bufferedReader().use { it.readText().trim() }
        }.getOrDefault("") in BROKEN_VULKAN
    }

    /** package -> (lastUpdateTime, is Flutter). */
    private val cache = HashMap<String, Pair<Long, Boolean>>()

    fun apply(context: Context, intent: Intent): Intent {
        if (!brokenVulkan || intent.hasExtra(EXTRA)) return intent
        val pkg = intent.component?.packageName ?: intent.`package` ?: return intent
        if (pkg == context.packageName || !isFlutter(context, pkg)) return intent
        return intent.putExtra(EXTRA, false)
    }

    @Synchronized
    private fun isFlutter(context: Context, pkg: String): Boolean = runCatching {
        val info = context.packageManager.getPackageInfo(pkg, 0)
        cache[pkg]?.takeIf { it.first == info.lastUpdateTime }?.let { return it.second }
        val app = info.applicationInfo ?: return false
        val apks = listOf(app.sourceDir) + app.splitSourceDirs.orEmpty()
        val entries = Build.SUPPORTED_ABIS.map { "lib/$it/libflutter.so" }
        val flutter = java.io.File(app.nativeLibraryDir ?: "", "libflutter.so").exists() ||
            apks.any { apk -> ZipFile(apk).use { z -> entries.any { z.getEntry(it) != null } } }
        cache[pkg] = info.lastUpdateTime to flutter
        flutter
    }.getOrDefault(false)

    private const val EXTRA = "enable-impeller"
}
