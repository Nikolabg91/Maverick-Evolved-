package com.maverick.launcher.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.maverick.launcher.ui.LauncherActions
import com.maverick.launcher.ui.LauncherUiState
import com.maverick.launcher.ui.Screen
import com.maverick.launcher.ui.components.GlassBubble
import com.maverick.launcher.ui.components.LiveClock
import com.maverick.launcher.ui.components.SectionHeader
import com.maverick.launcher.ui.components.sharedSection
import com.maverick.launcher.ui.i18n.LocalStrings
import com.maverick.launcher.ui.screens.RestoreFocus
import com.maverick.launcher.ui.theme.Accents

/** PODESAVANJA: mehuri razlicitih velicina (kao u mockup-u). Svaki otvara svoju stranicu. */
@Composable
fun SettingsScreen(state: LauncherUiState, actions: LauncherActions, focusEnabled: Boolean, onRemoteQr: () -> Unit = {}) {
    val s = LocalStrings.current
    // Fokus se vraca na mehur iz kog se izaslo (FocusMemory), ne na prvi.
    val reqs = remember { HashMap<String, FocusRequester>() }
    fun req(key: String) = reqs.getOrPut(key) { FocusRequester() }
    RestoreFocus(req(com.maverick.launcher.ui.screens.FocusMemory[Screen.SETTINGS.name] ?: Screen.SET_GENERAL.name), focusEnabled)

    Column(Modifier.fillMaxSize()) {
        SectionHeader(
            screen = Screen.SETTINGS,
            trailing = { LiveClock() },
        )
        Box(Modifier.fillMaxSize().padding(bottom = 78.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(22.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(30.dp), verticalAlignment = Alignment.CenterVertically) {
                    Tile(Screen.SET_GENERAL, req(Screen.SET_GENERAL.name), Icons.Filled.Tune, s.general, s.setGeneralDesc, 300.dp, 180.dp, 41, focusEnabled, actions)
                    Tile(Screen.SET_APPEARANCE, req(Screen.SET_APPEARANCE.name), Icons.Filled.Palette, s.appearance, s.setAppearanceDesc, 250.dp, 170.dp, 47, focusEnabled, actions)
                    Tile(Screen.SET_APPS, req(Screen.SET_APPS.name), Icons.Filled.VideoLibrary, s.appSources, s.setAppsDesc, 260.dp, 175.dp, 59, focusEnabled, actions)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(30.dp), verticalAlignment = Alignment.CenterVertically) {
                    Tile(
                        Screen.SET_PROFILE, req(Screen.SET_PROFILE.name), Icons.Filled.Person, s.profile,
                        state.activeProfile?.name ?: s.setProfileDesc, 270.dp, 112.dp, 61, focusEnabled, actions, horizontal = true,
                    )
                    // QR za telefon je uvek ovde, i kad je dugme u docku iskljuceno.
                    GlassBubble(
                        onClick = onRemoteQr,
                        modifier = Modifier.focusRequester(req("remote")).remember("remote").size(290.dp, 112.dp),
                        tint = Accents.Settings,
                        seed = 67,
                        focusEnabled = focusEnabled,
                    ) { TileLabel(Icons.Filled.QrCode2, s.remoteButton, s.evo.remoteDesc, horizontal = true) }
                    // Android podesavanja: otvara sistemska podesavanja.
                    GlassBubble(
                        onClick = actions.openSystemSettings,
                        modifier = Modifier.focusRequester(req("android")).remember("android").size(250.dp, 112.dp),
                        tint = Accents.Music,
                        seed = 71,
                        focusEnabled = focusEnabled,
                    ) { TileLabel(Icons.Filled.Android, s.setAndroid, s.setAndroidDesc, horizontal = true) }
                }
            }
        }
    }
}

/** Zapamti koji mehur podesavanja je imao fokus. */
private fun Modifier.remember(key: String) = onFocusChanged { if (it.isFocused) com.maverick.launcher.ui.screens.FocusMemory[Screen.SETTINGS.name] = key }

@Composable
private fun Tile(
    screen: Screen,
    req: FocusRequester,
    icon: ImageVector,
    title: String,
    subtitle: String,
    width: Dp,
    height: Dp,
    seed: Int,
    focusEnabled: Boolean,
    actions: LauncherActions,
    modifier: Modifier = Modifier,
    horizontal: Boolean = false,
) {
    GlassBubble(
        onClick = { actions.openScreen(screen) },
        tint = Accents.Settings,
        seed = seed,
        focusEnabled = focusEnabled,
        modifier = Modifier.sharedSection(screen.sharedKey).size(width, height).focusRequester(req).remember(screen.name).then(modifier),
    ) { TileLabel(icon, title, subtitle, horizontal) }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.TileLabel(icon: ImageVector, title: String, subtitle: String, horizontal: Boolean) {
    if (horizontal) {
        Row(Modifier.align(Alignment.Center).padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(34.dp))
            Spacer(Modifier.width(14.dp))
            Column {
                com.maverick.launcher.ui.components.FitText(title.uppercase(), androidx.compose.ui.text.TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp, letterSpacing = 1.sp), color = Color.White)
                Text(subtitle, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 1)
            }
        }
    } else {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(44.dp))
            Spacer(Modifier.height(10.dp))
            com.maverick.launcher.ui.components.FitText(title.uppercase(), androidx.compose.ui.text.TextStyle(fontWeight = FontWeight.Bold, fontSize = 18.sp, letterSpacing = 1.sp), color = Color.White, modifier = Modifier.padding(horizontal = 20.dp))
            Text(subtitle, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 1)
        }
    }
}
