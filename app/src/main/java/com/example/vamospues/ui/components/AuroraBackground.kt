package com.example.vamospues.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.tooling.preview.Preview
import com.example.vamospues.ui.theme.AuroraColors
import com.example.vamospues.ui.theme.MyApplicationTheme
import com.example.vamospues.ui.theme.honeyMistColors

@Composable
fun AuroraBackground(
    modifier: Modifier = Modifier,
    colors: AuroraColors = MaterialTheme.honeyMistColors.aurora,
    content: @Composable () -> Unit = {},
) {
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            if ((w <= 0f) || (h <= 0f)) return@Canvas

            // Base layer
            drawRect(color = colors.base)

            fun drawRadialLayer(
                color: Color,
                centerXPercent: Float,
                centerYPercent: Float,
                radiusXPercent: Float,
                radiusYPercent: Float,
                alpha: Float = 0.8f,
            ) {
                val cx = w * centerXPercent
                val cy = h * centerYPercent
                val rx = w * radiusXPercent
                val ry = h * radiusYPercent

                if ((rx <= 0f) || (ry <= 0f)) return
                val scaleY = ry / rx

                withTransform(
                    transformBlock = {
                        scale(scaleX = 1f, scaleY = scaleY, pivot = Offset(cx, cy))
                    },
                ) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                color.copy(alpha = alpha),
                                color.copy(alpha = 0f),
                            ),
                            center = Offset(cx, cy),
                            radius = rx,
                        ),
                        topLeft = Offset(-w * 2f, -h * 2f),
                        size = Size(w * 5f, h * 5f),
                    )
                }
            }

            // Layer 1: Lavender (Superior izquierda)
            drawRadialLayer(
                color = colors.lavender,
                centerXPercent = 0.33f,
                centerYPercent = 0.255f,
                radiusXPercent = 0.55f,
                radiusYPercent = 0.375f,
                alpha = 0.8f,
            )

            // Layer 2: Honey Mist (Superior derecha)
            drawRadialLayer(
                color = colors.honeyMist,
                centerXPercent = 0.93f,
                centerYPercent = 0.31f,
                radiusXPercent = 0.55f,
                radiusYPercent = 0.35f,
                alpha = 0.8f,
            )

            // Layer 3: Seafoam (Inferior izquierda)
            drawRadialLayer(
                color = colors.seafoam,
                centerXPercent = 0.30f,
                centerYPercent = 0.85f,
                radiusXPercent = 0.70f,
                radiusYPercent = 0.40f,
                alpha = 0.8f,
            )

            // Layer 4: Sky Mist (Inferior derecha)
            drawRadialLayer(
                color = colors.skyMist,
                centerXPercent = 1.10f,
                centerYPercent = 0.83f,
                radiusXPercent = 0.70f,
                radiusYPercent = 0.41f,
                alpha = 0.8f,
            )
        }
        content()
    }
}

@Preview(name = "Aurora Light", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun AuroraBackgroundLightPreview() {
    MyApplicationTheme(darkTheme = false) {
        AuroraBackground(
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Preview(name = "Aurora Dark", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun AuroraBackgroundDarkPreview() {
    MyApplicationTheme(darkTheme = true) {
        AuroraBackground(
            modifier = Modifier.fillMaxSize(),
        )
    }
}
