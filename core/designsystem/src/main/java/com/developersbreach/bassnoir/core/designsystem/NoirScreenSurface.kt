package com.developersbreach.bassnoir.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.scale
import kotlin.math.hypot

@Composable
fun NoirScreenSurface(
    dormant: Boolean,
    motion: Boolean,
    content: @Composable () -> Unit,
) {
    val backdrop = homeBackdrop(dormant = dormant, motion = motion)
    NoirTheme {
        CompositionLocalProvider(LocalContentColor provides NoirColors.Text) {
            Box(
                Modifier
                    .fillMaxSize()
                    .then(backdrop)
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                contentAlignment = Alignment.TopCenter,
            ) { content() }
        }
    }
}

@Composable
private fun homeBackdrop(
    dormant: Boolean,
    motion: Boolean,
): Modifier {
    val target = if (dormant) 1f else 0f
    val mix = if (motion) {
        animateFloatAsState(target, tween(NoirMotion.RibbonTransitionMillis), label = "Home backdrop")
    } else {
        rememberUpdatedState(target)
    }
    return Modifier.drawWithCache {
        val awake = Brush.radialGradient(
            0f to NoirColors.Center,
            .56f to NoirColors.Background,
            1f to NoirColors.Edge,
            center = Offset(.55f, .40f),
            radius = hypot(.55f, .60f),
        )
        val resting = Brush.radialGradient(
            0f to NoirColors.DormantCenter,
            .75f to NoirColors.DormantEdge,
            center = Offset(.50f, .45f),
            radius = hypot(.50f, .55f),
        )
        onDrawBehind {
            val opacity = mix.value
            scale(size.width, size.height, pivot = Offset.Zero) {
                if (opacity < 1f) {
                    drawRect(awake, size = Size(1f, 1f))
                }
                if (opacity > 0f) {
                    drawRect(resting, size = Size(1f, 1f), alpha = opacity)
                }
            }
        }
    }
}
