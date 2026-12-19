package com.maverick.launcher.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.maverick.launcher.data.BluetoothStatus
import com.maverick.launcher.data.NetworkStatus
import com.maverick.launcher.data.Weather
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.maverick.launcher.ui.i18n.LocalStrings
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import com.maverick.launcher.data.BatteryStatus
import com.maverick.launcher.data.StatusBarSettings
import com.maverick.launcher.data.ClockStyle


/** Trenutno vreme, osvezava se na pocetku svakog minuta. */
@Composable
fun rememberNow(): Date {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
            now = Date()
        }
    }
    return now
}

/** Sta se vidi u gornjoj traci (Podesavanja -> Izgled). */
val LocalStatusBar = staticCompositionLocalOf { StatusBarSettings() }

/** Sat: isti stil i velicina na svim ekranima. */
@Composable
fun LiveClock() {
    val bar = LocalStatusBar.current
    if (!bar.clock) return
    val now = rememberNow()
    ClockFace(remember(now) { SimpleDateFormat("HH:mm", Locale.US).format(now) }, bar.clockStyle, 23.sp * bar.clockSize.scale)
}

/** Sat u izabranom stilu (Podesavanja -> Izgled -> Sat i gornja traka). Puno belo, da se cita i preko slike. */
@Composable
fun ClockFace(text: String, style: ClockStyle, size: androidx.compose.ui.unit.TextUnit) {
    when (style) {
        ClockStyle.CLASSIC -> ClockText(text, FontWeight.SemiBold, size)
        ClockStyle.THIN -> ClockText(text, FontWeight.Light, size * 1.1f)
        ClockStyle.BOLD -> ClockText(text, FontWeight.Black, size)
        // tackice 5x7: visina ~ visina cifara ostalih stilova
        ClockStyle.DOTS -> DotMatrixText(text, dot = (size.value * 0.092f).dp, color = Color.White)
        ClockStyle.SEGMENT -> SegmentClockText(text, size)
    }
}

@Composable
private fun ClockText(text: String, weight: FontWeight, size: androidx.compose.ui.unit.TextUnit) =
    Text(text, color = Color.White, fontSize = size, fontWeight = weight, maxLines = 1, style = TextStyle(fontFeatureSettings = "tnum"))

/** Segmenti a..g za cifre 0-9 (a gore, pa u smeru kazaljke, g sredina). */
private val SEGMENTS = arrayOf("abcdef", "bc", "abdeg", "abcdg", "bcfg", "acdfg", "acdefg", "abc", "abcdefg", "abcdfg")

/** Digitalni sat od 7 segmenata; ugaseni segmenti se jedva naziru (kao LCD). */
@Composable
private fun SegmentClockText(text: String, size: androidx.compose.ui.unit.TextUnit) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val h = with(density) { size.toPx() } * 0.88f
    val w = h * 0.52f
    val t = h * 0.12f
    val gap = h * 0.16f
    val colon = h * 0.22f
    val total = text.sumOf { if (it == ':') colon.toDouble() else (w + gap).toDouble() }.toFloat() - gap
    val pad = with(density) { 3.dp.toPx() }
    androidx.compose.foundation.Canvas(Modifier.size(with(density) { (total + 2 * pad).toDp() }, with(density) { (h + 2 * pad).toDp() })) {
        val on = Color.White.copy(alpha = 0.92f)
        val off = Color.White.copy(alpha = 0.06f)
        val r = androidx.compose.ui.geometry.CornerRadius(t / 2f)
        var x = pad
        for (ch in text) {
            if (ch == ':') {
                val cx = x + colon / 2f - gap / 2f
                drawCircle(on, t * 0.55f, androidx.compose.ui.geometry.Offset(cx, pad + h * 0.32f))
                drawCircle(on, t * 0.55f, androidx.compose.ui.geometry.Offset(cx, pad + h * 0.68f))
                x += colon
                continue
            }
            val lit = SEGMENTS.getOrNull(ch - '0') ?: ""
            val half = h / 2f
            val inset = t * 0.65f
            fun seg(id: Char, left: Float, top: Float, sw: Float, sh: Float) = drawRoundRect(
                if (id in lit) on else off,
                topLeft = androidx.compose.ui.geometry.Offset(x + left, pad + top),
                size = androidx.compose.ui.geometry.Size(sw, sh),
                cornerRadius = r,
            )
            seg('a', inset, 0f, w - 2 * inset, t)
            seg('g', inset, half - t / 2f, w - 2 * inset, t)
            seg('d', inset, h - t, w - 2 * inset, t)
            seg('f', 0f, inset, t, half - inset - t * 0.15f)
            seg('b', w - t, inset, t, half - inset - t * 0.15f)
            seg('e', 0f, half + t * 0.15f, t, half - inset - t * 0.15f)
            seg('c', w - t, half + t * 0.15f, t, half - inset - t * 0.15f)
            x += w + gap
        }
    }
}

/** Gornja traka: levo logo, u sredini glavni meni ([center]), desno mreza i sat (ispod njega prognoza i datum). */
@Composable
fun EvoTopBar(
    weather: Weather?,
    network: NetworkStatus,
    bluetooth: BluetoothStatus,
    battery: BatteryStatus,
    profileName: String?,
    modifier: Modifier = Modifier,
    /** Levo od sata (podesavanja). */
    beforeClock: @Composable () -> Unit = {},
    center: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val now = rememberNow()
    val strings = LocalStrings.current
    val show = LocalStatusBar.current
    Box(modifier.fillMaxWidth().height(62.dp)) {
        Row(Modifier.align(Alignment.CenterStart).padding(start = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.Image(
                androidx.compose.ui.res.painterResource(com.maverick.launcher.R.drawable.logo_mark), null,
                modifier = Modifier.size(25.dp, 29.dp),
            )
            Spacer(Modifier.width(7.dp))
            Text("MAVERICK", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, letterSpacing = 0.7.sp)
        }
        Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
            center()
        }
        Row(Modifier.align(Alignment.CenterEnd).padding(end = 40.dp).widthIn(max = 216.dp), verticalAlignment = Alignment.CenterVertically) {
            // Status u tri kratka reda, pa podesavanja, pa sat: sve staje desno od menija i pretrage.
            val lines = listOfNotNull(
                listOfNotNull(weather?.temperature?.takeIf { show.weather }?.let { "$it°" }, weather?.city?.takeIf { show.location && it.isNotBlank() }).joinToString("  ·  ").ifBlank { null },
                if (show.date) remember(now.time / 86_400_000L, strings) { formatDate(now, strings.dateFormat, strings.englishDate) } else null,
            )
            androidx.compose.foundation.layout.Column(Modifier.weight(1f, fill = false).widthIn(max = 122.dp), horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(7.dp)) {
                    val dim = Color.White.copy(alpha = 0.8f)
                    @Composable
                    fun icon(v: ImageVector) = Icon(v, null, tint = dim, modifier = Modifier.size(14.dp))
                    if (show.network) icon(when (network) { NetworkStatus.WIFI -> Icons.Filled.Wifi; NetworkStatus.NONE -> Icons.Filled.WifiOff; else -> Icons.Filled.SettingsEthernet })
                    if (show.bluetooth && bluetooth == BluetoothStatus.ON) icon(Icons.Filled.Bluetooth)
                    if (show.battery && battery.present) { icon(if (battery.charging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd); Text("${battery.level}%", color = dim, fontSize = 10.sp) }
                    if (profileName != null) { icon(Icons.Outlined.AccountCircle); Text(profileName, color = dim, fontSize = 10.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                }
                lines.forEach { Text(it, color = Color.White.copy(alpha = 0.72f), fontSize = 10.sp, lineHeight = 13.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
            }
            Spacer(Modifier.width(6.dp))
            beforeClock()
            Spacer(Modifier.width(4.dp))
            LiveClock()
        }
    }
}

private fun formatDate(date: Date, pattern: String, english: Boolean): String {
    val locale = if (english) Locale.US else Locale.forLanguageTag("sr-Latn-RS")
    return SimpleDateFormat(pattern, locale).format(date).replaceFirstChar { it.titlecase(locale) }
}
