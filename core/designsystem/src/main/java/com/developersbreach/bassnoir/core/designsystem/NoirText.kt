package com.developersbreach.bassnoir.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp

enum class NoirTextRole {
    Hero,
    Headline,
    Lead,
    ScreenTitle,
    Section,
    Body,
    Detail,
    Route,
    Label,
}

@Composable
fun NoirText(
    text: String,
    role: NoirTextRole,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
    textDecoration: TextDecoration? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    val type = MaterialTheme.typography
    val style = when (role) {
        NoirTextRole.Hero -> type.headlineMedium
        NoirTextRole.Headline -> type.displayMedium
        NoirTextRole.Lead -> type.bodyLarge
        NoirTextRole.ScreenTitle -> type.titleLarge
        NoirTextRole.Section -> type.titleMedium
        NoirTextRole.Body -> type.bodyMedium
        NoirTextRole.Detail -> type.bodySmall
        NoirTextRole.Label -> type.labelLarge
        NoirTextRole.Route -> type.bodyMedium.copy(fontWeight = FontWeight.Medium)
    }
    Text(
        text,
        modifier,
        color = color,
        textAlign = textAlign,
        textDecoration = textDecoration,
        maxLines = maxLines,
        overflow = overflow,
        style = style,
    )
}

@Composable
fun NoirWordmark(
    first: String,
    last: String,
    modifier: Modifier = Modifier,
) {
    val label = buildAnnotatedString {
        append(first)
        append(' ')
        withStyle(SpanStyle(color = NoirColors.Violet)) {
            append(last)
        }
    }
    Text(label, modifier, style = MaterialTheme.typography.displayLarge)
}

@Composable
fun NoirDepthValue(
    value: String,
    percentSymbol: Char,
    active: Boolean,
) {
    val symbolIndex = value.indexOf(percentSymbol)
    val label = if (symbolIndex < 0) {
        AnnotatedString(value)
    } else {
        buildAnnotatedString {
            append(value)
            addStyle(SpanStyle(fontSize = 16.sp, color = NoirColors.Muted), symbolIndex, symbolIndex + 1)
        }
    }
    Text(label, style = noirDepthValueStyle(), color = if (active) NoirColors.DepthValue else NoirColors.Muted)
}
