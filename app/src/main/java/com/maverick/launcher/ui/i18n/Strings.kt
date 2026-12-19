package com.maverick.launcher.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import com.maverick.launcher.data.Language
import com.maverick.launcher.ui.Screen

/** Svi tekstovi interfejsa. Jezik se menja u Podesavanja -> Jezik, odmah, bez restarta. */
data class Strings(
    val home: String, val cinema: String, val music: String, val settings: String, val apps: String, val search: String,
    val general: String, val profile: String, val appearance: String, val appSources: String, val language: String,
    val tabMovies: String, val tabSeries: String, val tabYoutube: String,
    val shelfNew: String, val shelfContinue: String, val shelfPopular: String,
    val shelfRecommended: String, val moreLike: String,
    val movie: String, val series: String, val video: String, val channel: String, val track: String,
    val remaining: (Int) -> String,
    val live: String,
    val searchHint: String, val searchSources: String, val noResults: (String) -> String, val results: (Int) -> String,
    val searchOnYoutube: (String) -> String,
    val emptyFeed: String, val emptyYoutube: String,
    val dockHome: String, val dockAllApps: String, val openDock: String,
    val noApps: String, val comingSoon: String,
    val recentlyPlayed: String, val favoritePlaylists: String, val newByGenre: String, val musicApps: String, val emptyMusic: String,
    val setAndroid: String, val setAndroidDesc: String, val setGeneralDesc: String, val setProfileDesc: String,
    val setAppearanceDesc: String, val setAppsDesc: String, val setLanguageDesc: String,
    val on: String, val off: String, val open: String,
    val defaultLauncher: String, val defaultLauncherYes: String, val defaultLauncherNo: String, val change: String,
    val accessibility: String, val accessibilityDesc: String, val enabled: String, val disabled: String,
    val homeOverride: String, val homeOverrideDesc: String, val skipStock: String, val skipStockDesc: String,
    val switchLauncher: String, val switchLauncherDesc: String, val adbTitle: String, val adbDesc: String,
    val adbOk: String, val adbNo: String, val adbUnknown: String, val check: String,
    val stockLauncher: String, val stockLauncherDesc: String, val stockStart: String, val stockRemove: String,
    val stockActive: String, val stockDisabled: String, val stockNone: String,
    val revert: String, val revertDesc: (String) -> String, val revertUnknown: String, val makeDefaultHint: String,
    val working: String, val done: String,
    val name: String, val namePlaceholder: String, val birthYear: String, val optional: String, val user: String,
    val dockButtons: String, val dockButtonsDesc: String, val optimize: String,
    val optimizing: String, val optimizeDone: (Int, Long) -> String, val optimizeNoAdb: (Long) -> String,
    val dock: String, val dockMode: String, val dockAnimation: String, val dockApps: (Int, Int) -> String,
    val modeOnDemand: String, val modeAlways: String,
    val background: String, val bgDefault: String, val bgImage: String, val bgFolder: String, val bgSubreddit: String,
    val bgImagePath: String, val bgFolderPath: String, val bgSubredditName: String, val bgInterval: String, val minutes: String,
    val storagePermission: String,
    val iconPack: String, val iconPackNone: String, val noIconPacks: String,
    val continueSources: String, val watchNext: String, val watchNextDesc: String,
    val stremioContinue: String, val stremioContinueDesc: String, val stremioAccount: String,
    val email: String, val password: String, val login: String, val logout: String, val loggedInAs: (String) -> String,
    val feedApps: String, val feedAppsDesc: String, val searchApps: String, val searchAppsDesc: String,
    val tvPermission: String, val tvPermissionDesc: String, val grant: String,
    val dateFormat: String,
    val appInfo: String, val moveLeft: String, val moveRight: String, val chooseIcon: String, val removeFromDock: String,
    val iconOriginal: String, val iconBanner: String, val close: String,
    val profilesTitle: String, val noProfiles: String, val addProfile: String, val activeProfile: String, val switchTo: String,
    val deleteProfile: String, val save: String, val newProfile: String,
    val appLock: String, val appLockDesc: String, val setPin: String, val changePin: String, val removePin: String,
    val lockedApps: String, val pinEnter: String, val pinNew: String, val pinConfirm: String, val pinWrong: String, val pinMismatch: String,
    val statusBar: String, val statusNetwork: String, val statusBluetooth: String, val statusBattery: String,
    val statusClock: String, val statusDate: String, val statusWeather: String, val statusLocation: String,
    val gradientTitle: String, val gradientNames: List<String>,
    val dockSize: String, val animOff: String, val animInflate: String, val animSwirl: String, val sizeSmall: String, val sizeMedium: String, val sizeLarge: String,
    val remoteTitle: String, val remoteSteps: String, val remoteWaiting: String, val remoteNoAdb: String, val remoteNoNetwork: String, val remoteConnected: (String) -> String, val remoteButton: String,
    val tv: String, val tvApp: String, val tvAppDesc: String, val musicApp: String, val musicAppDesc: String, val noMusicApps: String, val secMusic: String, val musicSources: String, val musicSourcesDesc: String,
    val chooseApp: String, val notChosen: String, val clear: String,
    val confirmDelete: String, val pinSection: String, val pinAppsDesc: String, val chooseApps: String, val doneSelecting: String,
    val selectedCount: (Int) -> String, val pinFirst: String,
    val secLauncher: String, val secHomeButton: String, val secDefaultApps: String, val secDockApps: String,
    val secEditProfile: String, val reorderHint: String, val dockLook: String,
    val reorder: String, val dockOrder: String, val dockOrderDesc: String, val autoOptimize: String, val autoOptimizeDesc: String,
    val youtubeApp: String, val youtubeAppDesc: String, val opensIn: String, val autoSmartTube: String, val searching: String,
    val homeLayout: String, val layoutBubbles: String, val layoutSlider: String, val layoutBlob: String, val layoutDesc: String,
    val otherServices: String, val otherServicesDesc: String, val otherServicesNone: String, val disable: String,
    /** Datum na engleskom (engleski i svi zabavni jezici). */
    val englishDate: Boolean = false,
    /** Zvuk (posebna klasa, isti razlog kao [upd]). */
    val snd: SoundStrings = SoundStrings.EN,
    /** Azuriranje (posebna klasa: konstruktor Strings je blizu granice od 255 parametara u DEX-u). */
    val upd: UpdateStrings = UpdateStrings.EN,
    val dbg: DebugStrings = DebugStrings.EN,
    /** Sat i QR u gornjoj traci (posebna klasa, isti razlog kao [upd]). */
    val clk: ClockStrings = ClockStrings.EN,
    /** Poruke podesavanja launchera kad ADB nije dostupan / TV ne dozvoljava (posebna klasa, isti razlog kao [upd]). */
    val setup: SetupStrings = SetupStrings.EN,
    /** Novi ekrani Evolved verzije (posebna klasa, isti razlog kao [upd]). */
    val evo: EvoStrings = EvoStrings.EN,
) {
    fun title(screen: Screen): String = when (screen) {
        Screen.MEDIA -> cinema
        Screen.MUSIC -> music
        Screen.SETTINGS -> settings
        Screen.SET_GENERAL -> general
        Screen.SET_PROFILE -> profile
        Screen.SET_APPEARANCE -> appearance
        Screen.SET_APPS -> appSources
        Screen.SET_LANGUAGE -> language
        Screen.APPS -> apps
        Screen.SEARCH -> search
    }.uppercase()

    companion object {
        fun of(language: Language) = when (language) {
            Language.SR -> SR
            Language.EN -> EN
            Language.PIRATE -> FunStrings.PIRATE
            Language.YODA -> FunStrings.YODA
            Language.KLINGON -> FunStrings.KLINGON
            Language.MEDIEVAL -> FunStrings.MEDIEVAL
            Language.ROBOT -> FunStrings.ROBOT
            Language.CAVEMAN -> FunStrings.CAVEMAN
            Language.CHEF -> FunStrings.CHEF
            Language.LEET -> FunStrings.LEET
            Language.VALLEY -> FunStrings.VALLEY
            Language.SHAKESPEARE -> FunStrings.SHAKESPEARE
        }

        val SR = Strings(
            home = "Početna", cinema = "Bioskop", music = "Muzika", settings = "Podešavanja", apps = "Aplikacije", search = "Pretraga",
            general = "Opšte", profile = "Profil", appearance = "Izgled", appSources = "Aplikacije", language = "Jezik",
            tabMovies = "Filmovi", tabSeries = "Serije", tabYoutube = "Tube",
            shelfNew = "Novo", shelfContinue = "Nastavi da gledaš", shelfPopular = "Popularno",
            shelfRecommended = "Preporučeno", moreLike = "Slično kao",
            movie = "Film", series = "Serija", video = "Video", channel = "Kanal", track = "Muzika",
            remaining = { m -> if (m >= 60) "još ${m / 60} h ${m % 60} min" else "još $m min" },
            live = "Uživo",
            searchHint = "Pretraži filmove, serije, YouTube…",
            searchSources = "Pretraga obuhvata Stremio katalog, kanale aplikacija (EON, Iris, Move…), Netflix i YouTube (SmartTube).",
            noResults = { q -> "Nema rezultata za „$q“" }, results = { n -> "REZULTATI ($n)" },
            searchOnYoutube = { q -> "Pretraži „$q“ na YouTube-u" },
            emptyFeed = "Još nema sadržaja. Proveri internet vezu ili dozvoli pristup kanalima u Podešavanja → Aplikacije.",
            emptyYoutube = "Instaliraj SmartTube i uključi njegove Android TV kanale da bi se ovde pojavio YouTube sadržaj.",
            dockHome = "Početna", dockAllApps = "Sve aplikacije", openDock = "Otvori traku",
            noApps = "Nema instaliranih aplikacija", comingSoon = "Uskoro",
            recentlyPlayed = "Istorija / nedavno slušano", favoritePlaylists = "Omiljene playliste", newByGenre = "Najnovije po žanrovima",
            musicApps = "Muzičke aplikacije",
            emptyMusic = "Muzičke aplikacije još nisu objavile playliste. Otvori Spotify, Deezer ili radio aplikaciju pa se vrati ovde.",
            setAndroid = "Android", setAndroidDesc = "Sistemska podešavanja",
            setGeneralDesc = "Launcher, Home dugme", setProfileDesc = "Ime i godište", setAppearanceDesc = "Traka, pozadina, ikone",
            setAppsDesc = "Feed i pretraga", setLanguageDesc = "Srpski, English i 10 zabavnih",
            on = "Uključeno", off = "Isključeno", open = "Otvori",
            defaultLauncher = "Podrazumevani launcher", defaultLauncherYes = "Maverick je podrazumevani launcher.",
            defaultLauncherNo = "Maverick još nije podrazumevani launcher.", change = "Promeni",
            accessibility = "Servis pristupačnosti",
            accessibilityDesc = "Potreban je da bi Home dugme vodilo na Maverick i na uređajima gde sistemski launcher ne može da se zameni (Google TV).",
            enabled = "Uključen", disabled = "Isključen",
            homeOverride = "Home dugme vodi na Maverick", homeOverrideDesc = "Servis presreće Home i otvara ovaj launcher.",
            skipStock = "Preskoči sistemski launcher", skipStockDesc = "Ako se ipak pojavi sistemski početni ekran, odmah prebaci na Maverick.",
            switchLauncher = "Zameni launcher", switchLauncherDesc = "Otvori neki drugi instalirani launcher.",
            adbTitle = "ADB pristup",
            adbDesc = "Potreban za kanale drugih aplikacija (Stremio, SmartTube…) i za opcije ispod. Prvi put TV pita „Dozvoliti otklanjanje grešaka?“ – izaberi „Uvek dozvoli“. Mrežni ADB mora biti uključen u Opcijama za programere.",
            adbOk = "Povezan", adbNo = "Nije dostupan", adbUnknown = "Nije provereno", check = "Proveri",
            stockLauncher = "Sistemski launcher",
            stockLauncherDesc = "Potpuno isključuje fabrički početni ekran (bez brisanja njegovih podataka). „Pokreni“ ga vraća.",
            stockStart = "Pokreni", stockRemove = "Ukloni",
            stockActive = "aktivan", stockDisabled = "isključen", stockNone = "Nije pronađen na ovom uređaju.",
            revert = "Vrati podešavanja na staro",
            revertDesc = { name -> "Vraća „$name“ kao početni ekran, ponovo uključuje sve što je Maverick isključio i vraća servise pristupačnosti. Podešavanja oba launchera ostaju sačuvana." },
            revertUnknown = "prethodni launcher",
            makeDefaultHint = "Postavi Maverick kao podrazumevani (prethodni se pamti za vraćanje).",
            working = "Radim…", done = "Gotovo",
            name = "Ime", namePlaceholder = "Kako da te zovemo?", birthYear = "Godina rođenja", optional = "nije obavezno", user = "PROFIL",
            dockButtons = "Dugmići u traci", dockButtonsDesc = "Prečice pored aplikacija. Optimizacija gasi aplikacije u pozadini i oslobađa memoriju.",
            optimize = "Optimizacija", optimizing = "Optimizacija…",
            optimizeDone = { n, mb -> "Ugašeno aplikacija: $n • oslobođeno $mb MB" },
            optimizeNoAdb = { mb -> "Oslobođeno $mb MB (za potpunu optimizaciju uključi ADB pristup u Podešavanja → Opšte)" },
            dock = "Traka", dockMode = "Prikaz", dockAnimation = "Animacija", dockApps = { n, max -> "APLIKACIJE U TRACI ($n/$max)" },
            modeOnDemand = "Na zahtev", modeAlways = "Uvek otvorena",
            background = "Pozadina", bgDefault = "Podrazumevana", bgImage = "Slika", bgFolder = "Folder sa slikama", bgSubreddit = "Subreddit",
            bgImagePath = "Putanja do slike", bgFolderPath = "Putanja do foldera", bgSubredditName = "Subreddit", bgInterval = "Promena na", minutes = "min",
            storagePermission = "Za slike sa uređaja potrebna je dozvola za pristup slikama.",
            iconPack = "Paket ikonica", iconPackNone = "Originalne", noIconPacks = "Nema instaliranih icon pack-ova.",
            continueSources = "Red „Nastavi da gledaš“", watchNext = "Android Watch Next",
            watchNextDesc = "Ono što aplikacije same prijave sistemu (SmartTube, Stremio, Netflix…).",
            stremioContinue = "Stremio continue watching", stremioContinueDesc = "Direktno iz tvoje Stremio biblioteke (potrebna prijava).",
            stremioAccount = "Stremio nalog", email = "E-mail", password = "Lozinka", login = "Prijavi se", logout = "Odjavi se",
            loggedInAs = { e -> "Prijavljen: $e" },
            feedApps = "Aplikacije u Bioskopu", feedAppsDesc = "Koje aplikacije dodaju filmove, serije i video u Bioskop (sve su uključene). Muzika ima svoj izbor.",
            searchApps = "Aplikacije u pretrazi", searchAppsDesc = "Gde pretraga traži sadržaj.",
            tvPermission = "Pristup kanalima", tvPermissionDesc = "Dozvola da Maverick čita Watch Next i kanale drugih aplikacija.",
            grant = "Dozvoli",
            dateFormat = "EEEE, d. MMMM",
            appInfo = "Info o aplikaciji", moveLeft = "Pomeri levo", moveRight = "Pomeri desno", chooseIcon = "Izaberi ikonicu",
            removeFromDock = "Ukloni iz trake", iconOriginal = "Originalna", iconBanner = "Baner", close = "Zatvori",
            profilesTitle = "Profili",
            noProfiles = "Nema profila. Dodaj profil i svako će imati svoj izgled, traku i jezik – promena profila vraća tvoja podešavanja.",
            addProfile = "Dodaj profil", activeProfile = "Aktivan", switchTo = "Prebaci", deleteProfile = "Obriši profil",
            save = "Sačuvaj", newProfile = "Novi profil",
            appLock = "Zaključavanje aplikacija", appLockDesc = "Zaključane aplikacije traže 4-cifreni PIN kada se pokreću iz Mavericka.",
            setPin = "Postavi PIN", changePin = "Promeni PIN", removePin = "Ukloni PIN", lockedApps = "ZAKLJUČANE APLIKACIJE",
            pinEnter = "Unesi PIN", pinNew = "Novi PIN (4 cifre)", pinConfirm = "Ponovi novi PIN", pinWrong = "Pogrešan PIN", pinMismatch = "PIN-ovi se ne poklapaju",
            statusBar = "Gornja traka", statusNetwork = "Mreža", statusBluetooth = "Bluetooth", statusBattery = "Baterija",
            statusClock = "Sat", statusDate = "Datum", statusWeather = "Prognoza", statusLocation = "Lokacija",
            gradientTitle = "Boja pozadine", gradientNames = listOf("Grafit", "Ponoć", "Šljiva", "Šuma", "Žar", "Okean", "Cyber neon", "Kakao"),
            dockSize = "Veličina", animOff = "Isključena", animInflate = "Balon", animSwirl = "Vrtlog", sizeSmall = "Mala", sizeMedium = "Srednja", sizeLarge = "Velika",
            remoteTitle = "Telefon kao daljinski",
            remoteSteps = "1. Instaliraj aplikaciju Maverick daljinski na telefon.\n2. Poveži telefon na istu Wi-Fi mrežu kao TV.\n3. Otvori aplikaciju i skeniraj ovaj kod.",
            remoteWaiting = "Čeka se telefon…",
            remoteNoAdb = "Za tastere u drugim aplikacijama potvrdi na TV-u \"Dozvoli otklanjanje grešaka\" (Uvek dozvoli).",
            remoteNoNetwork = "TV nije povezan na mrežu",
            remoteConnected = { "Povezano: $it" },
            remoteButton = "Daljinski (QR)",
            tv = "TV", tvApp = "Aplikacija za TV", tvAppDesc = "Kanali iz odeljka TV uživo puštaju se u ovoj aplikaciji.",
            musicApp = "Aplikacija za muziku", musicAppDesc = "Otvara se iz mehura Muzika kada nema muzičkog sadržaja (feed-a).",
            noMusicApps = "Nije pronađena nijedna muzička aplikacija (Spotify, Deezer, YouTube Music…).", secMusic = "Muzika",
            musicSources = "Aplikacije za muzički feed", musicSourcesDesc = "Iz ovih aplikacija ekran Muzika prikazuje istoriju, plejliste i novo.",
            chooseApp = "Izaberi aplikaciju", notChosen = "Nije izabrana", clear = "Ukloni",
            confirmDelete = "Potvrdi brisanje", pinSection = "PIN kod", pinAppsDesc = "Ove aplikacije traže PIN pri pokretanju iz Mavericka.",
            chooseApps = "Izaberi aplikacije", doneSelecting = "Gotovo",
            selectedCount = { n -> if (n == 0) "Nijedna izabrana" else "Izabrano: $n" },
            pinFirst = "Prvo postavi PIN.",
            secLauncher = "Launcher", secHomeButton = "Home dugme", secDefaultApps = "Izbor aplikacija",
            secDockApps = "Aplikacije u traci", secEditProfile = "Uredi profil", reorderHint = "OK – premesti", dockLook = "Izgled trake",
            reorder = "Premesti", dockOrder = "Redosled u traci", dockOrderDesc = "OK uzme aplikaciju, ▲ ▼ je pomeraju (gore = levo u traci), OK je spusti. Isto radi i dugi OK u traci → Premesti.",
            upd = UpdateStrings.SR,
            dbg = DebugStrings.SR,
            snd = SoundStrings.SR,
            clk = ClockStrings.SR,
            setup = SetupStrings.SR,
            evo = EvoStrings.SR,
            autoOptimize = "Automatska optimizacija",
            autoOptimizeDesc = "Kad memorija postane tesna, a ti si na početnom ekranu, oslobađa se memorija pozadinskih procesa (najviše jednom u 30 min). Aplikacije se ne gase nasilno; muzika i aktivni servisi ostaju.",
            youtubeApp = "Aplikacija za YouTube", youtubeAppDesc = "Odeljak Tube, pretraga i video snimci otvaraju se u ovoj aplikaciji.",
            opensIn = "Otvara se u", autoSmartTube = "SmartTube (automatski)", searching = "Tražim…",
            homeLayout = "Početni ekran", layoutBubbles = "Mehurići", layoutSlider = "Klizna traka", layoutBlob = "Veliki mehur",
            layoutDesc = "Tema celog launchera: mehurići sa drhtanjem, klizna staklena traka, jedan veliki mehur koji se nadima na izboru ili Neon (uglaste ploče sa neonskim svetlom).",
            otherServices = "Servisi drugih launchera", otherServicesDesc = "Pristupačnost drugih launchera ih vraća na ekran. Isključi ih ovde (pamti se za vraćanje).", otherServicesNone = "Nijedan nije uključen", disable = "Isključi",
        )

        val EN = Strings(
            home = "Home", cinema = "Cinema", music = "Music", settings = "Settings", apps = "Apps", search = "Search",
            general = "General", profile = "Profile", appearance = "Appearance", appSources = "Apps", language = "Language",
            tabMovies = "Movies", tabSeries = "Series", tabYoutube = "Tube",
            shelfNew = "New", shelfContinue = "Continue watching", shelfPopular = "Popular",
            shelfRecommended = "Recommended", moreLike = "More like",
            movie = "Movie", series = "Series", video = "Video", channel = "Channel", track = "Music",
            remaining = { m -> if (m >= 60) "${m / 60} h ${m % 60} min left" else "$m min left" },
            live = "Live",
            searchHint = "Search movies, series, YouTube…",
            searchSources = "Search covers the Stremio catalog, app channels (EON, Iris, Move…), Netflix and YouTube (SmartTube).",
            noResults = { q -> "No results for “$q”" }, results = { n -> "RESULTS ($n)" },
            searchOnYoutube = { q -> "Search “$q” on YouTube" },
            emptyFeed = "Nothing here yet. Check your connection or allow channel access in Settings → Apps.",
            emptyYoutube = "Install SmartTube and enable its Android TV channels to see YouTube content here.",
            dockHome = "Home", dockAllApps = "All apps", openDock = "Open dock",
            noApps = "No apps installed", comingSoon = "Coming soon",
            recentlyPlayed = "History / recently played", favoritePlaylists = "Favorite playlists", newByGenre = "New by genre",
            musicApps = "Music apps",
            emptyMusic = "Music apps haven't published playlists yet. Open Spotify, Deezer or a radio app, then come back.",
            setAndroid = "Android", setAndroidDesc = "System settings",
            setGeneralDesc = "Launcher, Home button", setProfileDesc = "Name and birth year", setAppearanceDesc = "Dock, background, icons",
            setAppsDesc = "Feed and search", setLanguageDesc = "Srpski, English and 10 fun ones",
            on = "On", off = "Off", open = "Open",
            defaultLauncher = "Default launcher", defaultLauncherYes = "Maverick is the default launcher.",
            defaultLauncherNo = "Maverick is not the default launcher yet.", change = "Change",
            accessibility = "Accessibility service",
            accessibilityDesc = "Needed so the Home button opens Maverick even where the system launcher can't be replaced (Google TV).",
            enabled = "Enabled", disabled = "Disabled",
            homeOverride = "Home button opens Maverick", homeOverrideDesc = "The service intercepts Home and opens this launcher.",
            skipStock = "Skip system launcher", skipStockDesc = "If the system home screen shows up anyway, switch to Maverick right away.",
            switchLauncher = "Switch launcher", switchLauncherDesc = "Open another installed launcher.",
            adbTitle = "ADB access",
            adbDesc = "Needed for other apps' channels (Stremio, SmartTube…) and the options below. The first time, the TV asks “Allow debugging?” – choose “Always allow”. Network ADB must be on in Developer options.",
            adbOk = "Connected", adbNo = "Not available", adbUnknown = "Not checked", check = "Check",
            stockLauncher = "System launcher",
            stockLauncherDesc = "Fully disables the stock home screen (its data is kept). “Start” brings it back.",
            stockStart = "Start", stockRemove = "Remove",
            stockActive = "active", stockDisabled = "disabled", stockNone = "Not found on this device.",
            revert = "Restore previous setup",
            revertDesc = { name -> "Makes “$name” the home screen again, re-enables everything Maverick disabled and restores accessibility services. Settings of both launchers are kept." },
            revertUnknown = "previous launcher",
            makeDefaultHint = "Make Maverick the default (the previous one is remembered for restoring).",
            working = "Working…", done = "Done",
            name = "Name", namePlaceholder = "What should we call you?", birthYear = "Birth year", optional = "optional", user = "PROFILE",
            dockButtons = "Dock buttons", dockButtonsDesc = "Shortcuts next to the apps. Optimize closes background apps and frees memory.",
            optimize = "Optimize", optimizing = "Optimizing…",
            optimizeDone = { n, mb -> "Apps closed: $n • freed $mb MB" },
            optimizeNoAdb = { mb -> "Freed $mb MB (for full optimization enable ADB access in Settings → General)" },
            dock = "Dock", dockMode = "Mode", dockAnimation = "Animation", dockApps = { n, max -> "APPS IN DOCK ($n/$max)" },
            modeOnDemand = "On demand", modeAlways = "Always open",
            background = "Background", bgDefault = "Default", bgImage = "Image", bgFolder = "Image folder", bgSubreddit = "Subreddit",
            bgImagePath = "Image path", bgFolderPath = "Folder path", bgSubredditName = "Subreddit", bgInterval = "Change every", minutes = "min",
            storagePermission = "Images from the device need photo access permission.",
            iconPack = "Icon pack", iconPackNone = "Original", noIconPacks = "No icon packs installed.",
            continueSources = "“Continue watching” row", watchNext = "Android Watch Next",
            watchNextDesc = "What apps report to the system (SmartTube, Stremio, Netflix…).",
            stremioContinue = "Stremio continue watching", stremioContinueDesc = "Straight from your Stremio library (sign-in required).",
            stremioAccount = "Stremio account", email = "E-mail", password = "Password", login = "Sign in", logout = "Sign out",
            loggedInAs = { e -> "Signed in: $e" },
            feedApps = "Apps in Cinema", feedAppsDesc = "Which apps add movies, series and video to Cinema (all on by default). Music has its own choice.",
            searchApps = "Apps in search", searchAppsDesc = "Where search looks for content.",
            tvPermission = "Channel access", tvPermissionDesc = "Lets Maverick read Watch Next and other apps' channels.",
            grant = "Allow",
            dateFormat = "EEEE, MMMM d",
            appInfo = "App info", moveLeft = "Move left", moveRight = "Move right", chooseIcon = "Choose icon",
            removeFromDock = "Remove from dock", iconOriginal = "Original", iconBanner = "Banner", close = "Close",
            profilesTitle = "Profiles",
            noProfiles = "No profiles. Add one and everyone gets their own look, dock and language – switching brings your setup back.",
            addProfile = "Add profile", activeProfile = "Active", switchTo = "Switch", deleteProfile = "Delete profile",
            save = "Save", newProfile = "New profile",
            appLock = "App lock", appLockDesc = "Locked apps ask for a 4-digit PIN when launched from Maverick.",
            setPin = "Set PIN", changePin = "Change PIN", removePin = "Remove PIN", lockedApps = "LOCKED APPS",
            pinEnter = "Enter PIN", pinNew = "New PIN (4 digits)", pinConfirm = "Repeat new PIN", pinWrong = "Wrong PIN", pinMismatch = "PINs don't match",
            statusBar = "Top bar", statusNetwork = "Network", statusBluetooth = "Bluetooth", statusBattery = "Battery",
            statusClock = "Clock", statusDate = "Date", statusWeather = "Weather", statusLocation = "Location",
            gradientTitle = "Background color", gradientNames = listOf("Graphite", "Midnight", "Plum", "Forest", "Ember", "Ocean", "Cyber neon", "Cocoa"),
            dockSize = "Size", animOff = "Off", animInflate = "Balloon", animSwirl = "Swirl", sizeSmall = "Small", sizeMedium = "Medium", sizeLarge = "Large",
            remoteTitle = "Phone as a remote",
            remoteSteps = "1. Install the Maverick Remote app on your phone.\n2. Connect the phone to the same Wi-Fi as the TV.\n3. Open the app and scan this code.",
            remoteWaiting = "Waiting for a phone…",
            remoteNoAdb = "To send keys to other apps, accept \"Allow USB debugging\" on the TV (Always allow).",
            remoteNoNetwork = "TV is not connected to a network",
            remoteConnected = { "Connected: $it" },
            remoteButton = "Remote (QR)",
            tv = "TV", tvApp = "TV app", tvAppDesc = "Channels from the Live TV section play in this app.",
            musicApp = "Music app", musicAppDesc = "Opened from the Music bubble when there is no music feed.",
            noMusicApps = "No music app found (Spotify, Deezer, YouTube Music…).", secMusic = "Music",
            musicSources = "Apps for the music feed", musicSourcesDesc = "The Music screen shows history, playlists and new releases from these apps.",
            chooseApp = "Choose app", notChosen = "Not chosen", clear = "Remove",
            confirmDelete = "Confirm delete", pinSection = "PIN code", pinAppsDesc = "These apps ask for the PIN when launched from Maverick.",
            chooseApps = "Choose apps", doneSelecting = "Done",
            selectedCount = { n -> if (n == 0) "None selected" else "Selected: $n" },
            pinFirst = "Set a PIN first.",
            secLauncher = "Launcher", secHomeButton = "Home button", secDefaultApps = "Default apps",
            secDockApps = "Apps in the dock", secEditProfile = "Edit profile", reorderHint = "OK – move", dockLook = "Dock look",
            reorder = "Move", dockOrder = "Dock order", dockOrderDesc = "OK picks an app up, ▲ ▼ move it (up = left in the dock), OK drops it. Long-press OK in the dock → Move does the same.",
            autoOptimize = "Automatic optimization",
            autoOptimizeDesc = "When memory gets tight and you are on the home screen, memory of background processes is freed (at most once every 30 min). Apps are not force-stopped; music and active services keep running.",
            youtubeApp = "YouTube app", youtubeAppDesc = "The Tube section, search and videos open in this app.",
            opensIn = "Opens in", autoSmartTube = "SmartTube (automatic)", searching = "Searching…",
            homeLayout = "Home screen", layoutBubbles = "Bubbles", layoutSlider = "Slide bar", layoutBlob = "Big bubble",
            layoutDesc = "Theme of the whole launcher: wobbling bubbles, a sliding glass bar, one big bubble that swells at the selection, or Neon (chamfered panels with neon light).",
            otherServices = "Other launchers' services", otherServicesDesc = "Other launchers' accessibility services bring them back on screen. Turn them off here (remembered for restore).", otherServicesNone = "None enabled", disable = "Turn off",
            englishDate = true,
        )
    }
}

val LocalStrings = staticCompositionLocalOf { Strings.SR }

/** Tekstovi za azuriranje (izdvojeni iz [Strings] zbog granice broja parametara konstruktora). */
data class UpdateStrings(
    val secUpdate: String, val versionLabel: String, val updateAvailable: String, val updateNow: String, val updateLater: String,
    val updateCheck: String, val updateUpToDate: String, val updateChecking: String, val updateDownloading: String,
    val updateDesc: String, val updateRemoteHint: String,
) {
    companion object {
        val EN = UpdateStrings(
            secUpdate = "Update", versionLabel = "Version", updateAvailable = "New version", updateNow = "Update", updateLater = "Later",
            updateCheck = "Check", updateUpToDate = "This is the latest version.", updateChecking = "Checking…", updateDownloading = "Downloading",
            updateDesc = "Maverick checks the project's GitHub page for new versions by itself; the update installs without extra steps and the launcher restarts.",
            updateRemoteHint = "The phone remote offers its own update when it starts.",
        )
        val SR = UpdateStrings(
            secUpdate = "Ažuriranje", versionLabel = "Verzija", updateAvailable = "Nova verzija", updateNow = "Ažuriraj", updateLater = "Kasnije",
            updateCheck = "Proveri", updateUpToDate = "Ovo je najnovija verzija.", updateChecking = "Proveravam…", updateDownloading = "Preuzimam",
            updateDesc = "Maverick sam proverava nove verzije na GitHub stranici projekta; ažuriranje se instalira bez dodatnih koraka i launcher se ponovo pokrene.",
            updateRemoteHint = "Daljinski na telefonu sam nudi svoje ažuriranje kad se pokrene.",
        )
    }
}

/** Dijagnostika / logovi (Opste). */
data class DebugStrings(
    val secDebug: String, val logging: String, val loggingDesc: String, val logFile: String, val logFileDesc: String,
    val showOnPhone: String, val save: String, val clear: String, val saved: String, val saveFailed: String, val cleared: String,
    val noNetwork: String, val viewerTitle: String, val viewerSteps: String, val empty: String,
) {
    companion object {
        val EN = DebugStrings(
            secDebug = "Diagnostics", logging = "Debug logging",
            loggingDesc = "Records what Maverick does so problems can be tracked down: launcher setup steps, ADB commands and their answers, the Home button service, updates, sound, phone remote connections, apps that fail to open, errors and crashes, plus Maverick's own system log. Leave it on while you reproduce the problem. The log stays on this TV (up to ~3 MB) and contains no passwords; it does list installed launchers and the device model.",
            logFile = "Log", logFileDesc = "Open it on a phone on the same Wi-Fi (scan the QR, the log opens in the browser), save a copy to Download, or delete it.",
            showOnPhone = "Show on phone", save = "Save to Download", clear = "Delete",
            saved = "Saved to Download:", saveFailed = "Couldn't save the log (Android 10 or newer is needed).", cleared = "Log deleted.",
            noNetwork = "The TV has no network address, so the phone can't open the log.",
            viewerTitle = "Maverick log",
            viewerSteps = "Scan the code with the phone's camera (same Wi-Fi as the TV). The log opens in the browser, where you can copy or share it. The link works only while this window is open.",
            empty = "empty",
        )
        val SR = DebugStrings(
            secDebug = "Dijagnostika", logging = "Logovanje (debug)",
            loggingDesc = "Beleži šta Maverick radi, da bi se problemi lakše pronašli: korake podešavanja launchera, ADB komande i odgovore, servis za Home dugme, ažuriranja, zvuk, povezivanje daljinskog, aplikacije koje ne mogu da se otvore, greške i padove, plus sistemski log samog Mavericka. Ostavi uključeno dok ponoviš problem. Log ostaje na ovom TV-u (do ~3 MB) i nema lozinke; sadrži spisak launchera i model uređaja.",
            logFile = "Log", logFileDesc = "Otvori ga na telefonu na istoj Wi-Fi mreži (skeniraj QR, log se otvara u pregledaču), sačuvaj kopiju u Download ili ga obriši.",
            showOnPhone = "Prikaži na telefonu", save = "Sačuvaj u Download", clear = "Obriši",
            saved = "Sačuvano u Download:", saveFailed = "Log nije sačuvan (potreban je Android 10 ili noviji).", cleared = "Log je obrisan.",
            noNetwork = "TV nema mrežnu adresu, pa telefon ne može da otvori log.",
            viewerTitle = "Maverick log",
            viewerSteps = "Skeniraj kod kamerom telefona (ista Wi-Fi mreža kao TV). Log se otvara u pregledaču, odakle može da se kopira ili podeli. Link radi samo dok je ovaj prozor otvoren.",
            empty = "prazan",
        )
    }
}

/** Tekstovi za zvuk (izdvojeni iz [Strings] zbog granice broja parametara). */
data class SoundStrings(
    val secSound: String,
    val volume: String,
    val volumeDesc: String,
    val audioOutput: String,
    val audioOutputDesc: String,
    val outputSystem: String,
    val outputAuto: String,
    val audioNow: String,
    val audioDefault: String,
    val mixerMax: String,
    val mixerMaxDesc: String,
    val testSound: String,
    val testSoundDesc: String,
    val play: String,
) {
    companion object {
        val EN = SoundStrings(
            secSound = "Sound",
            volume = "Volume",
            volumeDesc = "Main volume for music and video.",
            audioOutput = "Sound output",
            audioOutputDesc = "Where sound goes (HDMI to the TV, analog jack, USB). Maverick sets it again at every start, no separate audio app needed.",
            outputSystem = "System (unchanged)",
            outputAuto = "Automatic (HDMI if a TV is connected)",
            audioNow = "Now",
            audioDefault = "system default",
            mixerMax = "Mixer at maximum",
            mixerMaxDesc = "Unmutes the sound card channels (Master, PCM, HDMI/S/PDIF) and sets them to 100%; the volume above stays in charge.",
            testSound = "Test sound",
            testSoundDesc = "Plays a short tone on the selected output.",
            play = "Play",
        )
        val SR = SoundStrings(
            secSound = "Zvuk",
            volume = "Jačina zvuka",
            volumeDesc = "Glavna jačina za muziku i video.",
            audioOutput = "Izlaz zvuka",
            audioOutputDesc = "Gde ide zvuk (HDMI ka TV-u, analogni izlaz, USB). Maverick ga ponovo postavlja pri svakom pokretanju, bez posebne aplikacije za zvuk.",
            outputSystem = "Sistem (bez promene)",
            outputAuto = "Automatski (HDMI ako je TV povezan)",
            audioNow = "Sada",
            audioDefault = "podrazumevano",
            mixerMax = "Mikser na maksimum",
            mixerMaxDesc = "Uključuje kanale zvučne kartice (Master, PCM, HDMI/S/PDIF) i stavlja ih na 100%; jačinu i dalje određuje gornja opcija.",
            testSound = "Probni zvuk",
            testSoundDesc = "Pušta kratak ton na izabranom izlazu.",
            play = "Pusti",
        )
    }
}

/** Sat (stil, velicina) i QR dugme u gornjoj traci. */
data class ClockStrings(
    val statusQr: String,
    val secClock: String,
    val clockStyle: String,
    val clockStyleDesc: String,
    val clockSize: String,
    /** Redom kao [com.maverick.launcher.data.ClockStyle]. */
    val styles: List<String>,
    /** Redom kao [com.maverick.launcher.data.ClockSize]. */
    val sizes: List<String>,
    val clockHidden: String,
) {
    companion object {
        val EN = ClockStrings(
            statusQr = "Phone remote (QR)",
            secClock = "Clock",
            clockStyle = "Clock style",
            clockStyleDesc = "How the time looks on every screen.",
            clockSize = "Clock size",
            styles = listOf("Glass", "Dot matrix", "Thin", "Outline", "Bold", "Digital"),
            sizes = listOf("Small", "Medium", "Large", "Extra large"),
            clockHidden = "The clock is turned off in Top bar.",
        )
        val SR = ClockStrings(
            statusQr = "Daljinski na telefonu (QR)",
            secClock = "Sat",
            clockStyle = "Izgled sata",
            clockStyleDesc = "Kako izgleda vreme na svim ekranima.",
            clockSize = "Veličina sata",
            styles = listOf("Staklo", "Tačkice", "Tanak", "Obris", "Debeo", "Digitalni"),
            sizes = listOf("Mali", "Srednji", "Veliki", "Najveći"),
            clockHidden = "Sat je isključen u Gornjoj traci.",
        )
    }
}

/** Podesavanje launchera: sta se desava kad TV ne dozvoljava korak (nema ADB-a, prodajni rezim...). */
data class SetupStrings(
    val adbOff: String,
    val homeByService: String,
    val homeServiceManual: String,
    val homeAsk: String,
    val homeServiceToggle: String,
    val otherManual: String,
    val stockManual: String,
    val alreadyOn: String,
    val alreadyOff: String,
    val demoMode: String,
    val debugBlocked: String,
    val waitAdb: String,
    val promptTitle: String,
    val promptText: String,
    val promptTurnOn: String,
    val promptLater: String,
) {
    companion object {
        val EN = SetupStrings(
            adbOff = "Network debugging is off on this TV, so Maverick can't do this step by itself.",
            homeByService = "This TV doesn't let another app become the home screen, so Maverick now takes over the Home button instead (Maverick Home button service is on).",
            homeServiceManual = "This TV doesn't let another app become the home screen. In the accessibility settings that just opened, turn on “Maverick Home button”: the Home button will then open Maverick.",
            homeAsk = "Choose Maverick in the window that just opened.",
            homeServiceToggle = "Change “Maverick Home button” in the accessibility settings that just opened.",
            otherManual = "In the accessibility settings that just opened, turn off the other launcher's service.",
            stockManual = "In the app info that just opened, choose Disable (or Enable to bring it back).",
            alreadyOn = "Already running: nothing to start.",
            alreadyOff = "Already turned off.",
            demoMode = "This TV is in retail (store demo) mode. That mode can block debugging and the choice of home screen. Turn retail mode off in the TV's settings, or reset the TV, for full control; until then the Home button service still works.",
            debugBlocked = "Debugging is blocked on this TV by a device policy, so steps that need ADB can't work here. The Home button service still works.",
            waitAdb = "Working… If the TV asks “Allow debugging?”, choose Always allow.",
            promptTitle = "Make Maverick your home screen?",
            promptText = "Right now the Home button on the remote opens the TV's own home screen. Maverick can take over: it becomes the default home screen, or, if this TV doesn't allow that, it catches the Home button with its “Maverick Home button” service (it only listens for the Home key and doesn't read the screen). You can change this any time in Settings → General.",
            promptTurnOn = "Yes, set it up",
            promptLater = "Not now",
        )
        val SR = SetupStrings(
            adbOff = "Mrežno otklanjanje grešaka (network debugging) je isključeno na ovom TV-u, pa Maverick ne može sam da uradi ovaj korak.",
            homeByService = "Ovaj TV ne dozvoljava da druga aplikacija bude početni ekran, pa Maverick sada preuzima Home dugme (uključen je servis „Maverick Home dugme“).",
            homeServiceManual = "Ovaj TV ne dozvoljava da druga aplikacija bude početni ekran. U podešavanjima pristupačnosti koja su se otvorila uključi „Maverick Home dugme“: Home dugme će tada otvarati Maverick.",
            homeAsk = "U prozoru koji se otvorio izaberi Maverick.",
            homeServiceToggle = "Promeni „Maverick Home dugme“ u podešavanjima pristupačnosti koja su se otvorila.",
            otherManual = "U podešavanjima pristupačnosti koja su se otvorila isključi servis drugog launchera.",
            stockManual = "U informacijama o aplikaciji koje su se otvorile izaberi Onemogući (ili Omogući da ga vratiš).",
            alreadyOn = "Već radi: nema šta da se pokrene.",
            alreadyOff = "Već je isključen.",
            demoMode = "Ovaj TV je u prodajnom (demo / retail) režimu. Taj režim može da blokira otklanjanje grešaka i izbor početnog ekrana. Za punu kontrolu isključi retail režim u podešavanjima TV-a ili resetuj TV; do tada radi servis za Home dugme.",
            debugBlocked = "Otklanjanje grešaka je na ovom TV-u zabranjeno politikom uređaja, pa koraci kojima treba ADB ovde ne mogu da rade. Servis za Home dugme i dalje radi.",
            waitAdb = "Radi se… Ako TV pita „Dozvoliti otklanjanje grešaka?“, izaberi Uvek dozvoli.",
            promptTitle = "Da Maverick bude početni ekran?",
            promptText = "Sada Home dugme na daljinskom otvara početni ekran samog TV-a. Maverick može da ga zameni: postaje podrazumevani početni ekran, a ako ovaj TV to ne dozvoljava, preuzima Home dugme preko servisa „Maverick Home dugme“ (sluša samo Home taster i ne čita ekran). Uvek možeš da promeniš u Podešavanja → Opšte.",
            promptTurnOn = "Da, podesi",
            promptLater = "Ne sada",
        )
    }
}
