package com.maverick.launcher.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type

/** Kad sadrzaj ekrana ponovo sme da ima fokus (npr. zatvoren dock), vrati fokus na [requester]. */
@Composable
fun RestoreFocus(requester: FocusRequester, enabled: Boolean, vararg keys: Any?) {
    LaunchedEffect(enabled, *keys) {
        if (enabled) {
            withFrameNanos { }
            runCatching { requester.requestFocus() }
        }
    }
}

/**
 * Poslednji fokus po ekranu (u memoriji procesa): kad se korisnik vrati nazad u meni,
 * fokus ostaje na stavci na kojoj je bio, a ne na pocetku menija.
 */
object FocusMemory {
    private val map = HashMap<String, String>()
    operator fun get(screen: String): String? = map[screen]
    operator fun set(screen: String, key: String?) {
        if (key == null) map.remove(screen) else map[screen] = key
    }
}

/**
 * Levo kad fokus ne moze dalje levo = Back (prethodni ekran). Hvata samo strelicu koju
 * niko unutra nije iskoristio (npr. kursor u tekstu), pa fokus pomera rucno; drzanje
 * strelice (ponavljanje) ne vraca vise ekrana odjednom. Na pocetnom ekranu [onEdge] otvara dock.
 */
@Composable
fun androidx.compose.ui.Modifier.leftEdgeBack(enabled: Boolean, onEdge: (() -> Unit)? = null): androidx.compose.ui.Modifier {
    if (!enabled) return this
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val dispatcher = androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    return this.onKeyEvent { e ->
        if (e.key != androidx.compose.ui.input.key.Key.DirectionLeft || e.type != androidx.compose.ui.input.key.KeyEventType.KeyDown) return@onKeyEvent false
        if (!focusManager.moveFocus(androidx.compose.ui.focus.FocusDirection.Left) && e.nativeKeyEvent.repeatCount == 0) {
            if (onEdge != null) onEdge() else dispatcher?.onBackPressed()
        }
        true
    }
}
