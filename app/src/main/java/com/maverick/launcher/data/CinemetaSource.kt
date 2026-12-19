package com.maverick.launcher.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Cinemeta (Stremio-ov besplatni katalog, bez API kljuca): popularno, novo po godini, pretraga.
 * Daje IMDb ID-jeve, postere i pozadine.
 */
class CinemetaSource {
    data class Meta(
        val imdbId: String,
        val type: ContentType,
        val name: String,
        val year: Int?,
        val poster: String?,
        val background: String?,
        val genre: String? = null,
        val description: String? = null,
        val rating: String? = null,
        val runtime: String? = null,
        val genres: List<String> = emptyList(),
        val cast: List<String> = emptyList(),
        val director: List<String> = emptyList(),
        val country: String? = null,
        val awards: String? = null,
    )

    /** Svi podaci o naslovu (glumci, rezija, drzava...), za info panel. */
    suspend fun details(type: ContentType, imdbId: String): Meta? = withContext(Dispatchers.IO) {
        val t = if (type == ContentType.SERIES) "series" else "movie"
        JSONObject(Http.get("$BASE/meta/$t/$imdbId.json")).optJSONObject("meta")?.let { parse(org.json.JSONArray().put(it), type).firstOrNull() }
    }

    /** Prvi zanr naslova (meta endpoint), za stavke iz kanala koje imaju samo IMDb id. */
    suspend fun genreOf(type: ContentType, imdbId: String): String? = withContext(Dispatchers.IO) {
        val t = if (type == ContentType.SERIES) "series" else "movie"
        val m = JSONObject(Http.get("$BASE/meta/$t/$imdbId.json")).optJSONObject("meta") ?: return@withContext null
        firstGenre(m)
    }

    private fun firstGenre(m: JSONObject): String? =
        (m.optJSONArray("genres") ?: m.optJSONArray("genre"))?.let { a -> (0 until a.length()).map { a.optString(it) }.firstOrNull { it.isNotBlank() } }

    private val cache = HashMap<String, Pair<Long, List<Meta>>>()

    suspend fun popular(type: ContentType) = catalog(type, "top", null)

    suspend fun newest(type: ContentType, year: Int) = catalog(type, "year", "genre=$year")

    suspend fun search(type: ContentType, query: String) = catalog(type, "top", "search=${Http.encode(query)}", cacheable = false)

    private suspend fun catalog(type: ContentType, catalog: String, extra: String?, cacheable: Boolean = true): List<Meta> =
        withContext(Dispatchers.IO) {
            val t = if (type == ContentType.SERIES) "series" else "movie"
            val url = "$BASE/catalog/$t/$catalog${extra?.let { "/$it" }.orEmpty()}.json"
            cache[url]?.takeIf { cacheable && System.currentTimeMillis() - it.first < CACHE_MS }?.let { return@withContext it.second }
            val metas = JSONObject(Http.get(url)).optJSONArray("metas") ?: return@withContext emptyList()
            val list = parse(metas, type)
            if (cacheable) cache[url] = System.currentTimeMillis() to list
            list
        }

    /** Katalog jednog servisa (Netflix, Prime...): javni Stremio dodatak "Streaming Catalogs", samo metapodaci. */
    suspend fun service(type: ContentType, code: String): List<Meta> = withContext(Dispatchers.IO) {
        val t = if (type == ContentType.SERIES) "series" else "movie"
        val url = "$SERVICES/catalog/$t/$code.json"
        cache[url]?.takeIf { System.currentTimeMillis() - it.first < SERVICE_CACHE_MS }?.let { return@withContext it.second }
        val list = parse(JSONObject(Http.get(url)).optJSONArray("metas") ?: return@withContext emptyList(), type)
        if (list.isNotEmpty()) cache[url] = System.currentTimeMillis() to list
        list
    }

    private fun parse(metas: org.json.JSONArray, type: ContentType): List<Meta> =
            (0 until metas.length()).mapNotNull { i ->
                val m = metas.getJSONObject(i)
                val id = m.optString("imdb_id").ifBlank { m.optString("id") }
                if (!id.startsWith("tt")) return@mapNotNull null
                Meta(
                    imdbId = id,
                    type = type,
                    name = plainText(m.optString("name")),
                    year = Regex("\\d{4}").find(m.optString("releaseInfo").ifBlank { m.optString("year") })?.value?.toIntOrNull(),
                    poster = m.optString("poster").ifBlank { null },
                    background = m.optString("background").ifBlank { null },
                    genre = firstGenre(m),
                    description = m.text("description"),
                    rating = m.text("imdbRating"),
                    runtime = m.text("runtime"),
                    genres = (m.optJSONArray("genres") ?: m.optJSONArray("genre"))?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty(),
                    cast = m.list("cast"),
                    director = m.list("director"),
                    country = m.text("country"),
                    awards = m.text("awards"),
                )
            }

    private fun JSONObject.list(key: String): List<String> =
        optJSONArray(key)?.let { a -> (0 until a.length()).map { plainText(a.optString(it)) }.filter { it.isNotBlank() && it != "null" } }.orEmpty()

    private fun JSONObject.text(key: String): String? = if (isNull(key)) null else plainText(optString(key)).ifBlank { null }

    private companion object {
        const val BASE = "https://v3-cinemeta.strem.io"
        const val SERVICES = "https://7a82163c306e-stremio-netflix-catalog-addon.baby-beamup.club"
        const val SERVICE_CACHE_MS = 6 * 3600_000L
        const val CACHE_MS = 30 * 60_000L
    }
}

/** Katalog ponekad salje HTML oznake u tekstu ("Sava&apos; Jeffries"). */
internal fun plainText(s: String): String = if ('&' !in s) s else
    s.replace("&quot;", "\"").replace("&apos;", "'").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
