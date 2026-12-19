package com.maverick.launcher.remote

import com.maverick.launcher.data.SearchResult
import org.json.JSONArray
import org.json.JSONObject

/**
 * Rezultati pretrage za telefon (`RS <json>`): q, busy, items[k = kljuc za `SO`, t = naslov,
 * s = podnaslov (godina · zanr/opis), b = izvor, i = slika]. Telefon ih cita u `Results.parse`.
 */
fun remoteResultsJson(query: String, results: List<SearchResult>, busy: Boolean): String {
    val items = JSONArray()
    results.take(40).forEach { r ->
        val sub = listOfNotNull(r.item.year?.toString(), r.item.subtitle ?: r.item.genre).joinToString(" · ")
        items.put(
            JSONObject()
                .put("k", "${r.item.id}-${r.source.id}")
                .put("t", r.item.title)
                .put("s", sub)
                .put("b", r.source.name)
                .put("i", r.item.imageUrl ?: ""),
        )
    }
    return JSONObject().put("q", query).put("busy", busy).put("items", items).toString()
}
