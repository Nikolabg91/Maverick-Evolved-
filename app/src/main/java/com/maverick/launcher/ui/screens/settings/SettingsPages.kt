package com.maverick.launcher.ui.screens.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ViewSidebar
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Apps
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.maverick.launcher.data.AppInfo
import com.maverick.launcher.data.DockButton
import com.maverick.launcher.data.DockMode
import com.maverick.launcher.data.DockSettings
import com.maverick.launcher.data.DockSize
import com.maverick.launcher.data.GradientPreset
import com.maverick.launcher.data.LauncherTheme
import com.maverick.launcher.data.Language
import com.maverick.launcher.data.Provider
import com.maverick.launcher.data.Providers
import com.maverick.launcher.data.StatusBarSettings
import com.maverick.launcher.ui.AppPickerKind
import com.maverick.launcher.ui.LauncherActions
import com.maverick.launcher.ui.LauncherUiState
import com.maverick.launcher.ui.Screen
import com.maverick.launcher.ui.components.OriginBadge
import com.maverick.launcher.ui.i18n.LocalStrings

/*
 * Sve stranice podesavanja imaju isti raspored (SettingsSplitPage): levo kategorije,
 * desno njihove opcije kao vertikalni redovi (prekidac, kvacica, padajuci izbor, dugmici).
 */

@Composable
private fun AppIcon(icon: ImageBitmap) {
    Image(icon, null, contentScale = ContentScale.Fit, modifier = Modifier.size(28.dp))
}

/** OPSTE: launcher (sve jednim pritiskom, pa pojedinacni prekidaci, vracanje), jezik, zvuk, azuriranje, optimizacija, dijagnostika. */
@Composable
fun GeneralSettingsScreen(state: LauncherUiState, actions: LauncherActions, focusEnabled: Boolean) {
    val s = LocalStrings.current
    val set = state.settings
    val sys = state.system
    val action = state.systemAction
    val e = s.evo
    val mainReady = sys.isDefaultLauncher && sys.accessibilityEnabled
    val sections = listOf(
        SettingsSection("launcher", s.secLauncher, if (mainReady) e.mainReady else s.setup.promptTitle, Icons.Filled.Home) {
            // Prodajni rezim / zabranjen debug: objasni zasto koraci mozda ne rade.
            if (sys.demoMode) item { StatusText(false, s.setup.demoMode) }
            if (sys.debugBlocked) item { StatusText(false, s.setup.debugBlocked) }
            item {
                val desc = if (sys.isDefaultLauncher) e.mainDesc else e.mainOther(sys.currentHomeLabel ?: s.revertUnknown)
                StepRow(if (mainReady) e.mainLauncher else s.defaultLauncher, desc, if (mainReady) e.mainReady else e.mainSet, focusEnabled, ok = mainReady) { actions.chooseDefaultLauncher() }
            }
            item {
                SwitchRow(e.homeKey, e.homeKeyDesc, sys.accessibilityEnabled && set.overrideHome, focusEnabled) { actions.setHomeService(it) }
            }
            if (sys.stockLaunchers.isNotEmpty()) item {
                val free = sys.stockLaunchers.filter { !it.guarded }
                if (free.isEmpty()) StepRow(e.stockOff, e.stockKept, s.stockActive, focusEnabled) {}
                else SwitchRow(e.stockOff, e.stockOffDesc, free.none { it.enabled }, focusEnabled) { actions.setStockLauncher(!it) }
            }
            if (sys.otherLauncherServices.isNotEmpty()) item {
                StepRow(s.otherServices, sys.otherLauncherServices.joinToString(", "), s.disable, focusEnabled, ok = false) { actions.disableOtherLauncherServices() }
            }
            item { GroupTitle(e.others) }
            item {
                val text = when (sys.adbAvailable) { true -> s.adbOk; false -> s.adbNo; null -> s.check }
                StepRow(e.connection, if (sys.adbAvailable == false) s.adbDesc else e.connectionDesc, text, focusEnabled, ok = sys.adbAvailable) { actions.checkAdb() }
            }
            sys.launchers.forEach { home ->
                item(key = "home-${home.packageName}") { StepRow(e.openOther(home.label), null, s.open, focusEnabled) { actions.openHomeApp(home) } }
            }
            sys.previousHomeLabel?.let { name ->
                item {
                    var sure by remember { mutableStateOf(false) }
                    LaunchedEffect(sure) { if (sure) { kotlinx.coroutines.delay(5000); sure = false } }
                    StepRow(e.back, e.revertDesc(name), if (sure) e.confirm else s.revert, focusEnabled, ok = if (sure) false else null) {
                        if (sure) { sure = false; actions.revertLauncher() } else sure = true
                    }
                }
            }
        },
        SettingsSection("language", s.language, set.language.label, Icons.Filled.Translate) {
            Language.entries.forEach { lang ->
                item(key = "lang-$lang") { CheckRow(lang.label, set.language == lang, focusEnabled, radio = true) { actions.updateSettings { it.copy(language = lang) } } }
            }
        },
        SettingsSection("sound", s.snd.secSound, audioSummary(state, s), Icons.Filled.VolumeUp) {
            val audio = state.audio
            val outputs = audio.outputs
            val keys = listOf(null, com.maverick.launcher.data.AudioControl.AUTO) + outputs.map { it.key }
            val labels = listOf(s.snd.outputSystem, s.snd.outputAuto) + outputs.map { "${it.name} (${it.cardId})" }
            item {
                ActionRow(s.snd.volume, s.snd.volumeDesc) {
                    Choice("−", false, focusEnabled) { actions.changeVolume(-1) }
                    Text("${audio.volume * 100 / audio.maxVolume.coerceAtLeast(1)} %", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(64.dp))
                    Choice("+", false, focusEnabled) { actions.changeVolume(1) }
                }
            }
            item {
                val now = audio.active?.name ?: s.snd.audioDefault
                val desc = s.snd.audioOutputDesc + "\n" + s.snd.audioNow + ": " + now + (audio.monitor?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "")
                DropdownRow(s.snd.audioOutput, desc, labels, keys.indexOf(state.device.audioOutput).coerceAtLeast(0), focusEnabled) { i ->
                    actions.setAudioOutput(keys[i])
                }
            }
            item { SwitchRow(s.snd.mixerMax, s.snd.mixerMaxDesc, state.device.audioMixer, focusEnabled) { v -> actions.setAudioMixer(v) } }
            item {
                ActionRow(s.snd.testSound, s.snd.testSoundDesc) {
                    Choice(s.snd.play, false, focusEnabled) { actions.testSound() }
                }
            }
        },
        SettingsSection("update", s.upd.secUpdate, state.update.available?.let { "${s.upd.updateAvailable}: ${it.versionName}" } ?: "${s.upd.versionLabel} ${state.update.currentName}", Icons.Filled.SystemUpdate) {
            val u = state.update
            item {
                ActionRow("${s.upd.versionLabel} ${u.currentName}", s.upd.updateDesc + "\n" + s.upd.updateRemoteHint) {
                    when {
                        u.progress != null -> StatusText(true, "${s.upd.updateDownloading} ${u.progress} %")
                        u.available != null -> {
                            StatusText(true, "${s.upd.updateAvailable}: ${u.available.versionName}")
                            Choice(s.upd.updateNow, true, focusEnabled) { actions.installUpdate() }
                        }
                        u.checking -> StatusText(true, s.upd.updateChecking)
                        u.error != null -> StatusText(false, u.error)
                        u.upToDate -> StatusText(true, s.upd.updateUpToDate)
                    }
                    if (u.progress == null) Choice(s.upd.updateCheck, false, focusEnabled) { actions.checkUpdate() }
                }
            }
            u.available?.notes?.takeIf { it.isNotBlank() }?.let { notes -> item { Hint(notes) } }
        },
        SettingsSection("optimize", s.optimize, if (set.autoOptimize) s.on else s.off, Icons.Filled.Speed) {
            item { SwitchRow(s.autoOptimize, s.autoOptimizeDesc, set.autoOptimize, focusEnabled) { v -> actions.updateSettings { it.copy(autoOptimize = v) } } }
            item { StepRow(e.cleanNow, e.cleanNowDesc, e.start, focusEnabled) { actions.optimize() } }
        },
        SettingsSection("debug", s.dbg.secDebug, if (state.debugLog.enabled) s.on else s.off, Icons.Filled.BugReport) {
            val log = state.debugLog
            item { SwitchRow(s.dbg.logging, s.dbg.loggingDesc, log.enabled, focusEnabled) { v -> actions.setDebugLog(v) } }
            item {
                val size = if (log.bytes <= 0) s.dbg.empty else "%.1f KB".format(java.util.Locale.US, log.bytes / 1024.0)
                ActionRow("${s.dbg.logFile} · $size", s.dbg.logFileDesc) {
                    Choice(s.dbg.showOnPhone, false, focusEnabled) { actions.showLogOnPhone() }
                    Choice(s.dbg.save, false, focusEnabled) { actions.saveLog() }
                    Choice(s.dbg.clear, false, focusEnabled) { actions.clearLog() }
                }
            }
        },
    )
    LaunchedEffect(Unit) { actions.refreshAudio() }
    val showBanner = action.busy || action.message != null
    val banner: @Composable () -> Unit = { StatusText(!action.error, if (action.busy) s.setup.waitAdb else action.message.orEmpty()) }
    SettingsSplitPage(Screen.SET_GENERAL, focusEnabled, sections, banner = banner.takeIf { showBanner })
}

private fun audioSummary(state: LauncherUiState, s: com.maverick.launcher.ui.i18n.Strings): String =
    when (state.device.audioOutput) {
        null -> s.snd.outputSystem
        com.maverick.launcher.data.AudioControl.AUTO -> s.snd.outputAuto
        else -> state.audio.outputs.find { it.key == state.device.audioOutput }?.name ?: state.device.audioOutput.orEmpty()
    }

/** PROFIL: lista profila (prebaci / obrisi), preimenovanje aktivnog, dodavanje. */
@Composable
fun ProfileSettingsScreen(state: LauncherUiState, actions: LauncherActions, focusEnabled: Boolean) {
    val s = LocalStrings.current
    val active = state.activeProfile
    val sections = listOfNotNull(
        SettingsSection("profiles", s.profilesTitle, active?.name ?: s.noProfiles, Icons.Filled.Group) {
            state.profiles.forEach { p ->
                item(key = "profile-${p.id}") {
                    var confirm by remember(p.id) { mutableStateOf(false) }
                    val isActive = p.id == state.activeProfileId
                    ActionRow(p.name, if (isActive) s.activeProfile else null) {
                        if (!isActive) Choice(s.switchTo, false, focusEnabled) { actions.switchProfile(p.id) }
                        Choice(if (confirm) s.confirmDelete else s.deleteProfile, confirm, focusEnabled) {
                            if (confirm) actions.deleteProfile(p.id) else confirm = true
                        }
                    }
                }
            }
        }.takeIf { state.profiles.isNotEmpty() },
        active?.let { a ->
            SettingsSection("edit", s.secEditProfile, a.name, Icons.Filled.Edit) {
                item { NameRow(a.name, s.save, focusEnabled, key = a.id) { actions.renameProfile(a.id, it) } }
            }
        },
        SettingsSection("add", s.addProfile, if (state.profiles.isEmpty()) s.noProfiles else s.newProfile, Icons.Filled.PersonAdd) {
            item { NameRow("", s.addProfile, focusEnabled, key = "new-${state.profiles.size}") { actions.addProfile(it) } }
        },
    )
    SettingsSplitPage(Screen.SET_PROFILE, focusEnabled, sections)
}

/** Polje za ime i dugme. */
@Composable
private fun NameRow(initial: String, action: String, focusEnabled: Boolean, key: String, onDone: (String) -> Unit) {
    var name by remember(key) { mutableStateOf(initial) }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        GlassTextField(name, { name = it.take(24) }, LocalStrings.current.namePlaceholder, focusEnabled, width = 300.dp)
        Choice(action, false, focusEnabled) { onDone(name.trim().ifBlank { initial }) }
    }
}

/** IZGLED: tema (i boja pozadine uz Mehurice), sat i gornja traka, dock i aplikacije u njemu, ikonice. */
@Composable
fun AppearanceSettingsScreen(state: LauncherUiState, actions: LauncherActions, focusEnabled: Boolean) {
    val s = LocalStrings.current
    val set = state.settings
    val dock = set.dock
    val st = set.status
    val chosen = dock.apps.ifEmpty {
        state.apps.filter { it.banner != null }.ifEmpty { state.apps }.take(5).map { it.packageName }
    }
    fun status(t: (StatusBarSettings) -> StatusBarSettings) = actions.updateSettings { it.copy(status = t(it.status)) }
    val themes = listOf(LauncherTheme.BUBBLES to s.layoutBubbles, LauncherTheme.NEON to "Neon")
    val modes = listOf(DockMode.ON_DEMAND to s.modeOnDemand, DockMode.ALWAYS to s.modeAlways)
    val sizes = listOf(DockSize.SMALL to s.sizeSmall, DockSize.MEDIUM to s.sizeMedium, DockSize.LARGE to s.sizeLarge)

    // Premestanje u redosledu: koja aplikacija je "uzeta" i fokus koji je prati kroz listu.
    var moving by remember { mutableStateOf<String?>(null) }
    val orderReqs = remember { HashMap<String, FocusRequester>() }
    LaunchedEffect(moving, chosen) {
        val m = moving ?: return@LaunchedEffect
        withFrameNanos { }
        runCatching { orderReqs[m]?.requestFocus() }
    }

    val sections = listOfNotNull(
        SettingsSection("theme", s.evo.theme, themes.first { it.first == set.theme }.second, Icons.Filled.Dashboard) {
            item { Hint(s.evo.themeDesc) }
            themes.forEach { (t, label) ->
                item(key = "theme-$t") { CheckRow(label, set.theme == t, focusEnabled, radio = true) { actions.updateSettings { it.copy(theme = t) } } }
            }
            // Neon ima svoju pozadinu; boja se bira samo uz Mehurice.
            if (set.theme == LauncherTheme.BUBBLES) {
                item { GroupTitle(s.gradientTitle) }
                GradientPreset.entries.forEach { g ->
                    item(key = "grad-$g") {
                        CheckRow(s.gradientNames.getOrElse(g.ordinal) { g.name }, set.gradient == g, focusEnabled, radio = true, leading = { Swatch(g) }) {
                            actions.updateSettings { it.copy(gradient = g) }
                        }
                    }
                }
            }
        },
        // Sat gore desno na ovoj stranici je isti kao na pocetnom ekranu: promena se vidi odmah.
        SettingsSection("clock", s.evo.clockBar, if (st.clock) "${s.statusClock}: ${s.clk.styles.getOrElse(st.clockStyle.ordinal) { "" }}" else s.clk.clockHidden, Icons.Filled.Schedule) {
            item(key = "clock-on") { SwitchRow(s.statusClock, s.clk.clockStyleDesc, st.clock, focusEnabled) { status { it.copy(clock = !it.clock) } } }
            if (st.clock) {
                item(key = "clock-style") {
                    DropdownRow(s.clk.clockStyle, null, s.clk.styles, st.clockStyle.ordinal, focusEnabled) { i ->
                        status { it.copy(clockStyle = com.maverick.launcher.data.ClockStyle.entries[i]) }
                    }
                }
                item(key = "clock-size") {
                    DropdownRow(s.clk.clockSize, null, s.clk.sizes, st.clockSize.ordinal, focusEnabled) { i ->
                        status { it.copy(clockSize = com.maverick.launcher.data.ClockSize.entries[i]) }
                    }
                }
            }
            item(key = "bar-title") { GroupTitle(s.evo.nextToClock) }
            item(key = "bar-date") { SwitchRow(s.statusDate, null, st.date, focusEnabled) { status { it.copy(date = !it.date) } } }
            item(key = "bar-weather") { SwitchRow(s.statusWeather, null, st.weather, focusEnabled) { status { it.copy(weather = !it.weather) } } }
            item(key = "bar-location") { SwitchRow(s.statusLocation, null, st.location, focusEnabled) { status { it.copy(location = !it.location) } } }
            item(key = "bar-network") { SwitchRow(s.statusNetwork, null, st.network, focusEnabled) { status { it.copy(network = !it.network) } } }
            // Samo ono sto ovaj uredjaj stvarno ima.
            if (state.bluetooth != com.maverick.launcher.data.BluetoothStatus.UNAVAILABLE) item(key = "bar-bluetooth") {
                SwitchRow(s.statusBluetooth, null, st.bluetooth, focusEnabled) { status { it.copy(bluetooth = !it.bluetooth) } }
            }
            if (state.battery.present) item(key = "bar-battery") { SwitchRow(s.statusBattery, null, st.battery, focusEnabled) { status { it.copy(battery = !it.battery) } } }
        },
        SettingsSection("dock", s.dock, modes.first { it.first == dock.mode }.second, Icons.Filled.ViewSidebar) {
            item {
                DropdownRow(s.dockMode, null, modes.map { it.second }, modes.indexOfFirst { it.first == dock.mode }, focusEnabled) { i ->
                    actions.updateDockSettings { it.copy(mode = modes[i].first) }
                }
            }
            item {
                DropdownRow(s.dockSize, null, sizes.map { it.second }, sizes.indexOfFirst { it.first == dock.size }, focusEnabled) { i ->
                    actions.updateDockSettings { it.copy(size = sizes[i].first) }
                }
            }
            item { SwitchRow(s.dockAnimation, null, dock.animated, focusEnabled) { v -> actions.updateDockSettings { it.copy(animated = v) } } }
            item { Column(Modifier.padding(top = 10.dp)) { GroupTitle(s.dockButtons); Hint(s.dockButtonsDesc) } }
            listOf(
                DockButton.MUSIC to s.music, DockButton.SETTINGS to s.settings, DockButton.OPTIMIZE to s.optimize,
                DockButton.ALL_APPS to s.dockAllApps, DockButton.REMOTE to s.remoteButton,
            ).forEach { (b, label) ->
                item(key = "btn-$b") {
                    CheckRow(label, b in dock.buttons, focusEnabled) {
                        actions.updateDockSettings { d -> d.copy(buttons = if (b in d.buttons) d.buttons - b else d.buttons + b) }
                    }
                }
            }
        },
        SettingsSection("dockApps", s.secDockApps, "${chosen.size}/${DockSettings.MAX_APPS}", Icons.Filled.Apps) {
            item { Column { GroupTitle(s.dockOrder); Hint(s.dockOrderDesc) } }
            chosen.forEachIndexed { i, pkg ->
                item(key = "order-$pkg") {
                    val app = state.apps.find { it.packageName == pkg }
                    ReorderRow(
                        position = i + 1,
                        title = app?.label ?: pkg,
                        moving = moving == pkg,
                        focusEnabled = focusEnabled,
                        requester = orderReqs.getOrPut(pkg) { FocusRequester() },
                        leading = app?.let { a -> { AppIcon(a.icon) } },
                        hint = s.reorderHint,
                        onPick = { moving = pkg },
                        onMove = { d -> actions.moveDockApp(pkg, d) },
                        onDrop = { moving = null },
                    )
                }
            }
            item { GroupTitle(s.dockApps(chosen.size, DockSettings.MAX_APPS)) }
            items(state.apps, key = { "app-${it.packageName}" }) { app ->
                val isIn = app.packageName in chosen
                CheckRow(app.label, isIn, focusEnabled, leading = { AppIcon(app.icon) }) {
                    actions.updateDockSettings { d ->
                        val current = d.apps.ifEmpty { chosen }
                        val next = if (isIn) current - app.packageName else (current + app.packageName).take(DockSettings.MAX_APPS)
                        d.copy(apps = next)
                    }
                }
            }
        },
        // Samo ako je neki paket ikonica stvarno instaliran.
        if (state.iconPacks.isEmpty()) null else SettingsSection(
            "icons", s.iconPack, state.iconPacks.find { it.packageName == set.iconPack }?.label ?: s.iconPackNone, Icons.Filled.Style,
        ) {
            (listOf<Pair<String?, String>>(null to s.iconPackNone) + state.iconPacks.map { it.packageName to it.label }).forEach { (pkg, label) ->
                item(key = "pack-$pkg") { CheckRow(label, set.iconPack == pkg, focusEnabled, radio = true) { actions.updateSettings { it.copy(iconPack = pkg) } } }
            }
        },
    )
    SettingsSplitPage(Screen.SET_APPEARANCE, focusEnabled, sections)
}

@Composable
private fun Swatch(g: GradientPreset) {
    Box(
        Modifier.size(28.dp)
            .background(Brush.verticalGradient(listOf(Color(g.top), Color(g.bottom))), CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
    )
}

/** SADRZAJ: po odeljcima launchera (TV uzivo, Filmovi i serije, Tube, Muzika, Pretraga), pa zakljucavanje PIN-om. */
@Composable
fun AppsSettingsScreen(state: LauncherUiState, actions: LauncherActions, focusEnabled: Boolean) {
    val s = LocalStrings.current
    val e = s.evo
    val set = state.settings
    val pinSet = state.device.pinHash != null
    // Aplikacija koja se stvarno koristi: izabrana, inace ona koju launcher sam nadje.
    fun inUse(chosen: String?, auto: Provider) = state.apps.find { it.packageName == chosen } ?: state.apps.find { it.packageName in auto.packageNames }
    val tv = inUse(set.tvApp, Providers.EON)
    val tube = inUse(set.youtubeApp, Providers.SMARTTUBE)
    val sections = listOf(
        SettingsSection("live", e.tabLive, tv?.label ?: s.notChosen, Icons.Filled.LiveTv) {
            item { AppChoiceRow(s.tvApp, s.tvAppDesc, tv, set.tvApp == null, focusEnabled, { actions.pickApp(AppPickerKind.TV) }) { actions.chooseApp(AppPickerKind.TV, null) } }
            state.tvProfiles?.let { found ->
                // Izabrani profil ostaje u listi i kad jos nije ponovo procitan.
                val names = (found + listOfNotNull(set.tvProfile)).distinctBy { it.lowercase() }
                if (names.isNotEmpty()) item {
                    DropdownRow(
                        e.tvProfile, e.tvProfileDesc, listOf(e.askProfile) + names,
                        names.indexOfFirst { it.equals(set.tvProfile, true) } + 1, focusEnabled,
                    ) { i -> actions.updateSettings { it.copy(tvProfile = names.getOrNull(i - 1)) } }
                }
                item { StepRow(if (names.isEmpty()) e.tvProfile else e.readProfiles, e.readProfilesDesc, e.start, focusEnabled) { actions.readTvProfiles() } }
            }
        },
        SettingsSection("cinema", e.moviesSeries, state.stremioAddons?.let(e.addonCount) ?: e.notRead, Icons.Filled.Movie) {
            item { StepRow(e.stremio, e.stremioDesc + "\n" + (state.stremioAddons?.let(e.addonCount) ?: e.notRead), e.refresh, focusEnabled, ok = state.stremioAddons != null) { actions.refreshStremio() } }
            item { SwitchRow(s.continueSources, s.watchNextDesc, set.feedWatchNext, focusEnabled) { v -> actions.updateSettings { it.copy(feedWatchNext = v) } } }
            if (!state.system.tvPermission && state.system.adbAvailable != true) item {
                StepRow(s.tvPermission, s.tvPermissionDesc, s.grant, focusEnabled, ok = false) { actions.requestTvPermission() }
            }
            if (state.sources.feed.isNotEmpty()) {
                item { Column(Modifier.padding(top = 10.dp)) { GroupTitle(s.feedApps); Hint(s.feedAppsDesc) } }
                providerRows("feed", state.sources.feed, set.feedExcluded, focusEnabled) { id -> actions.updateSettings { it.copy(feedExcluded = it.feedExcluded.toggle(id)) } }
            }
        },
        SettingsSection("tube", s.tabYoutube, tube?.label ?: s.notChosen, Icons.Filled.PlayCircle) {
            item { AppChoiceRow(s.youtubeApp, s.youtubeAppDesc, tube, set.youtubeApp == null, focusEnabled, { actions.pickApp(AppPickerKind.YOUTUBE) }) { actions.chooseApp(AppPickerKind.YOUTUBE, null) } }
        },
        // Muzika je odvojena od filmova: svoj feed i svoja aplikacija.
        SettingsSection("music", s.secMusic, set.musicFeedApps?.let { s.selectedCount(it.size) } ?: s.notChosen, Icons.Filled.MusicNote) {
            item { StepRow(s.musicSources, s.musicSourcesDesc, set.musicFeedApps?.let { s.selectedCount(it.size) } ?: s.chooseApps, focusEnabled, ok = set.musicFeedApps != null) { actions.pickMusicSources() } }
            item { AppChoiceRow(s.musicApp, s.musicAppDesc, state.apps.find { it.packageName == set.musicApp }, false, focusEnabled, { actions.pickApp(AppPickerKind.MUSIC) }) { actions.chooseApp(AppPickerKind.MUSIC, null) } }
        },
        SettingsSection("search", s.search, s.selectedCount(state.sources.search.count { it.id !in set.searchExcluded }), Icons.Filled.Search) {
            item { Hint(s.searchAppsDesc) }
            providerRows("search", state.sources.search, set.searchExcluded, focusEnabled) { id -> actions.updateSettings { it.copy(searchExcluded = it.searchExcluded.toggle(id)) } }
        },
        SettingsSection("lock", s.appLock, if (pinSet) s.selectedCount(state.device.lockedApps.size) else s.off, Icons.Filled.Lock) {
            item { Hint(s.appLockDesc) }
            item {
                ActionRow(s.pinSection, null) {
                    StatusText(pinSet, if (pinSet) s.on else s.off)
                    Choice(if (pinSet) s.changePin else s.setPin, false, focusEnabled) { actions.setPin() }
                    if (pinSet) Choice(s.removePin, false, focusEnabled) { actions.removePin() }
                }
            }
            item {
                Column(Modifier.padding(top = 10.dp)) {
                    GroupTitle(s.lockedApps)
                    Hint(if (pinSet) s.pinAppsDesc else s.pinFirst)
                }
            }
            if (pinSet) items(state.apps, key = { "lock-${it.packageName}" }) { app ->
                CheckRow(app.label, app.packageName in state.device.lockedApps, focusEnabled, leading = { AppIcon(app.icon) }) {
                    actions.toggleLockedApp(app.packageName)
                }
            }
        },
    )
    SettingsSplitPage(Screen.SET_APPS, focusEnabled, sections)
}

private fun LazyListScope.providerRows(prefix: String, sources: List<Provider>, excluded: Set<String>, focusEnabled: Boolean, onToggle: (String) -> Unit) {
    items(sources, key = { "$prefix-${it.id}" }) { p ->
        CheckRow(p.name, p.id !in excluded, focusEnabled, leading = { OriginBadge(p, small = true) }) { onToggle(p.id) }
    }
}

/** Red sa aplikacijom koja se koristi (ikonica + naziv; [auto] = launcher ju je sam nasao) i dugmicima Promeni i Ukloni. */
@Composable
private fun AppChoiceRow(title: String, description: String, app: AppInfo?, auto: Boolean, focusEnabled: Boolean, onPick: () -> Unit, onClear: () -> Unit) {
    val s = LocalStrings.current
    ActionRow(title, description) {
        if (app != null) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp)) {
                AppIcon(app.icon)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.width(140.dp)) {
                    Text(app.label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    if (auto) Hint(s.evo.automatic)
                }
            }
        } else StatusText(false, s.notChosen)
        Choice(if (app != null) s.change else s.chooseApp, false, focusEnabled, onClick = onPick)
        if (app != null && !auto) Choice(s.clear, false, focusEnabled, onClick = onClear)
    }
}

private fun Set<String>.toggle(id: String) = if (id in this) this - id else this + id
