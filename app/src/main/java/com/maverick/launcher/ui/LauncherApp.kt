package com.maverick.launcher.ui

import androidx.compose.animation.AnimatedContent
import com.maverick.launcher.ui.screens.leftEdgeBack
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import com.maverick.launcher.data.DockMode
import com.maverick.launcher.data.DockButton
import androidx.compose.material.icons.filled.CleaningServices
import com.maverick.launcher.ui.components.Dock
import com.maverick.launcher.ui.components.DockEntry
import com.maverick.launcher.ui.components.DockHandle
import com.maverick.launcher.ui.components.DockAppMenu
import com.maverick.launcher.ui.components.IconPickerDialog
import com.maverick.launcher.ui.components.PinDialog
import com.maverick.launcher.ui.components.AppPickerDialog
import com.maverick.launcher.ui.components.LocalStatusBar
import com.maverick.launcher.ui.components.LocalHeaderBackground
import com.maverick.launcher.ui.components.headerColor
import com.maverick.launcher.ui.components.LocalAnimatedScope
import com.maverick.launcher.ui.components.LocalSharedTransitionScope
import com.maverick.launcher.ui.components.launcherBackground
import com.maverick.launcher.ui.screens.AppsScreen
import com.maverick.launcher.ui.screens.MediaScreen
import com.maverick.launcher.ui.screens.MusicScreen
import com.maverick.launcher.ui.screens.SearchScreen
import com.maverick.launcher.ui.screens.settings.AppearanceSettingsScreen
import com.maverick.launcher.ui.screens.settings.AppsSettingsScreen
import com.maverick.launcher.ui.screens.settings.GeneralSettingsScreen
import com.maverick.launcher.ui.screens.settings.LanguageSettingsScreen
import com.maverick.launcher.ui.screens.settings.ProfileSettingsScreen
import com.maverick.launcher.ui.screens.settings.SettingsScreen
import com.maverick.launcher.ui.i18n.LocalStrings
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.maverick.launcher.ui.theme.Accents

private const val DEFAULT_DOCK_APPS = 5

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun LauncherApp(state: LauncherUiState, actions: LauncherActions) {
    val mode = state.dockSettings.mode
    val inSettings = state.screen.noDock
    val dockShown = !inSettings && when (mode) {
        DockMode.ALWAYS -> true
        DockMode.ON_DEMAND -> state.dockVisible
    }
    // Meni aplikacije u traci (dugi OK) i na koju stavku se vraca fokus kad se zatvori.
    var menuApp by remember { mutableStateOf<String?>(null) }
    var dockFocusKey by remember { mutableStateOf<String?>(null) }
    var reorderKey by remember { mutableStateOf<String?>(null) }
    var remoteQr by remember { mutableStateOf(state.showRemoteQr) }
    val logUrl by com.maverick.launcher.data.DebugLog.viewer.collectAsState()
    // Prvo pokretanje bez podesenog pocetnog ekrana: ponuda (pre automatskog QR-a).
    val homeSetup = state.screen == Screen.MEDIA && state.system.loaded && state.system.homeCapable && !state.system.isDefaultLauncher &&
        !state.system.accessibilityEnabled && !state.device.setupPromptShown
    val homeSetupNow by androidx.compose.runtime.rememberUpdatedState(homeSetup)
    // No phone remote connected a while after start (boot) -> show the QR once; it closes itself when a phone connects.
    if (!androidx.compose.ui.platform.LocalInspectionMode.current) {
        val phones by com.maverick.launcher.remote.RemoteServer.state.collectAsState()
        var autoQr by remember { mutableStateOf(false) }
        LaunchedEffect(state.system.homeCapable) {
            if (!state.system.homeCapable) return@LaunchedEffect
            if (com.maverick.launcher.remote.RemoteServer.autoQrDone) return@LaunchedEffect
            kotlinx.coroutines.delay(10_000)
            // ponuda za pocetni ekran ima prednost: QR tek kad se ona zatvori (najduze ~3 min)
            repeat(180) { if (homeSetupNow) kotlinx.coroutines.delay(1_000) }
            if (com.maverick.launcher.remote.RemoteServer.autoQrDone) return@LaunchedEffect
            com.maverick.launcher.remote.RemoteServer.autoQrDone = true
            if (com.maverick.launcher.remote.RemoteServer.state.value.phones.isEmpty() && !remoteQr) { autoQr = true; remoteQr = true }
        }
        LaunchedEffect(autoQr, phones.phones.isNotEmpty()) {
            if (autoQr && phones.phones.isNotEmpty()) { kotlinx.coroutines.delay(1500); remoteQr = false; autoQr = false }
        }
        if (!remoteQr) autoQr = false
    }
    if (!state.dockVisible && reorderKey != null) reorderKey = null
    if (androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current != null) androidx.activity.compose.BackHandler(enabled = reorderKey != null) { dockFocusKey = reorderKey; reorderKey = null }
    val overlayOpen = remoteQr || homeSetup || logUrl != null || menuApp != null || state.iconPicker != null || state.appPicker != null || state.musicSourcePicker != null || state.pinRequest != null || state.streamWindow != null
    // Dok je dock otvoren na zahtev (ili je otvoren prozor), sadrzaj iza ne sme da dobije fokus.
    val contentFocus = !(mode == DockMode.ON_DEMAND && state.dockVisible && !inSettings) && !overlayOpen


    val strings = LocalStrings.current
    val buttons = state.dockSettings.buttons
    val navEntries = remember(actions, strings, buttons) {
        listOfNotNull(
            DockEntry("music", strings.music, Accents.Music, Icons.Filled.MusicNote) { actions.openMusic() }
                .takeIf { DockButton.MUSIC in buttons },
            DockEntry("settings", strings.settings, Accents.Settings, Icons.Filled.Settings) { actions.openScreen(Screen.SETTINGS) }
                .takeIf { DockButton.SETTINGS in buttons },
            DockEntry("optimize", strings.optimize, Accents.Neutral, Icons.Filled.CleaningServices) { actions.optimize() }
                .takeIf { DockButton.OPTIMIZE in buttons },
            DockEntry("apps", strings.dockAllApps, Accents.Apps, Icons.Filled.Apps) { actions.openScreen(Screen.APPS) }
                .takeIf { DockButton.ALL_APPS in buttons },
            DockEntry("remote", strings.remoteButton, Accents.Neutral, Icons.Filled.QrCode2) { actions.closeDock(); remoteQr = true }
                .takeIf { DockButton.REMOTE in buttons },
        )
    }
    val appEntries = remember(state.apps, state.dockSettings.apps, actions) {
        val chosen = if (state.dockSettings.apps.isEmpty()) {
            state.apps.filter { it.banner != null }.ifEmpty { state.apps }.take(DEFAULT_DOCK_APPS)
        } else {
            state.dockSettings.apps.mapNotNull { pkg -> state.apps.find { it.packageName == pkg } }
        }
        chosen.map { app ->
            DockEntry(
                app.packageName, app.label, Accents.Neutral, bitmap = app.icon,
                onLongClick = { menuApp = app.packageName; dockFocusKey = null },
            ) { actions.launchApp(app) }
        }
    }

    CompositionLocalProvider(
        LocalStatusBar provides state.settings.status,
        com.maverick.launcher.ui.components.LocalSurfaceStyle provides state.settings.homeLayout,
        LocalHeaderBackground provides state.settings.gradient.headerColor(),
    ) {
    Box(
        Modifier
            .fillMaxSize()
            .launcherBackground(state.settings.gradient),
    ) {
        // Otvoren dock gura ceo ekran udesno, dovoljno i za natpis stavke; stalno otvoren dock suzi ekran.
        val always = dockShown && mode == DockMode.ALWAYS
        val shift by androidx.compose.animation.core.animateFloatAsState(if (dockShown && !always) 1f else 0f, tween(320, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "dockShift")
        // Iza staklenog prozora sadrzaj je zamucen (Android 12+; na starijim samo zatamnjen).
        SharedTransitionLayout(Modifier.fillMaxSize().then(if (state.streamWindow != null) Modifier.blur(22.dp) else Modifier).padding(start = if (always) 96.dp else 0.dp).graphicsLayer { translationX = shift * DOCK_PUSH.toPx(); alpha = 1f - 0.35f * shift }) {
            CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                AnimatedContent(
                    targetState = state.screen,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = { fadeIn(tween(380)) togetherWith fadeOut(tween(260)) },
                    label = "screen",
                ) { target ->
                    CompositionLocalProvider(LocalAnimatedScope provides this) {
                        // Levo kad se ne moze dalje levo: na pocetnom ekranu dock, u menijima nazad (ne u pretrazi zbog kursora).
                        Box(Modifier.fillMaxSize().leftEdgeBack(target != Screen.SEARCH, actions.openDock.takeIf { target == Screen.MEDIA })) {
                        when (target) {
                            Screen.MEDIA -> MediaScreen(state, actions, contentFocus)
                            Screen.SEARCH -> SearchScreen(state, actions, contentFocus)
                            Screen.MUSIC -> MusicScreen(state, actions, contentFocus)
                            Screen.SETTINGS -> SettingsScreen(state, actions, contentFocus)
                            Screen.SET_GENERAL -> GeneralSettingsScreen(state, actions, contentFocus)
                            Screen.SET_PROFILE -> ProfileSettingsScreen(state, actions, contentFocus)
                            Screen.SET_APPEARANCE -> AppearanceSettingsScreen(state, actions, contentFocus)
                            Screen.SET_APPS -> AppsSettingsScreen(state, actions, contentFocus)
                            Screen.SET_LANGUAGE -> LanguageSettingsScreen(state, actions, contentFocus)
                            Screen.APPS -> AppsScreen(state.apps, contentFocus, actions.launchApp)
                        }
                        }
                    }
                }
            }
        }

        Dock(
            visible = dockShown,
            navEntries = navEntries,
            appEntries = appEntries,
            animated = state.dockSettings.animated,
            grabFocus = mode == DockMode.ON_DEMAND,
            dockSize = state.dockSettings.size,
            interactive = !overlayOpen,
            onClose = actions.closeDock.takeIf { mode == DockMode.ON_DEMAND },
            focusKey = dockFocusKey,
            reorderKey = reorderKey,
            onReorderMove = { d -> reorderKey?.let { actions.moveDockApp(it, d) } },
            onReorderDone = { dockFocusKey = reorderKey; reorderKey = null },
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 16.dp),
        )
        if (mode == DockMode.ON_DEMAND && !state.dockVisible && !inSettings && state.streamWindow == null) {
            DockHandle(Modifier.align(Alignment.CenterStart).padding(start = 10.dp))
        }

        // ---------- Prozori ----------
        state.streamWindow?.let { com.maverick.launcher.ui.components.StreamPanel(it, state.pinRequest == null, actions) }
        menuApp?.let { pkg ->
            val label = state.apps.find { it.packageName == pkg }?.label ?: pkg
            val close = { menuApp = null; dockFocusKey = pkg }
            DockAppMenu(
                label = label,
                onInfo = { close(); actions.appInfo(pkg) },
                onReorder = { menuApp = null; reorderKey = pkg },
                onIcon = { menuApp = null; actions.openIconPicker(pkg) },
                onRemove = { menuApp = null; dockFocusKey = null; actions.removeFromDock(pkg) },
                onDismiss = close,
            )
        }
        state.iconPicker?.let { picker ->
            IconPickerDialog(
                picker = picker,
                onSelect = { key -> actions.setCustomIcon(picker.packageName, key); dockFocusKey = picker.packageName },
                onDismiss = { actions.closeIconPicker(); dockFocusKey = picker.packageName },
            )
        }
        state.appPicker?.let { req ->
            AppPickerDialog(
                title = when (req.kind) { AppPickerKind.TV -> strings.tvApp; AppPickerKind.MUSIC -> strings.musicApp; AppPickerKind.YOUTUBE -> strings.youtubeApp },
                apps = state.apps,
                selected = when (req.kind) { AppPickerKind.TV -> state.settings.tvApp; AppPickerKind.MUSIC -> state.settings.musicApp; AppPickerKind.YOUTUBE -> state.settings.youtubeApp },
                onSelect = { pkg -> actions.chooseApp(req.kind, pkg) },
                onDismiss = actions.closeAppPicker,
            )
        }
        state.musicSourcePicker?.let { picker ->
            com.maverick.launcher.ui.components.MusicSourcesDialog(
                apps = picker.candidates.mapNotNull { p -> state.apps.find { it.packageName == p } },
                selected = picker.selected,
                onToggle = actions.toggleMusicSource,
                onDone = actions.confirmMusicSources,
                onDismiss = actions.closeMusicSources,
            )
        }
        if (logUrl != null) com.maverick.launcher.ui.components.LogViewerDialog(logUrl!!, onDismiss = com.maverick.launcher.data.DebugLog::stopViewer)
        else if (remoteQr) com.maverick.launcher.ui.components.RemoteQrDialog(onDismiss = { remoteQr = false })
        else if (homeSetup && menuApp == null && state.pinRequest == null) com.maverick.launcher.ui.components.HomeSetupDialog(
            onSetUp = {
                actions.dismissHomeSetup()
                com.maverick.launcher.ui.screens.FocusMemory[Screen.SET_GENERAL.name] = "launcher"
                // Rezultat (ili uputstvo) se vidi u Podesavanja -> Opste -> Launcher.
                actions.openScreen(Screen.SET_GENERAL)
                actions.chooseDefaultLauncher()
            },
            onLater = actions.dismissHomeSetup,
        )
        else state.update.available?.let { info ->
            if (state.screen == Screen.MEDIA && info.versionCode != state.device.skippedUpdate && menuApp == null && state.pinRequest == null) {
                com.maverick.launcher.ui.components.UpdateDialog(info, state.update.progress, state.update.error, actions.installUpdate, actions.skipUpdate)
            }
        }
        state.pinRequest?.let { PinDialog(it, actions.submitPin, actions.cancelPin) }
    }
    }
}

/** Koliko se ekran odmakne dok je dock otvoren: sirina docka + natpis izabrane stavke. */
private val DOCK_PUSH = 200.dp
