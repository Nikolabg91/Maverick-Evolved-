# mEvolved (phone remote, module `:remote`)

Phone app `com.maverick.evolved.remote` (code namespace still `com.maverick.remote`), copied on 2026-12-19 from the old "Maverick daljinski" (`../../Maverick launcher/remote`, never edited from here). It installs next to the old one. The user wants the LOOK of the old remote kept: calm near-black, bubbles, no colour accents.

- Build: `./gradlew :remote:assembleRelease --no-daemon`; previews `:remote:recordPaparazziDebug` (made-up titles only); in `releases/` it is `mEvolved-X.Y.Z.apk`, entry `remote` in `latest.json`. The user installs the APK on the phone.
- `Bubbles.kt`: one row TV / FILMOVI / SERIJE / TUBE. TV tap = `O tv` (TV app on the profile set in the launcher), hold = `O live` (TV uživo section). FILMOVI / SERIJE replace the row with `ServiceFilters.kt` (user's request): back, SVE and the 8 service logos in a 5x2 grid; codes must match `StreamingService`. `section` lives in `MainActivity`; `TvShelf.follow` moves it when the section changes on the TV, but never enters the filters by itself.
- `KeyboardScreen.kt`: search tabs Filmovi / Serije / Tube; query and tab live in `MainActivity`, so coming back from the links keeps them.
- `LinksScreen.kt`: mirror of the TV's link window (season, episode, addon, link). Opens by itself when the window opens on the TV, also when opened with the D-pad; Back closes both.
- Can be the phone's HOME app (direct boot, ALL prefs through `createDeviceProtectedStorageContext()`, otherwise it crashes at boot), connects only while in front, updates itself from this repo (`Updater.kt`).
- The user's dedicated phone: mEvolved holds the HOME role (no device owner / lock task), old `com.maverick.remote` is disabled with `pm disable-user`. Undo: `pm enable com.maverick.remote`, then give it the HOME role. The old `telefon-kiosk.sh` still targets the old package.
- After changes to startup code, reboot the phone and check `logcat -b crash`.

## Protocol (TV side `app/.../launcher/remote/`, TCP 8642, one line each)
- QR `maverick://connect?h=ip&p=port&k=token&n=tv&w=wifi`; `HELLO token name` → `OK name|wifi|vol|max|lang` + current `ST`, or `DENIED`.
- Phone → TV: `D/R/U/K keycode`, `T text`, `V 0..1000`, `P`, `S f|s|t query` (`m` = everything and `a` = music still work for the old remote), `SG`, `SO key`, `O tv|live|movies|series|tube|optimize`, `O movies|series <code|all>` (service; without it the TV keeps the last one), `LS season`, `LE episodeId`, `LA addon`, `LP addon link` (play), `LX` (close). Addon and link are indexes from `ST`.
- TV → phone: `P`, `L sr|en`, `M section service` (selected on the TV, e.g. `movies nfx`; also after `OK`), `RS {q,m,busy,items[k,t,s,b,i,l]}` (`l` = opens the link window), `ST {open,t,s,i,series,seasons,season,eps[k,n,t],ep,addons[k,n],addon,links[t,q,z,p],busy,err}`.
- Never send addon addresses to the phone: they can contain the user's private key (tested in `ProtocolTest`).
- Without a phone, test with a small TCP client that sends these lines.
