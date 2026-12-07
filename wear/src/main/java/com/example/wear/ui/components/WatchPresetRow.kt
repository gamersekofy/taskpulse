package com.example.wear.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text

/** A preset chip: either a short text label or an icon. */
sealed interface WatchPresetOption {
    data class Label(val text: String) : WatchPresetOption
    data class Glyph(val icon: ImageVector, val contentDescription: String) : WatchPresetOption
}

data class WatchPresetItem(
    val option: WatchPresetOption,
    val selected: Boolean
)

/**
 * A row of equal-width preset chips (deadline / schedule shortcuts).
 *
 * Labels are centred and the horizontal content padding is shrunk so a four-up row on a watch
 * does not clip short labels — "2 Wk" previously rendered as "2". Chips may render a [Icon]
 * instead of text, which is used for the "Custom" deadline chip since the word crowded the
 * button.
 */
@Composable
fun WatchPresetRow(
    options: List<WatchPresetItem>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { index, item ->
            Button(
                onClick = { onSelect(index) },
                colors = if (item.selected) {
                    ButtonDefaults.buttonColors()
                } else {
                    ButtonDefaults.filledTonalButtonColors()
                },
                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
                modifier = Modifier.weight(1f)
            ) {
                when (val option = item.option) {
                    is WatchPresetOption.Label -> Text(
                        text = option.text,
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        // Keep "2 Wk" intact rather than dropping the unit.
                        softWrap = false,
                        overflow = TextOverflow.Visible,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // The Button content slot is a Row, so a bare Icon sat against the start
                    // edge of the pill. Centre it explicitly to match the text chips.
                    is WatchPresetOption.Glyph -> Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = option.icon,
                            contentDescription = option.contentDescription,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
