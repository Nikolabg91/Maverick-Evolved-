package com.maverick.launcher

import android.content.Intent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.Paint
import androidx.compose.ui.graphics.asImageBitmap
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.Keyboard
import com.android.resources.Navigation
import com.android.resources.ScreenOrientation
import com.android.resources.ScreenRatio
import com.android.resources.ScreenSize
import com.android.resources.TouchScreen
import com.maverick.launcher.data.AppInfo
import com.maverick.launcher.data.BluetoothStatus
import com.maverick.launcher.data.DemoContent
import com.maverick.launcher.data.MediaTab
import com.maverick.launcher.data.NetworkStatus
import com.maverick.launcher.data.Weather
import com.maverick.launcher.data.HomeApp
import com.maverick.launcher.data.Language
import com.maverick.launcher.data.LauncherSettings
import com.maverick.launcher.data.Profile
import com.maverick.launcher.ui.PinRequest
import com.maverick.launcher.ui.PinMode
import com.maverick.launcher.data.SystemState
import com.maverick.launcher.data.StockLauncher
import com.maverick.launcher.ui.i18n.LocalStrings
import com.maverick.launcher.ui.i18n.Strings
import android.content.ComponentName
import com.maverick.launcher.ui.LauncherActions
import com.maverick.launcher.ui.LauncherApp
import com.maverick.launcher.ui.LauncherUiState
import com.maverick.launcher.ui.Screen
import com.maverick.launcher.ui.theme.MaverickTheme
import org.junit.Rule
import org.junit.Test

/** Renders the screens on the JVM (no emulator). `./gradlew recordPaparazziDebug` -> app/src/test/snapshots/images */
class ScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig(
            // 960x540 px per tile (below Paparazzi's 1000 px limit), 4 tiles = 1920x1080.
            screenWidth = 960,
            screenHeight = 540,
            xdpi = 320,
            ydpi = 320,
            orientation = ScreenOrientation.LANDSCAPE,
            density = Density.XHIGH,
            ratio = ScreenRatio.LONG,
            size = ScreenSize.XLARGE,
            keyboard = Keyboard.NOKEY,
            touchScreen = TouchScreen.NOTOUCH,
            navigation = Navigation.DPAD,
            softButtons = false,
        ),
        theme = "android:Theme.DeviceDefault.NoActionBar",
        maxPercentDifference = 0.1,
    )

    private val demo = DemoContent

    private val apps by lazy {
        listOf(
        // Made-up apps (public screenshots without real brands), same as DemoProviders.
        "ViewTube" to 0xFFE53935, "FlixWave" to 0xFFD7263D, "Streamly" to 0xFF7B5BF5,
        "Orbit+" to 0xFF2D6CDF, "KablTV" to 0xFF00A0DF, "Wavelet" to 0xFF1DB98A,
        ).map { (name, color) -> fakeApp(name, color.toInt()) }
    }

    // ---------- Novi ekrani (na srpskom, izmisljeni sadrzaj) ----------

    private val evo by lazy { base.copy(settings = base.settings.copy(language = Language.SR), weather = Weather(temperature = 8, code = 3, city = ""), profiles = emptyList(), details = EvoDemo.details(), videos = EvoDemo.videos()) }
    private fun evoShot(state: LauncherUiState) = shot(state, Language.SR)

    @Test fun evoLive() = evoShot(evo.copy(mediaTab = MediaTab.LIVE, mediaFeed = EvoDemo.live(), favoriteChannels = setOf("k1")))
    @Test fun evoChannels() = evoShot(evo.copy(mediaTab = MediaTab.LIVE, mediaFeed = EvoDemo.channels(), favoriteChannels = setOf("RTS 1")))
    @Test fun evoMovies() = evoShot(evo.copy(mediaTab = MediaTab.MOVIES, mediaFeed = EvoDemo.movies()))
    @Test fun evoNetflix() = evoShot(evo.copy(mediaTab = MediaTab.MOVIES, service = com.maverick.launcher.data.StreamingService.NETFLIX, mediaFeed = EvoDemo.service(com.maverick.launcher.data.Providers.NETFLIX)))
    @Test fun evoSeries() = evoShot(evo.copy(mediaTab = MediaTab.SERIES, mediaFeed = EvoDemo.series()))
    @Test fun evoTube() = evoShot(evo.copy(mediaTab = MediaTab.YOUTUBE, mediaFeed = EvoDemo.tube()))
    @Test fun evoSearch() = evoShot(evo.copy(screen = Screen.SEARCH, searchQuery = "horizont", searchResults = EvoDemo.search()))
    @Test fun evoDock() = evoShot(evo.copy(mediaTab = MediaTab.LIVE, mediaFeed = EvoDemo.live(), dockVisible = true))
    @Test fun evoLinksMovie() = evoShot(evo.copy(mediaTab = MediaTab.MOVIES, mediaFeed = EvoDemo.movies(), streamWindow = EvoDemo.movieWindow()))
    @Test fun evoLinksSeries() = evoShot(evo.copy(mediaTab = MediaTab.SERIES, mediaFeed = EvoDemo.series(), streamWindow = EvoDemo.seriesWindow()))
    @Test fun evoTvProfile() = evoShot(evo.copy(screen = Screen.SET_APPS, tvProfiles = listOf("Porodični", "Profil 1", "Profil 2"), stremioAddons = 3, settings = evo.settings.copy(tvProfile = "Profil 1")))
    @Test fun evoSettingsLauncher() = evoShot(evo.copy(screen = Screen.SET_GENERAL, settings = evo.settings.copy(overrideHome = true), system = SystemState(
        isDefaultLauncher = true, accessibilityEnabled = true, adbAvailable = true, loaded = true, previousHomeLabel = "Google TV",
        stockLaunchers = listOf(StockLauncher("demo.stock", "Google TV", false)),
    )))
    @Test fun evoDockNeon() = evoShot(evo.copy(mediaTab = MediaTab.MOVIES, mediaFeed = EvoDemo.movies(), dockVisible = true, settings = evo.settings.copy(theme = com.maverick.launcher.data.LauncherTheme.NEON)))

    @Test fun evoNeon() = evoShot(evo.copy(mediaTab = MediaTab.LIVE, mediaFeed = EvoDemo.live(), settings = evo.settings.copy(theme = com.maverick.launcher.data.LauncherTheme.NEON)))
    /** Najsiri sadrzaj desno od menija: veliki sat i dugacak datum ne smeju da udju u meni. */
    @Test fun evoBigClock() = evoShot(evo.copy(mediaTab = MediaTab.MOVIES, mediaFeed = EvoDemo.movies(), settings = evo.settings.copy(status = evo.settings.status.copy(clockSize = com.maverick.launcher.data.ClockSize.LARGE, clockStyle = com.maverick.launcher.data.ClockStyle.SEGMENT))))
    @Test fun evoSettings() = evoShot(evo.copy(screen = Screen.SETTINGS))
    @Test fun evoSettingsTheme() = evoShot(evo.copy(screen = Screen.SET_APPEARANCE))
    @Test fun evoSettingsClock() = shot(evo.copy(screen = Screen.SET_APPEARANCE), Language.SR, section = "clock")
    @Test fun evoSettingsDock() = shot(evo.copy(screen = Screen.SET_APPEARANCE), Language.SR, section = "dockApps")
    @Test fun evoSettingsCinema() = shot(evo.copy(screen = Screen.SET_APPS, stremioAddons = 3, sources = demo.sources()), Language.SR, section = "cinema")

    private val base by lazy {
        LauncherUiState(
        apps = apps,
        weather = Weather(temperature = 8, code = 3, city = ""),
        network = NetworkStatus.WIFI,
        bluetooth = BluetoothStatus.ON,
        settings = LauncherSettings(language = Language.EN),
        profiles = listOf(Profile("a", "Alex"), Profile("b", "Kids")),
        activeProfileId = "a",
        update = com.maverick.launcher.data.UpdateState(currentName = "0.4.0", upToDate = true),
        )
    }

    @Test
    fun search() = shot(base.copy(screen = Screen.SEARCH, searchQuery = "the", searchResults = demo.searchNow("the")))

    @Test
    fun music() = shot(base.copy(screen = Screen.MUSIC, musicFeed = demo.musicNow()))

    @Test
    fun settings() = shot(base.copy(screen = Screen.SETTINGS))

    @Test
    fun settingsGeneral() = shot(
        base.copy(
            screen = Screen.SET_GENERAL,
            system = SystemState(
                isDefaultLauncher = false,
                accessibilityEnabled = true,
                launchers = listOf(HomeApp("com.example.launcher", "Another launcher", ComponentName("a", "b"))),
                stockLaunchers = listOf(
                    StockLauncher("demo.stock.home", "Stock home screen", true),
                    StockLauncher("demo.stock.classic", "Classic TV home", false),
                ),
                previousHomeLabel = "Another launcher",
                adbAvailable = true,
            ),
        ),
    )

    @Test
    fun settingsAppearance() = shot(base.copy(screen = Screen.SET_APPEARANCE))

    @Test
    fun settingsApps() = shot(base.copy(screen = Screen.SET_APPS, sources = demo.sources()))

    @Test
    fun settingsProfile() = shot(base.copy(screen = Screen.SET_PROFILE))

    @Test
    fun pinDialog() = shot(base.copy(screen = Screen.APPS, pinRequest = PinRequest(PinMode.UNLOCK)))

    @Test
    fun appPicker() = shot(base.copy(appPicker = com.maverick.launcher.ui.AppPickerRequest(com.maverick.launcher.ui.AppPickerKind.TV, true)))

    @Test
    fun settingsAppsLock() = shot(
        base.copy(
            screen = Screen.SET_APPS,
            device = com.maverick.launcher.data.DeviceState(pinHash = "x", lockedApps = setOf("flixwave")),
            settings = LauncherSettings(language = Language.EN, tvApp = "kabltv"),
        ),
    )

    
    
    

    @Test
    fun settingsNeon() = shot(base.copy(screen = Screen.SETTINGS, settings = LauncherSettings(language = Language.EN, theme = com.maverick.launcher.data.LauncherTheme.NEON)))

    @Test
    fun remoteQr() = shot(base.copy(showRemoteQr = true))

    @Test
    fun musicSources() = shot(base.copy(apps = apps + listOf(fakeApp("Melodia", 0xFFA238FF.toInt()), fakeApp("TuneBox", 0xFFFF7043.toInt())),
        musicSourcePicker = com.maverick.launcher.ui.MusicSourcePicker(listOf("wavelet", "melodia", "tunebox"), setOf("wavelet", "melodia"), true)))

    @Test
    fun settingsSound() = shot(
        base.copy(
            screen = Screen.SET_GENERAL,
            device = com.maverick.launcher.data.DeviceState(audioOutput = com.maverick.launcher.data.AudioControl.AUTO),
            audio = com.maverick.launcher.data.AudioState(
                loaded = true,
                outputs = listOf(
                    com.maverick.launcher.data.AudioPcm("PCH", 0, 0, "ALC269 Analog"),
                    com.maverick.launcher.data.AudioPcm("PCH", 0, 3, "HDMI 0"),
                    com.maverick.launcher.data.AudioPcm("PCH", 0, 7, "HDMI 1"),
                    com.maverick.launcher.data.AudioPcm("PCH", 0, 8, "HDMI 2"),
                ),
                active = com.maverick.launcher.data.AudioPcm("PCH", 0, 3, "HDMI 0"),
                monitor = "TV",
                volume = 9,
                maxVolume = 15,
            ),
        ),
        section = "sound",
    )

    private val newVersion = com.maverick.launcher.data.UpdateInfo(
        6, "0.5.0", "", "New home themes and a faster Cinema feed.",
    )

    @Test
    fun settingsUpdate() = shot(
        base.copy(screen = Screen.SET_GENERAL, update = com.maverick.launcher.data.UpdateState(currentName = "0.4.0", available = newVersion)),
        section = "update",
    )

    @Test
    fun settingsClock() = shot(
        base.copy(
            screen = Screen.SET_APPEARANCE,
            settings = base.settings.copy(status = base.settings.status.copy(clockStyle = com.maverick.launcher.data.ClockStyle.DOTS, clockSize = com.maverick.launcher.data.ClockSize.LARGE)),
        ),
        section = "clock",
    )

    /** All clock styles side by side (internal check, not copied to screenshots/). */
    @Test
    fun clockStyles() {
        paparazzi.snapshot {
            Box(Modifier.fillMaxSize().then(Modifier.background(androidx.compose.ui.graphics.Color(0xFF15161A)))) {
                androidx.compose.foundation.layout.Column(Modifier.wrapContentSize().offset(10.dp, 10.dp)) {
                    com.maverick.launcher.data.ClockStyle.entries.chunked(2).forEach { row ->
                        androidx.compose.foundation.layout.Row {
                            row.forEach {
                                Box(Modifier.requiredSize(220.dp, 80.dp), contentAlignment = Alignment.Center) {
                                    com.maverick.launcher.ui.components.ClockFace("12:45", it, 40.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /** First start on a TV where Maverick isn't the home screen yet. */
    @Test
    fun homeSetupDialog() = shot(base.copy(system = SystemState(loaded = true, isDefaultLauncher = false, accessibilityEnabled = false)))

    @Test
    fun settingsDebug() = shot(
        base.copy(screen = Screen.SET_GENERAL, debugLog = com.maverick.launcher.data.DebugLog.State(enabled = true, bytes = 48_300)),
        section = "debug",
    )

    @Test
    fun logViewer() = paparazzi.snapshot {
        androidx.compose.runtime.CompositionLocalProvider(com.maverick.launcher.ui.i18n.LocalStrings provides com.maverick.launcher.ui.i18n.Strings.EN) {
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF0C0D0F))) {
                com.maverick.launcher.ui.components.LogViewerDialog("http://10.0.0.20:41234/ab12cd34", onDismiss = {})
            }
        }
    }

    @Test
    fun updateDialog() = shot(base.copy(update = com.maverick.launcher.data.UpdateState(currentName = "0.4.0", available = newVersion)))

    /**
     * Paparazzi scales every image down to at most 1000 px, so the 1920x1080 screen (960x540 dp)
     * is rendered as 4 tiles and stitched by tools/stitch_screenshots.py.
     */
    private fun shot(input: LauncherUiState, language: Language = Language.EN, section: String? = null) {
        // Public screenshots: no location (city) in the top bar.
        val state = input.copy(settings = input.settings.copy(status = input.settings.status.copy(location = false)))
        for (row in 0..1) for (col in 0..1) {
            paparazzi.snapshot(name = "r${row}c$col") {
                CompositionLocalProvider(LocalInspectionMode provides true) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .wrapContentSize(Alignment.TopStart, unbounded = true),
                    ) {
                        Box(
                            Modifier
                                .offset(x = (-480 * col).dp, y = (-270 * row).dp)
                                .requiredSize(960.dp, 540.dp),
                        ) {
                            CompositionLocalProvider(LocalStrings provides Strings.of(language)) {
                                CompositionLocalProvider(com.maverick.launcher.ui.components.LocalPreviewArt provides EvoDemo::art, com.maverick.launcher.ui.components.LocalPreviewLogo provides EvoDemo::logo) {
                                    CompositionLocalProvider(com.maverick.launcher.ui.screens.settings.LocalPreviewSection provides section) {
                                        MaverickTheme { LauncherApp(state = state, actions = LauncherActions()) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun fakeApp(name: String, color: Int): AppInfo {
        val bmp = Bitmap.createBitmap(144, 144, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawCircle(72f, 72f, 72f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
        canvas.drawText(
            name.take(1),
            72f,
            92f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = android.graphics.Color.WHITE
                textSize = 60f
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
            },
        )
        val image = bmp.asImageBitmap()
        return AppInfo(name.lowercase(), name, image, image, Intent())
    }
}

