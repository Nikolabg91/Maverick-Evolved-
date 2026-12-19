package com.maverick.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** Saved settings must survive an update: write -> read gives the same values, old/broken data falls back to defaults. */
class SettingsJsonTest {
    private val custom = LauncherSettings(
        language = Language.EN,
        dock = DockSettings(DockMode.ALWAYS, false, listOf("a.b", "c.d"), setOf(DockButton.REMOTE, DockButton.OPTIMIZE), DockSize.LARGE, DockAnimation.SWIRL),
        gradient = GradientPreset.CYBER,
        homeLayout = HomeLayout.NEON,
        status = StatusBarSettings(network = false, battery = false, qr = false, clockStyle = ClockStyle.SEGMENT, clockSize = ClockSize.XLARGE),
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
        skipStockLauncher = true,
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
        assertEquals(HomeLayout.BUBBLES, s.homeLayout)
        assertEquals(Language.SR, s.language)
        assertEquals(ClockStyle.GLASS, s.status.clockStyle)
    }

    @Test
    fun olderVersionWithoutNewFieldsKeepsDefaultsForThem() {
        // Settings saved before the QR switch, clock styles and dock buttons existed.
        val s = SettingsJson.parseSettings("""{"language":"EN","status":{"clock":false}}""")
        assertEquals(Language.EN, s.language)
        assertEquals(false, s.status.clock)
        assertEquals(true, s.status.qr)
        assertEquals(DockSettings().buttons, s.dock.buttons)
        assertEquals(null, s.musicFeedApps)
    }
}
