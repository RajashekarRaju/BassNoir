package com.developersbreach.bassnoir.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object NoirColors {

    val Background = Color(0xFF100B15)
    val Edge = Color(0xFF0D0A11)
    val Center = Color(0xFF1B1021)
    val DormantCenter = Color(0xFF17111D)
    val DormantEdge = Color(0xFF0E0B13)
    val Text = Color(0xFFF2EBF4)
    val Muted = Color(0xFFB6A7BF)
    val Quiet = Color(0xFF94839F)
    val Violet = Color(0xFFC698D9)
    val Amber = Color(0xFFDFA47E)
    val Line = Color(0xFF372B3E)
    val Surface = Color(0xFF211827)
    val Warning = Color(0xFFE7B48D)
    val DepthValue = Color(0xFFE5C0DC)
    val DepthTrack = Color(0xFF49384F)
    val RouteText = Color(0xFFE1D3E8)
    val Ribbon = arrayOf(
        0f to Color(0xFF733C95),
        .36f to Color(0xFFA45FBA),
        .74f to Color(0xFFDB8D75),
        1f to Color(0xFF70348F),
    )
    val MutedRibbon = arrayOf(
        0f to Color(0xFF4D3D59),
        .36f to Color(0xFF66546E),
        .74f to Color(0xFF74647C),
        1f to Color(0xFF4E3D59),
    )
}

object NoirSpacing {

    val Compact = 18.dp
    val Content = 25.dp
    val Section = 24.dp
    val Target = 48.dp
    val ContentWidth = 600.dp
    val HeroLineHeight = 34.sp
}

object NoirMotion {

    const val RibbonTransitionMillis = 550
}

private val colors = darkColorScheme(
    primary = NoirColors.Violet,
    onPrimary = NoirColors.Background,
    secondary = NoirColors.Muted,
    tertiary = NoirColors.Amber,
    background = NoirColors.Background,
    onBackground = NoirColors.Text,
    surface = NoirColors.Surface,
    onSurface = NoirColors.Text,
    onSurfaceVariant = NoirColors.Muted,
    surfaceContainer = NoirColors.Surface,
    outline = NoirColors.Quiet,
    outlineVariant = NoirColors.Line,
    error = NoirColors.Warning,
)

private val typography = Typography(
    displayMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 35.sp,
        lineHeight = 39.sp,
        letterSpacing = (-.8).sp,
    ),
    displayLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 41.sp,
        letterSpacing = (-.65).sp,
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = NoirSpacing.HeroLineHeight,
        letterSpacing = (-.25).sp,
    ),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 23.sp, lineHeight = 29.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 19.sp, lineHeight = 25.sp),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
)

val DepthValueStyle = TextStyle(
    fontSize = 35.sp,
    lineHeight = 42.sp,
    letterSpacing = (-1).sp,
    fontFeatureSettings = "tnum",
)

@Composable
fun NoirTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = colors,
        typography = typography,
        shapes = Shapes(
            small = RoundedCornerShape(8.dp),
            medium = RoundedCornerShape(14.dp),
            large = RoundedCornerShape(24.dp),
        ),
        content = content,
    )
}
