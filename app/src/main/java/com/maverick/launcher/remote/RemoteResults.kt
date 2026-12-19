package com.maverick.launcher.remote

import com.maverick.launcher.data.SearchKind
import com.maverick.launcher.data.SearchResult
import org.json.JSONArray
import org.json.JSONObject

/** Slovo taba u `S` i `RS`: telefon po njemu odbaci rezultate prethodnog taba. */
val SearchKind.letter get() = when (this) { SearchKind.MOVIES -> "f"; SearchKind.SERIES -> "s"; SearchKind.TUBE -> "t"; SearchKind.ALL -> "" }

/**
 * Rezultati pretrage za telefon (`RS <json>`): q, busy, items[k = kljuc za `SO`, t = naslov,
 * l = izbor otvara prozor sa linkovima,
 * s = podnaslov (godina · zanr/opis), b = izvor, i = slika]. Telefon ih cita u `Results.parse`.
 */
fun remoteResultsJson(query: String, results: List<SearchResult>, busy: Boolean, kind: SearchKind = SearchKind.ALL, opensLinks: (SearchResult) -> Boolean = { false }): String {
    val items = JSONArray()
    results.take(40).forEach { r ->
        val sub = listOfNotNull(r.item.year?.toString(), r.item.subtitle ?: r.item.genre).joinToString(" · ")
        items.put(
            JSONObject()
                .put("k", "${r.item.id}-${r.source.id}")
                .put("t", r.item.title)
                .put("s", sub)
                .put("b", r.source.name)
                .put("i", r.item.imageUrl ?: "")
                .put("l", opensLinks(r)),
        )
    }
    return JSONObject().put("q", query).put("m", kind.letter).put("busy", busy).put("items", items).toString()
}
