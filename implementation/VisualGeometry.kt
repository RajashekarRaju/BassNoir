package bassnoir.reference

import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

// Reference viewBox coordinates; scale independently to real Canvas bounds.
fun heroY(
    x: Float,
    index: Int,
    energy: Float,
    depth: Int,
    phase: Float,
): Float {
    val u = x / 390f
    val p = index / 41f
    val a = energy.coerceIn(0f, 1f)
    return 151f + (p - .5f) * (21f + a * 85f) +
        a * (
            .52f + depth.coerceIn(0, 100) * .007f
        ) *
        (
            40f *
                sin(u * 8.5f - phase + p * 1.7f) + 18f * cos(u * 13f + phase * .65f + p * 3f) +
                11f * sin(u * 5f + phase * .55f + p * 4f)
        ) +
        1.7f * sin(u * 7f + p)
}

fun depthY(
    x: Float,
    index: Int,
): Float {
    val u = (x / 320f).coerceIn(0f, 1f)
    val p = index / 14f - .5f
    return 50f + p * (
        7f + 69f * u.pow(1.35f)
    ) + (2f + u * 4f) * sin(u * 10f + p * 3f)
}

fun markerX(
    percent: Int,
    start: Float,
    end: Float,
): Float {
    return start + (end - start) * percent.coerceIn(0, 100) / 100f
}

fun valueAt(
    x: Float,
    start: Float,
    end: Float,
): Int {
    return if (end <= start) {
        0
    } else {
        (
            ((x - start) / (end - start)).coerceIn(0f, 1f) * 100f
        ).roundToInt()
    }
}
