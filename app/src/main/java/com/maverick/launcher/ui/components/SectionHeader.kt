package com.maverick.launcher.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.maverick.launcher.ui.Screen
import com.maverick.launcher.ui.i18n.LocalStrings

/** Mirni krug sa nazivom sekcije (u njega se "spusti" mehur sa pocetnog ekrana). Bez efekata. */
@Composable
fun SectionCircle(screen: Screen, modifier: Modifier = Modifier, size: Dp = 92.dp) {
    val outline = remember { OutlineBuilder(48) }
    val title = LocalStrings.current.title(screen)
    val neon = LocalSurfaceStyle.current == com.maverick.launcher.data.HomeLayout.NEON
    val neonColor = Neon.forKey(when (screen) { Screen.MEDIA -> "media"; Screen.MUSIC -> "music"; Screen.APPS -> "apps"; Screen.SEARCH -> "tv"; else -> "settings" })
    Box(
        modifier = modifier
            .sharedSection(screen.sharedKey)
            .size(size)
            .drawBehind {
                val r = this.size.minDimension / 2f
                if (neon) {
                    // Neon: metalni krug sa neonskim prstenom u boji sekcije.
                    val rr = r - 4.dp.toPx()
                    drawCircle(Brush.radialGradient(listOf(Color(0xFF2D2F34), Color(0xFF17181B)), center, rr), rr, center)
                    neonCircle(center, rr, neonColor, 1f, 2.2f * density)
                } else {
                    val path = outline.stadium(center.x, center.y, r, r)
                    drawGlass(path, center.x, center.y, r, r, screen.accent, highlight = 0.35f)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Dugi naslovi (zabavni jezici) se prelome u 2 reda i smanje da stanu u krug.
        FitText(
            text = title,
            color = Color.White,
            style = androidx.compose.ui.text.TextStyle(fontWeight = FontWeight.Bold, fontSize = if (title.length > 8) 12.sp else 14.sp, letterSpacing = 1.sp),
            maxLines = if (title.trim().contains(' ')) 2 else 1,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(horizontal = 14.dp),
        )
    }
}

/** Gornji red pod-ekrana: krug sekcije, srednji sadrzaj (tabovi...), desno sat/ikonice. */
@Composable
fun SectionHeader(
    screen: Screen,
    modifier: Modifier = Modifier,
    center: @Composable RowScope.() -> Unit = {},
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 40.dp, end = 48.dp, top = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionCircle(screen)
        Spacer(Modifier.width(24.dp))
        center()
        Spacer(Modifier.weight(1f))
        trailing()
    }
}
