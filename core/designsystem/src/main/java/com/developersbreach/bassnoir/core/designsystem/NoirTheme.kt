package com.developersbreach.bassnoir.core.designsystem

import android.icu.util.ULocale
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontVariation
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
    val DisabledAction = Color(0xFF302435)
    val SwitchTrackOn = Color(0xFF2B1C31)
    val SwitchOffThumb = Color(0xFF8D759C)
    val SwitchDisabledThumb = Color(0xFF605265)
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
    val Stroke = 1.dp
    val Icon = 20.dp
    val ControlPadding = 12.dp
    val RowTextGap = 4.dp
    val ActionLabelInset = 48.dp
    val ActionAccentMaxWidth = 108.dp
    val SwitchTrackWidth = 72.dp
    val SwitchTrackHeight = 28.dp
    val SwitchThumbSize = 22.dp
    val SwitchThumbInset = 3.dp
    val SwitchStringStroke = .8.dp
    val SectionHeadingMaxWidth = 240.dp
    val StepGap = 6.dp
    val ProgressStroke = 4.dp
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

private val displayFamily = FontFamily(Font(R.font.noir_audiowide))

@OptIn(ExperimentalTextApi::class)
private val interfaceFamily = FontFamily(
    Font(
        R.font.noir_comfortaa,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        R.font.noir_comfortaa,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
    ),
    Font(
        R.font.noir_comfortaa,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
)

private val typography = Typography(
    displayMedium = TextStyle(
        fontFamily = displayFamily,
        fontSynthesis = FontSynthesis.None,
        fontWeight = FontWeight.Normal,
        fontSize = 35.sp,
        lineHeight = 39.sp,
        letterSpacing = (-.8).sp,
    ),
    displayLarge = TextStyle(
        fontFamily = displayFamily,
        fontSynthesis = FontSynthesis.None,
        fontWeight = FontWeight.Normal,
        fontSize = 34.sp,
        lineHeight = 41.sp,
        letterSpacing = (-.65).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = displayFamily,
        fontSynthesis = FontSynthesis.None,
        fontWeight = FontWeight.Normal,
        fontSize = 28.sp,
        lineHeight = NoirSpacing.HeroLineHeight,
        letterSpacing = (-.25).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = displayFamily,
        fontSynthesis = FontSynthesis.None,
        fontSize = 22.sp,
        lineHeight = 29.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = interfaceFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 19.sp,
        lineHeight = 25.sp,
    ),
    bodyLarge = TextStyle(fontFamily = interfaceFamily, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = interfaceFamily, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = interfaceFamily, fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(
        fontFamily = interfaceFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
)

private val depthValueStyle = TextStyle(
    fontFamily = displayFamily,
    fontSynthesis = FontSynthesis.None,
    fontSize = 35.sp,
    lineHeight = 42.sp,
    letterSpacing = (-1).sp,
    fontFeatureSettings = "tnum",
)

@Composable
internal fun noirDepthValueStyle(): TextStyle {
    return if (usesNoirFonts()) depthValueStyle else depthValueStyle.copy(fontFamily = FontFamily.Default)
}

@Composable
private fun usesNoirFonts(): Boolean {
    val locale = LocalConfiguration.current.locales[0]
    return ULocale.addLikelySubtags(ULocale.forLocale(locale)).script == "Latn"
}

private val fallbackTypography = typography.copy(
    displayMedium = typography.displayMedium.copy(fontFamily = FontFamily.Default),
    displayLarge = typography.displayLarge.copy(fontFamily = FontFamily.Default),
    headlineMedium = typography.headlineMedium.copy(fontFamily = FontFamily.Default),
    titleLarge = typography.titleLarge.copy(fontFamily = FontFamily.Default),
    titleMedium = typography.titleMedium.copy(fontFamily = FontFamily.Default),
    bodyLarge = typography.bodyLarge.copy(fontFamily = FontFamily.Default),
    bodyMedium = typography.bodyMedium.copy(fontFamily = FontFamily.Default),
    bodySmall = typography.bodySmall.copy(fontFamily = FontFamily.Default),
    labelLarge = typography.labelLarge.copy(fontFamily = FontFamily.Default),
)

@Composable
fun NoirTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = colors,
        typography = if (usesNoirFonts()) typography else fallbackTypography,
        shapes = Shapes(
            small = RoundedCornerShape(8.dp),
            medium = RoundedCornerShape(14.dp),
            large = RoundedCornerShape(24.dp),
        ),
        content = content,
    )
}
