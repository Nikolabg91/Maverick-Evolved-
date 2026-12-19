package com.maverick.launcher.remote

import com.maverick.launcher.data.ContentItem
import com.maverick.launcher.data.ContentType
import com.maverick.launcher.data.Provider
import com.maverick.launcher.data.SearchResult
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.URI
import java.net.URLDecoder

/** What the TV sends must be what the phone app reads (QR code and search results). */
class ProtocolTest {
    private fun query(uri: String): Map<String, String> =
        URI(uri).rawQuery.split('&').associate { kv -> kv.substringBefore('=') to URLDecoder.decode(kv.substringAfter('='), "UTF-8") }

    @Test
    fun qrCodeKeepsNamesWithSpacesAndSymbols() {
        val uri = RemoteServer.connectUri("10.0.0.20", 8642, "ab12", "Living room – TV & more", "Home Wi-Fi #2 ?=&")
        assertEquals("maverick", URI(uri).scheme)
        val q = query(uri)
        assertEquals("10.0.0.20", q["h"])
        assertEquals("8642", q["p"])
        assertEquals("ab12", q["k"])
        assertEquals("Living room – TV & more", q["n"])
        assertEquals("Home Wi-Fi #2 ?=&", q["w"])
    }

    @Test
    fun qrCodeWithoutWifi() {
        val q = query(RemoteServer.connectUri("10.0.0.20", 8642, "ab12", "TV", null))
        assertEquals(null, q["w"])
    }

    @Test
    fun searchResultsHaveTheFieldsThePhoneReads() {
        val src = Provider("streamly", "Streamly", "S", 0xFF000000)
        val item = ContentItem("tt1", "The \"Quoted\" Film", ContentType.MOVIE, 2023, src, subtitle = "Drama")
        val many = List(50) { SearchResult(item.copy(id = "tt$it"), src) }
        val o = JSONObject(remoteResultsJson("film", many, busy = true))
        assertEquals("film", o.getString("q"))
        assertEquals(true, o.getBoolean("busy"))
        val items = o.getJSONArray("items")
        assertEquals(40, items.length())
        val first = items.getJSONObject(0)
        assertEquals("tt0-streamly", first.getString("k"))
        assertEquals("The \"Quoted\" Film", first.getString("t"))
        assertEquals("2023 · Drama", first.getString("s"))
        assertEquals("Streamly", first.getString("b"))
        assertEquals("", first.getString("i"))
    }

    @Test
    fun searchLettersOfNewAndOldRemote() {
        assertEquals(RemoteSearch(com.maverick.launcher.data.SearchKind.SERIES, "dark city"), RemoteSearch.parse("S s dark city"))
        assertEquals(com.maverick.launcher.data.SearchKind.ALL, RemoteSearch.parse("S m film").kind)
        assertEquals(true, RemoteSearch.parse("S a song").music)
    }

    /** Telefon dobija samo dodatke sa linkovima, a adresa dodatka (moze da sadrzi licni kljuc) nikad. */
    @Test
    fun linkWindowForThePhone() {
        val src = Provider("streamly", "Streamly", "S", 0xFF000000)
        val a = listOf("one", "two").map { com.maverick.launcher.data.StreamAddon(it, "Addon $it", "https://addon/secretkey-$it/manifest.json") }
        val link = com.maverick.launcher.data.StreamLink("Film 1080p", "1080p", "2 GB", "12", "x", "{\"url\":\"secretkey\"}")
        val w = com.maverick.launcher.ui.StreamWindow(
            ContentItem("tt1", "Film", ContentType.MOVIE, 2023, src), addons = a, addon = a[1],
            links = mapOf(a[0].url to emptyList(), a[1].url to listOf(link)),
        )
        val json = remoteStreamsJson(w)
        assertEquals(false, json.contains("secretkey"))
        val o = JSONObject(json)
        assertEquals(1, o.getJSONArray("addons").length())
        assertEquals(1, o.getJSONArray("addons").getJSONObject(0).getInt("k"))
        assertEquals(1, o.getInt("addon"))
        assertEquals("12", o.getJSONArray("links").getJSONObject(0).getString("p"))
        assertEquals(false, o.getBoolean("busy"))
        assertEquals(false, JSONObject(remoteStreamsJson(null)).getBoolean("open"))
    }

    @Test
    fun sectionWithService() {
        val nfx = com.maverick.launcher.data.StreamingService.NETFLIX
        assertEquals("movies nfx", remoteShelf(com.maverick.launcher.data.MediaTab.MOVIES, nfx))
        assertEquals("tube all", remoteShelf(com.maverick.launcher.data.MediaTab.YOUTUBE, null))
        assertEquals("nfx", RemoteAction.Open("series nfx").service)
        assertEquals(null, RemoteAction.Open("movies").service)
        assertEquals(nfx, com.maverick.launcher.data.StreamingService.of("nfx"))
    }
}
