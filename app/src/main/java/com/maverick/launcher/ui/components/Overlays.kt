package com.maverick.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.maverick.launcher.ui.IconPicker
import com.maverick.launcher.ui.PinMode
import com.maverick.launcher.ui.PinRequest
import com.maverick.launcher.ui.i18n.LocalStrings
import com.maverick.launcher.ui.theme.Accents

/** Zatamnjenje + staklena ploca. Back zatvara. Prvi fokus ide na [first]. */
@Composable
private fun Panel(
    onDismiss: () -> Unit,
    first: FocusRequester,
    alignment: Alignment = Alignment.Center,
    padding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.foundation.layout.PaddingValues(0.dp),
    content: @Composable () -> Unit,
) {
    // (U Paparazzi pregledu nema dispatcher-a za Back.)
    if (androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current != null) BackHandler(onBack = onDismiss)
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { first.requestFocus() }
    }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).padding(padding), contentAlignment = alignment) {
        Box(
            Modifier
                .widthIn(max = 760.dp)
                .background(Color(0xF0181A1D), RoundedCornerShape(28.dp))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(28.dp))
                .padding(26.dp),
        ) { content() }
    }
}

@Composable
private fun MenuButton(icon: ImageVector?, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    GlassChip(selected = false, onClick = onClick, focusEnabled = true, tint = Accents.Neutral, modifier = modifier) {
        if (icon != null) Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
        Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Meni aplikacije u traci (dugi OK): info, pomeri levo/desno, ikonica, ukloni. */
@Composable
fun DockAppMenu(
    label: String,
    onInfo: () -> Unit,
    onReorder: () -> Unit,
    onIcon: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val s = LocalStrings.current
    val first = remember { FocusRequester() }
    Panel(onDismiss, first, Alignment.BottomCenter, androidx.compose.foundation.layout.PaddingValues(bottom = 150.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MenuButton(Icons.Filled.Info, s.appInfo, Modifier.focusRequester(first), onInfo)
                MenuButton(Icons.AutoMirrored.Filled.ArrowForward, s.reorder, onClick = onReorder)
                MenuButton(Icons.Filled.Image, s.chooseIcon, onClick = onIcon)
                MenuButton(Icons.Filled.Delete, s.removeFromDock, onClick = onRemove)
            }
        }
    }
}

/** Izbor ikonice za aplikaciju (originalna, baner, icon pack-ovi). */
@Composable
fun IconPickerDialog(picker: IconPicker, onSelect: (String?) -> Unit, onDismiss: () -> Unit) {
    val s = LocalStrings.current
    val first = remember { FocusRequester() }
    Panel(onDismiss, first) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${s.chooseIcon} • ${picker.label}", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                picker.options.forEachIndexed { i, opt ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        GlassBubble(
                            onClick = { onSelect(opt.key) },
                            tint = if (opt.key == picker.selected) Accents.Settings else Accents.Neutral,
                            seed = 300 + i,
                            modifier = Modifier.size(96.dp).then(if (i == 0) Modifier.focusRequester(first) else Modifier),
                        ) {
                            Image(opt.bitmap, null, contentScale = ContentScale.Fit, modifier = Modifier.size(62.dp).clip(RoundedCornerShape(12.dp)))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(opt.label, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 110.dp))
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            MenuButton(null, s.close, onClick = onDismiss)
        }
    }
}

/** PIN (4 cifre): tastatura na ekranu + cifre sa daljinskog. */
@Composable
fun PinDialog(request: PinRequest, onSubmit: (String) -> Unit, onDismiss: () -> Unit) {
    val s = LocalStrings.current
    val first = remember { FocusRequester() }
    var code by remember(request) { mutableStateOf("") }
    fun type(d: Char) {
        if (code.length >= 4) return
        code += d
        if (code.length == 4) {
            onSubmit(code)
            code = ""
        }
    }
    Panel(onDismiss, first) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.onPreviewKeyEvent { e ->
                val c = e.key.nativeKeyCode
                if (e.type == KeyEventType.KeyDown && c in android.view.KeyEvent.KEYCODE_0..android.view.KeyEvent.KEYCODE_9) {
                    type('0' + (c - android.view.KeyEvent.KEYCODE_0)); true
                } else false
            },
        ) {
            Text(
                when (request.mode) { PinMode.UNLOCK -> s.pinEnter; PinMode.NEW -> s.pinNew; PinMode.CONFIRM -> s.pinConfirm },
                color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(4) { i ->
                    Box(
                        Modifier.size(16.dp).clip(CircleShape)
                            .background(if (i < code.length) Color.White else Color.White.copy(alpha = 0.18f)),
                    )
                }
            }
            Text(request.error.orEmpty(), color = Color(0xFFFF7B6B), fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp).height(18.dp))
            Spacer(Modifier.height(8.dp))
            val keys = listOf("123", "456", "789", "<0")
            keys.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    row.forEach { k ->
                        KeyButton(
                            modifier = if (k == '1') Modifier.focusRequester(first) else Modifier,
                            onClick = { if (k == '<') code = code.dropLast(1) else type(k) },
                        ) {
                            if (k == '<') Icon(Icons.Filled.Backspace, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            else Text(k.toString(), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyButton(modifier: Modifier = Modifier, onClick: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    GlassBubble(onClick = onClick, tint = Accents.Neutral, seed = 401, focusedScale = 1.1f, modifier = modifier.size(58.dp), content = content)
}

/** Izbor aplikacije (TV / muzika): mreza aplikacija sa ikonicama. */
@Composable
fun AppPickerDialog(
    title: String,
    apps: List<com.maverick.launcher.data.AppInfo>,
    selected: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val first = remember { FocusRequester() }
    Panel(onDismiss, first) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(700.dp)) {
            Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp),
                modifier = Modifier.height(380.dp),
            ) {
                items(apps.size) { i ->
                    val app = apps[i]
                    GlassChip(
                        selected = app.packageName == selected,
                        onClick = { onSelect(app.packageName) },
                        focusEnabled = true,
                        tint = Accents.Settings,
                        modifier = if (i == 0) Modifier.focusRequester(first) else Modifier,
                    ) {
                        Image(app.icon, null, contentScale = ContentScale.Fit, modifier = Modifier.size(30.dp))
                        Text(app.label, color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** Izbor aplikacija koje daju muzicki feed (vise njih), pa "Gotovo". */
@Composable
fun MusicSourcesDialog(
    apps: List<com.maverick.launcher.data.AppInfo>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
    onDone: () -> Unit,
    onDismiss: () -> Unit,
) {
    val s = LocalStrings.current
    val first = remember { FocusRequester() }
    Panel(onDismiss, first) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(720.dp)) {
            Text(s.musicSources, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(s.musicSourcesDesc, color = Color.White.copy(alpha = 0.65f), fontSize = 13.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            if (apps.isEmpty()) Text(s.noMusicApps, color = Color.White.copy(alpha = 0.8f), fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 40.dp))
            else androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp),
                modifier = Modifier.height(320.dp),
            ) {
                items(apps.size) { i ->
                    val app = apps[i]
                    val on = app.packageName in selected
                    GlassChip(
                        selected = on,
                        onClick = { onToggle(app.packageName) },
                        focusEnabled = true,
                        tint = Accents.Settings,
                        modifier = if (i == 0) Modifier.focusRequester(first) else Modifier,
                    ) {
                        Image(app.icon, null, contentScale = ContentScale.Fit, modifier = Modifier.size(30.dp))
                        Text(app.label, color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        if (on) Icon(androidx.compose.material.icons.Icons.Filled.CheckCircle, null, tint = Accents.Settings, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            GlassChip(selected = true, onClick = onDone, focusEnabled = true, tint = Accents.Settings, modifier = if (apps.isEmpty()) Modifier.focusRequester(first) else Modifier) {
                Text(s.done, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * QR za aplikaciju "Maverick daljinski" na telefonu: telefon (ista Wi-Fi mreza) skenira kod
 * i postaje daljinski. Prikazuje i koji telefoni su povezani.
 */
@Composable
fun RemoteQrDialog(onDismiss: () -> Unit) {
    val s = LocalStrings.current
    val first = remember { FocusRequester() }
    val inspection = androidx.compose.ui.platform.LocalInspectionMode.current
    val remote by if (inspection) remember { androidx.compose.runtime.mutableStateOf(com.maverick.launcher.remote.RemoteState(running = true, host = "10.0.0.20")) }
    else com.maverick.launcher.remote.RemoteServer.state.collectAsState()
    if (!inspection) LaunchedEffect(Unit) { com.maverick.launcher.remote.RemoteServer.refresh() }
    val payload = if (inspection) "https://github.com/Nikolabg91/Maverick-Evolved-" else com.maverick.launcher.remote.RemoteServer.payload(remote)
    Panel(onDismiss, first) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.width(680.dp)) {
            QrCode(payload, s.remoteNoNetwork)
            Spacer(Modifier.width(28.dp))
            Column(Modifier.weight(1f)) {
                Text(s.remoteTitle, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Text(s.remoteSteps, color = Color.White.copy(alpha = 0.72f), fontSize = 14.sp, lineHeight = 21.sp)
                Spacer(Modifier.height(14.dp))
                val status = when {
                    remote.phones.isNotEmpty() -> s.remoteConnected(remote.phones.joinToString(", "))
                    remote.injectorReady == false -> s.remoteNoAdb
                    else -> s.remoteWaiting
                }
                Text(status, color = Color.White.copy(alpha = if (remote.phones.isNotEmpty()) 0.95f else 0.55f), fontSize = 13.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(18.dp))
                MenuButton(null, s.close, modifier = Modifier.focusRequester(first), onClick = onDismiss)
            }
        }
    }
}

/** Nova verzija launchera (releases/latest.json): Azuriraj (preuzimanje sa procentom) ili Kasnije (ta verzija se vise ne nudi ovde). */
@Composable
fun UpdateDialog(
    info: com.maverick.launcher.data.UpdateInfo,
    progress: Int?,
    error: String?,
    onUpdate: () -> Unit,
    onLater: () -> Unit,
) {
    val s = LocalStrings.current
    val first = remember { FocusRequester() }
    Panel(onLater, first) {
        Column(Modifier.width(560.dp)) {
            Text("${s.upd.updateAvailable}: ${info.versionName}", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            if (info.notes.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(info.notes, color = Color.White.copy(alpha = 0.72f), fontSize = 14.sp, lineHeight = 21.sp)
            }
            Spacer(Modifier.height(14.dp))
            when {
                progress != null -> Text("${s.upd.updateDownloading} $progress %", color = Color.White.copy(alpha = 0.9f), fontSize = 14.sp)
                error != null -> Text(error, color = Color.White.copy(alpha = 0.55f), fontSize = 13.sp)
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MenuButton(null, s.upd.updateNow, modifier = Modifier.focusRequester(first), onClick = { if (progress == null) onUpdate() })
                MenuButton(null, s.upd.updateLater, onClick = onLater)
            }
        }
    }
}

/**
 * Prvo pokretanje, Maverick nije pocetni ekran i Home servis nije ukljucen: ponudi podesavanje
 * (kao drugi launcheri: uloga HOME ili preuzimanje Home dugmeta). Prikazuje se samo jednom.
 */
@Composable
fun HomeSetupDialog(onSetUp: () -> Unit, onLater: () -> Unit) {
    val s = LocalStrings.current
    val first = remember { FocusRequester() }
    Panel(onLater, first) {
        Column(Modifier.width(600.dp)) {
            Text(s.setup.promptTitle, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Text(s.setup.promptText, color = Color.White.copy(alpha = 0.72f), fontSize = 14.sp, lineHeight = 21.sp)
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MenuButton(null, s.setup.promptTurnOn, modifier = Modifier.focusRequester(first), onClick = onSetUp)
                MenuButton(null, s.setup.promptLater, onClick = onLater)
            }
        }
    }
}

/** Beli kvadrat sa QR kodom (ili [fallback] tekst kad nema sadrzaja). */
@Composable
fun QrCode(payload: String?, fallback: String) {
    val matrix = remember(payload) {
        payload?.let {
            runCatching {
                com.google.zxing.qrcode.QRCodeWriter().encode(
                    it, com.google.zxing.BarcodeFormat.QR_CODE, 0, 0,
                    mapOf(com.google.zxing.EncodeHintType.MARGIN to 0, com.google.zxing.EncodeHintType.ERROR_CORRECTION to com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.M),
                )
            }.getOrNull()
        }
    }
    Box(
        Modifier
            .size(250.dp)
            .background(Color.White, RoundedCornerShape(22.dp))
            .padding(18.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (matrix != null) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val n = matrix.width
                val cell = size.minDimension / n
                for (y in 0 until n) for (x in 0 until n) if (matrix.get(x, y)) {
                    drawRoundRect(
                        Color(0xFF101114),
                        topLeft = androidx.compose.ui.geometry.Offset(x * cell, y * cell),
                        size = androidx.compose.ui.geometry.Size(cell + 0.6f, cell + 0.6f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(cell * 0.18f),
                    )
                }
            }
        } else {
            Text(fallback, color = Color(0xFF101114), fontSize = 14.sp, textAlign = TextAlign.Center)
        }
    }
}

/** Dijagnostika: QR sa adresom loga (telefon na istoj mrezi ga otvara u pregledacu). */
@Composable
fun LogViewerDialog(url: String, onDismiss: () -> Unit) {
    val s = LocalStrings.current
    val first = remember { FocusRequester() }
    Panel(onDismiss, first) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.width(680.dp)) {
            QrCode(url, s.dbg.noNetwork)
            Spacer(Modifier.width(28.dp))
            Column(Modifier.weight(1f)) {
                Text(s.dbg.viewerTitle, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Text(s.dbg.viewerSteps, color = Color.White.copy(alpha = 0.72f), fontSize = 14.sp, lineHeight = 21.sp)
                Spacer(Modifier.height(10.dp))
                Text(url, color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp)
                Spacer(Modifier.height(18.dp))
                MenuButton(null, s.close, modifier = Modifier.focusRequester(first), onClick = onDismiss)
            }
        }
    }
}
