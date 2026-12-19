package com.maverick.launcher.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Poslednji feed svakog taba i muzike na disku. Pri pokretanju se prikazuje odmah (instant),
 * a sveze podatke repozitorijum dovuce u pozadini i samo zameni.
 */
class FeedCache(context: Context) {
    private val dir = File(context.filesDir, "feed").apply { mkdirs() }

    suspend fun loadMedia(key: String): MediaFeed? = read("media_$key") { o ->
        MediaFeed(
            new = o.items("new"),
            continueWatching = o.items("continue"),
            popular = o.items("popular"),
            channels = o.optJSONArray("channels")?.let { a ->
                (0 until a.length()).map { i ->
                    val s = a.getJSONObject(i)
                    Shelf(s.getString("title"), s.items("items"), s.optJSONObject("provider")?.let(::provider), s.optBoolean("moreLike"))
                }
            }.orEmpty(),
        )
    }

    fun has(key: String): Boolean = File(dir, "media_$key.json").exists()

    suspend fun saveMedia(key: String, feed: MediaFeed) = write("media_$key") {
        put("new", items(feed.new))
        put("continue", items(feed.continueWatching))
        put("popular", items(feed.popular))
        put("channels", JSONArray(feed.channels.map { s ->
            JSONObject().put("title", s.title).put("items", items(s.items)).put("moreLike", s.moreLike).apply { s.provider?.let { put("provider", provider(it)) } }
        }))
    }

    suspend fun loadMusic(): MusicFeed? = read("music") { o ->
        MusicFeed(
            nowPlaying = o.items("now").firstOrNull(),
            recent = o.items("recent"),
            playlists = o.items("playlists"),
            genres = o.items("genres"),
        )
    }

    suspend fun saveMusic(feed: MusicFeed) = write("music") {
        put("now", items(listOfNotNull(feed.nowPlaying)))
        put("recent", items(feed.recent))
        put("playlists", items(feed.playlists))
        put("genres", items(feed.genres))
    }

    /** Sve sto je ikad bilo "sada se slusa" / istorija (najnovije prvo), da istorija ne spadne na 1 stavku. */
    suspend fun loadMusicHistory(): List<ContentItem> = read("music_history") { it.items("items") }.orEmpty()

    suspend fun saveMusicHistory(list: List<ContentItem>) = write("music_history") { put("items", items(list)) }

    /** "Moja lista" (dugme + Lista na istaknutom naslovu). */
    suspend fun loadMyList(): List<ContentItem> = read("my_list") { it.items("items") }.orEmpty()

    suspend fun saveMyList(list: List<ContentItem>) = write("my_list") { put("items", items(list)) }

    private suspend fun <T> read(name: String, parse: (JSONObject) -> T): T? = withContext(Dispatchers.IO) {
        runCatching { parse(JSONObject(File(dir, "$name.json").readText())) }.getOrNull()
    }

    private suspend fun write(name: String, build: JSONObject.() -> Unit) = withContext(Dispatchers.IO) {
        runCatching {
            val tmp = File(dir, "$name.tmp")
            tmp.writeText(JSONObject().apply(build).toString())
            tmp.renameTo(File(dir, "$name.json"))
        }
        Unit
    }

    private fun JSONObject.items(key: String): List<ContentItem> =
        optJSONArray(key)?.let { a -> (0 until a.length()).mapNotNull { runCatching { item(a.getJSONObject(it)) }.getOrNull() } }.orEmpty()

    private fun items(list: List<ContentItem>) = JSONArray(list.map(::item))

    private fun item(i: ContentItem) = JSONObject().apply {
        put("id", i.id); put("title", i.title); put("type", i.type.name)
        i.year?.let { put("year", it) }
        put("origin", provider(i.origin))
        i.source?.let { put("source", provider(it)) }
        put("availableOn", JSONArray(i.availableOn.map(::provider)))
        put("p1", i.palette.first); put("p2", i.palette.second)
        i.imageUrl?.let { put("image", it) }
        i.subtitle?.let { put("subtitle", it) }
        i.progress?.let { put("progress", it.toDouble()) }
        i.remainingMinutes?.let { put("remaining", it) }
        i.imdbId?.let { put("imdb", it) }
        i.launchUri?.let { put("uri", it) }
        i.launchPackage?.let { put("pkg", it) }
        put("isNew", i.isNew); put("isPopular", i.isPopular)
        i.genre?.let { put("genre", it) }
        i.description?.let { put("desc", it) }
        i.rating?.let { put("rating", it) }
        i.runtime?.let { put("runtime", it) }
        i.channelId?.let { put("channel", it) }
        i.logoUrl?.let { put("logo", it) }
    }

    private fun item(o: JSONObject) = ContentItem(
        id = o.getString("id"),
        title = o.getString("title"),
        type = ContentType.valueOf(o.getString("type")),
        year = if (o.has("year")) o.getInt("year") else null,
        origin = provider(o.getJSONObject("origin")),
        source = o.optJSONObject("source")?.let(::provider),
        availableOn = o.optJSONArray("availableOn")?.let { a -> (0 until a.length()).map { provider(a.getJSONObject(it)) } }.orEmpty(),
        palette = o.getLong("p1") to o.getLong("p2"),
        imageUrl = o.optString("image").ifBlank { null },
        subtitle = o.optString("subtitle").ifBlank { null },
        progress = if (o.has("progress")) o.getDouble("progress").toFloat() else null,
        remainingMinutes = if (o.has("remaining")) o.getInt("remaining") else null,
        imdbId = o.optString("imdb").ifBlank { null },
        launchUri = o.optString("uri").ifBlank { null },
        launchPackage = o.optString("pkg").ifBlank { null },
        isNew = o.optBoolean("isNew"),
        isPopular = o.optBoolean("isPopular"),
        genre = o.optString("genre").ifBlank { null },
        description = o.optString("desc").ifBlank { null },
        rating = o.optString("rating").ifBlank { null },
        runtime = o.optString("runtime").ifBlank { null },
        channelId = o.optString("channel").ifBlank { null },
        logoUrl = o.optString("logo").ifBlank { null },
    )

    companion object {
        fun provider(p: Provider): JSONObject = JSONObject()
            .put("id", p.id).put("name", p.name).put("badge", p.badge)
            .put("color", p.color).put("text", p.textColor).put("pkgs", JSONArray(p.packageNames))

        fun provider(o: JSONObject): Provider = Provider(
            id = o.getString("id"),
            name = o.getString("name"),
            badge = o.getString("badge"),
            color = o.getLong("color"),
            textColor = o.optLong("text", 0xFFFFFFFF),
            packageNames = o.optJSONArray("pkgs")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty(),
        )
    }
}
