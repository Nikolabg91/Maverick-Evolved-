package com.maverick.launcher.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import android.content.Context
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Gde je naslov ORIGINALNO izasao (besplatni izvori, bez API kljuca):
 *  - serije: TVmaze (webChannel/network, npr. Netflix, HBO, AMC),
 *  - filmovi: Wikidata (originalni emiter P449 / distributer P750);
 *    ako nema streaming originala -> bioskopsko izdanje.
 */
class OriginResolver(context: Context) {
    private val prefs = context.getSharedPreferences("origins", Context.MODE_PRIVATE)
    /** imdb -> provider; trajno sacuvano (original se ne menja), pa se svaki naslov proverava samo jednom. */
    private val cache = ConcurrentHashMap<String, Provider>().apply {
        prefs.all.forEach { (k, v) -> runCatching { put(k, FeedCache.provider(JSONObject(v as String))) } }
    }
    private val tvmazeLimit = Semaphore(4)

    /** Samo vec poznati originali (bez mreze). */
    fun cached(ids: Collection<String>): Map<String, Provider> = ids.mapNotNull { id -> cache[id]?.let { id to it } }.toMap()

    suspend fun resolve(items: List<Pair<String, ContentType>>): Map<String, Provider> = withContext(Dispatchers.IO) {
        val missing = items.filter { !cache.containsKey(it.first) }.distinctBy { it.first }
        val series = missing.filter { it.second == ContentType.SERIES }.map { it.first }
        val movies = missing.filter { it.second != ContentType.SERIES }.map { it.first }
        coroutineScope {
            val s = series.map { id -> async { tvmazeLimit.withPermit { runCatching { seriesOrigin(id) }.getOrNull()?.let { cache[id] = it } } } }
            val m = async { runCatching { movieOrigins(movies) }.getOrNull()?.let { cache.putAll(it) } }
            s.awaitAll(); m.await()
        }
        val edit = prefs.edit()
        missing.forEach { (id, _) -> cache[id]?.let { edit.putString(id, FeedCache.provider(it).toString()) } }
        edit.apply()
        items.mapNotNull { (id, _) -> cache[id]?.let { id to it } }.toMap()
    }

    private fun seriesOrigin(imdb: String): Provider? {
        val show = JSONObject(Http.get("https://api.tvmaze.com/lookup/shows?imdb=$imdb"))
        val name = show.optJSONObject("webChannel")?.optString("name")?.ifBlank { null }
            ?: show.optJSONObject("network")?.optString("name")?.ifBlank { null }
            ?: return null
        return Providers.fromServiceName(name) ?: Providers.network(name)
    }

    private fun movieOrigins(ids: List<String>): Map<String, Provider> {
        val out = HashMap<String, Provider>()
        ids.chunked(40).forEach { chunk ->
            val values = chunk.joinToString(" ") { "\"$it\"" }
            val sparql = """
                SELECT ?imdb ?kind ?pLabel WHERE {
                  VALUES ?imdb { $values }
                  ?f wdt:P345 ?imdb .
                  { ?f wdt:P449 ?p . BIND("b" AS ?kind) } UNION { ?f wdt:P750 ?p . BIND("d" AS ?kind) }
                  SERVICE wikibase:label { bd:serviceParam wikibase:language "en". }
                }
            """.trimIndent()
            val json = JSONObject(
                Http.get("https://query.wikidata.org/sparql?format=json&query=${Http.encode(sparql)}", "application/sparql-results+json"),
            )
            val rows = json.getJSONObject("results").getJSONArray("bindings")
            val broadcasters = HashMap<String, MutableList<String>>()
            val distributors = HashMap<String, MutableList<String>>()
            for (i in 0 until rows.length()) {
                val r = rows.getJSONObject(i)
                val imdb = r.getJSONObject("imdb").getString("value")
                val label = r.optJSONObject("pLabel")?.optString("value") ?: continue
                val target = if (r.getJSONObject("kind").getString("value") == "b") broadcasters else distributors
                target.getOrPut(imdb) { mutableListOf() } += label
            }
            for (id in chunk) {
                val b = broadcasters[id].orEmpty().firstNotNullOfOrNull { Providers.fromServiceName(it) }
                val d = distributors[id].orEmpty()
                val dStreaming = d.mapNotNull { Providers.fromServiceName(it) }
                // Streaming original samo ako su SVI distributeri streaming servisi (inace je bio u bioskopima).
                out[id] = b ?: dStreaming.firstOrNull()?.takeIf { dStreaming.size == d.size } ?: Providers.CINEMA
            }
        }
        return out
    }
}
