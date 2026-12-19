# Maverick Evolved

*Created and maintained by [Nikolabg91](https://github.com/Nikolabg91).*

An Android TV launcher without a home screen: it opens straight on content. Live channels, films, series and videos are picked in the launcher and start playing without walking through the menus of other apps.

Based on [Maverick System](https://github.com/Nikolabg91/Maverick-System). Kotlin and Jetpack Compose for TV. Interface in Serbian (Latin) and English.

**Status: 1.0.0-alpha6.** Early test version.

![Films](screenshots/03_filmovi.png)

## What it does

| | |
|---|---|
| **Live TV** | What is on now, recently watched, channels with logos, live sport, films on TV. OK opens that channel in the TV app. |
| **Films / Series** | Catalogue with a second bar per service: Netflix, Prime Video, Apple TV, Paramount+, Hulu, HBO Max, Disney+, Peacock. OK opens a glass window with your Stremio add-ons that have links for that title, then the links. |
| **Tube** | YouTube videos with channel, views, likes, date, length and description, played in SmartTube or another YouTube app you choose. |
| **Search** | Choose Films, Series or Tube first; only that is searched. |
| **Dock** | On the left edge: press Left from the first card, or Home / Menu. The screen moves aside for it. |
| **Settings** | The gear left of the clock. Only options that exist on your TV are listed. |
| **Themes** | Bubbles (with a choice of background colours) and Neon. |

Hold OK on a card to add a title to My list or a channel to favourites.

| | |
|---|---|
| ![Channels](screenshots/02_tv_kanali.png) | ![Links](screenshots/07_linkovi_film.png) |
| ![Search](screenshots/12_pretraga.png) | ![Dock](screenshots/10_dock_levo.png) |
| ![Settings](screenshots/09e_podesavanja_sat.png) | ![Neon theme](screenshots/11b_tema_neon.png) |

Titles, people and pictures in the screenshots are made up.

## Install

1. Download the APK from [`releases/`](releases/) (Android 8.0+).
2. Turn on network debugging (ADB) on the TV: Settings → Developer options.
3. Install it and, when the TV asks, allow debugging for Maverick ("Always allow").

ADB is used only by the TV talking to itself (127.0.0.1).

Then open **Settings → General → Launcher** and press **Set up**: Maverick becomes the home screen, guards the Home button (accessibility service) and turns the stock launcher off. Nothing is deleted, and the same page brings the previous launcher back.

![Launcher settings](screenshots/09b_podesavanja_launcher.png)

## Phone remote: mEvolved

An Android phone on the same Wi-Fi becomes the remote. Install `mEvolved` from [`releases/`](releases/), open it and scan the code from the TV (Settings → Remote).

Buttons for TV, Films, Series and Tube, a touchpad, volume and playback, and a search where season, add-on and link are picked on the phone. **Films** and **Series** show a filter per service (Netflix, Prime Video and the others). **TV** opens the TV app on the profile chosen in the launcher; hold it for the Live TV section.

| | |
|---|---|
| ![mEvolved](screenshots/36_mevolved.png) | ![Links on the phone](screenshots/37_mevolved_links.png) |

## Stremio account

There is no sign-in. Maverick uses the account already signed in to the Stremio app on the same TV and reads **only the add-on list** from it. The account key and e-mail are not stored or sent anywhere. Maverick brings no add-ons of its own.

Reading another app's data needs **root ADB**, which Android-x86 TV boxes usually have and ordinary TVs don't. Where it can't be read, the window offers to open the title in Stremio instead.

## TV app profile

EON asks for a profile on a fresh start and forgets the requested channel. In **Settings → Content → Live TV**:

1. **Load profiles** reads the profile names from the app.
2. Pick one under **Profile in the TV app**.

From then on Maverick enters with that profile behind a cover picture and goes to the channel. With no profile chosen, the app shows its own picker, and the channel opens after you choose.

Direct channel opening and profiles are made for EON. Other TV apps work if they publish their channels to Android TV.

## Data sources

| Source | Used for |
|---|---|
| Cinemeta (Stremio) | Films and series, cast, ratings |
| epgshare01 | TV guide for Serbia |
| YouTube | Search and related videos |
| TVmaze, Wikidata | Which service a title belongs to |
| ipwho.is / ipapi.co, Open-Meteo | Weather |

No API keys and no analytics.

## Build

JDK 21 and Android SDK 35.

```bash
./gradlew assembleRelease
```

`-PtestInstall` builds an APK that can't become the home app, for testing next to another launcher. Screenshots are made without a device: `./gradlew :app:recordPaparazziDebug && python3 tools/stitch_screenshots.py`.

## Credits and license

Released under the [MIT License](LICENSE); see [NOTICE](NOTICE) for attribution. Service and channel logos belong to their owners and are used only to identify them. This project is not affiliated with Stremio, EON, YouTube or any of the services shown.
