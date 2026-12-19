package com.maverick.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChannelPickTest {
    private fun p(ch: String, from: Long, title: String, img: String) =
        GuideProgram(ch, from, from + 10, title, null, "https://a/2026/01/$img", null)

    private val guide = TvGuide(
        listOf(GuideChannel("A", "A", null), GuideChannel("B", "B", null)),
        listOf(
            p("A", 0, "Dnevnik", "x-1_stb_xl.jpg"), p("B", 0, "Dnevnik", "x-1_stb_xl.jpg"),
            p("A", 10, "Kviz", "k_xl.jpg"), p("B", 10, "Film", "f_xl.jpg"),
        ),
    )

    @Test fun sameImageOnBothServers() =
        assertEquals(showKey("Vesti", "https://images-web/4762/ab-cd_xl.jpg"), showKey("VESTI", "https://images-android-tv/4762/ab_cd_stb_xl.jpg"))

    @Test fun ownShowsComeFirst() = assertEquals(listOf("Kviz", "Dnevnik"), guide.tellingShows("A", 1).map { it.second })

    /** Isti dnevnik na dva kanala ne odlucuje sam; emisija koju daje samo jedan kanal odlucuje. */
    @Test fun simulcastIsDecidedByOwnShow() {
        val news = showKey("Dnevnik", "x-1_xl.jpg"); val quiz = showKey("Kviz", "k_xl.jpg")
        assertNull(pickChannel(mapOf(news to setOf(178, 726)), guide.carriers))
        assertEquals(ChannelPick(726, true), pickChannel(mapOf(news to setOf(178, 726), quiz to setOf(726)), guide.carriers))
        assertEquals(false, pickChannel(mapOf(quiz to setOf(737, 2109)), guide.carriers)?.sure)
    }
}
