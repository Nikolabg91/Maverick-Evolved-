package com.maverick.remote

/** Natpisi na telefonu; jezik prati launcher na TV-u (`L sr|en`). */
data class RStrings(
    val tv: String,
    val movies: String,
    val series: String,
    val tube: String,
    val all: String,
    val search: String,
    val typeHint: String,
    val hintMovies: String,
    val hintSeries: String,
    val hintTube: String,
    val searching: String,
    val noResults: String,
    val rescan: String,
    val disconnect: String,
    val rescanNeeded: String,
    val season: (Int) -> String,
    val loadingLinks: String,
    val noLinks: String,
    val noAddons: String,
    val stremioUnreadable: String,
    val offline: String,
    val reconnect: String,
    val scanCode: String,
    val updateAvailable: String = "New version",
    val updateNow: String = "Update",
    val updateDownloading: String = "Downloading",
    val updateFailed: String = "Download failed, try again.",
    val updateCheck: String = "Check for updates",
    val updateNone: String = "You have the latest version",
    val updateCheckFailed: String = "Couldn't check, no internet?",
) {
    companion object {
        val SR = RStrings(
            tv = "TV", all = "SVE", search = "PRETRAGA", typeHint = "Kucaj na TV-u",
            movies = "FILMOVI", series = "SERIJE", tube = "TUBE",
            hintMovies = "Naziv filma", hintSeries = "Naziv serije", hintTube = "Pretraži YouTube",
            searching = "Tražim…", noResults = "Nema rezultata",
            rescan = "Skeniraj kod ponovo", disconnect = "Prekini vezu", rescanNeeded = "Skeniraj kod ponovo",
            season = { "Sezona $it" }, loadingLinks = "Tražim linkove…", noLinks = "Nema linkova za ovaj naslov", noAddons = "U Stremiju nema dodataka koji daju linkove",
            stremioUnreadable = "Dodaci iz Stremija ne mogu da se pročitaju na TV-u",
            offline = "NIJE POVEZANO", reconnect = "POVEŽI PONOVO", scanCode = "SKENIRAJ KOD",
            updateAvailable = "Nova verzija", updateNow = "Ažuriraj", updateDownloading = "Preuzimam",
            updateFailed = "Preuzimanje nije uspelo, probaj ponovo.",
            updateCheck = "Proveri ažuriranja", updateNone = "Imaš najnoviju verziju", updateCheckFailed = "Provera nije uspela, ima li interneta?",
        )
        val EN = RStrings(
            tv = "TV", all = "ALL", search = "SEARCH", typeHint = "Type on the TV",
            movies = "MOVIES", series = "SERIES", tube = "TUBE",
            hintMovies = "Movie title", hintSeries = "Series title", hintTube = "Search YouTube",
            searching = "Searching…", noResults = "No results",
            rescan = "Scan code again", disconnect = "Disconnect", rescanNeeded = "Scan the code again",
            season = { "Season $it" }, loadingLinks = "Looking for links…", noLinks = "No links for this title", noAddons = "Stremio has no addons that give links",
            stremioUnreadable = "Stremio addons can't be read on the TV",
            offline = "NOT CONNECTED", reconnect = "RECONNECT", scanCode = "SCAN CODE",
        )

        fun of(lang: String) = if (lang == "en") EN else SR
    }
}
