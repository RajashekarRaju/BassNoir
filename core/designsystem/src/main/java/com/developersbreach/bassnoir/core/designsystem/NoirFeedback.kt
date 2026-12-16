package com.developersbreach.bassnoir.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.window.Dialog

@Composable
fun NoirDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.widthIn(max = NoirSpacing.ContentWidth),
            color = NoirColors.Surface,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(NoirSpacing.Stroke, NoirColors.Line),
        ) {
            Column(
                Modifier.padding(NoirSpacing.Content),
                verticalArrangement = Arrangement.spacedBy(NoirSpacing.ControlPadding),
            ) {
                NoirText(text = title, role = NoirTextRole.ScreenTitle, modifier = Modifier.semantics { heading() })
                content()
            }
        }
    }
}

@Composable
fun NoirSnackbar(
    message: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = NoirColors.Surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(NoirSpacing.Stroke, NoirColors.Line),
    ) {
        Row(
            Modifier.padding(NoirSpacing.ControlPadding),
            horizontalArrangement = Arrangement.spacedBy(NoirSpacing.ControlPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NoirIcon(icon = NoirIcons.Info, modifier = Modifier.size(NoirSpacing.Icon), tint = NoirColors.Violet)
            NoirText(text = message, role = NoirTextRole.Body, color = NoirColors.Text)
        }
    }
}

@Composable
fun NoirProgress(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = modifier.fillMaxWidth().height(NoirSpacing.ProgressStroke),
        color = NoirColors.Violet,
        trackColor = NoirColors.Line,
    )
}

@Composable
fun NoirStepIndicator(
    step: Int,
    count: Int,
    modifier: Modifier = Modifier,
    completed: Boolean = false,
    description: String? = null,
) {
    require(count > 0 && step in 0 until count)
    Row(
        modifier.semantics {
            progressBarRangeInfo = ProgressBarRangeInfo(if (completed) 1f else (step + 1f) / count, 0f..1f, count - 1)
            description?.let { stateDescription = it }
        },
        horizontalArrangement = Arrangement.spacedBy(NoirSpacing.StepGap),
    ) {
        repeat(count) { index ->
            val color = when {
                completed || index == step -> NoirColors.Violet
                index < step -> NoirColors.Violet.copy(alpha = .45f)
                else -> NoirColors.Line
            }
            Box(Modifier.weight(1f).height(NoirSpacing.ProgressStroke).background(color, CircleShape))
        }
    }
}

@Composable
fun NoirCheckbox(
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Checkbox(
        checked = checked,
        onCheckedChange = onChange,
        enabled = enabled,
        colors = CheckboxDefaults.colors(
            checkedColor = NoirColors.Violet,
            uncheckedColor = NoirColors.Violet,
            checkmarkColor = NoirColors.Background,
        ),
    )
}

@Composable
fun NoirRadio(
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    RadioButton(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        colors = RadioButtonDefaults.colors(selectedColor = NoirColors.Violet, unselectedColor = NoirColors.Violet),
    )
}

@Composable
fun NoirChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            NoirText(
                text = label,
                role = NoirTextRole.Label,
                color = if (selected && enabled) NoirColors.Background else NoirColors.Text,
            )
        },
        enabled = enabled,
        shape = MaterialTheme.shapes.large,
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NoirColors.Violet),
    )
}
