package com.maverick.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** Saved settings must survive an update: write -> read gives the same values, old/broken data falls back to defaults. */
class SettingsJsonTest {
    private val custom = LauncherSettings(
        language = Language.EN,
        dock = DockSettings(DockMode.ALWAYS, false, listOf("a.b", "c.d"), setOf(DockButton.REMOTE, DockButton.OPTIMIZE), DockSize.LARGE),
        gradient = GradientPreset.OCEAN,
        theme = LauncherTheme.NEON,
        status = StatusBarSettings(network = false, battery = false, clockStyle = ClockStyle.SEGMENT, clockSize = ClockSize.LARGE),
        iconPack = "pack.icons",
        customIcons = mapOf("a.b" to "pack:x"),
        tvApp = "tv.app",
        tvProfile = "Profil",
        musicApp = "music.app",
        musicFeedApps = setOf("m1", "m2"),
        youtubeApp = "yt.app",
        feedWatchNext = false,
        feedExcluded = setOf("f1"),
        searchExcluded = setOf("s1", "s2"),
        overrideHome = true,
        autoOptimize = false,
    )

    @Test
    fun settingsRoundTrip() {
        assertEquals(custom, SettingsJson.parseSettings(SettingsJson.settingsJson(custom).toString()))
        assertEquals(LauncherSettings(), SettingsJson.parseSettings(SettingsJson.settingsJson(LauncherSettings()).toString()))
    }

    @Test
    fun deviceRoundTrip() {
        val d = DeviceState(
            previousHome = "old.home/.Main", previousAccessibility = "", disabledByUs = setOf("x"), revokedByUs = setOf("y"),
            audioOutput = "PCH#3", audioMixer = false, skippedUpdate = 7, setupPromptShown = true, pinHash = "abc", lockedApps = setOf("z"),
        )
        assertEquals(d, SettingsJson.parseDevice(SettingsJson.deviceJson(d).toString()))
        assertEquals(DeviceState(), SettingsJson.parseDevice(SettingsJson.deviceJson(DeviceState()).toString()))
    }

    @Test
    fun missingOrBrokenDataGivesDefaults() {
        assertEquals(LauncherSettings(), SettingsJson.parseSettings(null))
        assertEquals(LauncherSettings(), SettingsJson.parseSettings("not json"))
        assertEquals(LauncherSettings(), SettingsJson.parseSettings("{}"))
        assertEquals(DeviceState(), SettingsJson.parseDevice(null))
        assertEquals(DeviceState(), SettingsJson.parseDevice("[1,2"))
    }

    @Test
    fun removedOrUnknownValuesFallBack() {
        // v0.5.1 removed the dock "Off" mode; Tiles layout was removed too.
        val s = SettingsJson.parseSettings("""{"dock":{"mode":"OFF","size":"HUGE"},"homeLayout":"TILES","language":"KLINGON_XX","status":{"clockStyle":"NOPE"}}""")
        assertEquals(DockMode.ON_DEMAND, s.dock.mode)
        assertEquals(DockSize.MEDIUM, s.dock.size)
        assertEquals(LauncherTheme.BUBBLES, s.theme)
        assertEquals(Language.SR, s.language)
        assertEquals(ClockStyle.CLASSIC, s.status.clockStyle)
    }

    /** Podesavanja sa TV-a pre 1.0.0-alpha3: klizna traka, Cyber pozadina, stakleni sat, vrtlog, QR dugme. */
    @Test
    fun settingsFromAlpha2KeepEverythingThatStillExists() {
        val s = SettingsJson.parseSettings(
            """{"language":"EN","gradient":"CYBER","homeLayout":"SLIDER","tvApp":"a.b","overrideHome":true,"skipStockLauncher":true,
                "dock":{"apps":["x.y"],"size":"LARGE","animation":"SWIRL"},"status":{"qr":false,"date":false,"clockStyle":"OUTLINE","clockSize":"XLARGE"}}""",
        )
        assertEquals(
            LauncherSettings(language = Language.EN, tvApp = "a.b", overrideHome = true, dock = DockSettings(apps = listOf("x.y"), size = DockSize.LARGE), status = StatusBarSettings(date = false)),
            s,
        )
        assertEquals(LauncherTheme.NEON, SettingsJson.parseSettings("""{"homeLayout":"NEON"}""").theme)
    }

    @Test
    fun olderVersionWithoutNewFieldsKeepsDefaultsForThem() {
        // Settings saved before the QR switch, clock styles and dock buttons existed.
        val s = SettingsJson.parseSettings("""{"language":"EN","status":{"clock":false}}""")
        assertEquals(Language.EN, s.language)
        assertEquals(false, s.status.clock)
        assertEquals(DockSettings().buttons, s.dock.buttons)
        assertEquals(null, s.musicFeedApps)
    }
}
