package com.maverick.launcher.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.maverick.launcher.ui.Screen
import com.maverick.launcher.ui.components.LiveClock
import com.maverick.launcher.ui.components.LocalHeaderBackground
import com.maverick.launcher.ui.components.SectionHeader
import com.maverick.launcher.ui.components.topFade
import com.maverick.launcher.ui.screens.RestoreFocus
import com.maverick.launcher.ui.theme.Accents

/** Kategorija na levoj strani stranice podesavanja; [content] su njene opcije desno. */
class SettingsSection(
    val key: String,
    val title: String,
    val summary: String?,
    val icon: ImageVector,
    val content: LazyListScope.() -> Unit,
)

/** Back samo kad postoji dispatcher (u Paparazzi pregledu ga nema). */
@Composable
fun SafeBackHandler(enabled: Boolean, onBack: () -> Unit) {
    if (LocalOnBackPressedDispatcherOwner.current != null) BackHandler(enabled = enabled, onBack = onBack)
}

/** Screenshot tests: which category a settings page opens on (by [SettingsSection.key]). */
val LocalPreviewSection = androidx.compose.runtime.staticCompositionLocalOf<String?> { null }

/**
 * Two-column settings page: categories on the left (focus shows their options on the right),
 * OK / Right moves focus to the options, Back / Left returns to the categories.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun SettingsSplitPage(
    screen: Screen,
    focusEnabled: Boolean,
    sections: List<SettingsSection>,
    banner: (@Composable () -> Unit)? = null,
) {
    if (sections.isEmpty()) return
    val previewKey = LocalPreviewSection.current
    // Povratak na stranicu: ista kategorija kao kad se izaslo (FocusMemory), ne prva.
    var selected by remember(screen) {
        val key = previewKey ?: com.maverick.launcher.ui.screens.FocusMemory[screen.name]
        mutableIntStateOf(sections.indexOfFirst { it.key == key }.coerceAtLeast(0))
    }
    if (selected > sections.lastIndex) selected = 0
    val leftReqs = remember(sections.size) { List(sections.size) { FocusRequester() } }
    var rightHasFocus by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    RestoreFocus(leftReqs[selected], focusEnabled)
    SafeBackHandler(rightHasFocus) { runCatching { leftReqs[selected].requestFocus() } }

    Column(Modifier.fillMaxSize()) {
        SectionHeader(screen = screen, trailing = { LiveClock() })
        Row(Modifier.fillMaxSize().padding(start = 48.dp, end = 48.dp, top = 18.dp)) {
            LazyColumn(
                modifier = Modifier
                    .width(290.dp)
                    .fillMaxHeight()
                    .focusProperties { enter = { leftReqs[selected] } },
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 120.dp),
            ) {
                itemsIndexed(sections, key = { _, s -> s.key }) { i, sec ->
                    CategoryRow(
                        section = sec,
                        selected = i == selected,
                        focusEnabled = focusEnabled,
                        modifier = Modifier.focusRequester(leftReqs[i]),
                        onFocused = { selected = i; com.maverick.launcher.ui.screens.FocusMemory[screen.name] = sec.key },
                        onOpen = {
                            selected = i
                            focusManager.moveFocus(FocusDirection.Right)
                        },
                    )
                }
            }
            Spacer(Modifier.width(26.dp))
            Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 8.dp).background(Color.White.copy(alpha = 0.10f)))
            Spacer(Modifier.width(26.dp))
            // Poruka stoji iznad liste (ne kao stavka): inace pomeri redove i fokus pobegne iz liste.
            Column(Modifier.weight(1f).fillMaxHeight()) {
            banner?.invoke()
            key(sections[selected].key) {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .onFocusChanged { rightHasFocus = it.hasFocus }
                        .topFade(LocalHeaderBackground.current, 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(start = 4.dp, end = 8.dp, top = 6.dp, bottom = 140.dp),
                ) {
                    item {
                        Column(Modifier.padding(bottom = 6.dp)) {
                            Text(sections[selected].title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            sections[selected].summary?.let {
                                Text(it, color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp, lineHeight = 17.sp)
                            }
                        }
                    }
                    sections[selected].content(this)
                }
            }
            }
        }
    }
}

/** Kategorija levo: ikonica + naziv + trenutna vrednost; izabrana je naglasena, strelica pokazuje da vodi desno. */
@Composable
private fun CategoryRow(
    section: SettingsSection,
    selected: Boolean,
    focusEnabled: Boolean,
    modifier: Modifier,
    onFocused: () -> Unit,
    onOpen: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val on = focused || (LocalInspectionMode.current && selected)
    GlassRowBase(focused = on, selected = selected, focusEnabled = focusEnabled, onClick = onOpen, modifier = modifier.onFocusChanged {
        if (it.isFocused) onFocused()
        focused = it.isFocused
    }) {
        Icon(section.icon, null, tint = if (selected) Accents.Settings else Color.White.copy(alpha = 0.8f), modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(section.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            section.summary?.let {
                Text(it, color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Color.White.copy(alpha = if (selected) 0.9f else 0.35f), modifier = Modifier.size(20.dp))
    }
}

/** Zajednicka staklena linija (fokus: svetlija + okvir, izabrano: boja podesavanja). */
@Composable
fun GlassRowBase(
    focused: Boolean,
    focusEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    accent: Color = Accents.Settings,
    content: @Composable RowScope.() -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .focusProperties { canFocus = focusEnabled }
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .background(
                when {
                    focused -> Color.White.copy(alpha = 0.16f)
                    selected -> accent.copy(alpha = 0.14f)
                    else -> Color.White.copy(alpha = 0.045f)
                },
                shape,
            )
            .border(
                if (focused) 2.dp else 1.dp,
                when {
                    focused -> Color.White.copy(alpha = 0.8f)
                    selected -> accent.copy(alpha = 0.55f)
                    else -> Color.White.copy(alpha = 0.10f)
                },
                shape,
            )
            .padding(horizontal = 18.dp, vertical = 10.dp),
        content = content,
    )
}

@Composable
private fun RowTexts(title: String, desc: String?, modifier: Modifier) {
    Column(modifier) {
        Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        if (desc != null) Text(desc, color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp, lineHeight = 15.sp)
    }
}

@Composable
private fun rememberFocus(): Pair<Boolean, Modifier> {
    var focused by remember { mutableStateOf(false) }
    return focused to Modifier.onFocusChanged { focused = it.isFocused }
}

/** Red koji radi jednu stvar: OK bilo gde na redu. Desno stanje ([ok]: zeleno / crveno / bez tacke). */
@Composable
fun StepRow(title: String, desc: String?, action: String, focusEnabled: Boolean, modifier: Modifier = Modifier, ok: Boolean? = null, onClick: () -> Unit) {
    val (focused, fm) = rememberFocus()
    GlassRowBase(focused, focusEnabled, onClick, modifier.then(fm)) {
        RowTexts(title, desc, Modifier.weight(1f))
        if (ok != null) Box(Modifier.size(9.dp).background(if (ok) Color(0xFF4CD07D) else Color(0xFFFF6B5A), CircleShape))
        Text(action, color = Color.White.copy(alpha = if (focused) 1f else 0.75f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Prekidac: ceo red je dugme, OK menja Ukljuceno/Iskljuceno. */
@Composable
fun SwitchRow(title: String, desc: String?, checked: Boolean, focusEnabled: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    val (focused, fm) = rememberFocus()
    GlassRowBase(focused, focusEnabled, { onChange(!checked) }, modifier.then(fm)) {
        RowTexts(title, desc, Modifier.weight(1f))
        val knob by animateFloatAsState(if (checked) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 500f), label = "knob")
        Box(
            Modifier
                .size(46.dp, 26.dp)
                .background(if (checked) Accents.Settings.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.15f), CircleShape)
                .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape)
                .padding(3.dp),
        ) {
            // offset (ne padding): opruga sme kratko da predje ispod 0 bez pada aplikacije.
            Box(Modifier.offset(x = (20 * knob).dp).size(20.dp).background(Color.White, CircleShape))
        }
    }
}

/** Stavka sa kvacicom (visestruki izbor) ili radio (jedan izbor). [leading] = npr. ikonica aplikacije. */
@Composable
fun CheckRow(
    title: String,
    checked: Boolean,
    focusEnabled: Boolean,
    modifier: Modifier = Modifier,
    desc: String? = null,
    radio: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val (focused, fm) = rememberFocus()
    GlassRowBase(focused, focusEnabled, onClick, modifier.then(fm), selected = checked && radio) {
        leading?.invoke()
        RowTexts(title, desc, Modifier.weight(1f))
        Box(
            Modifier
                .size(24.dp)
                .background(if (checked) Accents.Settings else Color.Transparent, if (radio) CircleShape else RoundedCornerShape(7.dp))
                .border(1.5.dp, if (checked) Accents.Settings else Color.White.copy(alpha = 0.45f), if (radio) CircleShape else RoundedCornerShape(7.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) Icon(Icons.Filled.Check, null, tint = Color.Black.copy(alpha = 0.8f), modifier = Modifier.size(16.dp))
        }
    }
}

/**
 * Padajuci izbor: red pokazuje trenutnu vrednost; OK ga otvara i ispod se pojave opcije (gore/dole),
 * izbor ga zatvara i vraca fokus na red.
 */
@Composable
fun DropdownRow(
    title: String,
    desc: String?,
    options: List<String>,
    selectedIndex: Int,
    focusEnabled: Boolean,
    modifier: Modifier = Modifier,
    leading: (@Composable (Int) -> Unit)? = null,
    onSelect: (Int) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val header = remember { FocusRequester() }
    val optionReqs = remember(options.size) { List(options.size) { FocusRequester() } }
    LaunchedEffect(open) {
        withFrameNanos { }
        runCatching { if (open) optionReqs[selectedIndex.coerceIn(options.indices)].requestFocus() }
    }
    SafeBackHandler(open) { open = false; runCatching { header.requestFocus() } }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val (focused, fm) = rememberFocus()
        GlassRowBase(focused, focusEnabled, { open = !open }, modifier.focusRequester(header).then(fm), selected = open) {
            RowTexts(title, desc, Modifier.weight(1f))
            if (leading != null && selectedIndex in options.indices) leading(selectedIndex)
            Text(options.getOrElse(selectedIndex) { "" }, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Icon(if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.UnfoldMore, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(20.dp))
        }
        if (open) {
            Column(Modifier.padding(start = 26.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                options.forEachIndexed { i, label ->
                    CheckRow(
                        title = label,
                        checked = i == selectedIndex,
                        focusEnabled = focusEnabled,
                        radio = true,
                        leading = leading?.let { l -> { l(i) } },
                        modifier = Modifier.focusRequester(optionReqs[i]),
                    ) {
                        onSelect(i)
                        open = false
                        runCatching { header.requestFocus() }
                    }
                }
            }
        }
    }
}

/** Red sa naslovom levo i dugmicima desno (akcije: Proveri, Promeni PIN...). */
@Composable
fun ActionRow(title: String, desc: String?, content: @Composable () -> Unit) {
    OptionRow(title, desc, labelWidth = 230.dp, content = content)
}

/**
 * Red za premestanje (gore/dole): OK "uzme" stavku, strelice gore/dole je pomeraju, OK ili Back je spusta.
 */
@Composable
fun ReorderRow(
    position: Int,
    title: String,
    moving: Boolean,
    focusEnabled: Boolean,
    requester: FocusRequester,
    leading: (@Composable () -> Unit)?,
    hint: String,
    onPick: () -> Unit,
    onMove: (Int) -> Unit,
    onDrop: () -> Unit,
) {
    val (focused, fm) = rememberFocus()
    SafeBackHandler(moving) { onDrop() }
    GlassRowBase(
        focused = focused,
        focusEnabled = focusEnabled,
        onClick = { if (moving) onDrop() else onPick() },
        selected = moving,
        modifier = Modifier
            .focusRequester(requester)
            .then(fm)
            .onPreviewKeyEvent { e ->
                if (!moving || e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.DirectionUp -> { onMove(-1); true }
                    Key.DirectionDown -> { onMove(1); true }
                    Key.DirectionLeft, Key.DirectionRight -> true
                    else -> false
                }
            },
    ) {
        Text("$position", color = Color.White.copy(alpha = 0.5f), fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(18.dp))
        leading?.invoke()
        Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (moving) {
            Icon(Icons.Filled.KeyboardArrowUp, null, tint = Color.White, modifier = Modifier.size(20.dp))
            Icon(Icons.Filled.KeyboardArrowDown, null, tint = Color.White, modifier = Modifier.size(20.dp))
        } else if (focused) {
            Text(hint, color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
        }
    }
}
