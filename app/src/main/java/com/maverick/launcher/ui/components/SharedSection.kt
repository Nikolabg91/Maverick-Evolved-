package com.maverick.launcher.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalAnimatedScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Deljena granica izmedju ekrana (npr. mehur na pocetnom -> krug gore levo). */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedSection(key: String): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val animated = LocalAnimatedScope.current ?: return this
    return with(shared) {
        this@sharedSection.sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = animated,
            boundsTransform = { _, _ -> spring(dampingRatio = 0.8f, stiffness = 220f) },
            resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds(ContentScale.Fit),
        )
    }
}
