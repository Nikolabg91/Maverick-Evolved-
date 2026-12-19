package com.maverick.launcher.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.maverick.launcher.ui.components.topFade
import com.maverick.launcher.ui.components.LocalHeaderBackground
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.maverick.launcher.ui.Screen
import com.maverick.launcher.ui.components.GlassChip
import com.maverick.launcher.ui.components.GlassPill
import com.maverick.launcher.ui.components.LiveClock
import com.maverick.launcher.ui.components.SectionHeader
import com.maverick.launcher.ui.screens.RestoreFocus
import com.maverick.launcher.ui.theme.Accents

/** Okvir pod-stranice podesavanja: krug sekcije gore levo + lista opcija. Prvi fokus ide na [first]. */
@Composable
fun SettingsPage(screen: Screen, first: FocusRequester, focusEnabled: Boolean, content: LazyListScope.() -> Unit) {
    RestoreFocus(first, focusEnabled)
    Column(Modifier.fillMaxSize()) {
        SectionHeader(screen = screen, trailing = { LiveClock() })
        LazyColumn(
            modifier = Modifier.topFade(LocalHeaderBackground.current, 28.dp),
            contentPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 28.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
}

@Composable
fun GroupTitle(text: String) {
    Text(
        text = text.uppercase(),
        color = Accents.Settings.copy(alpha = 0.9f),
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp,
        modifier = Modifier.padding(top = 8.dp),
    )
}

/** Red: naslov + opis levo, kontrole desno. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OptionRow(title: String, description: String? = null, labelWidth: Dp = 300.dp, content: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.width(labelWidth).padding(end = 16.dp)) {
            Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            if (description != null) {
                Text(description, color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp, lineHeight = 15.sp)
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) { content() }
    }
}

@Composable
fun Choice(
    label: String,
    selected: Boolean,
    focusEnabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    GlassChip(selected = selected, onClick = onClick, focusEnabled = focusEnabled, tint = Accents.Settings, modifier = modifier) {
        Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Ukljuceno / Iskljuceno. */
@Composable
fun Toggle(value: Boolean, on: String, off: String, focusEnabled: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    Choice(on, value, focusEnabled, modifier) { onChange(true) }
    Choice(off, !value, focusEnabled) { onChange(false) }
}

/** Stakleno tekstualno polje (na TV-u otvara tastaturu sistema). */
@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    focusEnabled: Boolean,
    modifier: Modifier = Modifier,
    width: Dp = 360.dp,
    keyboardType: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
    requester: FocusRequester? = null,
) {
    var focused by remember { mutableStateOf(false) }
    GlassPill(
        modifier = modifier.width(width),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 11.dp),
    ) {
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(placeholder, color = Color.White.copy(alpha = 0.4f), fontSize = 15.sp)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium),
                cursorBrush = SolidColor(Color.White),
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (requester != null) Modifier.focusRequester(requester) else Modifier)
                    .focusProperties { canFocus = focusEnabled }
                    .onFocusChanged { focused = it.isFocused },
            )
        }
        if (focused) Box(Modifier.size(8.dp).background(Color.White.copy(alpha = 0.8f), RoundedCornerShape(50)))
    }
}

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp, lineHeight = 16.sp, modifier = modifier)
}

@Composable
fun StatusText(ok: Boolean, text: String) {
    // Ista visina kao Choice (padding 10 + 1 dp okvir + tekst 15 sp), da stoji u liniji sa dugmicima.
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, end = 8.dp, top = 11.dp, bottom = 11.dp)) {
        Box(Modifier.size(10.dp).background(if (ok) Color(0xFF4CD07D) else Color(0xFFFF6B5A), RoundedCornerShape(50)))
        Spacer(Modifier.width(8.dp))
        Text(text, color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp)
    }
}
