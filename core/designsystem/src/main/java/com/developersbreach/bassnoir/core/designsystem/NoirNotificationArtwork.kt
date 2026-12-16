package com.developersbreach.bassnoir.core.designsystem

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.compose.ui.graphics.toArgb
import kotlin.math.sin

/** Reference-style static background. Decorative only; never signal or processing evidence. */
object NoirNotificationArtwork {

    val accent: Int get() = NoirColors.Violet.toArgb()
    val warning: Int get() = NoirColors.Warning.toArgb()
    val text: Int get() = NoirColors.Text.toArgb()
    val secondaryText: Int get() = NoirColors.RouteText.toArgb()
    val background: Bitmap by lazy { render(interrupted = false) }
    val interruptedBackground: Bitmap by lazy { render(interrupted = true) }

    private fun render(
        interrupted: Boolean,
    ): Bitmap {
        val width = 780f
        val height = 96f
        val tint = if (interrupted) warning else accent
        val bitmap = Bitmap.createBitmap(width.toInt(), height.toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.1f
        paint.shader = LinearGradient(
            0f,
            0f,
            width,
            0f,
            intArrayOf(Color.TRANSPARENT, (tint and 0x00FFFFFF) or 0x18000000, tint, Color.TRANSPARENT),
            floatArrayOf(0f, .4f, .76f, 1f),
            Shader.TileMode.CLAMP,
        )
        repeat(42) { index ->
            val p = index / 41f
            val path = Path()
            repeat(197) { sample ->
                val u = sample / 196f
                val envelope = sin(u * Math.PI).toFloat()
                val y = height * .65f - height * .26f * sin(u * 7f - 3.7f) * u +
                    (p - .5f) * height * .14f * envelope * sin(u * 5f + p * .8f)
                if (sample == 0) path.moveTo(0f, y) else path.lineTo(u * width, y)
            }
            paint.alpha = 70 + (p * 125).toInt()
            canvas.drawPath(path, paint)
        }
        return bitmap
    }
}
