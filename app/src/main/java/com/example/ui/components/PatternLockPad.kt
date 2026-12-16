package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.math.hypot

@Composable
fun PatternLockPad(
    patternValue: String,
    onPatternChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val selected = remember(patternValue) {
        mutableStateListOf<Int>().apply {
            patternValue.split("-").mapNotNull { it.toIntOrNull() }.filter { it in 1..9 }.forEach { add(it) }
        }
    }
    var dragPos by remember { mutableStateOf<Offset?>(null) }

    val activeColor = MaterialTheme.colorScheme.primary
    val dotIdle = MaterialTheme.colorScheme.outline
    val surfaceBg = MaterialTheme.colorScheme.surfaceVariant

    Column(
        modifier = modifier
            .background(surfaceBg, RoundedCornerShape(14.dp))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (selected.isEmpty()) "Draw Unlock Pattern" else "Pattern: ${selected.joinToString("-")}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            TextButton(
                onClick = {
                    selected.clear()
                    onPatternChange("")
                },
                modifier = Modifier.testTag("clear_pattern_button")
            ) {
                Text("Clear")
            }
        }

        Canvas(
            modifier = Modifier
                .size(180.dp)
                .pointerInput(Unit) {
                    fun hitNode(pos: Offset): Int? {
                        val step = size.width / 3f
                        val hitR = step * 0.34f
                        for (i in 0 until 9) {
                            val r = i / 3
                            val c = i % 3
                            val cx = c * step + step / 2f
                            val cy = r * step + step / 2f
                            if (hypot(pos.x - cx, pos.y - cy) <= hitR) return i + 1
                        }
                        return null
                    }
                    detectDragGestures(
                        onDragStart = { start ->
                            selected.clear()
                            dragPos = start
                            hitNode(start)?.let { selected.add(it) }
                        },
                        onDrag = { change, _ ->
                            dragPos = change.position
                            hitNode(change.position)?.let { node ->
                                if (node !in selected) selected.add(node)
                            }
                        },
                        onDragEnd = {
                            dragPos = null
                            onPatternChange(selected.joinToString("-"))
                        },
                        onDragCancel = {
                            dragPos = null
                            onPatternChange(selected.joinToString("-"))
                        }
                    )
                }
        ) {
            val step = size.width / 3f
            fun centerOf(node: Int): Offset {
                val i = node - 1
                val r = i / 3
                val c = i % 3
                return Offset(c * step + step / 2f, r * step + step / 2f)
            }

            if (selected.size >= 2) {
                for (i in 0 until selected.size - 1) {
                    drawLine(
                        color = activeColor,
                        start = centerOf(selected[i]),
                        end = centerOf(selected[i + 1]),
                        strokeWidth = 5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
            dragPos?.let { p ->
                if (selected.isNotEmpty()) {
                    drawLine(
                        color = activeColor.copy(alpha = 0.55f),
                        start = centerOf(selected.last()),
                        end = p,
                        strokeWidth = 4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            for (n in 1..9) {
                val center = centerOf(n)
                val isSel = n in selected
                drawCircle(
                    color = if (isSel) activeColor.copy(alpha = 0.25f) else dotIdle.copy(alpha = 0.22f),
                    radius = 16.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = if (isSel) activeColor else dotIdle,
                    radius = if (isSel) 8.dp.toPx() else 6.dp.toPx(),
                    center = center
                )
            }
        }
    }
}
