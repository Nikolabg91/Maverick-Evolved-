package com.maverick.launcher.data

/** Stavka podmenija ispod Filmova i Serija. [code] = katalog servisa u "Streaming Catalogs". */
enum class StreamingService(val code: String, val provider: Provider) {
    NETFLIX("nfx", Providers.NETFLIX),
    PRIME("amp", Providers.PRIME),
    APPLE("atp", Providers.APPLE),
    PARAMOUNT("pmp", Providers.PARAMOUNT),
    HULU("hlu", Providers.HULU),
    MAX("hbm", Providers.MAX),
    DISNEY("dnp", Providers.DISNEY),
    PEACOCK("pcp", Providers.PEACOCK);

    companion object {
        fun of(code: String?) = entries.firstOrNull { it.code == code }
    }
}

private const val GENRE_MIN = 5
private const val GENRE_SHELVES = 6

/**
 * Katalog servisa (do 100 naslova) -> police: popularno, novo (poslednje 2 godine), pa zanrovi sa dovoljno naslova.
 * Naslov police zanra je engleski kljuc zanra; prevodi se pri prikazu.
 */
internal fun serviceShelves(
    metas: List<CinemetaSource.Meta>,
    service: StreamingService,
    year: Int,
    toItem: (CinemetaSource.Meta) -> ContentItem,
): MediaFeed {
    val popular = metas.take(20)
    val shown = popular.map { it.imdbId }.toHashSet()
    val fresh = metas.filter { (it.year ?: 0) >= year - 1 && it.imdbId !in shown }.take(20)
    val genres = metas.flatMap { it.genres }.groupingBy { it }.eachCount().entries
        .sortedByDescending { it.value }.filter { it.value >= GENRE_MIN }.take(GENRE_SHELVES).map { it.key }
    return MediaFeed(
        popular = popular.map { toItem(it).copy(isPopular = true) },
        new = fresh.map { toItem(it).copy(isNew = true) },
        channels = genres.map { g -> Shelf(g, metas.filter { g in it.genres }.take(20).map(toItem)) },
    )
}
