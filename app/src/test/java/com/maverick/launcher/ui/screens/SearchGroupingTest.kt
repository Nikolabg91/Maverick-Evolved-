package com.maverick.launcher.ui.screens

import com.maverick.launcher.data.ContentItem
import com.maverick.launcher.data.ContentType
import com.maverick.launcher.data.Provider
import com.maverick.launcher.data.SearchResult
import com.maverick.launcher.data.YOUTUBE_SEARCH_ID
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchGroupingTest {
    private fun p(id: String) = Provider(id, id.uppercase(), id, 0xFF000000)
    private fun r(title: String, year: Int?, src: String, type: ContentType = ContentType.MOVIE, id: String = "$title-$src") =
        SearchResult(ContentItem(id, title, type, year, p("origin")), p(src))

    @Test
    fun sameTitleFromSeveralServicesIsOneRow() {
        val g = groupResults(listOf(r("The Physicist", 2023, "a"), r("Other", 2020, "a"), r("the physicist ", 2023, "b"), r("The Physicist", 2023, "b")))
        assertEquals(2, g.size)
        assertEquals(listOf("a", "b"), g[0].results.map { it.source.id })
        assertEquals("Other", g[1].item.title)
    }

    @Test
    fun differentYearOrTypeStaysSeparate() {
        val g = groupResults(listOf(r("Dune", 1984, "a"), r("Dune", 2021, "a"), r("Dune", 2021, "b", ContentType.SERIES)))
        assertEquals(3, g.size)
    }

    @Test
    fun youtubeSearchIsNeverMerged() {
        val yt = SearchResult(ContentItem(YOUTUBE_SEARCH_ID, "Dune", ContentType.VIDEO, null, p("yt")), p("yt"))
        val g = groupResults(listOf(r("Dune", null, "a", ContentType.VIDEO), yt))
        assertEquals(2, g.size)
    }
}
