package com.maverick.launcher.data

import android.content.Intent
import androidx.compose.ui.graphics.ImageBitmap

data class AppInfo(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap,
    /** TV banner (16:9), ako ga aplikacija ima. */
    val banner: ImageBitmap?,
    val launchIntent: Intent,
    val activityName: String = "",
    val isAudio: Boolean = false,
)
