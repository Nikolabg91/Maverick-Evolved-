package com.maverick.launcher.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maverick.launcher.ui.components.topFade
import com.maverick.launcher.ui.components.LocalHeaderBackground
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.maverick.launcher.data.AppInfo
import com.maverick.launcher.ui.Screen
import com.maverick.launcher.ui.components.LiveClock
import com.maverick.launcher.ui.components.SectionHeader

@Composable
fun AppsScreen(apps: List<AppInfo>, focusEnabled: Boolean, onLaunch: (AppInfo) -> Unit) {
    val first = remember { FocusRequester() }
    RestoreFocus(first, focusEnabled && apps.isNotEmpty(), apps.isNotEmpty())
    if (apps.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(com.maverick.launcher.ui.i18n.LocalStrings.current.noApps, color = Color.White.copy(alpha = 0.7f))
        }
        return
    }
    Column(Modifier.fillMaxSize()) {
    SectionHeader(screen = Screen.APPS, trailing = { LiveClock() })
    LazyVerticalGrid(
        modifier = Modifier.topFade(LocalHeaderBackground.current, 28.dp),
        columns = GridCells.Fixed(5),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        contentPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 28.dp, bottom = 140.dp),
    ) {
        itemsIndexed(apps, key = { _, app -> app.packageName }) { i, app ->
            AppTile(
                app = app,
                focusEnabled = focusEnabled,
                onClick = { onLaunch(app) },
                modifier = if (i == 0) Modifier.focusRequester(first) else Modifier,
            )
        }
    }
    }
}

@Composable
private fun AppTile(app: AppInfo, focusEnabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column {
        Card(
            onClick = onClick,
            modifier = modifier
                .focusProperties { canFocus = focusEnabled }
                .fillMaxWidth()
                .aspectRatio(16f / 9f),
            shape = CardDefaults.shape(RoundedCornerShape(20.dp)),
            colors = CardDefaults.colors(
                containerColor = Color.White.copy(alpha = 0.06f),
                focusedContainerColor = Color.White.copy(alpha = 0.14f),
            ),
            border = CardDefaults.border(
                border = Border(BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))),
                focusedBorder = Border(BorderStroke(2.dp, Color.White.copy(alpha = 0.75f))),
            ),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (app.banner != null) {
                    Image(app.banner, app.label, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Image(app.icon, app.label, modifier = Modifier.size(64.dp))
                }
            }
        }
        Text(
            text = app.label,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp, start = 4.dp),
        )
    }
}
