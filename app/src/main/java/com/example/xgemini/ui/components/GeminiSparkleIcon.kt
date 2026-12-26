package com.example.xgemini.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import com.example.xgemini.ui.theme.GeminiBlue
import com.example.xgemini.ui.theme.GeminiPurple
import com.example.xgemini.ui.theme.GeminiRose

@Composable
fun GeminiSparkleIcon(
    modifier: Modifier = Modifier,
    useGradient: Boolean = true,
    tint: Color = GeminiBlue
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val inner = minOf(w, h) * 0.14f

        val path = Path().apply {
            moveTo(cx, 0f)
            cubicTo(cx, cy - inner, cx + inner, cy, w, cy)
            cubicTo(cx + inner, cy, cx, cy + inner, cx, h)
            cubicTo(cx, cy + inner, cx - inner, cy, 0f, cy)
            cubicTo(cx - inner, cy, cx, cy - inner, cx, 0f)
            close()
        }

        if (useGradient) {
            drawPath(
                path = path,
                brush = Brush.linearGradient(
                    colors = listOf(GeminiBlue, GeminiPurple, GeminiRose),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
            )
        } else {
            drawPath(
                path = path,
                color = tint
            )
        }
    }
}
