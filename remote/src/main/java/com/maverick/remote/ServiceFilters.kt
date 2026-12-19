package com.maverick.remote

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Servis kao na TV-u; [code] mora da bude isti kao u `StreamingService` launchera. Velicina je podesena po logou da svi deluju isto. */
private class Service(val code: String, val name: String, @DrawableRes val logo: Int, val width: Dp, val height: Dp)

private val SERVICES = listOf(
    Service("nfx", "Netflix", R.drawable.logo_netflix, 49.dp, 14.dp),
    Service("amp", "Prime Video", R.drawable.logo_prime, 46.dp, 16.dp),
    Service("atp", "Apple TV", R.drawable.logo_apple, 34.dp, 18.dp),
    Service("pmp", "Paramount+", R.drawable.logo_paramount, 52.dp, 16.dp),
    Service("hlu", "Hulu", R.drawable.logo_hulu, 42.dp, 14.dp),
    Service("hbm", "HBO Max", R.drawable.logo_max, 53.dp, 12.dp),
    Service("dnp", "Disney+", R.drawable.logo_disney, 42.dp, 24.dp),
    Service("pcp", "Peacock", R.drawable.logo_peacock, 52.dp, 14.dp),
)

private val GAP = 8.dp
private val SHAPE = RoundedCornerShape(50)

/**
 * Filteri Filmova i Serija na mestu mehurica sekcija (ista visina): povratak na sekcije, Sve i logoi servisa,
 * svi vidljivi odjednom u dva reda.
 */
@Composable
fun ServiceFilters(s: RStrings, title: String, selected: String, onSelect: (String) -> Unit, onBack: () -> Unit) {
    val cells: List<@Composable (Modifier) -> Unit> = listOf(
        @Composable { m: Modifier ->
            Cell(false, onBack, m) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Glyph(Icons.AutoMirrored.Rounded.ArrowBack, 17.dp, 0.9f)
                    BasicText(title, style = label(8f, FontWeight.SemiBold, alpha = 0.75f, spacing = 0.6f), maxLines = 1)
                }
            }
        },
        @Composable { m: Modifier -> Cell(selected == "all", { onSelect("all") }, m) { BasicText(s.all, style = label(12f, FontWeight.SemiBold, alpha = 0.92f, spacing = 1.1f), maxLines = 1) } },
    ) + SERVICES.map { v ->
        @Composable { m: Modifier ->
            Cell(selected == v.code, { onSelect(v.code) }, m) {
                Image(painterResource(v.logo), v.name, Modifier.size(v.width, v.height), contentScale = ContentScale.Fit)
            }
        }
    }
    Column(Modifier.fillMaxWidth().height(100.dp), verticalArrangement = Arrangement.spacedBy(GAP)) {
        cells.chunked(5).forEach { row ->
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(GAP)) {
                row.forEach { it(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Cell(selected: Boolean, onTap: () -> Unit, modifier: Modifier, content: @Composable BoxScope.() -> Unit) {
    val lit by animateFloatAsState(if (selected) 1f else 0f, tween(220), label = "filter")
    RemoteKey(SHAPE, onDown = {}, onUp = onTap, modifier = modifier.fillMaxSize(), bubble = true) {
        if (lit > 0f) Box(Modifier.matchParentSize().glass(SHAPE, lit, 0.7f * lit))
        content()
    }
}
