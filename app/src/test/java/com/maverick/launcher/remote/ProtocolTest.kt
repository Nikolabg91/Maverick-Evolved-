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
}
