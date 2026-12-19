package com.maverick.launcher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Staticna staklena pilula (za gornju traku i natpise). */
@Composable
fun GlassPill(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 9.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val outline = remember { OutlineBuilder(64) }
    Row(
        modifier = modifier
            .drawBehind {
                val path = outline.stadium(center.x, center.y, size.width / 2f, size.height / 2f)
                drawGlass(path, center.x, center.y, size.width / 2f, size.height / 2f, Color.White, 0f)
            }
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** Mali stakleni krug sa ikonicom (WiFi, BT...). */
@Composable
fun GlassCircle(size: Dp = 40.dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val outline = remember { OutlineBuilder(32) }
    Box(
        modifier = modifier
            .size(size)
            .drawBehind {
                val r = this.size.minDimension / 2f
                val path = outline.stadium(center.x, center.y, r, r)
                drawGlass(path, center.x, center.y, r, r, Color.White, 0f)
            },
        contentAlignment = Alignment.Center,
    ) { content() }
}
