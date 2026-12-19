package com.maverick.launcher.ui.i18n

/** Tekstovi novih ekrana: TV uzivo, servisi, prozor sa dodacima i linkovima. */
data class EvoStrings(
    val tabLive: String, val all: String, val resume: String,
    val myList: String,
    val now: String, val recent: String, val channels: String, val sport: String, val movies: String, val soon: String,
    val liveEmpty: String, val serviceEmpty: String, val noTvApp: String,
    val season: String, val links: (Int) -> String, val loadingLinks: String, val noLinks: String,
    val noAddons: String,
    val stremio: String, val stremioDesc: String, val refresh: String, val notRead: String, val addonCount: (Int) -> String,
    val stremioUnreadable: String, val openInStremio: String,
    val tvProfile: String, val tvProfileDesc: String, val askProfile: String, val readProfiles: String, val readProfilesDesc: String, val readingProfiles: String, val profilesFailed: String,
    val openingChannel: String, val openingMovie: String, val openingVideo: String, val channelNotFound: String, val noStremio: String,
    val theme: String, val themeDesc: String,
    val cast: String, val director: String, val holdOk: (Boolean) -> String,
    val likes: (String) -> String,
    val mainLauncher: String, val mainDesc: String, val mainReady: String, val mainSet: String, val mainOther: (String) -> String,
    val homeKey: String, val homeKeyDesc: String, val stockOff: String, val stockOffDesc: String, val stockKept: String,
    val others: String, val back: String, val openOther: (String) -> String, val connection: String, val connectionDesc: String,
    val revertDesc: (String) -> String, val confirm: String,
    val clockBar: String, val nextToClock: String, val moviesSeries: String, val automatic: String,
    val remoteDesc: String,
    val start: String, val cleanNow: String, val cleanNowDesc: String,
) {
    /** Naslovi polica TV uzivo stizu kao kljucevi. */
    fun liveShelf(key: String): String = when (key) {
        "now" -> now
        "recent" -> recent
        "channels" -> channels
        "sport" -> sport
        "movies" -> movies
        "soon" -> soon
        else -> key
    }

    companion object {
        val SR = EvoStrings(
            tabLive = "TV uživo", all = "Sve", resume = "Nastavi",
            myList = "Moja lista",
            now = "Trenutno", recent = "Nedavno gledani", channels = "Kanali", sport = "Sport uživo", movies = "Filmovi na TV-u", soon = "Uskoro počinje",
            liveEmpty = "TV vodič trenutno nije dostupan. Proveri internet vezu.",
            serviceEmpty = "Katalog ovog servisa trenutno nije dostupan.", noTvApp = "Izaberi aplikaciju za TV",
            season = "Sezona", links = { n -> "Linkovi · $n" }, loadingLinks = "Tražim linkove…",
            noLinks = "Nijedan dodatak trenutno nema linkove za ovaj naslov.", noAddons = "Na tvom Stremio nalogu nema dodataka koji daju linkove za ovaj naslov.",
            stremio = "Stremio nalog", stremioDesc = "Maverick koristi nalog koji je prijavljen u Stremio aplikaciji na ovom TV-u: iz nje čita samo spisak dodataka. Nema posebne prijave.",
            refresh = "Osveži", notRead = "Još nije pročitano", addonCount = { n -> "Dodaci sa linkovima: $n" },
            stremioUnreadable = "Dodaci ne mogu da se pročitaju iz Stremio aplikacije na ovom uređaju.", openInStremio = "Otvori u Stremiju",
            tvProfile = "Profil u TV aplikaciji", tvProfileDesc = "Ovim profilom se ulazi u TV aplikaciju. Ako nije izabran, aplikacija prikaže svoj izbor profila.",
            askProfile = "Pitaj svaki put", readProfiles = "Učitaj profile", readProfilesDesc = "Nakratko otvara TV aplikaciju i čita imena profila iz nje.",
            readingProfiles = "Čitam profile…", profilesFailed = "Profili nisu pročitani iz TV aplikacije",
            openingChannel = "Otvaram kanal…", openingMovie = "Učitavam…", openingVideo = "Puštam…",
            channelNotFound = "Ovaj kanal nije pronađen u TV aplikaciji", noStremio = "Stremio nije instaliran na ovom uređaju",
            theme = "Tema", themeDesc = "Mehurići: stakleni mehurići, topla boja fokusa i pozadina po izboru. Neon: uglaste ploče, cyan fokus i svoja pozadina.",
            cast = "Uloge", director = "Režija", holdOk = { on -> if (on) "Na listi  ·  drži OK da ukloniš" else "Drži OK da dodaš na listu" },
            likes = { "$it sviđanja" },
            mainLauncher = "Maverick je glavni launcher", mainDesc = "Home dugme, paljenje TV-a i izlaz iz aplikacija vode na Maverick.",
            mainReady = "Podešeno", mainSet = "Podesi sve", mainOther = { "Sada je glavni: $it. Jednim pritiskom Maverick preuzima početni ekran i Home dugme, a ostale launchere gasi." },
            homeKey = "Čuvaj Home dugme", homeKeyDesc = "Servis pristupačnosti: Home uvek otvara Maverick, čak i ako se pojavi drugi launcher.",
            remoteDesc = "Poveži telefon (mEvolved)",
            stockOff = "Isključi fabrički launcher", stockOffDesc = "Google TV početni ekran se ne pokreće. Ništa se ne briše.", stockKept = "Na ovom TV-u mora da ostane uključen, jer bez njega sistem ne radi ispravno.",
            others = "Ostalo", back = "Vrati prethodni launcher", openOther = { "Otvori $it" }, connection = "ADB veza", connectionDesc = "Preko nje Maverick menja gornje opcije i otvara sadržaj bez menija drugih aplikacija.",
            revertDesc = { "Početni ekran je ponovo $it, a Maverick ostaje instaliran." }, confirm = "Pritisni još jednom",
            clockBar = "Sat i gornja traka", nextToClock = "Pored sata", moviesSeries = "Filmovi i serije", automatic = "automatski",
            start = "Pokreni", cleanNow = "Očisti sada", cleanNowDesc = "Gasi aplikacije u pozadini i oslobađa memoriju.",
        )
        val EN = EvoStrings(
            tabLive = "Live TV", all = "All", resume = "Resume",
            myList = "My list",
            now = "On now", recent = "Recently watched", channels = "Channels", sport = "Live sport", movies = "Movies on TV", soon = "Starting soon",
            liveEmpty = "The TV guide isn't available right now. Check the internet connection.",
            serviceEmpty = "This service's catalog isn't available right now.", noTvApp = "Choose a TV app",
            season = "Season", links = { n -> "Links · $n" }, loadingLinks = "Looking for links…",
            noLinks = "None of your add-ons has links for this title right now.", noAddons = "Your Stremio account has no add-ons with links for this title.",
            stremio = "Stremio account", stremioDesc = "Maverick uses the account signed in to the Stremio app on this TV: it reads only the add-on list from it. No separate sign-in.",
            refresh = "Refresh", notRead = "Not read yet", addonCount = { n -> "Add-ons with links: $n" },
            stremioUnreadable = "The add-ons can't be read from the Stremio app on this device.", openInStremio = "Open in Stremio",
            tvProfile = "Profile in the TV app", tvProfileDesc = "The TV app is entered with this profile. If none is chosen, the app shows its own profile picker.",
            askProfile = "Ask every time", readProfiles = "Load profiles", readProfilesDesc = "Opens the TV app for a moment and reads the profile names from it.",
            readingProfiles = "Reading profiles…", profilesFailed = "The profiles couldn't be read from the TV app",
            openingChannel = "Opening the channel…", openingMovie = "Loading…", openingVideo = "Starting…",
            channelNotFound = "This channel wasn't found in the TV app", noStremio = "Stremio isn't installed on this device",
            theme = "Theme", themeDesc = "Bubbles: glass bubbles, warm focus colour and a background of your choice. Neon: chamfered panels, cyan focus and its own background.",
            cast = "Cast", director = "Director", holdOk = { on -> if (on) "In your list  ·  hold OK to remove" else "Hold OK to add to your list" },
            likes = { "$it likes" },
            mainLauncher = "Maverick is the main launcher", mainDesc = "The Home button, turning the TV on and leaving apps all lead to Maverick.",
            mainReady = "All set", mainSet = "Set up", mainOther = { "The main one is now: $it. One press lets Maverick take over the home screen and the Home button and turns the other launchers off." },
            homeKey = "Guard the Home button", homeKeyDesc = "Accessibility service: Home always opens Maverick, even if another launcher shows up.",
            remoteDesc = "Connect a phone (mEvolved)",
            stockOff = "Turn off the stock launcher", stockOffDesc = "The Google TV home screen doesn't start. Nothing is deleted.", stockKept = "It has to stay on here, because this TV doesn't work properly without it.",
            others = "Other", back = "Go back to the previous launcher", openOther = { "Open $it" }, connection = "ADB connection", connectionDesc = "Maverick uses it for the options above and to open content without other apps' menus.",
            revertDesc = { "$it becomes the home screen again; Maverick stays installed." }, confirm = "Press once more",
            clockBar = "Clock and top bar", nextToClock = "Next to the clock", moviesSeries = "Movies and series", automatic = "automatic",
            start = "Start", cleanNow = "Clean now", cleanNowDesc = "Closes background apps and frees memory.",
        )
    }
}
