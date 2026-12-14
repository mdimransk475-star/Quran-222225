package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.SakinahGold
import com.example.ui.theme.SakinahTeal

/**
 * Custom minimalist geometric Sakinah emblem blending a crescent moon and soundwave bars.
 */
@Composable
fun SakinahLogo(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val gradient = Brush.linearGradient(
            colors = listOf(SakinahTeal, SakinahGold),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )

        // Subtle outer ambient ring
        drawCircle(
            color = SakinahTeal.copy(alpha = 0.14f),
            radius = w * 0.49f
        )

        // Minimalist geometric crescent moon on the left-arc
        val moonPath = Path().apply {
            val cx = w * 0.46f
            val cy = h * 0.50f
            val outerR = w * 0.36f
            val innerR = w * 0.29f
            addOval(
                androidx.compose.ui.geometry.Rect(
                    cx - outerR, cy - outerR, cx + outerR, cy + outerR
                )
            )
            val cutPath = Path().apply {
                addOval(
                    androidx.compose.ui.geometry.Rect(
                        cx - innerR + w * 0.13f,
                        cy - innerR - w * 0.02f,
                        cx + innerR + w * 0.13f,
                        cy + innerR - w * 0.02f
                    )
                )
            }
            op(this, cutPath, androidx.compose.ui.graphics.PathOperation.Difference)
        }
        drawPath(path = moonPath, brush = gradient, style = Fill)

        // Soundwave bars nestled inside the crescent
        val barHeights = listOf(0.20f, 0.36f, 0.50f, 0.32f, 0.18f)
        val barWidth = w * 0.055f
        val gap = w * 0.045f
        val totalBarsWidth = barHeights.size * barWidth + (barHeights.size - 1) * gap
        val startX = w * 0.56f - totalBarsWidth * 0.36f

        barHeights.forEachIndexed { index, ratio ->
            val bh = h * ratio
            val x = startX + index * (barWidth + gap)
            val y = (h - bh) / 2f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(SakinahGold, SakinahTeal)
                ),
                topLeft = Offset(x, y),
                size = Size(barWidth, bh),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
