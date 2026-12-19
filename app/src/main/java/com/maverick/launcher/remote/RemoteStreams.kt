package com.maverick.launcher.remote

import com.maverick.launcher.ui.StreamWindow
import org.json.JSONArray
import org.json.JSONObject

/** Najvise linkova jednog dodatka koje telefon prikazuje. */
private const val MAX_LINKS = 80

/**
 * Prozor sa dodacima i linkovima za telefon (`ST <json>`), isto ono sto se vidi na TV-u.
 * Dodatak i link se oznacavaju rednim brojem: adresa dodatka se ne salje, u njoj ume da bude licni kljuc korisnika.
 */
fun remoteStreamsJson(w: StreamWindow?): String {
    val item = w?.item ?: return JSONObject().put("open", false).toString()
    val series = item.type == com.maverick.launcher.data.ContentType.SERIES
    val addons = JSONArray()
    w.addons.forEachIndexed { i, a -> if (!w.links[a.url].isNullOrEmpty()) addons.put(JSONObject().put("k", i).put("n", a.name)) }
    val links = JSONArray()
    w.addon?.let { w.links[it.url] }.orEmpty().take(MAX_LINKS).forEach { l ->
        links.put(JSONObject().put("t", l.title).put("q", l.quality.orEmpty()).put("z", l.size.orEmpty()).put("p", l.seeds.orEmpty()))
    }
    val episodes = JSONArray()
    w.episodes.filter { it.season == w.season }.forEach { episodes.put(JSONObject().put("k", it.id).put("n", it.number).put("t", it.title)) }
    val busy = w.loadingAddons || w.loadingEpisodes || w.pending
    return JSONObject()
        .put("open", true)
        .put("t", item.title)
        .put("s", listOfNotNull(item.year?.toString(), item.genre).joinToString(" · "))
        .put("i", item.imageUrl.orEmpty())
        .put("series", series)
        .put("seasons", JSONArray(w.episodes.map { it.season }.distinct()))
        .put("season", w.season)
        .put("eps", episodes)
        .put("ep", w.episode?.id.orEmpty())
        .put("addons", addons)
        .put("addon", w.addon?.let { w.addons.indexOf(it) } ?: -1)
        .put("links", links)
        .put("busy", busy)
        .put("err", when {
            w.unreadable -> "unreadable"
            !busy && w.addons.isEmpty() -> "noaddons"
            else -> ""
        })
        .toString()
}
