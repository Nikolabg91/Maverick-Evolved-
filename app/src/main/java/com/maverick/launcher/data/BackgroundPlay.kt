package com.maverick.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.browse.MediaBrowser
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Bundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Pustanje muzike bez prikazivanja aplikacije: poveze se na MediaBrowserService muzicke aplikacije
 * (isti put kao Asistent / Android Auto) i trazi playFromUri / playFromSearch. Mnoge aplikacije
 * (npr. Spotify) dozvoljavaju to samo poznatim klijentima; tada vraca false i launcher otvara aplikaciju
 * pa se vraca cim zvuk krene ([waitForAudio]).
 */
object BackgroundPlay {
    private var browser: MediaBrowser? = null

    suspend fun tryPlay(context: Context, item: ContentItem): Boolean {
        val pkg = item.launchPackage ?: return false
        val service = withContext(Dispatchers.IO) {
            context.packageManager.queryIntentServices(Intent("android.media.browse.MediaBrowserService").setPackage(pkg), 0)
                .firstOrNull()?.serviceInfo
        } ?: return false
        browser?.runCatching { disconnect() }
        browser = null
        val controller = withTimeoutOrNull(2500) { connect(context, ComponentName(service.packageName, service.name)) } ?: return false
        val uri = item.launchUri?.takeIf { !it.startsWith("intent:") }?.let(Uri::parse)
        runCatching {
            if (uri != null) controller.transportControls.playFromUri(uri, Bundle())
            else controller.transportControls.playFromSearch("${item.title} ${item.subtitle.orEmpty()}".trim(), Bundle())
        }.onFailure { return false }
        val ok = withTimeoutOrNull(3500) {
            while (controller.playbackState?.state != PlaybackState.STATE_PLAYING) delay(150)
            true
        } == true
        if (!ok) { browser?.runCatching { disconnect() }; browser = null }
        return ok
    }

    private suspend fun connect(context: Context, component: ComponentName): MediaController? =
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                var b: MediaBrowser? = null
                b = MediaBrowser(context, component, object : MediaBrowser.ConnectionCallback() {
                    override fun onConnected() {
                        browser = b
                        if (cont.isActive) cont.resume(runCatching { MediaController(context, b!!.sessionToken) }.getOrNull())
                    }
                    override fun onConnectionFailed() { if (cont.isActive) cont.resume(null) }
                    override fun onConnectionSuspended() { if (cont.isActive) cont.resume(null) }
                }, null)
                runCatching { b.connect() }.onFailure { if (cont.isActive) cont.resume(null) }
                cont.invokeOnCancellation { runCatching { b.disconnect() } }
            }
        }

    /** Ceka da muzika krene (najduze [timeoutMs]); true ako je zvuk krenuo. */
    suspend fun waitForAudio(context: Context, timeoutMs: Long = 8000): Boolean {
        val am = context.getSystemService(AudioManager::class.java) ?: return false
        return withTimeoutOrNull(timeoutMs) {
            delay(400)
            while (!am.isMusicActive) delay(150)
            true
        } == true
    }
}
