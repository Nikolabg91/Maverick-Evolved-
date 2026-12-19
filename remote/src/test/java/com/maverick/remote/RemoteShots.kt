package com.maverick.remote

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import org.junit.Rule
import org.junit.Test

class RemoteShots {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 400, screenHeight = 820, xdpi = 160, ydpi = 160, density = Density.MEDIUM),
        maxPercentDifference = 1.0,
    )

    private fun shot(content: @androidx.compose.runtime.Composable () -> Unit) = paparazzi.snapshot {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalInspectionMode provides true) { content() }
    }

    private val tv = Tv("10.0.0.20", 8642, "x", "Living Room TV", "Home Wi-Fi")

    @Test
    fun remote() = shot {
        Box(Modifier.fillMaxSize().remoteBackground()) {
            RemoteScreen(tv, Link.CONNECTED, 0.45f, "en", {}, {}, {}, {})
        }
    }

    @Test
    fun filters() = shot {
        Box(Modifier.fillMaxSize().remoteBackground()) {
            RemoteScreen(tv, Link.CONNECTED, 0.45f, "sr", {}, {}, {}, {}, section = "movies", service = "nfx")
        }
    }

    @Test
    fun keyboard() = shot {
        Box(Modifier.fillMaxSize().remoteBackground()) { KeyboardScreen(tv, "en", Results(), {}, {}, {}, "", {}, 0, {}) }
    }

    @Test
    fun results() = shot {
        val items = listOf(
            // Izmisljeni naslovi i servisi (javne slike bez pravih brendova).
            TvResult("1", "Desert Crown: Part Two", "2024 · Sci-fi", "Streamly", null),
            TvResult("2", "Desert Crown", "2021 · Sci-fi", "Streamly", null),
            TvResult("3", "Desert Planet", "1984 · Adventure", "FlixWave", null),
            TvResult("4", "Desert Crown: Prophecy", "2024 · Series", "Nova Play", null),
            TvResult("5", "Search “Desert” on ViewTube", "", "TubeBox", null),
        )
        Box(Modifier.fillMaxSize().remoteBackground()) {
            KeyboardScreen(tv, "en", Results("Desert", false, items, "f"), {}, {}, {}, "Desert", {}, 0, {})
        }
    }

    private val addons = listOf(StreamAddon(0, "Addon One"), StreamAddon(2, "Addon Two"), StreamAddon(3, "Addon Three"))
    private val links = listOf(
        StreamLink("Desert.Crown.Part.Two.2024.2160p.WEB-DL.HDR.DDP5.1", "4K", "18.2 GB", "412"),
        StreamLink("Desert.Crown.Part.Two.2024.1080p.BluRay.x264", "1080p", "9.6 GB", "1280"),
        StreamLink("Desert.Crown.Part.Two.2024.1080p.WEB.x265", "1080p", "3.1 GB", "655"),
        StreamLink("Desert.Crown.Part.Two.2024.720p.WEB", "720p", "1.4 GB", "98"),
        StreamLink("Desert Crown Part Two CAM", "", "", "7"),
    )

    @Test
    fun movieLinks() = shot {
        Box(Modifier.fillMaxSize().remoteBackground()) {
            LinksScreen("sr", Streams(true, "Desert Crown: Part Two", "2024 · Sci-fi", addons = addons, addon = 0, links = links), {}, {}, {})
        }
    }

    @Test
    fun seriesLinks() = shot {
        val eps = listOf("Pilot", "The Well", "Sand and Salt").mapIndexed { i, t -> StreamEpisode("tt1:1:${i + 1}", i + 1, t) }
        Box(Modifier.fillMaxSize().remoteBackground()) {
            LinksScreen("en", Streams(true, "Desert Crown: Prophecy", "2024 · Drama", null, true, listOf(1, 2, 3), 1, eps, "tt1:1:1", addons, 2, links), {}, {}, {})
        }
    }

    @Test
    fun linksLoading() = shot {
        Box(Modifier.fillMaxSize().remoteBackground()) { LinksScreen("sr", Streams(true, "Desert Planet", "1984", busy = true), {}, {}, {}) }
    }

    @Test
    fun remoteSerbian() = shot {
        Box(Modifier.fillMaxSize().remoteBackground()) {
            RemoteScreen(tv, Link.CONNECTED, 0.45f, "sr", {}, {}, {}, {})
        }
    }
}
