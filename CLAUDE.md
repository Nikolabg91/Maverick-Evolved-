# Maverick Evolved

New launcher built from Maverick Launcher (`../../Maverick launcher`, never edited from here). Own applicationId `com.maverick.evolved`, code namespace still `com.maverick.launcher`. Repo: `Nikolabg91/Maverick-Evolved-` (own `releases/latest.json`; `Updater` must never point to Maverick-System, it would offer the old launcher).

## What is different from Maverick Launcher (this section wins over the older text below)
- **No Home screen.** `Screen.MEDIA` is the root; top tabs TV uživo / Filmovi / Serije / Tube (`MediaTab`). Goal: reach content without entering apps. Reference: `../ideja.webp`.
- **Dock is vertical on the left**: Left from the first item, Home or MENU opens it; Right/Back closes. The whole screen is pushed right by exactly `dockWidth()`; no item label in the dock (user's request).
- **TV uživo**: guide = epgshare01 RS1 XMLTV (`data/LiveTvSource.kt`, `liveFeed` builds the shelves). Channel opens in the default TV app; EON gets a direct intent, channel id looked up through its exported search provider.
- **Filmovi/Serije**: second bar with services (`data/StreamingService.kt`). OK on a Stremio title opens the glass window (`ui/components/StreamPanel.kt`): addons → links. `data/StremioSource.kt` reads ONLY the addon list from the Stremio app's own profile (`shared_prefs/core.xml`, root LocalAdb; never keep its auth key/e-mail; no QR sign-in, the user rejected it) and builds `stremio:///player/...` (format from stremio-core `deep_links`/`Stream::encode`).
- **TV app profile** (`data/TvProfiles.kt`, setting `tvProfile`): EON starts at "Izaberite profil" and drops the channel deep link, so the picker is read with `ScreenReader` (own `app_process` helper `ScreenDump.java`, ~5 ms per read; `uiautomator dump` took 3 s over live video and is only the fallback), the profile chosen with D-pad keys and the channel intent sent again until EON leaves its menu. When testing, never send keys while EON's picker is open (Down+OK switches on its "Zapamti me").
- Settings gear = left of the clock in `EvoTopBar` (user: MUST stay there).
- **Curtain** (`service/Curtain.kt`; no FLAG_NOT_TOUCHABLE, Android 12+ would make it 80% opaque; `hold` ignores sound until the right channel is sent): overlay that hides the other app's UI until sound starts or a timeout. TV, Stremio links and YouTube only.
- Focus frame of cards = `amberFocus` (colour from `LocalAccent`). New texts go in `EvoStrings` (`s.evo`). Phone remote = module `:remote`, app mEvolved, see `remote/CLAUDE.md` (port 8642, so don't run both launchers at once).
- Screenshots: `evo*` tests use `EvoDemo` + generated pictures (`tools/gen_preview_art.py`). `GUIDE=/path.xml.gz` makes `EvoDataTest.realGuide` parse a real guide.
- Info panel (`HeroPanel`) has NO buttons (user's request): year, genre, runtime, rating, country, director, cast (`details` = Cinemeta meta, loaded for the focused title). OK on a card plays, long OK toggles My list / favorite channel.
- Tube info panel (`VideoInfo`): InnerTube `next` + `player` (`YoutubeSource.video`, hl `sr-Latn`/`en`), loaded for the focused video (`state.videos`).
- Launcher settings (Opšte → Launcher, `StepRow`): `makeDefault` does everything in one press (role, Home service, other services off, stock launcher off); separate switches for the Home service and the stock launcher. LauncherX is `guarded` only while SetupWraith is ENABLED. `restorableHome` = saved previous launcher if still installed, else the stock one.
- On the test TV Evolved IS the main launcher since 2026-12-19: install the full APK (not -PtestInstall). Old Maverick is uninstalled, LauncherX disabled; backup in `../tv-backup/`. Check the foreground app before sending keys or rebooting: the TV is in use.
- Search: tabs Filmovi / Serije / Tube (`SearchKind`, starts from the current section), `ContentRepository.searchFlow` emits the catalog first and adds apps / origin service later; Tube results come from InnerTube search. `ALL` = only the old phone remote.
- Stream window asks all addons at once and shows only those with playable links (`StreamWindow.shownAddons`).
- Channel logos are bundled in `assets/logos` (`logoFile(name)`, tiles made by `tools/gen_channel_logos.py`), because the guide's logo URLs are dead (404).
- The phone QR is always in the Settings hub (tile "Daljinski (QR)"); the dock button is optional (user's request: the QR must be reachable by hand).
- Service logos: `ui/components/ServiceLogo.kt` + `drawable-nodpi/logo_*.png` (from Wikimedia Commons).
- **Themes: only Mehurići and Neon** (`LauncherTheme`, JSON key still `homeLayout`; slider / one bubble / tiles / Cyber gradient / swirl dock / glass and outline clocks are deleted, saved values fall back to defaults). `LocalAccent` = focus colour of the theme (amber / cyan); use it, not `Accents.Media`, for anything focused or selected. Gradients belong to Mehurići only.
- **Settings** (user's rule: show only what really exists and has an effect; delete the code of the rest). Hub: Opšte, Izgled, Sadržaj, Profil, Android. Sadržaj follows the launcher's sections (TV uživo, Filmovi i serije, Tube, Muzika, Pretraga, PIN). Rows for missing hardware (battery, Bluetooth), icon packs and empty lists are hidden. `ContentSources` = `feed` (apps that really publish) and `search`.
- **Clock**: one `LiveClock()` on all screens; `ClockStyle` CLASSIC/THIN/BOLD/DOTS/SEGMENT, three sizes. The status group left of the gear has a fixed max width so the largest clock never reaches the tabs.
- **Speed** (GPU-bound TV, Intel HD 630): no full-screen offscreen layers while moving focus. Dock dim = black scrim, hero fade is baked into one bitmap (`HeroArt`), fallback art is drawn only until the image loads, focused card is not screen-wide state, `compose_stability.conf` makes data classes skippable. Measure with `dumpsys gfxinfo`, several runs. Android caps the active launcher at `speed-profile`, so the baseline profile matters; `AotCompile` runs 20 s after the first start of each installation.
- **Optimize never stops the apps Maverick plays from** (`SystemCleaner.keep`: TV app, Stremio, YouTube/SmartTube, music app) and never uses `am kill-all`: a cold EON takes ~5 s per channel, a warm one ~3 s. `cold` = no activity record or no process.
- **EON ignores a channel deep link while a channel is full screen** ("Uncaught (in promise)" in its console, stays on the old channel; the other deep links are refused too). It works only from EON's menu, so `TvProfiles.switchChannel` brings EON to the front, presses Back until the menu is read, then sends the channel. Always test by opening several DIFFERENT channels in a row with EON running.
- EON channel id (`eonChannelId`): the search provider has no channel names, so `pickChannel` votes by shows (title + image file name, same in the guide and in EON) that are most specific to the channel; checked on the real offer: 229 of 239 channels, no duplicates. Unsure picks are used but not saved.
- `Curtain` lifts after 400 ms of continuous sound (old sound may finish first, max 1.2 s). The accessibility service must not read the screen: its description promises that.
- `StremioSource.warm()` starts Stremio's own streaming server when the link window opens (no download starts). `prepareServices` stores the shelves of never-opened services on disk; the guide is refreshed every 30 min check even while another app is on screen.
- Top bar: the tab pill is exactly centred (52 dp spacer balances the search button). Info panel text is pure white, 14 sp (user's request).
- Testing next to the old launcher: `assembleRelease -PtestInstall` = APK without the HOME category (the old launcher's HomeButtonService kicks every other HOME app off the screen). Home then always opens the old Maverick.
- Tried on the test TV: channel opening (cold/warm), profile choice, curtain, Stremio addon list and links. Playing a chosen link works too.

---
# Inherited from Maverick Launcher

Custom Android TV launcher (home screen app). Kotlin + Jetpack Compose for TV (`androidx.tv:tv-material`).

## Toolchain (installed in user home, no sudo)
- JDK 21 (Temurin): `~/.local/opt/jdk21` → `JAVA_HOME`
- Android SDK: `~/Android/Sdk` → `ANDROID_HOME` (platform 35, build-tools 35, platform-tools)
- Gradle via wrapper (8.11.1), AGP 8.7.3, Kotlin 2.1.0; versions in `gradle/libs.versions.toml`
- Screenshots are public (GitHub): no real names, city, IPs or device details in test data (`ScreenshotTest` hides location).
- Use `~/Android/Sdk/platform-tools/adb`, not the old `/usr/bin/adb`.

## Commands
- Build: `./gradlew assembleDebug --no-daemon` → `app/build/outputs/apk/debug/app-debug.apk`
- Release (R8, ~1.5 MB, much faster than debug; signed with debug key so it installs over debug): `./gradlew assembleRelease --no-daemon` → `app/build/outputs/apk/release/app-release.apk`
- Install on TV: `adb connect <tv-ip>:5555` then `./gradlew installDebug --no-daemon`
- Screenshots without emulator (Paparazzi, JVM): `./gradlew recordPaparazziDebug --no-daemon && python3 tools/stitch_screenshots.py` → `screenshots/*.png` (1920x1080).
  Paparazzi hard-caps images at 1000 px, so each screen is rendered as 4 tiles of 960x540 and stitched. Tests: `app/src/test/.../ScreenshotTest.kt`; previews use `LocalInspectionMode`.

## Structure
- `MainActivity.kt` — Compose host; Home in `onNewIntent` (Launcher3 trick); MENU toggles dock; Esc = Back; `openContent` (deep link from Watch Next/channel/Stremio → else source app); default-launcher RoleManager; permission requests
- `LauncherViewModel.kt` — screen, dock, apps (+icon pack), weather, WiFi/BT, media/music feed, search (debounced), sources, system state, background, Stremio login
- `ui/LauncherState.kt` — `LauncherUiState` + `LauncherActions` (whole UI driven by these; tests build them directly)
- `ui/i18n/Strings.kt` — ALL UI text, Serbian + English (`LocalStrings`); language from settings, switches live. `FunStrings.kt` = 10 fun languages (Pirate, Yoda, Klingon, Medieval, Robot, Caveman, Swedish Chef, Leet, Valley Girl, Shakespeare) as `Strings.EN.copy(...)` overriding visible labels; long descriptions stay English. Long labels use `FitText` (shrinks to fit, measured synchronously)
- `ui/Screen.kt` — screens with `parent` (Back) and `sharedKey` (bubble → top-left circle). Titles via `Strings.title(screen)`
- `data/Settings.kt` — per-profile `LauncherSettings` (language, dock incl. size, gradient preset, top-bar visibility, icon pack + per-app `customIcons`, feed/search exclusions, Home override) stored as `settings_<profileId>`; `DeviceState` (previous launcher/accessibility, disabledByUs, setupPromptShown, PIN hash, locked apps) shared by all profiles; profiles list + active id. No profiles → id "default" and no profile pill in the top bar. `SettingsRepository.get()` singleton (shared with the accessibility service)
- `data/` sources (all free, no API key):
  - `TvProviderSource` — Android TV Watch Next + preview channels of other apps (SmartTube, Stremio, Netflix, Spotify…). Needs `READ_EPG_DATA` (requested in Settings → Sadržaj)
  - `CinemetaSource` — Stremio's Cinemeta catalog: popular / new by year / search (IMDb ids, posters)
  - `OriginResolver` — TMDB replacement: TVmaze (series network/webChannel) + Wikidata SPARQL (film P449/P750); else `Providers.CINEMA`
  - `RealContentRepository` combines them; `DemoContent` (src/test) = placeholder data for screenshots, fully made up (titles, artists, channels) with fictional services `DemoProviders` (Streamly, FlixWave, ViewTube…) – no real brands in public screenshots. Screenshot QR (inspection mode) encodes the GitHub project page. `tools/stitch_screenshots.py` names the shots in English (01–28 + 33–35 TV, 29–32 remote; 04 removed); screenshot tests render in English (`Language.EN`), except `09_home_serbian` / `32_remote_serbian`. The GitHub repo is `Nikolabg91/Maverick-System` (the project is presented as "Maverick System" = launcher + remote); README and CHANGELOG are English-only.
  - `IconPackRepository` (ADW/Nova appfilter), `LauncherSystem` (default launcher, accessibility, other launchers)
- `data/LocalAdb.kt` — dadb client to the TV's own adbd (127.0.0.1:5555; user accepts the debug prompt once). Used for other apps' channels (`content query`, the shell can see everything, an app only sees its own rows), disabling/enabling the stock launcher, `cmd role` HOME, revert
- `data/FeedCache.kt` — last feed per tab + music on disk; VM shows it instantly, refreshes ALL tabs in background (max every 3 min on resume); origins resolved after (persistent `OriginResolver` cache)
- `data/SystemCleaner.kt` — "Optimizacija": force-stop running 3rd-party apps (except Maverick, the apps it plays from, default home, IME, accessibility, playing media) + `am kill` for the rest, via LocalAdb
- `MaverickApp.kt` — Coil ImageLoader (12% memory cache, RGB_565, 150 MB disk cache)
- `service/HomeButtonService.kt` — accessibility service (Projectivy-style takeover): Home → Maverick, skips ANY other launcher (every HOME package + STOCK_LAUNCHERS, minus setup wizards; `allowOthersUntil` 30 s after Switch launcher / revert). Opt-in in Settings → Opšte, or offered once on first start by `HomeSetupDialog` (Overlays.kt; `DeviceState.setupPromptShown`, shown before the auto QR when Maverick isn't default and the service is off; `SystemState.loaded`)
- `ui/components/` — `Blob.kt`, `GlassBubble` (square = bubble, wide = organic pill), `Dock` (+`DockHandle`), `GlassTabs`, `MediaCard` (+`OriginBadge`, `Artwork` via Coil), `SectionHeader`, `GlassChip`, `TopBar`, `DotMatrix`, `SharedSection`
- `ui/screens/` — Home, Media ("BIOSKOP"), Search, Music, Apps; `settings/` — see Settings above
- Design mockups: `../Slike (mockup)/`. Don't copy the "Nothing OS" branding from them.

## OLD phone remote (the new one is in `remote/CLAUDE.md`; app "Maverick daljinski", `com.maverick.remote`)
- Build: `./gradlew :remote:assembleRelease --no-daemon` → `remote/build/outputs/apk/release/remote-release.apk`; copy to `../Android Daljinski/Maverick-Daljinski.apk`; in `releases/` it is `Maverick-Remote-vX.Y.Z.apk`. App name: "Maverick Remote" (EN) / "Maverick daljinski" (`values-sr`). Previews: `./gradlew :remote:recordPaparazziDebug`.
- Design source: `../Android Daljinski/Daljinski Mobilni.jpeg`. Glass UI drawn at 380x780 dp and scaled to the screen. Screens: QR scan (CameraX + zxing) → remote (no divider lines; compact header = SSID · TV name; sliding play/pause toggle) → SEARCH slides the remote up into the TV search screen: top slider Bioskop | Tube | Muzika, query sent live (`S m|t|a query`; Muzika = music apps' content + radio-browser.info stations played in the launcher by `RadioPlayer` + "play in app" via MEDIA_PLAY_FROM_SEARCH, then back to Muzika), Pretraži = `SG` (TV focuses first result). Tube = only YouTube results (`LauncherViewModel.remoteSearch`). ⋮ = rescan / disconnect.
- TV side: QR bubble left of the settings gear on Home (clock far right) → `RemoteQrDialog` (Overlays.kt). `remote/RemoteServer.kt` (started in `MaverickApp`) listens on TCP 8642; QR = `maverick://connect?h=ip&p=port&k=token&n=tv&w=wifi`. Protocol lines: `HELLO token name` → `OK tv|wifi|vol|max|lang`; `D/R/U/K keycode`, `T text`, `V 0..1000`, `S m|t|a query`, `SG`, `SO key`, `O tv|cinema|music|movies|series|tube|recent|playlists|genres|optimize`, `P`; TV → phone `L sr|en`, `RS json` (search results). Details in `remote/CLAUDE.md`. A search from another app first injects HOME, then applies on resume.
- Keys are injected by `remote/Injector.java`, run as shell via local ADB (`CLASSPATH=<apk> app_process … Injector`, scrcpy-style `injectInputEvent`, kept by proguard). Needs the TV's "allow debugging" for the launcher key (same as LocalAdb). Volume: `AudioManager` or VOLUME± keys when volume is fixed (HDMI-CEC).

## Behaviour spec
- Bubbles static & nicely shaped; on focus shake ~1 s, return, keep a discreet glow.
- Tube tab: Novo = SmartTube Subscriptions (else Recommended), Nastavi da gledaš = SmartTube history + videos started from Maverick (`YoutubeHistory`), Preporučeno + 2× "Slično kao: …" (`Shelf.moreLike`) = related videos from YouTube's public InnerTube `next` endpoint (`data/YoutubeSource.kt`, no key, 30 min cache). YouTube app choice lives only in Settings → Sadržaj.
- Muzika history = now playing + ≥4 (saved history `music_history.json`, filled from genres/playlists; `LauncherViewModel.withHistory`). Choosing a song: `BackgroundPlay` (MediaBrowserService playFromUri/Search, no UI) else open it and return to Muzika when audio starts (`MainActivity.playMusic`, `am start` via LocalAdb).
- Bioskop tabs select on OK only; Up from the first shelf goes to the selected tab. YouTube app selectable (`youtubeApp`, default SmartTube) for feed, search and playback. Cards show genre (`ContentItem.genre`, Cinemeta/TvProvider/cached lookup) instead of Film/Serija.
- Dock long-press is detected manually from D-pad key repeat (GlassBubble `onLongClick`) → menu → "Premesti" = move mode (◀ ▶ move, OK/Back done); order also editable in Izgled.
- Resources: app list/icons reload only on package broadcasts (not every resume); Coil memory cache cleared in `onTrimMemory(UI_HIDDEN)`; auto-optimize = `am kill` only (no force-stop) when memory < 20% free / lowMemory, on returning home, max once per 30 min (`autoOptimize`, Opšte).
- Bubble wobble starts only if focus is held 110 ms (no wobble on pass-through focus).
- Neon theme: `ui/components/NeonKit.kt` = chamfered gunmetal panels, neon corner brackets (glow = layered strokes, no blur), `rememberNeonIgnite` (focus = 240 ms flicker-on). GlassBubble/Dock/SectionCircle draw neon when `LocalSurfaceStyle` is NEON. Background `cyberBackground()`.
- Dock modes: on demand / always open (saved OFF reads as ON_DEMAND).
- Settings sub-pages = `SettingsSplitPage` (SettingsSplit.kt): categories left, OK/Right moves focus to the options on the right (SwitchRow, CheckRow, DropdownRow, ReorderRow up/down, ActionRow); Back returns left.
- Menus: Left with nowhere further left = Back (`Modifier.leftEdgeBack`, all screens except Home/Search); `FocusMemory` (FocusUtil.kt) keeps the last focused item per screen (settings hub tile, split-page category, Home gear/QR, Bioskop search button) so Back returns to it. DockHandle shows three dots.
- Dock long-press OK on an app → menu (App info / move left-right / choose icon / remove); D-pad Up closes an on-demand dock. Overlays live in `ui/components/Overlays.kt` (dock menu, icon picker, PIN pad, first-run prompt).
- App lock: 4-digit PIN (Settings → Sadržaj); `LauncherViewModel.launchGuarded` wraps every launch.
- Launcher setup without root/ADB (e.g. Google TV, retail mode): `LocalAdb.portOpen()` fails fast when network debugging is off; `makeDefault` = `cmd role` → `cmd package set-home-activity` → else turns on our HomeButtonService via ADB; no ADB → RoleManager request launched FOR RESULT (`homeRoleRequest` in MainActivity; plain startActivity made the role dialog close itself) → else accessibility settings. Stock launcher / other launchers' services without ADB open app info / accessibility settings. Retail mode (`device_demo_mode`, demo user) and `no_debugging_features` show a warning (`SetupStrings` = `s.setup`). `runSystem` times out after 90 s.
- No automatic setup: each step is a manual button in Opšte → Launcher (ADB check, default launcher, disable stock launcher, turn off other launchers' accessibility services); tvOS Launcher re-enables its service (and gets WRITE_SECURE_SETTINGS back) at every boot, so `data/LauncherGuard.kt` (started in `MaverickApp`) switches other launchers' services off again whenever they appear while Maverick holds Home, revokes their WRITE_SECURE_SETTINGS (`revokedByUs`) and brings Maverick back in the first 3 min after boot; revert sets Home first, then grants and restores the services; "Vrati podešavanja na staro" reverts.
- Lists under a section header use `Modifier.topFade` (alpha mask) instead of a hard cut.
- Background: static dark gradient preset (`GradientPreset`) with soft white glows. No image backgrounds.
- Search: IME Search hides the keyboard and moves focus to results.
- Section bubble → static circle top-left of the section screen (shared bounds).
- BIOSKOP: tabs Filmovi/Serije/Tube + search; shelves Novo (large) → Nastavi da gledaš (Watch Next + Stremio) → Popularno → app channels in the same card format. YouTube tab = SmartTube content (its Watch Next + channels); search adds "search on YouTube" → SmartTube.
- Every banner shows the ORIGIN service badge bottom-right (hidden if unknown). Search shows the SOURCE app on the right.
- Muzika: history / favourite playlists / new by genre (from music apps' channels), each with its origin app badge. First press on Muzika asks which apps feed it (`musicFeedApps`, `MusicSourcesDialog`); editable in Sadržaj → Muzika. Music and Bioskop feeds are strictly separate: music = known music apps (`Providers.MUSIC`) or Android category Audio, never `Providers.VIDEO`; Bioskop feed/continue-watching/sources exclude music apps. Music items keep their source app as badge and launch target (`asMusic()`).
- Feed & search per-app toggles: all apps on by default (stored as exclusions).
- Long-press Home can't be caught by a normal app (system/Assistant owns it).
- Sound (Opšte → Zvuk): volume ± (STREAM_MUSIC), sound output (`data/AudioOutput.kt`: ALSA playback devices from `/proc/asound/pcm`, HDMI monitor from ELD; System = untouched / Automatic = HDMI if a TV is connected else analog / fixed `card#dev`), mixer at max (alsa_amixer Master/PCM/IEC958), test tone. Stored in `DeviceState.audioOutput/audioMixer`, applied via LocalAdb (root shell on Android-x86: `setprop hal.audio.out pcmCxDyp`, audioserver restarted only on change) when chosen and ~20 s after every boot (`AudioControl.startBoot` in `MaverickApp`) — replaces the Tulio audio app.
- Updates: `releases/latest.json` on GitHub main (public repo) has `launcher` and `remote` entries (versionCode, versionName, apk file in `releases/`, notes sr/en). Launcher: `data/Updater.kt` checks on resume (max every 6 h, manual in Opšte → Ažuriranje), Home dialog Ažuriraj/Kasnije (skipped version in `DeviceState.skippedUpdate`), download to cache, install via LocalAdb `dadb.install` (silent, Home restarts) else PackageInstaller session (`UpdateReceiver`). Remote: `RemoteUpdater`/`UpdateBanner` checks at start, system installer asks the user. **A release = bump versionCode in both build.gradle.kts, APKs in `releases/`, update `latest.json`, push** — installed apps then offer it. Test before pushing: serve a folder with latest.json + APK over HTTP and `setprop debug.maverick.update_base http://<pc>:<port>/` on the TV (cleared on reboot).
- `Strings` constructor is at the DEX/JVM limit of 255 argument registers (data class copy$default). New text groups go into their own class (`UpdateStrings` = `s.upd`, `SoundStrings` = `s.snd`); `DexLimitTest` fails before the app would die with VerifyError at start.
- Phone remote QR opens by itself ~10 s after the launcher starts (once per boot, `RemoteServer.autoQrDone`) when no phone is connected; it closes itself when a phone connects.
- Diagnostics (Opšte → Dijagnostika, `data/DebugLog.kt`, texts `s.dbg`): when on (`debug` prefs, survives restarts) writes `Android/data/<pkg>/files/logs/maverick.log` (rotates at 1.5 MB): device header, `DebugLog.log(tag, msg)` events (setup, LocalAdb commands, HomeButtonService, LauncherGuard, Updater, audio, remote, failed launches, toasts), own-process logcat W+ and crashes. View on phone = tiny HTTP server + `LogViewerDialog` QR (`DebugLog.viewer`), save to Download, delete. Add `DebugLog.log` at new failure points.
- Search results are grouped per title (`groupResults` in SearchScreen.kt: title + year + type; the YouTube search row never merges): OK opens the first source, chips on the right = other sources. The phone still gets one entry per source (`remote/RemoteResults.kt`).
- Weather location by public IP (`WeatherRepository`: ipwho.is, fallback ipapi.co, cached 24 h in `weather` prefs); no default city, the town is hidden when unknown.
- Baseline profile `app/src/main/baseline-prof.txt` = one rule per launcher class (R8 rewrites them; class wildcards don't survive R8). Regenerate with `tools/gen_baseline_profile.py` after a release build when classes change. `data/AotCompile.kt` (started in `MaverickApp`) runs `cmd package compile -m speed-profile` via LocalAdb 20 s after the first start of each installation (`aot` prefs): the test TV never ran the idle dexopt by itself (stayed `verify`).
- Unit tests (JVM, real `org.json` on the test classpath): `SettingsJsonTest` (settings/device JSON round trip + old/broken data; JSON lives in `SettingsJson`), `ProtocolTest` (QR `RemoteServer.connectUri`, `remoteResultsJson`), `ContentRowsTest`, `SearchGroupingTest`, `WeatherLocationTest`, `DexLimitTest`.
- Predictive back is on (`enableOnBackInvokedCallback`): Back reaches only `OnBackPressedDispatcher` callbacks (BackHandler), never key handlers — don't handle `Key.Back` in `onKeyEvent`.
- Avoid `rememberInfiniteTransition` on screens that can sit idle.
- `tools/stitch_screenshots.py` writes a picture only when its pixels changed, and copies the remote shots only when the :remote snapshot is newer.
- Flutter apps on Intel Gen7/8 GPUs (`ro.hardware.vulkan=intel_hasvk`, e.g. the NUC) get the `enable-impeller=false` extra when launched (`data/FlutterCompat.kt`); on Google TV ROMs with SetupWraith, LauncherX is `guarded` and never disabled (SetupWraith loops on Home without it).

## Test TV
- Device details (IP, stock launcher, backup file) are in `CLAUDE.local.md` (gitignored, private).
- State before Maverick: `tools/tv-backup/` (gitignored); restore with `tools/revert_tv.sh <tv-ip> [backup] [--uninstall]`.
- Don't change the TV's default launcher or disable anything unless the user asks; installing (`adb install -r`) is fine.

## Resource limits (important)
- User's PC has 14 GB RAM shared with other work. Gradle is capped in `gradle.properties`. Build with `--no-daemon`.
- Do NOT start the emulator (`MaverickTV` AVD exists) unless the user asks; it overloaded the machine.

## Notes
- User communicates in Serbian (latin); UI strings are in `res/values/strings.xml`.
