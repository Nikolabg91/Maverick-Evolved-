package com.maverick.launcher.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.maverick.launcher.R
import com.maverick.launcher.data.Provider

/**
 * Logo servisa za tamnu podlogu. [height] = visina u dp u baru servisa, podesena po logou da svi deluju iste velicine
 * (Disney+ i Apple su visoki, HBO Max i Netflix siroki).
 */
class ServiceLogo(@DrawableRes val image: Int, val height: Float)

private val LOGOS = mapOf(
    "netflix" to ServiceLogo(R.drawable.logo_netflix, 14f),
    "prime" to ServiceLogo(R.drawable.logo_prime, 18f),
    "apple" to ServiceLogo(R.drawable.logo_apple, 17f),
    "paramount" to ServiceLogo(R.drawable.logo_paramount, 17f),
    "hulu" to ServiceLogo(R.drawable.logo_hulu, 14f),
    "max" to ServiceLogo(R.drawable.logo_max, 11f),
    "disney" to ServiceLogo(R.drawable.logo_disney, 23f),
    "peacock" to ServiceLogo(R.drawable.logo_peacock, 16f),
)

/** null = servis nema logo (prikazuje se naziv). */
fun serviceLogo(provider: Provider): ServiceLogo? = LOGOS[provider.id]

@Composable
fun LogoImage(logo: ServiceLogo, name: String, modifier: Modifier = Modifier, scale: Float = 1f, alpha: Float = 1f) =
    Image(painterResource(logo.image), name, modifier.height((logo.height * scale).dp), contentScale = ContentScale.FillHeight, alpha = alpha)

/** Oznaka servisa na kartici: logo na tamnoj podlozi. */
@Composable
fun LogoTag(logo: ServiceLogo, name: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier.height(19.dp).background(Color(0xE00F0D0C), shape).border(0.5.dp, Color.White.copy(alpha = 0.18f), shape).padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center,
    ) { LogoImage(logo, name, scale = 0.72f) }
}
