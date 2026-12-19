package com.maverick.remote

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

/** Tabovi pretrage, isti kao na TV-u. */
private const val KINDS = "fst"

/**
 * Pretraga na TV-u (Maverick): klizac gore bira Filmove, Serije ili Tube. Upit se salje uzivo dok kucas; TV vraca rezultate koji se
 * prikazuju i ovde – prevlacenje gore/dole lista, dodir pusta naslov na TV-u.
 */
@Composable
fun KeyboardScreen(
    tv: Tv,
    lang: String,
    results: Results,
    send: (String) -> Unit,
    onOpen: (TvResult) -> Unit,
    onClose: () -> Unit,
    query: String,
    onQuery: (String) -> Unit,
    /** 0 Filmovi, 1 Serije, 2 Tube. */
    scope: Int,
    onScope: (Int) -> Unit,
) {
    val s = RStrings.of(lang)
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val view = LocalView.current
    val list = rememberLazyListState()
    val inspection = LocalInspectionMode.current
    fun push() = send("S ${KINDS[scope]} $query")
    fun go() { push(); send("SG"); keyboard?.hide() }
    LaunchedEffect(Unit) {
        // Povratak sa strane sa linkovima: rezultati su vec tu, tastatura ih ne pokriva.
        if (!inspection && query.isEmpty()) { focus.requestFocus(); keyboard?.show() }
    }
    // Uzivo, ali ne na svaki taster: kratka pauza spoji brzo kucanje u jednu poruku.
    LaunchedEffect(query, scope) {
        delay(if (query.isEmpty()) 0 else 120)
        push()
    }
    // Prevlacenje liste sklanja tastaturu (vise mesta za rezultate).
    LaunchedEffect(list.isScrollInProgress) { if (list.isScrollInProgress) keyboard?.hide() }
    LaunchedEffect(results.items.firstOrNull()?.key, results.query) { list.scrollToItem(0) }

    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 18.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(64.dp)) {
            RemoteKey(CircleShape, onDown = {}, onUp = { keyboard?.hide(); onClose() }, modifier = Modifier.size(50.dp)) {
                Glyph(Icons.AutoMirrored.Rounded.ArrowBack, 22.dp, 0.9f)
            }
            Spacer(Modifier.width(12.dp))
            ScopeSlider(scope, listOf(s.movies, s.series, s.tube), onScope, Modifier.weight(1f).height(50.dp))
        }
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .height(58.dp)
                .glass(RoundedCornerShape(29.dp))
                .padding(start = 20.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Glyph(Icons.Rounded.Search, 21.dp, 0.55f)
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    BasicText(listOf(s.hintMovies, s.hintSeries, s.hintTube)[scope], style = TextStyle(Color.White.copy(alpha = 0.34f), 17.sp))
                }
                BasicTextField(
                    value = query,
                    onValueChange = { onQuery(it.replace('\n', ' ')) },
                    singleLine = true,
                    textStyle = TextStyle(Color.White, 17.sp, FontWeight.Medium),
                    cursorBrush = SolidColor(Color.White),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { go() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
            if (query.isNotEmpty()) {
                RemoteKey(CircleShape, onDown = {}, onUp = { onQuery(""); focus.requestFocus(); keyboard?.show() }, modifier = Modifier.size(38.dp), strength = 0.7f) {
                    Glyph(Icons.Rounded.Close, 17.dp, 0.8f)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        val q = query.trim()
        val shown = if (q.length >= 2 && (results.kind.isEmpty() || results.kind == KINDS[scope].toString())) results.items else emptyList()
        val status = when {
            q.length < 2 -> null
            shown.isEmpty() && (results.busy || results.query.trim() != q || results.kind != KINDS[scope].toString()) -> s.searching
            shown.isEmpty() -> s.noResults
            else -> null
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (status != null) {
                BasicText(status, style = label(14f, alpha = 0.45f, spacing = 0.3f), modifier = Modifier.align(Alignment.TopCenter).padding(top = 28.dp))
            }
            LazyColumn(
                state = list,
                contentPadding = PaddingValues(top = 10.dp, bottom = 16.dp),
                modifier = Modifier.fillMaxSize().edgeFade(),
            ) {
                items(shown, key = { it.key }) { r ->
                    ResultRow(r) {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        keyboard?.hide()
                        send("SO ${r.key}")
                        onOpen(r)
                    }
                }
            }
        }
    }
}

/** Gornja i donja ivica liste blago nestaju umesto ostrog reza. */
internal fun Modifier.edgeFade(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val f = 18.dp.toPx() / size.height
        drawRect(
            Brush.verticalGradient(0f to Color.Transparent, f to Color.Black, 1f - f to Color.Black, 1f to Color.Transparent),
            blendMode = BlendMode.DstIn,
        )
    }

@Composable
private fun ResultRow(r: TvResult, onClick: () -> Unit) {
    var pressed by remember { mutableStateOf(false) }
    val press by animateFloatAsState(if (pressed) 1f else 0f, spring(stiffness = if (pressed) 2500f else 500f), label = "row")
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.07f * press))
            .pointerInput(r.key) {
                detectTapGestures(
                    onPress = { pressed = true; tryAwaitRelease(); pressed = false },
                    onTap = { onClick() },
                )
            }
            .padding(horizontal = 6.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(44.dp, 64.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White.copy(alpha = 0.06f)),
            contentAlignment = Alignment.Center,
        ) {
            if (r.image != null) {
                AsyncImage(model = r.image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                BasicText(r.title.take(1).uppercase(), style = label(18f, FontWeight.SemiBold, alpha = 0.4f))
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            BasicText(r.title, style = label(15.5f, FontWeight.Medium, alpha = 0.95f, spacing = 0.1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (r.subtitle.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                BasicText(r.subtitle, style = label(12.5f, FontWeight.Normal, alpha = 0.5f, spacing = 0.1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (r.source.isNotBlank()) {
            Spacer(Modifier.width(10.dp))
            BasicText(r.source.uppercase(), style = label(10f, FontWeight.Medium, alpha = 0.45f, spacing = 1.2f), maxLines = 1)
        }
    }
}

/** Klizac sa vise opcija: istaknuti deo klizi oprugom ispod izabrane. */
@Composable
private fun ScopeSlider(selected: Int, labels: List<String>, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val view = LocalView.current
    var width by remember { mutableStateOf(0) }
    val pos by animateFloatAsState(selected.toFloat(), spring(dampingRatio = 0.8f, stiffness = 520f), label = "scope")
    val n = labels.size
    Box(
        modifier
            .glass(RoundedCornerShape(50), strength = 0.85f)
            .onSizeChanged { width = it.width }
            .pointerInput(n) {
                detectTapGestures { o ->
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onChange((o.x / size.width * n).toInt().coerceIn(0, n - 1))
                }
            },
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(1f / n)
                .padding(4.dp)
                .graphicsLayer { translationX = width / n.toFloat() * pos }
                .glass(RoundedCornerShape(50), 1f, strength = 1.1f),
        )
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            labels.forEachIndexed { i, label ->
                val near = (1f - kotlin.math.abs(pos - i)).coerceIn(0f, 1f)
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    BasicText(label, maxLines = 1, style = TextStyle(Color.White.copy(alpha = 0.45f + 0.5f * near), 11.sp, FontWeight.Medium, letterSpacing = 1.2.sp))
                }
            }
        }
    }
}
