package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
fun SoulmateAtmosphere(
    modifier: Modifier = Modifier,
    showOrbitalRings: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val background = MaterialTheme.colorScheme.background
    val primaryGlow = MaterialTheme.colorScheme.primary
    val secondaryGlow = MaterialTheme.colorScheme.secondary
    val ringColor = MaterialTheme.colorScheme.outline

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(background),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height

            // Top-right warm coral aurora
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryGlow.copy(alpha = 0.16f),
                        Color.Transparent,
                    ),
                    center = Offset(width * 0.85f, height * 0.14f),
                    radius = width * 0.72f,
                ),
                center = Offset(width * 0.85f, height * 0.14f),
                radius = width * 0.72f,
            )

            // Bottom-left peach-amber soft glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        secondaryGlow.copy(alpha = 0.12f),
                        Color.Transparent,
                    ),
                    center = Offset(width * 0.12f, height * 0.88f),
                    radius = width * 0.65f,
                ),
                center = Offset(width * 0.12f, height * 0.88f),
                radius = width * 0.65f,
            )

            if (showOrbitalRings) {
                val center = Offset(width * 0.5f, height * 0.40f)
                drawCircle(
                    color = ringColor.copy(alpha = 0.22f),
                    radius = width * 0.42f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx()),
                )
                drawCircle(
                    color = ringColor.copy(alpha = 0.13f),
                    radius = width * 0.62f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
        }

        content()
    }
}
