package com.aurelia.study.ui.pdf

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import com.aurelia.study.domain.model.AnnotationEntry
import com.aurelia.study.pdf.AnnotationTool

/**
 * Draws annotations over a PDF page. All stored coordinates are normalised
 * 0..1, so they stay aligned regardless of zoom or screen size.
 */
@Composable
fun AnnotationCanvas(
    page: Int,
    annotations: List<AnnotationEntry>,
    tool: AnnotationTool,
    color: Long,
    onAdd: (AnnotationEntry) -> Unit,
    onNoteTap: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragPoints by remember { mutableStateOf(emptyList<Pair<Float, Float>>()) }

    Canvas(
        modifier = modifier.pointerInput(tool, page) {
            when (tool) {
                AnnotationTool.NOTE -> detectTapGestures { offset ->
                    if (size.width > 0 && size.height > 0) {
                        onNoteTap(
                            (offset.x / size.width).coerceIn(0f, 1f),
                            (offset.y / size.height).coerceIn(0f, 1f),
                        )
                    }
                }

                AnnotationTool.HIGHLIGHT, AnnotationTool.PEN -> detectDragGestures(
                    onDragStart = { offset ->
                        dragPoints = listOf(
                            (offset.x / size.width).coerceIn(0f, 1f) to
                                (offset.y / size.height).coerceIn(0f, 1f),
                        )
                    },
                    onDrag = { change, _ ->
                        dragPoints = dragPoints + (
                            (change.position.x / size.width).coerceIn(0f, 1f) to
                                (change.position.y / size.height).coerceIn(0f, 1f)
                            )
                    },
                    onDragEnd = {
                        if (dragPoints.size >= 2) {
                            onAdd(
                                AnnotationEntry(
                                    page = page,
                                    type = if (tool == AnnotationTool.HIGHLIGHT) "highlight" else "ink",
                                    points = dragPoints.flatMap { listOf(it.first, it.second) },
                                    color = color,
                                )
                            )
                        }
                        dragPoints = emptyList()
                    },
                    onDragCancel = { dragPoints = emptyList() },
                )

                AnnotationTool.VIEW -> Unit
            }
        },
    ) {
        annotations.filter { it.page == page }.forEach { annotation ->
            drawAnnotation(this, annotation, size.width, size.height)
        }

        if (dragPoints.size >= 2 && tool != AnnotationTool.VIEW) {
            drawAnnotation(
                this,
                AnnotationEntry(
                    page = page,
                    type = if (tool == AnnotationTool.HIGHLIGHT) "highlight" else "ink",
                    points = dragPoints.flatMap { listOf(it.first, it.second) },
                    color = color,
                ),
                size.width,
                size.height,
            )
        }
    }
}

private fun drawAnnotation(
    scope: DrawScope,
    annotation: AnnotationEntry,
    width: Float,
    height: Float,
) {
    val points = annotation.points
    when (annotation.type) {
        "highlight" -> {
            if (points.size >= 4) {
                val xs = listOf(points[0], points[2])
                val ys = listOf(points[1], points[3])
                val left = xs.minOrNull()!! * width
                val top = ys.minOrNull()!! * height
                val right = xs.maxOrNull()!! * width
                val bottom = ys.maxOrNull()!! * height
                scope.drawRect(
                    color = Color(annotation.color).copy(alpha = 0.35f),
                    topLeft = Offset(left, top),
                    size = Size(right - left, bottom - top),
                )
            }
        }

        "ink" -> {
            if (points.size >= 4) {
                val path = Path().apply {
                    moveTo(points[0] * width, points[1] * height)
                    var i = 2
                    while (i + 1 < points.size) {
                        lineTo(points[i] * width, points[i + 1] * height)
                        i += 2
                    }
                }
                scope.drawPath(path, Color(annotation.color), style = Stroke(width = 5f))
            }
        }

        "note" -> {
            if (points.size >= 2) {
                scope.drawCircle(
                    color = Color(annotation.color),
                    radius = 14f,
                    center = Offset(points[0] * width, points[1] * height),
                )
            }
        }
    }
}
