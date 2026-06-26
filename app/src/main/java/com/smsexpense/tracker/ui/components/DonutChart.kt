package com.smsexpense.tracker.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.smsexpense.tracker.data.CategoryTotal
import com.smsexpense.tracker.util.Format

/** A donut chart of category spend with a legend. Pure-Compose, no chart library. */
@Composable
fun DonutChart(
    totals: List<CategoryTotal>,
    modifier: Modifier = Modifier
) {
    val grandTotal = totals.sumOf { it.total }
    if (grandTotal <= 0.0) return

    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(140.dp)) {
            Canvas(modifier = Modifier.size(140.dp)) {
                var startAngle = -90f
                val stroke = Stroke(width = 34f)
                val inset = stroke.width / 2
                totals.forEach { slice ->
                    val sweep = (slice.total / grandTotal * 360f).toFloat()
                    drawArc(
                        color = CategoryVisuals.color(slice.category),
                        startAngle = startAngle,
                        sweepAngle = sweep - 1.5f, // tiny gap between slices
                        useCenter = false,
                        topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                        size = androidx.compose.ui.geometry.Size(size.width - stroke.width, size.height - stroke.width),
                        style = stroke
                    )
                    startAngle += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Spent", style = MaterialTheme.typography.labelSmall)
                Text(
                    Format.money(grandTotal),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

        Spacer(Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            totals.take(6).forEach { slice ->
                val pct = (slice.total / grandTotal * 100).toInt()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 3.dp)
                ) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(CategoryVisuals.color(slice.category))
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        slice.category,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Text("$pct%", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
