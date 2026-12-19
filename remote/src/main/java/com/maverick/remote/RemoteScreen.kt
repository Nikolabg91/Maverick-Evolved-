package com.maverick.remote

import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardHide
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

private val White = Color.White
internal fun label(size: Float, weight: FontWeight = FontWeight.Medium, alpha: Float = 1f, spacing: Float = 0.6f) =
    TextStyle(color = White.copy(alpha = alpha), fontSize = size.sp, fontWeight = weight, letterSpacing = spacing.sp)

@Composable
fun Glyph(icon: ImageVector, size: Dp, alpha: Float = 1f, modifier: Modifier = Modifier) {
    Image(rememberVectorPainter(icon), null, colorFilter = ColorFilter.tint(White.copy(alpha = alpha)), modifier = modifier.size(size))
}

/** Dizajn je za 380x780 dp; na drugim ekranima se ceo daljinski proporcionalno skalira. */
private const val DESIGN_W = 380f
private const val DESIGN_H = 780f

/** Sirina desne kolone (jacina + play/pause). */
private val SIDE = 64.dp

/**
 * Raspored u dve kolone: levo navigacija (D-pad, Nazad, Pocetna), desno medij (jacina, play/pause).
 * Gore sekcije launchera, dole pretraga.
 */
@Composable
fun RemoteScreen(
    tv: Tv,
    link: Link,
    volume: Float,
    lang: String,
    send: (String) -> Unit,
    onSearch: () -> Unit,
    onDisconnect: () -> Unit,
    onRescan: () -> Unit,
    /** Sekcija izabrana na telefonu; Filmovi i Serije umesto mehurica sekcija prikazuju filtere servisa. Pocetna je brise. */
    section: String? = null,
    onSection: (String?) -> Unit = {},
    /** Servis izabran na TV-u i izbor novog. */
    service: String = "all",
    onService: (String) -> Unit = {},
) {
    val s = RStrings.of(lang)
    val filters = section in TvShelf.FILTERED
    if (filters && !LocalInspectionMode.current) BackHandler { onSection(null) }
    var typing by rememberSaveable { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val scale = minOf(maxWidth.value / DESIGN_W, maxHeight.value / DESIGN_H)
        Box(
            Modifier
                .requiredSize(DESIGN_W.dp, DESIGN_H.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale },
        ) {
            Column(Modifier.fillMaxSize().padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 20.dp)) {
                Header(tv, link, s, send, onDisconnect, onRescan)
                Spacer(Modifier.height(10.dp))
                AnimatedContent(
                    if (filters) section else null,
                    transitionSpec = { (fadeIn(tween(200)) + scaleIn(spring(dampingRatio = 0.7f, stiffness = 320f), initialScale = 0.94f)) togetherWith fadeOut(tween(120)) },
                    label = "sections",
                ) { shown ->
                    if (shown == null) SectionBubbles(s, section, onSection, send)
                    else ServiceFilters(s, if (shown == "movies") s.movies else s.series, service, onService) { onSection(null) }
                }
                Spacer(Modifier.height(14.dp))
                // Navigacija i jacina od mehurica sekcija sve do reda medija.
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            IconKey(Icons.AutoMirrored.Rounded.ArrowBack, KeyEvent.KEYCODE_BACK, send, Modifier.weight(1f)) { if (!filters) onSection(null) }
                            IconKey(Icons.Rounded.Home, KeyEvent.KEYCODE_HOME, send, Modifier.weight(1f)) { onSection(null) }
                        }
                        // D-pad: najveci krug koji staje u preostali prostor, centriran.
                        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            DPad(send, Modifier.size(minOf(maxWidth, maxHeight - 12.dp)))
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    VolumeSlider(volume, send, Modifier.width(48.dp).fillMaxHeight())
                }
                Spacer(Modifier.height(14.dp))
                MediaKeys(send)
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    RemoteKey(RoundedCornerShape(50), onDown = {}, onUp = onSearch, modifier = Modifier.weight(1f).height(SIDE)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Glyph(Icons.Rounded.Search, 21.dp, 0.9f)
                            Spacer(Modifier.width(10.dp))
                            BasicText(s.search, style = label(13.5f, alpha = 0.9f, spacing = 1.8f))
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    RemoteKey(CircleShape, onDown = {}, onUp = { typing = true }, modifier = Modifier.size(SIDE)) {
                        Glyph(Icons.Rounded.Keyboard, 26.dp, 0.92f)
                    }
                }
            }
        }
        if (typing) TypeBar(s, send, { typing = false }, Modifier.align(Alignment.BottomCenter))
    }
}

/** Prethodna / Play-Pauza / Sledeca: tri mehura-pilule u jednom redu iznad pretrage. */
@Composable
private fun MediaKeys(send: (String) -> Unit) {
    var playing by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().height(58.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        IconKey(Icons.Rounded.SkipPrevious, KeyEvent.KEYCODE_MEDIA_PREVIOUS, send, Modifier.weight(1f))
        RemoteKey(
            RoundedCornerShape(50), onDown = {},
            onUp = {
                playing = !playing
                send("K ${if (playing) KeyEvent.KEYCODE_MEDIA_PLAY else KeyEvent.KEYCODE_MEDIA_PAUSE}")
            },
            modifier = Modifier.weight(1f).height(58.dp), bubble = true,
        ) {
            Glyph(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 28.dp, 0.92f)
        }
        IconKey(Icons.Rounded.SkipNext, KeyEvent.KEYCODE_MEDIA_NEXT, send, Modifier.weight(1f))
    }
}

/**
 * Kucanje na TV-u: polje iznad tastature telefona. Novi znakovi idu kao `T`, brisanje kao DEL,
 * Enter na tastaturi = ENTER na TV-u (polje se isprazni). Radi u bilo kom polju koje je fokusirano na TV-u.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TypeBar(s: RStrings, send: (String) -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val inspection = LocalInspectionMode.current
    fun close() { keyboard?.hide(); onClose() }
    BackHandler { close() }
    LaunchedEffect(Unit) { if (!inspection) { focus.requestFocus(); keyboard?.show() } }
    // Back dok je tastatura otvorena prvo skloni tastaturu (to Back nikad ne stigne do nas):
    // cim tastatura nestane, zatvori i polje i vrati daljinski.
    val imeOpen = WindowInsets.isImeVisible
    var imeWasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(imeOpen) {
        if (imeOpen) imeWasOpen = true
        else if (imeWasOpen) onClose()
    }
    Row(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xF00E0F11), Color(0xFF0E0F11))))
            .imePadding()
            .padding(start = 18.dp, end = 18.dp, top = 28.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RemoteKey(CircleShape, onDown = {}, onUp = { close() }, modifier = Modifier.size(50.dp)) {
            Glyph(Icons.Rounded.KeyboardHide, 22.dp, 0.9f)
        }
        Spacer(Modifier.width(12.dp))
        Box(
            Modifier.weight(1f).height(54.dp).glass(RoundedCornerShape(27.dp)).padding(horizontal = 20.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (text.isEmpty()) BasicText(s.typeHint, style = TextStyle(White.copy(alpha = 0.34f), 17.sp))
            BasicTextField(
                value = text,
                onValueChange = { new ->
                    val v = new.replace('\n', ' ')
                    val common = text.commonPrefixWith(v).length
                    repeat(text.length - common) { send("K ${KeyEvent.KEYCODE_DEL}") }
                    if (v.length > common) send("T " + v.substring(common))
                    text = v
                },
                singleLine = true,
                textStyle = TextStyle(White, 17.sp, FontWeight.Medium),
                cursorBrush = SolidColor(White),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send("K ${KeyEvent.KEYCODE_ENTER}"); text = "" }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
    }
}

@Composable
private fun Header(tv: Tv, link: Link, s: RStrings, send: (String) -> Unit, onDisconnect: () -> Unit, onRescan: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val dot by animateFloatAsState(
        when (link) { Link.CONNECTED -> 0.9f; Link.CONNECTING -> 0.45f; else -> 0.18f },
        tween(400), label = "dot",
    )
    Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
        // Tacka stanja veze: puna = povezano, prigusena = povezivanje.
        Box(Modifier.size(6.dp).background(White.copy(alpha = dot), CircleShape))
        Spacer(Modifier.width(12.dp))
        BasicText(
            if (link == Link.DENIED) s.rescanNeeded else tv.name,
            style = label(16f, FontWeight.SemiBold, alpha = 0.92f, spacing = 0.2f),
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        // Optimizacija TV-a (kao u docku): oslobadja memoriju, poruka se vidi na TV-u.
        RemoteKey(CircleShape, onDown = {}, onUp = { send("O optimize") }, modifier = Modifier.size(40.dp), strength = 0.8f) {
            Glyph(Icons.Rounded.CleaningServices, 19.dp, 0.75f)
        }
        Spacer(Modifier.width(6.dp))
        Box(
            Modifier.size(44.dp).clickable(remember { MutableInteractionSource() }, indication = null) { menu = true },
            contentAlignment = Alignment.Center,
        ) {
            Glyph(Icons.Rounded.MoreVert, 22.dp, 0.7f)
            if (menu) {
                Popup(alignment = Alignment.TopEnd, offset = IntOffset(0, 120), onDismissRequest = { menu = false }, properties = PopupProperties(focusable = true)) {
                    var shown by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) { shown = true }
                    androidx.compose.animation.AnimatedVisibility(
                        shown,
                        enter = fadeIn(tween(140)) + scaleIn(spring(dampingRatio = 0.8f, stiffness = 900f), initialScale = 0.94f, transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0f)),
                        exit = fadeOut(tween(100)) + scaleOut(targetScale = 0.94f),
                    ) {
                        Column(
                            Modifier
                                .width(220.dp)
                                .background(Color(0xF71C1E21), RoundedCornerShape(16.dp))
                                .glass(RoundedCornerShape(16.dp), strength = 0.8f)
                                .padding(vertical = 6.dp),
                        ) {
                            MenuItem(s.rescan) { menu = false; onRescan() }
                            MenuItem(s.disconnect) { menu = false; onDisconnect() }
                            MenuItem(s.updateCheck) { menu = false; RemoteUpdater.request(manual = true) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuItem(text: String, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 15.dp)) {
        BasicText(text, style = label(15f, alpha = 0.92f, spacing = 0.2f))
    }
}

/** Nazad / Pocetna: izduzeni mehur (pilula, ne krug) koji se pri pustanju zatrese. */
@Composable
private fun IconKey(icon: ImageVector, code: Int, send: (String) -> Unit, modifier: Modifier, onUp: () -> Unit = {}) {
    RemoteKey(RoundedCornerShape(50), onDown = { send("D $code") }, onUp = { send("U $code"); onUp() }, modifier = modifier.height(56.dp), bubble = true) {
        Glyph(icon, 24.dp, 0.9f)
    }
}

/**
 * D-pad kao touchpad: jedan veliki prazan mehur. Prevlacenje = jedan pomeraj u tom smeru
 * (zadrzan prst posle prevlacenja ponavlja), dodir = OK, drzanje u mestu = dugi OK.
 * Dok prst vuce mehur se naginje za njim; posle prevlacenja se zatrese duz te ose, a svetla
 * strelica odleti u smeru pomeraja. Dodir zatrese ceo mehur i pusti talas iz tacke dodira.
 */
@Composable
private fun DPad(send: (String) -> Unit, modifier: Modifier) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val sendNow by rememberUpdatedState(send)
    val leanX = remember { Animatable(0f) }
    val leanY = remember { Animatable(0f) }
    val jelly = remember { Animatable(0f) }
    val pulse = remember { Animatable(0f) }
    val arrow = remember { Animatable(1f) }
    val ring = remember { Animatable(1f) }
    var arrowDir by remember { mutableStateOf(Offset.Zero) }
    var ringAt by remember { mutableStateOf(Offset.Zero) }

    fun dirOf(d: Offset) = if (abs(d.x) > abs(d.y)) Offset(if (d.x > 0) 1f else -1f, 0f) else Offset(0f, if (d.y > 0) 1f else -1f)
    fun codeOf(u: Offset) = when {
        u.x > 0 -> KeyEvent.KEYCODE_DPAD_RIGHT
        u.x < 0 -> KeyEvent.KEYCODE_DPAD_LEFT
        u.y > 0 -> KeyEvent.KEYCODE_DPAD_DOWN
        else -> KeyEvent.KEYCODE_DPAD_UP
    }
    fun swiped(u: Offset, kick: Float) {
        arrowDir = u
        scope.launch { arrow.snapTo(0f); arrow.animateTo(1f, tween(460, easing = FastOutSlowInEasing)) }
        scope.launch { jelly.wobble(if (u.x != 0f) 0.07f else -0.07f) }
        scope.launch {
            leanX.animateTo(u.x * kick, tween(90)); leanX.animateTo(0f, spring(dampingRatio = 0.28f, stiffness = 260f))
        }
        scope.launch {
            leanY.animateTo(u.y * kick, tween(90)); leanY.animateTo(0f, spring(dampingRatio = 0.28f, stiffness = 260f))
        }
    }
    fun tapped(at: Offset) {
        ringAt = at
        scope.launch { ring.snapTo(0f); ring.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) }
        scope.launch { pulse.snapTo(-0.07f); pulse.animateTo(0f, spring(dampingRatio = 0.25f, stiffness = 280f)) }
        scope.launch { jelly.wobble(0.03f) }
    }

    Box(
        modifier
            .pointerInput(Unit) {
                val slop = 26.dp.toPx()
                val kick = 16.dp.toPx()
                val maxLean = 10.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val start = down.position
                    var fired: Offset? = null
                    var held = false
                    // Prst miruje: dugi OK (TV prepoznaje dugi pritisak po ponavljanjima).
                    val holdJob = scope.launch {
                        delay(480)
                        held = true
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        sendNow("D ${KeyEvent.KEYCODE_DPAD_CENTER}")
                        pulse.animateTo(-0.05f, spring(stiffness = 600f))
                        while (true) { delay(90); sendNow("R ${KeyEvent.KEYCODE_DPAD_CENTER}") }
                    }
                    var repeatJob: Job? = null
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val d = change.position - start
                        if (fired == null && !held) {
                            scope.launch {
                                leanX.snapTo((d.x * 0.18f).coerceIn(-maxLean, maxLean))
                                leanY.snapTo((d.y * 0.18f).coerceIn(-maxLean, maxLean))
                            }
                            if (d.getDistance() > slop) {
                                holdJob.cancel()
                                val u = dirOf(d)
                                fired = u
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                sendNow("K ${codeOf(u)}")
                                swiped(u, kick)
                                repeatJob = scope.launch {
                                    delay(600)
                                    while (true) {
                                        sendNow("K ${codeOf(u)}")
                                        swiped(u, kick * 0.6f)
                                        delay(150)
                                    }
                                }
                            }
                        }
                        change.consume()
                    }
                    holdJob.cancel(); repeatJob?.cancel()
                    when {
                        held -> {
                            sendNow("U ${KeyEvent.KEYCODE_DPAD_CENTER}")
                            scope.launch { pulse.animateTo(0f, spring(dampingRatio = 0.25f, stiffness = 280f)) }
                        }
                        fired == null -> {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            sendNow("K ${KeyEvent.KEYCODE_DPAD_CENTER}")
                            tapped(start)
                        }
                    }
                    if (fired == null) scope.launch {
                        launch { leanX.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 300f)) }
                        leanY.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 300f))
                    }
                }
            }
            .graphicsLayer {
                val j = jelly.value; val p = 1f + pulse.value
                translationX = leanX.value; translationY = leanY.value
                scaleX = p * (1f + j); scaleY = p * (1f - j)
            }
            .bubble(CircleShape)
            .drawBehind {
                val r = size.minDimension / 2f
                // Talas iz tacke dodira.
                val rp = ring.value
                if (rp < 1f) drawCircle(White.copy(alpha = 0.22f * (1f - rp)), r * (0.08f + 0.75f * rp), ringAt, style = Stroke(1.5.dp.toPx()))
                // Strelica odleti u smeru prevlacenja, ivica na toj strani zasvetli.
                val ap = arrow.value
                if (ap < 1f) {
                    val u = arrowDir
                    val a = kotlin.math.sin(Math.PI * ap).toFloat()
                    val tip = center + u * (r * (0.1f + 0.55f * ap))
                    val w = 13.dp.toPx()
                    val n = Offset(-u.y, u.x)
                    val path = Path().apply {
                        moveTo(tip.x - u.x * w + n.x * w, tip.y - u.y * w + n.y * w)
                        lineTo(tip.x, tip.y)
                        lineTo(tip.x - u.x * w - n.x * w, tip.y - u.y * w - n.y * w)
                    }
                    drawPath(path, White.copy(alpha = 0.75f * a), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    val mid = when { u.x > 0 -> 0f; u.y > 0 -> 90f; u.x < 0 -> 180f; else -> 270f }
                    drawArc(White.copy(alpha = 0.35f * (1f - ap)), mid - 35f, 70f, false, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round),
                        topLeft = center - Offset(r - 2.dp.toPx(), r - 2.dp.toPx()), size = Size((r - 2.dp.toPx()) * 2, (r - 2.dp.toPx()) * 2))
                }
            },
    )
}

/**
 * Jacina: tanka vertikalna linija sa kruzicem, bez okvira. Prevlacenje salje nivo TV-u
 * (najvise ~25 puta u sekundi), dodir na zvucnik = mute.
 */
@Composable
private fun VolumeSlider(initial: Float, send: (String) -> Unit, modifier: Modifier) {
    val view = LocalView.current
    var level by remember { mutableFloatStateOf(initial) }
    var dragging by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }
    var lastSent by remember { mutableLongStateOf(0L) }
    var lastStep by remember { mutableIntStateOf((initial * 15).toInt()) }
    LaunchedEffect(initial) { if (!dragging) level = initial }
    // Dok se vuce, kruzic raste sa jacinom; pusten se vrati na osnovnu velicinu oprugom (wobble).
    val thumbR by animateFloatAsState(
        if (dragging) 8f + 13f * level else 9f,
        if (dragging) spring(dampingRatio = 0.75f, stiffness = 900f) else spring(dampingRatio = 0.3f, stiffness = 260f),
        label = "thumb",
    )
    val jelly = remember { androidx.compose.animation.core.Animatable(0f) }
    val scope = rememberCoroutineScope()
    fun wobble() = scope.launch {
        jelly.snapTo(0.2f)
        jelly.animateTo(0f, spring(dampingRatio = 0.22f, stiffness = 240f))
    }
    var trackH by remember { mutableFloatStateOf(1f) }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(44.dp)
                .clickable(remember { MutableInteractionSource() }, indication = null) {
                    muted = !muted
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    send("K ${KeyEvent.KEYCODE_VOLUME_MUTE}")
                },
            contentAlignment = Alignment.Center,
        ) { Glyph(if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp, 22.dp, 0.75f) }
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(top = 18.dp, bottom = 14.dp)
                .onSizeChanged { trackH = it.height.toFloat() }
                .pointerInput(Unit) {
                    fun update(y: Float) {
                        level = (1f - y / trackH).coerceIn(0f, 1f)
                        val step = (level * 15).toInt()
                        if (step != lastStep) { lastStep = step; view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
                        val now = System.currentTimeMillis()
                        if (now - lastSent > 40) { lastSent = now; send("V ${(level * 1000).toInt()}") }
                    }
                    detectVerticalDragGestures(
                        onDragStart = { dragging = true; update(it.y) },
                        onDragEnd = { dragging = false; wobble(); send("V ${(level * 1000).toInt()}") },
                        onDragCancel = { dragging = false; wobble() },
                    ) { change, _ -> update(change.position.y) }
                }
                .pointerInput(Unit) {
                    detectTapGestures { level = (1f - it.y / trackH).coerceIn(0f, 1f); wobble(); send("V ${(level * 1000).toInt()}") }
                }
                .drawBehind {
                    val w = 3.dp.toPx()
                    val x = center.x
                    val y = size.height * (1f - level)
                    drawRoundRect(White.copy(alpha = 0.10f), Offset(x - w / 2, 0f), Size(w, size.height), CornerRadius(w))
                    drawRoundRect(White.copy(alpha = 0.78f), Offset(x - w / 2, y), Size(w, size.height - y), CornerRadius(w))
                    val tr = thumbR.dp.toPx()
                    val j = jelly.value
                    val rx = tr * (1f + j)
                    val ry = tr * (1f - j)
                    val sh = 3.dp.toPx()
                    drawOval(Color.Black.copy(alpha = 0.35f), Offset(x - rx - sh, y - ry - sh), Size(2 * (rx + sh), 2 * (ry + sh)))
                    drawOval(White.copy(alpha = 0.95f), Offset(x - rx, y - ry), Size(2 * rx, 2 * ry))
                },
        )
    }
}
