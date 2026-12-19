package com.maverick.launcher.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Dodatni sadrzaj za Tube tab bez API kljuca: YouTube-ov javni InnerTube "next" (isto sto web prikazuje
 * desno od snimka) daje ~20 slicnih snimaka za dati video. Rezultat se kesira u memoriji 30 min.
 */
class YoutubeSource {
    private data class Cached(val time: Long, val items: List<Related>)
    data class Related(val videoId: String, val title: String, val channel: String?)

    private val cache = HashMap<String, Cached>()

    /** Podaci o snimku za info panel (sve vec formatirano na jeziku interfejsa). */
    data class Video(
        val id: String, val channel: String? = null, val subscribers: String? = null, val views: String? = null,
        val date: String? = null, val ago: String? = null, val likes: String? = null, val duration: String? = null, val description: String? = null,
    )

    private fun context(hl: String) = JSONObject().put("client", JSONObject().put("clientName", "WEB").put("clientVersion", CLIENT_VERSION)
        .put("hl", hl).put("gl", java.util.Locale.getDefault().country.ifBlank { "US" }))

    /** Pregledi, datum, kanal, lajkovi, opis ("next") i trajanje ("player"). [hl] = "sr-Latn" / "en". */
    fun video(id: String, hl: String): Video {
        fun ask(ep: String) = JSONObject(Http.postJson("https://www.youtube.com/youtubei/v1/$ep?prettyPrint=false", JSONObject().put("context", context(hl)).put("videoId", id)))
        val v = parseVideo(id, ask("next"))
        val seconds = runCatching { ask("player").optJSONObject("videoDetails")?.optString("lengthSeconds")?.toIntOrNull() }.getOrNull()
        return v.copy(duration = seconds?.takeIf { it > 0 }?.let(::duration))
    }

    /** Slicni snimci za [videoId] (prazno ako YouTube ne odgovori). */
    fun related(videoId: String): List<Related> {
        synchronized(cache) { cache[videoId]?.takeIf { System.currentTimeMillis() - it.time < CACHE_MS }?.let { return it.items } }
        val body = JSONObject()
            .put("context", JSONObject().put("client", JSONObject()
                .put("clientName", "WEB").put("clientVersion", CLIENT_VERSION)
                .put("hl", java.util.Locale.getDefault().language)
                .put("gl", java.util.Locale.getDefault().country.ifBlank { "US" })))
            .put("videoId", videoId)
        val json = JSONObject(Http.postJson("https://www.youtube.com/youtubei/v1/next?prettyPrint=false", body))
        val out = ArrayList<Related>()
        walk(json) { l ->
            if (l.optString("contentType") != "LOCKUP_CONTENT_TYPE_VIDEO") return@walk
            val id = l.optString("contentId").takeIf { it.length == 11 } ?: return@walk
            val meta = l.optJSONObject("metadata")?.optJSONObject("lockupMetadataViewModel") ?: return@walk
            val title = meta.optJSONObject("title")?.optString("content")?.takeIf { it.isNotBlank() } ?: return@walk
            val channel = meta.optJSONObject("metadata")?.optJSONObject("contentMetadataViewModel")
                ?.optJSONArray("metadataRows")?.optJSONObject(0)?.optJSONArray("metadataParts")?.optJSONObject(0)
                ?.optJSONObject("text")?.optString("content")?.takeIf { it.isNotBlank() }
            out += Related(id, title, channel)
        }
        val items = out.distinctBy { it.videoId }
        synchronized(cache) { cache[videoId] = Cached(System.currentTimeMillis(), items) }
        return items
    }

    /** Pretraga YouTube-a (isti javni InnerTube), da se rezultati vide ovde, bez otvaranja aplikacije. */
    fun search(query: String): List<Related> {
        val body = JSONObject()
            .put("context", JSONObject().put("client", JSONObject().put("clientName", "WEB").put("clientVersion", CLIENT_VERSION)
                .put("hl", java.util.Locale.getDefault().language).put("gl", java.util.Locale.getDefault().country.ifBlank { "US" })))
            .put("query", query)
        return parseSearch(JSONObject(Http.postJson("https://www.youtube.com/youtubei/v1/search?prettyPrint=false", body)))
    }

    private fun walk(o: Any?, onLockup: (JSONObject) -> Unit) {
        when (o) {
            is JSONObject -> {
                o.optJSONObject("lockupViewModel")?.let(onLockup)
                o.keys().forEach { walk(o.opt(it), onLockup) }
            }
            is JSONArray -> for (i in 0 until o.length()) walk(o.opt(i), onLockup)
        }
    }

    companion object {
        internal fun duration(sec: Int): String =
            if (sec >= 3600) "%d:%02d:%02d".format(java.util.Locale.US, sec / 3600, sec / 60 % 60, sec % 60) else "%d:%02d".format(java.util.Locale.US, sec / 60, sec % 60)

        private fun find(o: Any?, key: String): JSONObject? = when (o) {
            is JSONObject -> o.optJSONObject(key) ?: o.keys().asSequence().firstNotNullOfOrNull { find(o.opt(it), key) }
            is JSONArray -> (0 until o.length()).firstNotNullOfOrNull { find(o.opt(it), key) }
            else -> null
        }

        private fun plain(t: JSONObject?): String? = (t?.optString("simpleText")?.ifBlank { null }
            ?: t?.optJSONArray("runs")?.let { r -> (0 until r.length()).joinToString("") { r.getJSONObject(it).optString("text") } })?.trim()?.ifBlank { null }

        internal fun parseVideo(id: String, json: JSONObject): Video {
            val main = find(json, "videoPrimaryInfoRenderer")
            val second = find(json, "videoSecondaryInfoRenderer")
            val owner = second?.optJSONObject("owner")?.optJSONObject("videoOwnerRenderer")
            return Video(
                id = id,
                channel = plain(owner?.optJSONObject("title")),
                subscribers = plain(owner?.optJSONObject("subscriberCountText")),
                views = plain(main?.optJSONObject("viewCount")?.optJSONObject("videoViewCountRenderer")?.optJSONObject("viewCount")),
                date = plain(main?.optJSONObject("dateText")),
                ago = plain(main?.optJSONObject("relativeDateText")),
                // Bez broja na dugmetu pise samo "Svidja mi se".
                likes = find(find(main, "likeButtonViewModel"), "buttonViewModel")?.optString("title")?.takeIf { t -> t.any(Char::isDigit) },
                description = second?.optJSONObject("attributedDescription")?.optString("content")
                    ?.take(700)?.replace(Regex("\\s*\\n+\\s*"), "  ")?.trim()?.ifBlank { null },
            )
        }

        internal fun parseSearch(o: Any?): List<Related> {
            val out = ArrayList<Related>()
            fun text(t: JSONObject?) = t?.optString("simpleText")?.ifBlank { null }
                ?: t?.optJSONArray("runs")?.let { r -> (0 until r.length()).joinToString("") { r.getJSONObject(it).optString("text") } }?.ifBlank { null }
            fun go(x: Any?) {
                when (x) {
                    is JSONObject -> {
                        x.optJSONObject("videoRenderer")?.let { v ->
                            val id = v.optString("videoId")
                            val title = text(v.optJSONObject("title"))
                            if (id.length == 11 && title != null) out += Related(id, title, text(v.optJSONObject("ownerText")))
                        }
                        x.keys().forEach { go(x.opt(it)) }
                    }
                    is JSONArray -> for (i in 0 until x.length()) go(x.opt(i))
                }
            }
            go(o)
            return out.distinctBy { it.videoId }
        }

        private const val CACHE_MS = 30 * 60_000L
        private const val CLIENT_VERSION = "2.20251201.01.00"
        private val ID = Regex("(?:[?&]v=|youtu\\.be/|/watch/|/embed/|video_?id=)([A-Za-z0-9_-]{11})")

        fun videoId(item: ContentItem): String? =
            item.id.removePrefix("yt:").takeIf { item.id.startsWith("yt:") }
                ?: ID.find(item.launchUri.orEmpty())?.groupValues?.get(1)
                ?: ID.find(item.imageUrl.orEmpty())?.groupValues?.get(1)
                ?: Regex("/vi/([A-Za-z0-9_-]{11})/").find(item.imageUrl.orEmpty())?.groupValues?.get(1)

        /** Stavka za karticu; otvara se u izabranoj YouTube aplikaciji (SmartTube podrazumevano). */
        fun item(r: Related, yt: Provider): ContentItem = ContentItem(
            id = "yt:${r.videoId}",
            title = r.title,
            type = ContentType.VIDEO,
            year = null,
            origin = Providers.YOUTUBE,
            source = yt,
            imageUrl = "https://i.ytimg.com/vi/${r.videoId}/hqdefault.jpg",
            subtitle = r.channel,
            launchUri = "https://www.youtube.com/watch?v=${r.videoId}",
            launchPackage = yt.packageNames.firstOrNull(),
        )
    }
}

/** YouTube snimci pokrenuti iz launchera (najnoviji prvi), za policu "Nastavi da gledas" i slicne snimke. */
class YoutubeHistory(context: Context) {
    private val prefs = context.getSharedPreferences("yt_history", Context.MODE_PRIVATE)

    fun list(): List<YoutubeSource.Related> = runCatching {
        val a = JSONArray(prefs.getString("items", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map {
            YoutubeSource.Related(it.getString("id"), it.getString("t"), it.optString("c").ifBlank { null })
        }
    }.getOrDefault(emptyList())

    fun add(item: ContentItem) {
        val id = YoutubeSource.videoId(item) ?: return
        val all = listOf(YoutubeSource.Related(id, item.title, item.subtitle)) + list().filter { it.videoId != id }
        prefs.edit().putString("items", JSONArray(all.take(MAX).map {
            JSONObject().put("id", it.videoId).put("t", it.title).put("c", it.channel ?: "")
        }).toString()).apply()
    }

    companion object { private const val MAX = 20 }
}
