package com.developersbreach.bassnoir.core.designsystem

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

@Composable
fun NoirIconButton(
    label: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    IconButton(
        onClick,
        Modifier
            .size(NoirSpacing.Target)
            .semantics { contentDescription = label },
    ) {
        icon()
    }
}

@Composable
fun NoirPrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick,
        modifier.heightIn(min = NoirSpacing.Target),
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
    ) {
        Text(label)
    }
}

@Composable
fun NoirNotice(
    message: String,
    warning: Boolean,
    modifier: Modifier = Modifier,
) {
    Text(
        message,
        modifier,
        style = MaterialTheme.typography.bodyLarge,
        color = if (warning) NoirColors.Warning else NoirColors.Muted,
    )
}
