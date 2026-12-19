package com.maverick.remote

import org.junit.Assert.assertEquals
import org.junit.Test

/** Ono sto TV salje (`remoteStreamsJson` u launcheru) telefon mora tako i da procita. */
class StreamsTest {
    @Test
    fun followsTheSectionOnTheTv() {
        assertEquals(TvShelf("movies", "nfx"), TvShelf.parse("movies nfx"))
        assertEquals(null, TvShelf.parse(""))
        assertEquals("movies", TvShelf().follow("movies")) // TV jos nije javio
        assertEquals("series", TvShelf("series").follow("movies"))
        assertEquals(null, TvShelf("live").follow("movies"))
        assertEquals(null, TvShelf("movies").follow(null)) // telefon sam ne ulazi u filtere
    }

    @Test
    fun readsTheLinkWindow() {
        val s = Streams.parse(
            """{"open":true,"t":"Show","s":"2024","i":"","series":true,"seasons":[1,2],"season":2,"eps":[{"k":"tt1:2:1","n":1,"t":"A"}],"ep":"tt1:2:1",
            "addons":[{"k":3,"n":"Addon"}],"addon":3,"links":[{"t":"L","q":"4K","z":"2 GB","p":"9"}],"busy":false,"err":""}""",
        )
        val want = Streams(true, "Show", "2024", null, true, listOf(1, 2), 2, listOf(StreamEpisode("tt1:2:1", 1, "A")), "tt1:2:1",
            listOf(StreamAddon(3, "Addon")), 3, listOf(StreamLink("L", "4K", "2 GB", "9")))
        assertEquals(want, s)
        assertEquals(false, Streams.parse("""{"open":false}""")?.open)
    }
}
