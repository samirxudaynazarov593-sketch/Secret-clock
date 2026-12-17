package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.hypot

@Composable
fun PatternGrid(
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    enabled: Boolean = true,
    onPatternComplete: (List<Int>) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val hitRadiusPx = with(density) { 30.dp.toPx() }

    val selectedDots = remember { mutableStateListOf<Int>() }
    var activePointer by remember { mutableStateOf<Offset?>(null) }
    var gridSize by remember { mutableStateOf(IntSize.Zero) }

    val primaryColor = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error
    val inactiveDotColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val surfaceColor = MaterialTheme.colorScheme.surfaceVariant
    val activeColor = if (isError) errorColor else primaryColor

    fun dotCenter(index: Int, size: IntSize): Offset {
        val row = index / 3
        val col = index % 3
        val padX = size.width * 0.16f
        val padY = size.height * 0.16f
        val stepX = (size.width - 2f * padX) / 2f
        val stepY = (size.height - 2f * padY) / 2f
        return Offset(padX + col * stepX, padY + row * stepY)
    }

    fun trySelectDotAt(pos: Offset) {
        if (gridSize.width == 0 || gridSize.height == 0) return
        for (i in 0 until 9) {
            val center = dotCenter(i, gridSize)
            val dist = hypot((pos.x - center.x).toDouble(), (pos.y - center.y).toDouble())
            if (dist <= hitRadiusPx && !selectedDots.contains(i)) {
                val last = selectedDots.lastOrNull()
                if (last != null) {
                    val mid = intermediateDot(last, i)
                    if (mid != null && !selectedDots.contains(mid)) {
                        selectedDots.add(mid)
                    }
                }
                selectedDots.add(i)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                break
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .testTag("pattern_grid")
            .onSizeChanged { gridSize = it }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectDragGestures(
                    onDragStart = { offset ->
                        selectedDots.clear()
                        activePointer = offset
                        trySelectDotAt(offset)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        activePointer = change.position
                        trySelectDotAt(change.position)
                    },
                    onDragEnd = {
                        activePointer = null
                        if (selectedDots.isNotEmpty()) {
                            val result = selectedDots.toList()
                            selectedDots.clear()
                            onPatternComplete(result)
                        }
                    },
                    onDragCancel = {
                        activePointer = null
                        selectedDots.clear()
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasSize = IntSize(size.width.toInt(), size.height.toInt())
            if (selectedDots.isNotEmpty()) {
                val path = Path()
                selectedDots.forEachIndexed { idx, dotIndex ->
                    val center = dotCenter(dotIndex, canvasSize)
                    if (idx == 0) path.moveTo(center.x, center.y) else path.lineTo(center.x, center.y)
                }
                activePointer?.let { ptr ->
                    path.lineTo(ptr.x, ptr.y)
                }
                drawPath(
                    path = path,
                    color = activeColor.copy(alpha = 0.72f),
                    style = Stroke(
                        width = 6.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            for (i in 0 until 9) {
                val center = dotCenter(i, canvasSize)
                val isSelected = selectedDots.contains(i)
                val outerRadius = if (isSelected) 22.dp.toPx() else 14.dp.toPx()
                val innerRadius = if (isSelected) 8.dp.toPx() else 5.dp.toPx()

                if (isSelected) {
                    drawCircle(
                        color = activeColor.copy(alpha = 0.2f),
                        radius = outerRadius,
                        center = center
                    )
                    drawCircle(
                        color = activeColor,
                        radius = outerRadius,
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                } else {
                    drawCircle(
                        color = surfaceColor.copy(alpha = 0.55f),
                        radius = outerRadius,
                        center = center
                    )
                }

                drawCircle(
                    color = if (isSelected) activeColor else inactiveDotColor,
                    radius = innerRadius,
                    center = center
                )
            }
        }
    }
}

private fun intermediateDot(a: Int, b: Int): Int? {
    val r1 = a / 3
    val c1 = a % 3
    val r2 = b / 3
    val c2 = b % 3
    val dr = r2 - r1
    val dc = c2 - c1
    return if (dr % 2 == 0 && dc % 2 == 0 && (dr != 0 || dc != 0)) {
        ((r1 + dr / 2) * 3) + (c1 + dc / 2)
    } else {
        null
    }
}
