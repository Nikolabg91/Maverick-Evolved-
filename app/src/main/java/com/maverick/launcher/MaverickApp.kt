package com.maverick.launcher

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache

/** Jedan stedljivi ImageLoader: mali memorijski kes, RGB_565 slike, kes na disku (instant posteri). */
class MaverickApp : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        // Dijagnostika: log u fajl ako je ukljucena (Podesavanja -> Opste), hvatanje padova.
        com.maverick.launcher.data.DebugLog.init(this)
        // Server za daljinski na telefonu (aplikacija "Maverick daljinski", ista Wi-Fi mreza).
        com.maverick.launcher.remote.RemoteServer.start(this)
        // Drugi launcheri (tvOS) ne smeju da preuzmu Home dok je Maverick podrazumevani.
        com.maverick.launcher.data.LauncherGuard.start(this)
        // Izlaz zvuka (HDMI/analogni) se postavlja pri svakom pokretanju, bez posebne aplikacije.
        com.maverick.launcher.data.AudioControl.startBoot(this)
        // Jednom po verziji: unapred preveden kod (baseline profil) i na TV-ima gde Android to sam ne uradi.
        com.maverick.launcher.data.AotCompile.start(this)
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.10).build() }
        .diskCache { DiskCache.Builder().directory(cacheDir.resolve("images")).maxSizeBytes(150L * 1024 * 1024).build() }
        .allowRgb565(true)
        .crossfade(false)
        .respectCacheHeaders(false)
        .build()

    /** Kad launcher nije vidljiv (korisnik je u drugoj aplikaciji), oslobodi slike iz RAM-a; na disku ostaju. */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN) coil.Coil.imageLoader(this).memoryCache?.clear()
    }
}
