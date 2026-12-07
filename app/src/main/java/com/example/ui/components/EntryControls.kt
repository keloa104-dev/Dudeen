package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.*

@Composable
internal fun Modifier.entryFrame(): Modifier = this
    .heightIn(min = ControlMetrics.primary)
    .clip(ControlMetrics.shape)
    .background(GeoSurfaceVariant)
    .border(1.dp, GeoBorder, ControlMetrics.shape)
    .padding(horizontal = 8.dp, vertical = 4.dp)

@Composable
internal fun EntryAction(label: String, tag: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.heightIn(min = ControlMetrics.primary).testTag(tag),
        shape = ControlMetrics.shape, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer)) {
        DialogSingleLineButtonText(text = label)
    }
}
