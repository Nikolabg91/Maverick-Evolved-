package com.maverick.launcher.ui

import androidx.compose.ui.graphics.Color
import com.maverick.launcher.ui.theme.Accents

/** Ekrani launchera. Naslovi su u [com.maverick.launcher.ui.i18n.Strings.title]. Back vodi na [parent]. */
enum class Screen(val accent: Color, val parent: Screen?) {
    /** Pocetni ekran: TV uzivo / Filmovi / Serije / Tube. */
    MEDIA(Accents.Media, null),
    MUSIC(Accents.Music, MEDIA),
    SETTINGS(Accents.Settings, MEDIA),
    SET_GENERAL(Accents.Settings, SETTINGS),
    SET_PROFILE(Accents.Settings, SETTINGS),
    SET_APPEARANCE(Accents.Settings, SETTINGS),
    SET_APPS(Accents.Settings, SETTINGS),
    SET_LANGUAGE(Accents.Settings, SETTINGS),
    APPS(Accents.Apps, MEDIA),
    SEARCH(Accents.Media, MEDIA),
    ;

    /** Kljuc za deljenu tranziciju mehur -> krug u gornjem levom uglu. */
    val sharedKey: String get() = "section-$name"

    /** Podesavanja: traka tu ne postoji (ni prikaz ni fokus). */
    val isSettings: Boolean get() = this == SETTINGS || parent == SETTINGS

    /** Traka (dock) postoji samo na pocetnom ekranu; na ostalim ekranima je nema (ni prikaz ni fokus). */
    val noDock: Boolean get() = this != MEDIA
}
