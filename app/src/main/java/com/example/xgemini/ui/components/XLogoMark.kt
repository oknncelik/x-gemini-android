package com.example.xgemini.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import com.example.xgemini.ui.theme.XTextPrimary

@Composable
fun XLogoMark(
    modifier: Modifier = Modifier,
    tint: Color = XTextPrimary
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val path = Path().apply {
            moveTo(w * 0.08f, h * 0.08f)
            lineTo(w * 0.30f, h * 0.08f)
            lineTo(w * 0.54f, h * 0.42f)
            lineTo(w * 0.80f, h * 0.08f)
            lineTo(w * 0.92f, h * 0.08f)
            lineTo(w * 0.59f, h * 0.50f)
            lineTo(w * 0.94f, h * 0.92f)
            lineTo(w * 0.72f, h * 0.92f)
            lineTo(w * 0.47f, h * 0.57f)
            lineTo(w * 0.19f, h * 0.92f)
            lineTo(w * 0.07f, h * 0.92f)
            lineTo(w * 0.41f, h * 0.50f)
            close()
        }

        drawPath(path = path, color = tint)
    }
}
