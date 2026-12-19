package com.maverick.launcher.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text

@Composable
fun BubbleLabel(icon: ImageVector, label: String, subtitle: String? = null, compact: Boolean = false) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = 0.92f), modifier = Modifier.size(if (compact) 54.dp else 64.dp))
        Spacer(Modifier.height(if (compact) 10.dp else 12.dp))
        com.maverick.launcher.ui.components.FitText(
            text = label,
            style = (if (compact) MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp) else MaterialTheme.typography.titleLarge)
                .copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
            color = Color.White,
            modifier = Modifier.padding(horizontal = 18.dp),
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.6f),
            )
        }
    }
}
