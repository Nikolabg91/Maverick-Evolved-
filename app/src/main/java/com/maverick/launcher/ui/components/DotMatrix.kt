package com.maverick.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val GLYPHS: Map<Char, Array<String>> = mapOf(
    '0' to arrayOf("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
    '1' to arrayOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
    '2' to arrayOf("01110", "10001", "00001", "00010", "00100", "01000", "11111"),
    '3' to arrayOf("11111", "00010", "00100", "00010", "00001", "10001", "01110"),
    '4' to arrayOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
    '5' to arrayOf("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
    '6' to arrayOf("00110", "01000", "10000", "11110", "10001", "10001", "01110"),
    '7' to arrayOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
    '8' to arrayOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
    '9' to arrayOf("01110", "10001", "10001", "01111", "00001", "00010", "01100"),
    ':' to arrayOf("0", "0", "1", "0", "1", "0", "0"),
    '-' to arrayOf("00000", "00000", "00000", "11111", "00000", "00000", "00000"),
)
private val BLANK = arrayOf("000", "000", "000", "000", "000", "000", "000")

/** Tekst ispisan tackicama (5x7), za sat. */
@Composable
fun DotMatrixText(text: String, modifier: Modifier = Modifier, dot: Dp = 3.dp, color: Color = Color.White) {
    val pitch = dot * 1.45f
    val cols = text.sumOf { (GLYPHS[it] ?: BLANK)[0].length } + (text.length - 1).coerceAtLeast(0)
    Canvas(modifier.size(width = pitch * cols, height = pitch * 7)) {
        val p = pitch.toPx()
        val rad = dot.toPx() / 2f
        var x = 0
        for (ch in text) {
            val glyph = GLYPHS[ch] ?: BLANK
            val w = glyph[0].length
            for (row in 0 until 7) for (col in 0 until w) {
                val lit = glyph[row][col] == '1'
                if (!lit && ch == ':') continue
                drawCircle(
                    color = if (lit) color else color.copy(alpha = 0.07f),
                    radius = rad,
                    center = Offset((x + col) * p + p / 2f, row * p + p / 2f),
                )
            }
            x += w + 1
        }
    }
}
