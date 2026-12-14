package com.rulvix.ui.util

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints

/**
 * App-owned wrapping row. Replaces androidx.compose.foundation.layout.FlowRow, whose binary
 * signature differs between Compose versions and crashed at runtime with NoSuchMethodError.
 * Children wrap to a new line when they do not fit and are centered vertically inside their row.
 */
@Composable
fun FlowRow(
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable () -> Unit
) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val hSpacing = horizontalArrangement.spacing.roundToPx()
        val vSpacing = verticalArrangement.spacing.roundToPx()
        val bounded = constraints.maxWidth != Constraints.Infinity
        val childConstraints = Constraints(maxWidth = constraints.maxWidth, maxHeight = constraints.maxHeight)
        val placeables = measurables.map { it.measure(childConstraints) }

        val rows = ArrayList<MutableList<Placeable>>()
        var current = ArrayList<Placeable>()
        var currentWidth = 0
        for (p in placeables) {
            val needed = if (current.isEmpty()) p.width else currentWidth + hSpacing + p.width
            if (current.isNotEmpty() && bounded && needed > constraints.maxWidth) {
                rows.add(current)
                current = ArrayList()
                current.add(p)
                currentWidth = p.width
            } else {
                current.add(p)
                currentWidth = needed
            }
        }
        if (current.isNotEmpty()) rows.add(current)

        val rowWidths = rows.map { r -> r.sumOf { it.width } + hSpacing * (r.size - 1).coerceAtLeast(0) }
        val rowHeights = IntArray(rows.size) { i -> rows[i].maxOfOrNull { it.height } ?: 0 }

        val widest = rowWidths.maxOrNull() ?: 0
        val width = widest.coerceAtLeast(constraints.minWidth)
            .let { if (bounded) it.coerceAtMost(constraints.maxWidth) else it }
        val naturalHeight = rowHeights.sum() + vSpacing * (rows.size - 1).coerceAtLeast(0)
        val height = naturalHeight.coerceIn(constraints.minHeight, constraints.maxHeight)

        val rowYs = IntArray(rows.size)
        with(verticalArrangement) { arrange(height, rowHeights, rowYs) }

        layout(width, height) {
            rows.forEachIndexed { i, row ->
                val sizes = IntArray(row.size) { row[it].width }
                val xs = IntArray(row.size)
                with(horizontalArrangement) { arrange(width, sizes, layoutDirection, xs) }
                row.forEachIndexed { j, p -> p.placeRelative(xs[j], rowYs[i] + (rowHeights[i] - p.height) / 2) }
            }
        }
    }
}
