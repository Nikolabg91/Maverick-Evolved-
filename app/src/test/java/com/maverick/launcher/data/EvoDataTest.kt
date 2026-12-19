package com.maverick.launcher.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLDecoder
import java.util.zip.InflaterInputStream

class EvoDataTest {
    private val xml = """<?xml version="1.0"?><tv>
        <channel id="a"><display-name>Prvi HD (RS)</display-name><icon src="http://x/a.png"/></channel>
        <channel id="b"><display-name>Drugi (RS)</display-name></channel>
        <channel id="c"><display-name>Tudji</display-name></channel>
        <programme start="20261219120000 +0100" stop="20261219130000 +0100" channel="a"><title>Vesti &amp; sport</title><category>Sport</category><icon src="https://images-web.ug-be.cdn.united.cloud/1.jpg"/></programme>
        <programme start="20261219130000 +0100" stop="20261219140000 +0100" channel="a"><title>Film</title></programme>
        <programme start="20261218100000 +0100" stop="20261218110000 +0100" channel="a"><title>Juce</title></programme>
        <programme start="20261219100000 +0000" stop="20261219130000 +0000" channel="b"><title>Erotic night</title><icon src="https://images-web.ug-be.cdn.united.cloud/2.jpg"/></programme>
        <programme start="20261219100000 +0000" stop="20261219130000 +0000" channel="c"><title>X</title></programme></tv>"""
    private val noon = xmltvTime("20261219113000 +0000") // 12:30 u Beogradu

    @Test fun guideKeepsOnlyCurrentEonProgrammes() {
        val g = parseXmltv(xml.byteInputStream(), noon)
        assertEquals(listOf("Prvi"), g.channels.map { it.name })
        assertEquals(listOf("Vesti & sport", "Film"), g.byChannel.getValue("a").map { it.title })
        assertEquals("Vesti & sport", g.now("a", noon)?.title)
        assertEquals("Film", g.next("a", noon)?.title)
    }

    @Test fun liveFeedHasShelvesWithProgress() {
        val f = liveFeed(parseXmltv(xml.byteInputStream(), noon), noon, Providers.EON, listOf("a"), emptySet())
        assertEquals(listOf("now", "recent", "channels", "sport", "soon"), f.channels.map { it.title })
        val now = f.channels.first().items.single()
        assertEquals(0.5f, now.progress!!, 0.001f)
        assertEquals(30, now.remainingMinutes)
        assertEquals("a", now.channelId)
        assertNull(f.channels.last().items.single().progress)
    }

    @Test fun addonsWithoutStreamsOrLocalOnesAreSkipped() {
        val list = JSONArray("""[
            {"transportUrl":"https://m/manifest.json","manifest":{"id":"m","name":"Meta","resources":["catalog","meta"],"types":["movie"]}},
            {"transportUrl":"http://127.0.0.1:11470/local-addon/manifest.json","manifest":{"id":"l","name":"Local","resources":["stream"],"types":["movie"]}},
            {"transportUrl":"https://a/opt=1/manifest.json","manifest":{"id":"a","name":"A","resources":["stream"],"types":["movie","series"],"idPrefixes":["tt"]}},
            {"transportUrl":"https://b/manifest.json","manifest":{"id":"b","name":"B","resources":[{"name":"stream","types":["series"],"idPrefixes":["kitsu"]}],"types":["movie"]}}]""")
        val a = StremioSource.parseAddons(list)
        assertEquals(listOf("A", "B"), a.map { it.name })
        assertTrue(a[0].supports("movie", "tt1"))
        assertTrue(!a[1].supports("series", "tt1"))
    }

    @Test fun streamTextIsSplitIntoColumns() {
        val json = JSONObject("""{"streams":[{"name":"Addon\n4k HDR","title":"Film.2026.2160p.WEB\n👤 89 💾 15.2 GB ⚙️ X","infoHash":"abc","fileIdx":1},{"name":"nema izvora"},{"name":"B 1080p","description":"opis","url":"http://x/y.mp4"}]}""")
        val l = StremioSource.parseStreams(json, StreamAddon("a", "Addon", "https://a/manifest.json"))
        assertEquals(2, l.size)
        assertEquals(listOf("Film.2026.2160p.WEB", "4K", "15.2 GB", "89"), listOf(l[0].title, l[0].quality, l[0].size, l[0].seeds))
        assertEquals("1080p", l[1].quality)
    }

    /** Isti format kao stremio-core: base64(zlib(json)) + adrese dodatka i Cinemete, tip, naslov, video. */
    @Test fun playerLinkRoundTrip() {
        val raw = """{"name":"A","infoHash":"abc","fileIdx":3}"""
        val addon = StreamAddon("a", "A", "https://a/opt=1|b/manifest.json")
        val uri = StremioSource.playerUri(StreamLink("t", null, null, null, "", raw), addon, "series", "tt1", "tt1:2:3")
        val parts = uri.removePrefix("stremio:///player/").split("/").map { URLDecoder.decode(it, "UTF-8") }
        assertEquals(6, parts.size)
        assertEquals(raw, InflaterInputStream(java.util.Base64.getDecoder().decode(parts[0]).inputStream()).readBytes().decodeToString())
        assertEquals(listOf(addon.url, "https://v3-cinemeta.strem.io/manifest.json", "series", "tt1", "tt1:2:3"), parts.drop(1))
    }

    @Test fun episodesSkipSpecialsAndUnreleased() {
        val e = StremioSource.parseEpisodes(JSONObject("""{"meta":{"videos":[
            {"id":"tt1:0:1","season":0,"episode":1,"name":"S"},{"id":"tt1:1:2","season":1,"episode":2,"name":"B","released":"2020-01-01T00:00:00.000Z"},
            {"id":"tt1:1:1","season":1,"number":1,"name":"A"},{"id":"tt1:2:1","season":2,"episode":1,"name":"C","released":"2099-01-01T00:00:00.000Z"}]}}"""), "2026-12-19T00:00:00Z")
        assertEquals(listOf("tt1:1:1", "tt1:1:2"), e.map { it.id })
    }

    @Test fun channelLogoNames() {
        assertEquals("rts1.webp", logoFile("RTS 1 HD (RS)"))
        assertEquals("tv5uzice.webp", logoFile("TV 5 Užice"))
        val files = java.io.File("src/main/assets/logos").list().orEmpty().toSet()
        listOf("RTS 1", "Pink", "Prva", "N1", "Arena Sport 1", "HBO").forEach { assertTrue(it, logoFile(it) in files) }
    }

    @Test fun onlyAddonsWithLinksAreShown() {
        val a = listOf("a", "b", "c", "d").map { StreamAddon(it, it, it) }
        val link = StreamLink("t", null, null, null, "", "{}")
        val w = com.maverick.launcher.ui.StreamWindow(null, addons = a, links = mapOf("a" to emptyList(), "b" to listOf(link)), errors = setOf("c"))
        assertEquals(listOf("b"), w.shownAddons.map { it.id })
        assertTrue(w.pending)
        assertTrue(!w.copy(errors = setOf("c", "d")).pending)
    }

    @Test fun youtubeSearchResults() {
        val json = JSONObject("""{"contents":[{"videoRenderer":{"videoId":"abcdefghijk","title":{"runs":[{"text":"Snimak"}]},"ownerText":{"runs":[{"text":"Kanal"}]}}},{"adRenderer":{}}]}""")
        assertEquals(listOf(YoutubeSource.Related("abcdefghijk", "Snimak", "Kanal")), YoutubeSource.parseSearch(json))
    }

    /** Iz Stremijevog profila se uzimaju samo dodaci. */
    @Test fun stremioProfile() {
        val xml = """    <string name="profile">{&quot;auth&quot;:{&quot;key&quot;:&quot;x&quot;},&quot;addons&quot;:[{&quot;transportUrl&quot;:&quot;https://a.b/c=1&amp;d/manifest.json&quot;,&quot;manifest&quot;:{&quot;id&quot;:&quot;a&quot;,&quot;name&quot;:&quot;A &amp;quot;x&quot;,&quot;resources&quot;:[&quot;stream&quot;]}}]}</string>"""
        val a = StremioSource.parseProfile(xml)!!
        assertEquals(1, a.length())
        assertEquals("https://a.b/c=1&d/manifest.json", StremioSource.parseAddons(a).single().url)
        assertEquals(null, StremioSource.parseProfile(""))
    }

    @Test fun tvProfileScreen() {
        fun n(text: String, desc: String, b: String) = """<node index="0" text="$text" class="x" package="tv" content-desc="$desc" bounds="$b" />"""
        val picker = n("Izaberite profil", "", "[0,0][1,1]") + n("", "avatar", "[280,388][530,638]") + n("Prvi", "", "[0,0][1,1]") + n("Zapamti me", "", "[0,0][1,1]") +
            n("", "avatar", "[675,413][875,613]") + n("Drugi", "", "[0,0][1,1]") + n("", "avatar", "[1415,413][1615,613]") + n("Novi profil", "", "[0,0][1,1]")
        val list = (TvProfiles.parse(picker, "tv") as TvProfiles.Screen.Profiles).list
        assertEquals(listOf("Prvi", "Drugi"), list.map { it.name })
        assertEquals(1, TvProfiles.moves(list, "drugi"))
        assertEquals(0, TvProfiles.moves(list, "Prvi"))
        assertEquals(null, TvProfiles.moves(list, "Treci"))
        assertEquals(TvProfiles.Screen.Other, TvProfiles.parse(n("Emisija", "", "[0,0][1,1]"), "tv"))
        assertEquals(TvProfiles.Screen.Menu, TvProfiles.parse(n("", "avatar", "[0,0][9,9]") + n("Prvi", "", "[0,0][1,1]"), "tv"))
        assertEquals(TvProfiles.Screen.None, TvProfiles.parse(picker, "other"))
    }

    /** Prava mreza (LIVE=1): koliko traju pretrage i da li se odgovori citaju. */
    @Test fun realSearch() = kotlinx.coroutines.runBlocking {
        if (System.getenv("LIVE") == null) return@runBlocking
        suspend fun <T> timed(name: String, f: suspend () -> List<T>) { val t = System.nanoTime(); val r = f(); println("LIVE $name ${(System.nanoTime() - t) / 1_000_000} ms, ${r.size}: ${r.take(2)}"); assertTrue(name, r.isNotEmpty()) }
        val c = CinemetaSource()
        timed("film") { c.search(ContentType.MOVIE, "spiderman") }
        timed("serija") { c.search(ContentType.SERIES, "spiderman") }
        timed("tube") { YoutubeSource().search("spiderman") }
        timed("detalji") { listOfNotNull(c.details(ContentType.MOVIE, "tt1375666")) }
    }

    /** Pravi vodic sa diska (GUIDE=/putanja.xml.gz); bez promenljive se preskace. */
    @Test fun youtubeVideoDetails() {
        val json = JSONObject("""{"a":[{"videoPrimaryInfoRenderer":{"viewCount":{"videoViewCountRenderer":{"viewCount":{"simpleText":"1.234 pregleda"}}},
            "dateText":{"simpleText":"10. 11. 2024."},"relativeDateText":{"simpleText":"pre 2 godine"},
            "x":{"likeButtonViewModel":{"b":{"buttonViewModel":{"title":"Sviđa mi se"}}}}}},
            {"videoSecondaryInfoRenderer":{"owner":{"videoOwnerRenderer":{"title":{"runs":[{"text":"Kanal"}]},"subscriberCountText":{"simpleText":"5 pratilaca"}}},
            "attributedDescription":{"content":"Prvi red\n\nDrugi red"}}}]}""")
        assertEquals(YoutubeSource.Video("id", "Kanal", "5 pratilaca", "1.234 pregleda", "10. 11. 2024.", "pre 2 godine", null, null, "Prvi red  Drugi red"), YoutubeSource.parseVideo("id", json))
        assertEquals("1:02:05", YoutubeSource.duration(3725)); assertEquals("10:35", YoutubeSource.duration(635))
        if (System.getenv("LIVE") != null) println("LIVE video " + YoutubeSource().video("aqz-KE-bpKQ", "sr-Latn"))
    }

    @Test fun realGuide() {
        val path = System.getenv("GUIDE") ?: return
        val now = System.currentTimeMillis()
        val g = java.util.zip.GZIPInputStream(java.io.File(path).inputStream()).use { parseXmltv(it, now) }
        val f = liveFeed(g, now, Providers.EON, emptyList(), emptySet())
        println("GUIDE ${System.currentTimeMillis() - now} ms, channels=${g.channels.size}, programs=${g.byChannel.values.sumOf { it.size }}")
        f.channels.forEach { s -> println("GUIDE ${s.title} ${s.items.size}: " + s.items.take(8).joinToString(" | ") { "${it.title} [${it.subtitle}] ${it.genre}" }) }
        assertNotNull(f.channels.firstOrNull())
    }
}
