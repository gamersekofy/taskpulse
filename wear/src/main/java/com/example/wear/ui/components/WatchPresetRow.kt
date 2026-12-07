package com.example.wear.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text

/**
 * A row of equal-width preset chips (deadline / schedule shortcuts).
 *
 * Previously each call site built its own `Row` of weighted `Button`s whose label used
 * `maxLines = 1` with the default (start) alignment and the Button's full content padding. In a
 * four-chip row on a watch that clipped labels — "2 Wk" rendered as "2" — and mixed label lengths
 * looked misaligned. This helper shrinks the horizontal content padding and centres every label.
 *
 * Callers apply `Modifier.transformedHeight(...)` themselves, since that requires the lazy item
 * scope.
 */
@Composable
fun WatchPresetRow(
    options: List<Pair<String, Boolean>>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { index, (label, selected) ->
            Button(
                onClick = { onSelect(index) },
                colors = if (selected) {
                    ButtonDefaults.buttonColors()
                } else {
                    ButtonDefaults.filledTonalButtonColors()
                },
                // Default button padding is wide enough to squeeze a short label out of a 4-up row.
                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    // Keep "2 Wk" intact rather than dropping the unit.
                    softWrap = false,
                    overflow = TextOverflow.Visible,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
