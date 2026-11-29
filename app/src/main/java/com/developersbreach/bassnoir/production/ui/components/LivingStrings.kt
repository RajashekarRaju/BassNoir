package com.developersbreach.bassnoir.production.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.developersbreach.bassnoir.production.domain.PlaybackStatus
import com.developersbreach.bassnoir.production.ui.theme.NoirColors
import com.developersbreach.bassnoir.production.ui.theme.NoirMotion
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun LivingStrings(status: PlaybackStatus, depth: Int, motion: Boolean, modifier: Modifier = Modifier) {
    val targetEnergy = when (status) {
        PlaybackStatus.Dormant -> 0f
        PlaybackStatus.Awakening -> .38f
        PlaybackStatus.Awakened -> 1f
        PlaybackStatus.Waiting -> .22f
        PlaybackStatus.Unavailable -> .06f
        PlaybackStatus.Interrupted -> .12f
    }
    val animatedEnergy = if (motion) {
        animateFloatAsState(targetEnergy, tween(NoirMotion.RibbonTransitionMillis), label = "Ribbon lift")
    } else {
        null
    }
    val phase = if (motion && status == PlaybackStatus.Awakened) {
        rememberInfiniteTransition(label = "Living Strings").animateFloat(
            initialValue = 1.4f,
            targetValue = 1.4f + NoirMotion.RibbonPhaseTravel,
            animationSpec = infiniteRepeatable(tween(NoirMotion.RibbonCycleMillis, easing = LinearEasing)),
            label = "Ribbon phase",
        )
    } else {
        null
    }

    Box(modifier.drawWithCache {
        val paths = List(42) { Path() }
        val normal = Brush.horizontalGradient(*NoirColors.Ribbon, endX = size.width)
        val muted = Brush.horizontalGradient(*NoirColors.MutedRibbon, endX = size.width)
        var lastEnergy = -1f
        var lastPhase = Float.NaN
        var stroke = Stroke(.65.dp.toPx())
        onDrawBehind {
            val energy = animatedEnergy?.value ?: targetEnergy
            val currentPhase = phase?.value ?: 1.4f
            if (energy != lastEnergy || currentPhase != lastPhase) {
                val amplitude = energy * (.52f + depth * .007f)
                paths.forEachIndexed { index, path ->
                    val p = index / 41f
                    val center = 151f + (p - .5f) * (21f + energy * 85f)
                    path.rewind()
                    for (sample in 0..195) {
                        val u = sample / 195f
                        val y = center + amplitude * (
                            40f * sin(u * 8.5f - currentPhase + p * 1.7f) +
                                18f * cos(u * 13f + currentPhase * .65f + p * 3f) +
                                11f * sin(u * 5f + currentPhase * .55f + p * 4f)
                            ) + 1.7f * sin(u * 7f + p)
                        val x = u * size.width
                        val scaledY = y * size.height / 352f
                        if (sample == 0) path.moveTo(x, scaledY) else path.lineTo(x, scaledY)
                    }
                }
                if (energy != lastEnergy) stroke = Stroke((.65f + energy * .23f).dp.toPx())
                lastEnergy = energy
                lastPhase = currentPhase
            }
            paths.forEachIndexed { index, path ->
                val opacity = (.4f + index / 41f * .52f) * (.55f + energy * .45f)
                drawPath(path, if (energy < .15f) muted else normal, alpha = opacity, style = stroke)
            }
        }
    })
}
