package com.maverick.launcher.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.isSpecified
import androidx.tv.material3.Text

/**
 * Tekst koji se smanjuje dok ne stane (dugi natpisi zabavnih jezika, npr. "Configure, you must").
 * Velicina se racuna odmah (TextMeasurer), u istom prolazu, pa nema treperenja. Ispod [minScale] se ne smanjuje.
 */
@Composable
fun FitText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    maxLines: Int = 1,
    textAlign: TextAlign? = null,
    minScale: Float = 0.45f,
) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val maxW = constraints.maxWidth
        val fitted = remember(text, style, maxW, maxLines) {
            var s = 1f
            while (s > minScale) {
                val r = measurer.measure(
                    text, style.scaled(s), overflow = TextOverflow.Clip, softWrap = maxLines > 1, maxLines = maxLines,
                    constraints = Constraints(maxWidth = maxW),
                )
                if (!r.hasVisualOverflow) break
                s = (s * 0.9f).coerceAtLeast(minScale)
                if (s == minScale) break
            }
            style.scaled(s)
        }
        Text(
            text = text,
            color = color,
            style = fitted,
            maxLines = maxLines,
            softWrap = maxLines > 1,
            overflow = TextOverflow.Clip,
            textAlign = textAlign,
        )
    }
}

private fun TextStyle.scaled(s: Float) = if (s == 1f) this else copy(
    fontSize = if (fontSize.isSpecified) fontSize * s else fontSize,
    letterSpacing = if (letterSpacing.isSpecified) letterSpacing * s else letterSpacing,
    lineHeight = if (lineHeight.isSpecified) lineHeight * s else lineHeight,
)
