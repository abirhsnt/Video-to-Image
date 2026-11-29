package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Camera
import androidx.compose.material3.Icon
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VioletDeep
import com.example.ui.theme.VioletGlow
import com.example.ui.theme.VioletPrimary
import com.example.ui.theme.VioletVibrant

@Composable
fun ShutterCaptureButton(
    isExtracting: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = when {
            isPressed && enabled && !isExtracting -> 0.91f
            isExtracting -> 0.96f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "shutter_scale"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "shutter_spinner")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shutter_arc_angle"
    )

    val cdText = stringResource(R.string.cd_capture_frame)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(92.dp)
            .scale(scale)
            .testTag("capture_frame_button")
            .semantics { contentDescription = cdText }
            .clip(CircleShape)
            .clickable(
                enabled = enabled && !isExtracting,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = VioletGlow),
                onClick = onClick
            )
    ) {
        // Outer luminous ambient halo + precision bezel ring
        Canvas(modifier = Modifier.size(92.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val haloRadius = size.minDimension / 2f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        VioletVibrant.copy(alpha = if (enabled) 0.42f else 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = haloRadius
                ),
                radius = haloRadius,
                center = center
            )

            // Outer ring bezel
            val ringInset = 6.dp.toPx()
            val ringStroke = 2.5.dp.toPx()
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(VioletDeep, VioletVibrant, VioletGlow, VioletDeep)
                ),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(ringInset, ringInset),
                size = Size(size.width - ringInset * 2, size.height - ringInset * 2),
                style = Stroke(width = ringStroke)
            )

            // Active extraction rotating progress arc
            if (isExtracting) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(Color.Transparent, VioletGlow, TextPrimary)
                    ),
                    startAngle = spinAngle,
                    sweepAngle = 220f,
                    useCenter = false,
                    topLeft = Offset(ringInset, ringInset),
                    size = Size(size.width - ringInset * 2, size.height - ringInset * 2),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        // Dark gap ring for crisp camera shutter separation
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(ObsidianBackground)
        ) {
            // Core purple-violet gradient shutter button
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(
                        brush = Brush.linearGradient(
                            colors = if (enabled) {
                                listOf(VioletDeep, VioletPrimary, VioletVibrant, VioletGlow)
                            } else {
                                listOf(Color(0xFF2D253E), Color(0xFF3A314F))
                            },
                            start = Offset(0f, 0f),
                            end = Offset(180f, 180f)
                        )
                    )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Camera,
                    contentDescription = null,
                    tint = if (enabled) TextPrimary else TextPrimary.copy(alpha = 0.45f),
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}
