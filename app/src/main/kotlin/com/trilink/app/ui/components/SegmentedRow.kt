package com.trilink.app.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

internal val SegmentedRowSpacing = 3.dp

@Composable
internal fun SegmentedRow(
    first: Boolean,
    last: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val rest = 4.dp
    val outer = 16.dp
    val inner by animateDpAsState(
        targetValue = if (pressed && !(first && last)) outer else rest,
        animationSpec =
            if (pressed) {
                MaterialTheme.motionScheme.fastSpatialSpec()
            } else {
                MaterialTheme.motionScheme.defaultSpatialSpec()
            },
        label = "segmented row corners",
    )
    val radius = inner.coerceIn(rest, outer)
    val top = if (first) outer else radius
    val bottom = if (last) outer else radius
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
        interactionSource = interactionSource,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom),
        content = content,
    )
}
