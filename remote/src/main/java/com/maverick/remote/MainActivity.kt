package com.maverick.remote

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private enum class Page { SCAN, REMOTE, KEYBOARD, LINKS, OFFLINE }

class MainActivity : ComponentActivity() {
    private lateinit var client: RemoteClient

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Kao pocetni ekran: Back na glavnoj strani ne zatvara daljinski (BackHandler-i u Compose-u imaju prednost).
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) { override fun handleOnBackPressed() {} })
        client = (lastCustomNonConfigurationInstance as? RemoteClient) ?: RemoteClient(applicationContext)
        setContent {
            val tv by client.tv.collectAsStateWithLifecycle()
            val link by client.link.collectAsStateWithLifecycle()
            val volume by client.volume.collectAsStateWithLifecycle()
            val lang by client.lang.collectAsStateWithLifecycle()
            val results by client.results.collectAsStateWithLifecycle()
            var page by rememberSaveable { mutableStateOf(if (tv != null) Page.REMOTE else Page.SCAN) }
            val streams by client.streams.collectAsStateWithLifecycle()
            // Pretraga ostaje zapamcena dok se bira link (povratak na iste rezultate).
            var query by rememberSaveable { mutableStateOf("") }
            var scope by rememberSaveable { mutableStateOf(0) }
            // Izabrana sekcija prezivi odlazak na pretragu i linkove; promena sekcije na TV-u je pomera.
            var section by rememberSaveable { mutableStateOf<String?>(null) }
            val shelf by client.shelf.collectAsStateWithLifecycle()
            androidx.compose.runtime.LaunchedEffect(shelf) { section = shelf.follow(section) }
            var linksFrom by rememberSaveable { mutableStateOf(Page.REMOTE) }
            // Prozor sa linkovima na TV-u, otvoren odavde ili tasterima, otvara i zatvara istu stranu na telefonu.
            androidx.compose.runtime.LaunchedEffect(streams.open) {
                if (streams.open && (page == Page.REMOTE || page == Page.KEYBOARD)) { linksFrom = page; page = Page.LINKS }
                else if (!streams.open && page == Page.LINKS) page = linksFrom
            }
            val closeLinks = { client.closeStreams(); page = linksFrom }
            if (page == Page.LINKS) BackHandler { closeLinks() }
            if (page == Page.KEYBOARD) BackHandler { page = Page.REMOTE }
            if (page == Page.SCAN && tv != null) BackHandler { page = Page.REMOTE; client.connect() }
            Box(Modifier.fillMaxSize().remoteBackground()) {
                AnimatedContent(
                    targetState = page,
                    transitionSpec = {
                        when {
                            // Pretraga: ceo daljinski klizne gore, tastatura dolazi odozdo.
                            // Pretraga: sporije i meko, sa blagim prebacajem (wobble) – nova strana dodje oprugom, stara klizne bez trzaja.
                            targetState == Page.KEYBOARD -> (slideInVertically(spring(dampingRatio = 0.7f, stiffness = 190f)) { it } +
                                fadeIn(tween(320)) + scaleIn(spring(dampingRatio = 0.45f, stiffness = 220f), initialScale = 0.94f)) togetherWith
                                (slideOutVertically(spring(dampingRatio = 1f, stiffness = 190f)) { -it } + fadeOut(tween(380)) + scaleOut(tween(420), targetScale = 0.96f))
                            initialState == Page.KEYBOARD -> (slideInVertically(spring(dampingRatio = 0.7f, stiffness = 190f)) { -it } +
                                fadeIn(tween(320)) + scaleIn(spring(dampingRatio = 0.45f, stiffness = 220f), initialScale = 0.94f)) togetherWith
                                (slideOutVertically(spring(dampingRatio = 1f, stiffness = 190f)) { it } + fadeOut(tween(380)) + scaleOut(tween(420), targetScale = 0.96f))
                            else -> (fadeIn(tween(260)) + scaleIn(spring(dampingRatio = 0.85f, stiffness = 300f), initialScale = 0.96f)) togetherWith
                                (fadeOut(tween(180)) + scaleOut(targetScale = 1.03f))
                        }
                    },
                    label = "page",
                ) { p ->
                    val current = tv
                    when {
                        p == Page.SCAN || current == null -> ScanScreen { found ->
                            client.pair(found)
                            page = Page.REMOTE
                        }
                        p == Page.KEYBOARD -> Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                            KeyboardScreen(current, lang, results, client::send, 
                                onOpen = { if (it.links) { client.expectStreams(it); linksFrom = Page.KEYBOARD; page = Page.LINKS } else page = Page.REMOTE }, onClose = { page = Page.REMOTE },
                                query = query, onQuery = { query = it }, scope = scope, onScope = { scope = it })
                        }
                        p == Page.LINKS -> Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                            LinksScreen(lang, streams, client::send, onPlay = { page = Page.REMOTE }, onClose = closeLinks)
                        }
                        p == Page.OFFLINE -> Offline(RStrings.of(lang), current, onReconnect = { client.connect(); page = Page.REMOTE }, onScan = { page = Page.SCAN })
                        else -> Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                            RemoteScreen(
                                tv = current, link = link, volume = volume, lang = lang, send = client::send,
                                onSearch = { client.clearResults(); query = ""; page = Page.KEYBOARD },
                                onDisconnect = { client.disconnect(); page = Page.OFFLINE },
                                onRescan = { client.pause(); page = Page.SCAN },
                                section = section, onSection = { section = it },
                                service = shelf.service, onService = { code -> section?.let { client.openService(it, code) } },
                            )
                        }
                    }
                }
                // Nova verzija daljinskog (releases/latest.json na GitHub-u).
                UpdateBanner(lang, Modifier.align(Alignment.TopCenter))
            }
        }
    }

    @Deprecated("Cuva vezu pri rotaciji/promeni konfiguracije.")
    override fun onRetainCustomNonConfigurationInstance(): Any = client

    override fun onStart() {
        super.onStart()
        // Posle otkljucavanja / povratka u aplikaciju odmah ponovo poveži (osim ako je korisnik sam prekinuo).
        if (client.tv.value != null && !client.userOffline) client.connect()
        // Nova verzija sa GitHub-a (najvise jednom na sat).
        RemoteUpdater.request(manual = false)
    }

    override fun onStop() {
        super.onStop()
        // U pozadini nema veze (stedi bateriju); po povratku se odmah ponovo poveze.
        if (!isChangingConfigurations) client.pause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideNavigationBar()
    }

    /** Telefon je samo daljinski: bez navigacione trake (prevlacenjem od dna se privremeno pojavi). */
    private fun hideNavigationBar() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.navigationBars())
        }
    }
}

@androidx.compose.runtime.Composable
private fun Offline(s: RStrings, tv: Tv, onReconnect: () -> Unit, onScan: () -> Unit) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        BasicText(s.offline, style = TextStyle(Color.White, 20.sp, FontWeight.Bold, letterSpacing = 1.2.sp))
        Spacer(Modifier.height(8.dp))
        BasicText(tv.name, style = TextStyle(Color.White.copy(alpha = 0.6f), 14.sp, textAlign = TextAlign.Center))
        Spacer(Modifier.height(34.dp))
        RemoteKey(RoundedCornerShape(50), onDown = {}, onUp = onReconnect, modifier = Modifier.size(230.dp, 62.dp)) {
            BasicText(s.reconnect, style = TextStyle(Color.White, 15.sp, FontWeight.SemiBold, letterSpacing = 1.sp))
        }
        Spacer(Modifier.height(14.dp))
        RemoteKey(RoundedCornerShape(50), onDown = {}, onUp = onScan, modifier = Modifier.size(230.dp, 62.dp), strength = 0.6f) {
            BasicText(s.scanCode, style = TextStyle(Color.White, 15.sp, FontWeight.SemiBold, letterSpacing = 1.sp))
        }
    }
}
