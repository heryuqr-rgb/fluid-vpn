package com.fluid.vpn.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluid.vpn.Tunnel

/**
 * Soft dark background with slow moving liquid light.
 */
@Composable
fun FluidBackground(content: @Composable BoxScope.() -> Unit) {
    val transition = rememberInfiniteTransition(label = "background")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(14000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "shift",
    )

    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF05070F), Color(0xFF0B1233), Color(0xFF190B2C), Color(0xFF05070F)),
                ),
            ),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension * 0.95f
            val first = Offset(size.width * (0.1f + 0.1f * shift), size.height * 0.12f)
            val second = Offset(size.width * (0.9f - 0.12f * shift), size.height * 0.45f)
            val third = Offset(size.width * 0.5f, size.height * (0.9f - 0.06f * shift))

            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFF3E63FF).copy(alpha = 0.34f), Color.Transparent),
                    center = first,
                    radius = radius,
                ),
                radius = radius,
                center = first,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFF9B5BFF).copy(alpha = 0.28f), Color.Transparent),
                    center = second,
                    radius = radius * 0.9f,
                ),
                radius = radius * 0.9f,
                center = second,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFF1FD8C4).copy(alpha = 0.18f), Color.Transparent),
                    center = third,
                    radius = radius * 0.8f,
                ),
                radius = radius * 0.8f,
                center = third,
            )
        }
        content()
    }
}

/**
 * Frosted panel with a light edge.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.13f), Color.White.copy(alpha = 0.04f)),
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.38f), Color.White.copy(alpha = 0.05f)),
                ),
                shape = shape,
            )
            .padding(20.dp),
        content = content,
    )
}

@Composable
fun GlassPill(text: String, onClick: () -> Unit) {
    val shape = CircleShape
    Row(
        modifier = Modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.09f))
            .border(1.dp, Color.White.copy(alpha = 0.22f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = Mist, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

/**
 * Big gel button with a drawn power glyph.
 */
@Composable
fun PowerOrb(status: Tunnel.Status, onClick: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "orb")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = LinearEasing),
        ),
        label = "spin",
    )

    val accent = when (status) {
        Tunnel.Status.CONNECTED -> Mint
        Tunnel.Status.CONNECTING -> Aqua
        Tunnel.Status.ERROR -> Rose
        else -> Aqua
    }

    Box(Modifier.size(268.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = center
            val radius = size.minDimension / 2f

            drawCircle(
                brush = Brush.radialGradient(
                    listOf(accent.copy(alpha = 0.26f + 0.1f * pulse), Color.Transparent),
                    center = c,
                    radius = radius,
                ),
                radius = radius,
                center = c,
            )

            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.03f)),
                    center = Offset(c.x - radius * 0.32f, c.y - radius * 0.34f),
                    radius = radius * 0.9f,
                ),
                radius = radius * 0.66f,
                center = c,
            )

            drawCircle(
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.5f), Color.White.copy(alpha = 0.06f)),
                ),
                radius = radius * 0.7f,
                center = c,
                style = Stroke(width = 1.6.dp.toPx()),
            )

            if (status == Tunnel.Status.CONNECTING) {
                rotate(spin, c) {
                    drawArc(
                        color = accent,
                        startAngle = 0f,
                        sweepAngle = 96f,
                        useCenter = false,
                        topLeft = Offset(c.x - radius * 0.7f, c.y - radius * 0.7f),
                        size = Size(radius * 1.4f, radius * 1.4f),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }

            val g = radius * 0.24f
            drawArc(
                color = accent,
                startAngle = -55f,
                sweepAngle = 290f,
                useCenter = false,
                topLeft = Offset(c.x - g, c.y - g * 0.75f),
                size = Size(g * 2f, g * 2f),
                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
            )
            drawLine(
                color = accent,
                start = Offset(c.x, c.y - g * 1.55f),
                end = Offset(c.x, c.y - g * 0.15f),
                strokeWidth = 6.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        Box(
            Modifier
                .matchParentSize()
                .clip(CircleShape)
                .clickable(onClick = onClick),
        )
    }
}
