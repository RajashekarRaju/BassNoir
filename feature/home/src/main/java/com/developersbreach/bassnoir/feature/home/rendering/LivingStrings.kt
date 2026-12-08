package com.developersbreach.bassnoir.feature.home.rendering

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.developersbreach.bassnoir.core.designsystem.NoirColors
import com.developersbreach.bassnoir.core.designsystem.NoirMotion
import com.developersbreach.bassnoir.feature.home.HeroVisual
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first

@Composable
internal fun LivingStrings(
    status: HeroVisual,
    depth: Int,
    motion: Boolean,
    modifier: Modifier = Modifier,
) {
    val targetEnergy = when (status) {
        HeroVisual.Dormant, HeroVisual.Releasing -> 0f
        HeroVisual.Awakening -> .38f
        HeroVisual.Awakened -> 1f
        HeroVisual.Waiting -> .22f
        HeroVisual.Unavailable -> .06f
        HeroVisual.Interrupted -> .12f
    }
    val energy = if (motion) {
        animateFloatAsState(targetEnergy, tween(NoirMotion.RibbonTransitionMillis), label = "Ribbon lift")
    } else {
        rememberUpdatedState(targetEnergy)
    }
    val latestDepth = rememberUpdatedState(depth)
    // Let the ribbon settle from the last drawn shape when the Awakened phase clock stops.
    val phase = remember {
        mutableDoubleStateOf(RibbonGeometry.AnchorPhase)
    }
    val drifting = motion && status == HeroVisual.Awakened
    LaunchedEffect(drifting) {
        if (!drifting) return@LaunchedEffect
        val durationScale = coroutineContext[MotionDurationScale]
        var previousFrame = 0L
        while (true) {
            if ((durationScale?.scaleFactor ?: 1f) == 0f) {
                previousFrame = 0L
                snapshotFlow { durationScale?.scaleFactor ?: 1f }.first { it > 0f }
            }
            val frame = withFrameNanos { it }
            val scale = durationScale?.scaleFactor ?: 1f
            val previous = previousFrame
            if (previous != 0L && scale > 0f) {
                val seconds = ((frame - previous) / 1e9).coerceAtMost(.05)
                phase.doubleValue = RibbonGeometry.advance(phase.doubleValue, seconds / scale)
            }
            previousFrame = frame
        }
    }

    Spacer(
        modifier.drawWithCache {
            val paths = List(RibbonGeometry.Strings) { Path() }
            val x = FloatArray(RibbonGeometry.Samples) {
                RibbonGeometry.fraction(it) * size.width
            }
            val y = FloatArray(RibbonGeometry.Samples)
            val scaleY = size.height / RibbonGeometry.ReferenceHeight
            val gradients = Array(33) { step ->
                val blend = ((step / 32f - .12f) / .35f).coerceIn(0f, 1f)
                val stops = Array(NoirColors.Ribbon.size) { i ->
                    val (offset, color) = NoirColors.Ribbon[i]
                    offset to lerp(NoirColors.MutedRibbon[i].second, color, blend)
                }
                Brush.horizontalGradient(*stops, endX = size.width)
            }
            val strokes = Array(33) {
                Stroke((.65f + .23f * it / 32f).dp.toPx())
            }
            var lastEnergy = Float.NaN
            var lastPhase = Double.NaN
            var lastDepth = -1
            onDrawBehind {
                val amount = energy.value
                val currentPhase = phase.doubleValue
                val currentDepth = latestDepth.value
                if (amount != lastEnergy || currentPhase != lastPhase || (amount > 0f && currentDepth != lastDepth)) {
                    paths.forEachIndexed { index, path ->
                        RibbonGeometry.fillRow(index, amount, currentDepth, currentPhase, y)
                        path.rewind()
                        path.moveTo(x[0], y[0] * scaleY)
                        for (sample in 1 until x.size) {
                            path.lineTo(x[sample], y[sample] * scaleY)
                        }
                    }
                    lastEnergy = amount
                    lastPhase = currentPhase
                    lastDepth = currentDepth
                }
                val step = (amount * 32f).roundToInt()
                paths.forEachIndexed { index, path ->
                    val opacity = (.4f + index / (RibbonGeometry.Strings - 1f) * .52f) * (.55f + amount * .45f)
                    drawPath(path, gradients[step], alpha = opacity, style = strokes[step])
                }
            }
        },
    )
}
