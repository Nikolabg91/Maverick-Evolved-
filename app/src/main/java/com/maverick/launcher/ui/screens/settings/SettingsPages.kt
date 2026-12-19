package com.maverick.launcher.ui.screens.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.CallToAction
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DynamicFeed
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.WebAsset
import androidx.compose.material.icons.filled.Extension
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.maverick.launcher.data.DockButton
import com.maverick.launcher.data.DockMode
import com.maverick.launcher.data.DockSettings
import com.maverick.launcher.data.DockSize
import com.maverick.launcher.data.GradientPreset
import com.maverick.launcher.data.HomeLayout
import com.maverick.launcher.data.Language
import com.maverick.launcher.data.Provider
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

/** OPSTE: launcher (koraci rucno: ADB, podrazumevani, sistemski, servisi drugih launchera, vracanje), Home dugme, optimizacija. */
@Composable
fun GeneralSettingsScreen(state: LauncherUiState, actions: LauncherActions, focusEnabled: Boolean) {
    val s = LocalStrings.current
    val set = state.settings
    val sys = state.system
    val action = state.systemAction
    val sections = listOf(
        SettingsSection("launcher", s.secLauncher, if (sys.isDefaultLauncher) s.defaultLauncherYes else s.makeDefaultHint, Icons.Filled.Home) {
            // Prodajni rezim / zabranjen debug: objasni zasto koraci mozda ne rade.
            if (sys.demoMode) item { StatusText(false, s.setup.demoMode) }
            if (sys.debugBlocked) item { StatusText(false, s.setup.debugBlocked) }
            item {
                ActionRow(s.adbTitle, s.adbDesc) {
                    StatusText(sys.adbAvailable == true, when (sys.adbAvailable) { true -> s.adbOk; false -> s.adbNo; null -> s.adbUnknown })
                    Choice(s.check, false, focusEnabled) { actions.checkAdb() }
                }
            }
            item {
                ActionRow(s.defaultLauncher, if (sys.isDefaultLauncher) s.defaultLauncherYes else s.makeDefaultHint) {
                    StatusText(sys.isDefaultLauncher, if (sys.isDefaultLauncher) s.on else s.off)
                    if (!sys.isDefaultLauncher) Choice(s.change, false, focusEnabled) { actions.chooseDefaultLauncher() }
                }
            }
            item {
                ActionRow(s.stockLauncher, s.stockLauncherDesc) {
                    // stanje pa dugmad (kao ostali redovi), da dugmad ne "lebde" iznad naslova
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (sys.stockLaunchers.isEmpty()) Hint(s.stockNone)
                        sys.stockLaunchers.forEach { st ->
                            StatusText(st.enabled, "${st.label}: ${if (st.enabled) s.stockActive else s.stockDisabled}")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Choice(s.stockStart, false, focusEnabled) { actions.setStockLauncher(true) }
                            Choice(s.stockRemove, false, focusEnabled) { actions.setStockLauncher(false) }
                        }
                    }
                }
            }
            item {
                val others = sys.otherLauncherServices
                ActionRow(s.otherServices, s.otherServicesDesc) {
                    StatusText(others.isEmpty(), if (others.isEmpty()) s.otherServicesNone else others.joinToString(", "))
                    if (others.isNotEmpty()) Choice(s.disable, false, focusEnabled) { actions.disableOtherLauncherServices() }
                }
            }
            item {
                ActionRow(s.revert, s.revertDesc(sys.previousHomeLabel ?: s.revertUnknown)) {
                    Choice(s.revert, false, focusEnabled) { actions.revertLauncher() }
                }
            }
            if (sys.launchers.isNotEmpty()) item {
                ActionRow(s.switchLauncher, s.switchLauncherDesc) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        sys.launchers.forEach { home -> Choice(home.label, false, focusEnabled) { actions.openHomeApp(home) } }
                    }
                }
            }
        },
        SettingsSection("home", s.secHomeButton, if (sys.accessibilityEnabled) s.enabled else s.disabled, Icons.Filled.TouchApp) {
            item {
                ActionRow(s.accessibility, s.accessibilityDesc) {
                    StatusText(sys.accessibilityEnabled, if (sys.accessibilityEnabled) s.enabled else s.disabled)
                    Choice(s.open, false, focusEnabled) { actions.openAccessibilitySettings() }
                }
            }
            item { SwitchRow(s.homeOverride, s.homeOverrideDesc, set.overrideHome, focusEnabled) { v -> actions.updateSettings { it.copy(overrideHome = v) } } }
            item { SwitchRow(s.skipStock, s.skipStockDesc, set.skipStockLauncher, focusEnabled) { v -> actions.updateSettings { it.copy(skipStockLauncher = v) } } }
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

/** PROFIL: lista profila (prebaci / obrisi), izmena aktivnog, dodavanje. */
@Composable
fun ProfileSettingsScreen(state: LauncherUiState, actions: LauncherActions, focusEnabled: Boolean) {
    val s = LocalStrings.current
    val active = state.activeProfile
    var newName by remember { mutableStateOf("") }
    var newYear by remember { mutableStateOf("") }
    val sections = listOfNotNull(
        SettingsSection("profiles", s.profilesTitle, active?.name ?: s.noProfiles, Icons.Filled.Group) {
            if (state.profiles.isEmpty()) item { Hint(s.noProfiles) }
            state.profiles.forEach { p ->
                item(key = "profile-${p.id}") {
                    var confirm by remember(p.id) { mutableStateOf(false) }
                    val isActive = p.id == state.activeProfileId
                    ActionRow(p.name, listOfNotNull(p.birthYear?.toString(), if (isActive) s.activeProfile else null).joinToString(" • ").ifBlank { null }) {
                        Choice(if (isActive) s.activeProfile else s.switchTo, isActive, focusEnabled) { actions.switchProfile(p.id) }
                        Choice(if (confirm) s.confirmDelete else s.deleteProfile, confirm, focusEnabled) {
                            if (confirm) actions.deleteProfile(p.id) else confirm = true
                        }
                    }
                }
            }
        },
        if (active == null) null else SettingsSection("edit", s.secEditProfile, active.name, Icons.Filled.Edit) {
            item {
                var name by remember(active.id) { mutableStateOf(active.name) }
                var year by remember(active.id) { mutableStateOf(active.birthYear?.toString().orEmpty()) }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Hint("${s.birthYear} – ${s.optional}")
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        GlassTextField(name, { name = it.take(24) }, s.namePlaceholder, focusEnabled, width = 260.dp)
                        GlassTextField(year, { year = it.filter(Char::isDigit).take(4) }, "1990", focusEnabled, width = 120.dp, keyboardType = KeyboardType.Number)
                        Choice(s.save, false, focusEnabled) { actions.editProfile(active.id, name.trim().ifBlank { active.name }, year.toIntOrNull()) }
                    }
                }
            }
        },
        SettingsSection("add", s.addProfile, s.newProfile, Icons.Filled.PersonAdd) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Hint("${s.birthYear} – ${s.optional}")
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        GlassTextField(newName, { newName = it.take(24) }, s.namePlaceholder, focusEnabled, width = 260.dp)
                        GlassTextField(newYear, { newYear = it.filter(Char::isDigit).take(4) }, "1990", focusEnabled, width = 120.dp, keyboardType = KeyboardType.Number)
                        Choice(s.addProfile, false, focusEnabled) {
                            actions.addProfile(newName, newYear.toIntOrNull())
                            newName = ""; newYear = ""
                        }
                    }
                }
            }
        },
    )
    SettingsSplitPage(Screen.SET_PROFILE, focusEnabled, sections)
}

/** IZGLED: tema/pocetni ekran, gornja traka, traka (dock), redosled, aplikacije u traci, pozadina, ikonice. */
@Composable
fun AppearanceSettingsScreen(state: LauncherUiState, actions: LauncherActions, focusEnabled: Boolean) {
    val s = LocalStrings.current
    val dock = state.settings.dock
    val st = state.settings.status
    val chosen = dock.apps.ifEmpty {
        state.apps.filter { it.banner != null }.ifEmpty { state.apps }.take(5).map { it.packageName }
    }
    fun status(t: (StatusBarSettings) -> StatusBarSettings) = actions.updateSettings { it.copy(status = t(it.status)) }
    val layouts = listOf(HomeLayout.BUBBLES to s.layoutBubbles, HomeLayout.SLIDER to s.layoutSlider, HomeLayout.NEON to "Neon")
    val modes = listOf(DockMode.ON_DEMAND to s.modeOnDemand, DockMode.ALWAYS to s.modeAlways)
    val sizes = listOf(DockSize.SMALL to s.sizeSmall, DockSize.MEDIUM to s.sizeMedium, DockSize.LARGE to s.sizeLarge)
    val gradientName = { g: GradientPreset -> s.gradientNames.getOrElse(g.ordinal) { g.name } }

    // Premestanje u "Redosledu": koja aplikacija je "uzeta" i fokus koji je prati kroz listu.
    var moving by remember { mutableStateOf<String?>(null) }
    val orderReqs = remember { HashMap<String, FocusRequester>() }
    LaunchedEffect(moving, chosen) {
        val m = moving ?: return@LaunchedEffect
        withFrameNanos { }
        runCatching { orderReqs[m]?.requestFocus() }
    }

    val sections = listOf(
        SettingsSection("layout", s.evo.theme, layouts.first { it.first == state.settings.homeLayout }.second, Icons.Filled.Dashboard) {
            item { Hint(s.evo.themeDesc) }
            layouts.forEach { (l, label) ->
                item(key = "layout-$l") {
                    CheckRow(label, state.settings.homeLayout == l, focusEnabled, radio = true) {
                        // Neon dolazi sa svojom pozadinom (moze se promeniti posle).
                        actions.updateSettings { it.copy(homeLayout = l, gradient = if (l == HomeLayout.NEON) GradientPreset.CYBER else it.gradient) }
                    }
                }
            }
        },
        SettingsSection("status", s.statusBar, null, Icons.Filled.WebAsset) {
            listOf(
                s.statusNetwork to (st.network to { x: StatusBarSettings -> x.copy(network = !x.network) }),
                s.statusBluetooth to (st.bluetooth to { x: StatusBarSettings -> x.copy(bluetooth = !x.bluetooth) }),
                s.statusBattery to (st.battery to { x: StatusBarSettings -> x.copy(battery = !x.battery) }),
                s.statusClock to (st.clock to { x: StatusBarSettings -> x.copy(clock = !x.clock) }),
                s.statusDate to (st.date to { x: StatusBarSettings -> x.copy(date = !x.date) }),
                s.statusWeather to (st.weather to { x: StatusBarSettings -> x.copy(weather = !x.weather) }),
                s.statusLocation to (st.location to { x: StatusBarSettings -> x.copy(location = !x.location) }),
                s.clk.statusQr to (st.qr to { x: StatusBarSettings -> x.copy(qr = !x.qr) }),
            ).forEach { (label, pair) ->
                item(key = "status-$label") { SwitchRow(label, null, pair.first, focusEnabled) { status(pair.second) } }
            }
        },
        SettingsSection(
            "clock", s.clk.secClock,
            "${s.clk.styles.getOrElse(st.clockStyle.ordinal) { "" }} · ${s.clk.sizes.getOrElse(st.clockSize.ordinal) { "" }}",
            Icons.Filled.Schedule,
        ) {
            item(key = "clock-preview") {
                // Pregled: kako sat izgleda u izabranom stilu i velicini.
                Box(
                    Modifier.fillMaxWidth().height(120.dp)
                        .background(Color.White.copy(alpha = 0.04f), androidx.compose.foundation.shape.RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    com.maverick.launcher.ui.components.ClockFace("12:45", st.clockStyle, 44.sp * st.clockSize.scale)
                }
            }
            if (!st.clock) item { Hint(s.clk.clockHidden) }
            item(key = "clock-style") {
                DropdownRow(s.clk.clockStyle, s.clk.clockStyleDesc, s.clk.styles, st.clockStyle.ordinal, focusEnabled) { i ->
                    status { it.copy(clockStyle = com.maverick.launcher.data.ClockStyle.entries[i]) }
                }
            }
            item(key = "clock-size") {
                DropdownRow(s.clk.clockSize, null, s.clk.sizes, st.clockSize.ordinal, focusEnabled) { i ->
                    status { it.copy(clockSize = com.maverick.launcher.data.ClockSize.entries[i]) }
                }
            }
        },
        SettingsSection("dock", s.dockLook, modes.first { it.first == dock.mode }.second, Icons.Filled.CallToAction) {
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
            item {
                val anims = listOf(s.animOff, s.animInflate)
                val cur = if (dock.animated) 1 else 0
                DropdownRow(s.dockAnimation, null, anims, cur, focusEnabled) { i ->
                    actions.updateDockSettings {
                        it.copy(animated = i == 1)
                    }
                }
            }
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
            item { Hint(s.dockApps(chosen.size, DockSettings.MAX_APPS)) }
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
        SettingsSection("order", s.dockOrder, s.selectedCount(chosen.size), Icons.Filled.SwapVert) {
            item { Hint(s.dockOrderDesc) }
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
        },
        SettingsSection("background", s.gradientTitle, gradientName(state.settings.gradient), Icons.Filled.Wallpaper) {
            GradientPreset.entries.forEach { g ->
                item(key = "grad-$g") {
                    CheckRow(gradientName(g), state.settings.gradient == g, focusEnabled, radio = true, leading = { Swatch(g) }) {
                        actions.updateSettings { it.copy(gradient = g) }
                    }
                }
            }
        },
        SettingsSection(
            "icons", s.iconPack,
            state.iconPacks.find { it.packageName == state.settings.iconPack }?.label ?: s.iconPackNone,
            Icons.Filled.Style,
        ) {
            val packs = listOf<Pair<String?, String>>(null to s.iconPackNone) + state.iconPacks.map { it.packageName to it.label }
            item {
                DropdownRow(
                    s.iconPack, if (state.iconPacks.isEmpty()) s.noIconPacks else null,
                    packs.map { it.second }, packs.indexOfFirst { it.first == state.settings.iconPack }.coerceAtLeast(0), focusEnabled,
                ) { i -> actions.updateSettings { it.copy(iconPack = packs[i].first) } }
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

/** APLIKACIJE: podrazumevane aplikacije, zakljucavanje PIN-om, "Nastavi da gledas", feed i pretraga po aplikaciji. */
@Composable
fun AppsSettingsScreen(state: LauncherUiState, actions: LauncherActions, focusEnabled: Boolean) {
    val s = LocalStrings.current
    val set = state.settings
    val pinSet = state.device.pinHash != null
    val sections = listOf(
        SettingsSection("defaults", s.secDefaultApps, listOfNotNull(set.tvApp, set.youtubeApp).size.let { "$it/2" }, Icons.Filled.PlayCircle) {
            item { AppChoiceRow(s.tvApp, s.tvAppDesc, set.tvApp, state, focusEnabled, { actions.pickApp(AppPickerKind.TV) }) { actions.chooseApp(AppPickerKind.TV, null) } }
            state.tvProfiles?.let { found ->
                // Izabrani profil ostaje u listi i kad jos nije ponovo procitan.
                val names = (found + listOfNotNull(set.tvProfile)).distinctBy { it.lowercase() }
                if (names.isNotEmpty()) item {
                    DropdownRow(
                        s.evo.tvProfile, s.evo.tvProfileDesc, listOf(s.evo.askProfile) + names,
                        names.indexOfFirst { it.equals(set.tvProfile, true) } + 1, focusEnabled,
                    ) { i -> actions.updateSettings { it.copy(tvProfile = names.getOrNull(i - 1)) } }
                }
                item {
                    ActionRow(if (names.isEmpty()) s.evo.tvProfile else s.evo.readProfiles, s.evo.readProfilesDesc) {
                        Choice(s.evo.readProfiles, false, focusEnabled) { actions.readTvProfiles() }
                    }
                }
            }
            item { AppChoiceRow(s.youtubeApp, s.youtubeAppDesc, set.youtubeApp, state, focusEnabled, { actions.pickApp(AppPickerKind.YOUTUBE) }) { actions.chooseApp(AppPickerKind.YOUTUBE, null) } }
        },
        // Stremio nalog: odatle dolaze dodaci (addon-i) koji se nude uz film / epizodu.
        SettingsSection("stremio", s.evo.stremio, state.stremioAddons?.let(s.evo.addonCount) ?: s.evo.notRead, Icons.Filled.Extension) {
            item { Hint(s.evo.stremioDesc) }
            item {
                ActionRow(s.evo.stremio, null) {
                    StatusText(state.stremioAddons != null, state.stremioAddons?.let(s.evo.addonCount) ?: s.evo.notRead)
                    Choice(s.evo.refresh, false, focusEnabled) { actions.refreshStremio() }
                }
            }
        },
        // Muzika je odvojena od Bioskopa: svoj feed i svoja aplikacija.
        SettingsSection("music", s.secMusic, set.musicFeedApps?.let { s.selectedCount(it.size) } ?: s.notChosen, Icons.Filled.MusicNote) {
            item {
                ActionRow(s.musicSources, s.musicSourcesDesc) {
                    StatusText(set.musicFeedApps != null, if (set.musicFeedApps == null) s.notChosen else s.selectedCount(set.musicFeedApps.size))
                    Choice(s.chooseApps, false, focusEnabled) { actions.pickMusicSources() }
                }
            }
            item { AppChoiceRow(s.musicApp, s.musicAppDesc, set.musicApp, state, focusEnabled, { actions.pickApp(AppPickerKind.MUSIC) }) { actions.chooseApp(AppPickerKind.MUSIC, null) } }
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
        SettingsSection("continue", s.continueSources, if (set.feedWatchNext) s.on else s.off, Icons.Filled.History) {
            if (!state.system.tvPermission && state.system.adbAvailable != true) item {
                ActionRow(s.tvPermission, s.tvPermissionDesc) { Choice(s.grant, false, focusEnabled) { actions.requestTvPermission() } }
            }
            item { SwitchRow(s.watchNext, s.watchNextDesc, set.feedWatchNext, focusEnabled) { v -> actions.updateSettings { it.copy(feedWatchNext = v) } } }
        },
        SettingsSection("feed", s.feedApps, s.selectedCount(state.sources.count { it.id !in set.feedExcluded }), Icons.Filled.DynamicFeed) {
            item { Hint(s.feedAppsDesc) }
            providerRows("feed", state.sources, set.feedExcluded, focusEnabled) { id -> actions.updateSettings { it.copy(feedExcluded = it.feedExcluded.toggle(id)) } }
        },
        SettingsSection("search", s.searchApps, s.selectedCount(state.sources.count { it.id !in set.searchExcluded }), Icons.Filled.Search) {
            item { Hint(s.searchAppsDesc) }
            providerRows("search", state.sources, set.searchExcluded, focusEnabled) { id -> actions.updateSettings { it.copy(searchExcluded = it.searchExcluded.toggle(id)) } }
        },
    )
    SettingsSplitPage(Screen.SET_APPS, focusEnabled, sections)
}

private fun LazyListScope.providerRows(prefix: String, sources: List<Provider>, excluded: Set<String>, focusEnabled: Boolean, onToggle: (String) -> Unit) {
    items(sources, key = { "$prefix-${it.id}" }) { p ->
        CheckRow(p.name, p.id !in excluded, focusEnabled, leading = { OriginBadge(p, small = true) }) { onToggle(p.id) }
    }
}

/** Red sa izabranom aplikacijom (ikonica + naziv) i dugmicima Izaberi/Promeni i Ukloni. */
@Composable
private fun AppChoiceRow(
    title: String,
    description: String,
    pkg: String?,
    state: LauncherUiState,
    focusEnabled: Boolean,
    onPick: () -> Unit,
    onClear: () -> Unit,
) {
    val s = LocalStrings.current
    val app = pkg?.let { p -> state.apps.find { it.packageName == p } }
    ActionRow(title, description) {
        if (app != null) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp)) {
                AppIcon(app.icon)
                Spacer(Modifier.width(10.dp))
                Text(app.label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(140.dp), maxLines = 1)
            }
        } else StatusText(false, s.notChosen)
        Choice(if (app != null) s.change else s.chooseApp, false, focusEnabled, onClick = onPick)
        if (app != null) Choice(s.clear, false, focusEnabled, onClick = onClear)
    }
}

private fun Set<String>.toggle(id: String) = if (id in this) this - id else this + id

/** JEZIK: srpski, engleski i zabavni jezici (FunStrings). */
@Composable
fun LanguageSettingsScreen(state: LauncherUiState, actions: LauncherActions, focusEnabled: Boolean) {
    val s = LocalStrings.current
    SettingsSplitPage(
        Screen.SET_LANGUAGE, focusEnabled,
        listOf(
            SettingsSection("language", s.language, state.settings.language.label, Icons.Filled.Translate) {
                Language.entries.forEach { lang ->
                    item(key = "lang-$lang") {
                        CheckRow(lang.label, state.settings.language == lang, focusEnabled, radio = true) { actions.updateSettings { it.copy(language = lang) } }
                    }
                }
            },
        ),
    )
}
