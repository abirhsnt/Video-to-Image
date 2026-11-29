package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.model.Formatters
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.MonoTimestampStyle
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceLevel2
import com.example.ui.theme.SurfaceLevel3
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletGlow
import com.example.ui.theme.VioletPrimary
import com.example.ui.theme.VioletVibrant
import kotlin.math.roundToInt

@Composable
fun PrecisionTimeline(
    currentPositionMs: Long,
    durationMs: Long,
    thumbnails: List<Bitmap>,
    isLoadingThumbnails: Boolean,
    onScrubStart: () -> Unit,
    onScrubTo: (Long) -> Unit,
    onScrubEnd: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    var trackWidthPx by remember { mutableIntStateOf(1) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val displayFraction = if (isDragging) {
        dragFraction
    } else {
        (currentPositionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    }

    val displayMs = if (isDragging) {
        (dragFraction * safeDuration).toLong().coerceIn(0L, durationMs)
    } else {
        currentPositionMs.coerceIn(0L, durationMs)
    }

    val density = LocalDensity.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "Precision video timeline at ${Formatters.formatTimestamp(displayMs)}"
            }
    ) {
        // Floating active scrubbing timestamp tooltip
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = isDragging,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                val pillHalfPx = with(density) { 46.dp.toPx() }
                val rawX = displayFraction * trackWidthPx
                val clampedX = (rawX - pillHalfPx).coerceIn(0f, (trackWidthPx - pillHalfPx * 2f).coerceAtLeast(0f))
                Surface(
                    color = VioletPrimary,
                    shape = RoundedCornerShape(8.dp),
                    shadowElevation = 6.dp,
                    modifier = Modifier.offset { IntOffset(clampedX.roundToInt(), 0) }
                ) {
                    Text(
                        text = Formatters.formatTimestamp(displayMs, includeMillis = true),
                        style = MonoBadgeStyle,
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (!isDragging) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = Formatters.formatTimestamp(displayMs, includeMillis = true),
                        style = MonoTimestampStyle,
                        color = VioletGlow
                    )
                    Text(
                        text = Formatters.formatTimestamp(durationMs, includeMillis = true),
                        style = MonoTimestampStyle,
                        color = TextSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Interactive filmstrip track
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .testTag("precision_timeline_track")
                .onSizeChanged { trackWidthPx = it.width.coerceAtLeast(1) }
                .pointerInput(durationMs) {
                    detectTapGestures { offset ->
                        val fraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val targetMs = (fraction * safeDuration).toLong().coerceIn(0L, durationMs)
                        onScrubStart()
                        onScrubTo(targetMs)
                        onScrubEnd(targetMs)
                    }
                }
                .pointerInput(durationMs) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            val fraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            dragFraction = fraction
                            onScrubStart()
                            onScrubTo((fraction * safeDuration).toLong().coerceIn(0L, durationMs))
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val fraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            dragFraction = fraction
                            onScrubTo((fraction * safeDuration).toLong().coerceIn(0L, durationMs))
                        },
                        onDragEnd = {
                            val finalMs = (dragFraction * safeDuration).toLong().coerceIn(0L, durationMs)
                            isDragging = false
                            onScrubEnd(finalMs)
                        },
                        onDragCancel = {
                            val finalMs = (dragFraction * safeDuration).toLong().coerceIn(0L, durationMs)
                            isDragging = false
                            onScrubEnd(finalMs)
                        }
                    )
                }
        ) {
            // Filmstrip background container
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceLevel2)
                    .border(
                        width = 1.dp,
                        color = if (isDragging) VioletVibrant else SurfaceBorder,
                        shape = RoundedCornerShape(12.dp)
                    )
            ) {
                if (thumbnails.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        thumbnails.forEach { bmp ->
                            if (!bmp.isRecycled) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                        }
                    }
                } else {
                    // Elegant placeholder filmstrip shimmer pattern while thumbnails decode
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        SurfaceLevel2,
                                        if (isLoadingThumbnails) SurfaceLevel3 else SurfaceLevel2,
                                        SurfaceLevel2
                                    )
                                )
                            )
                    )
                }

                // Dimmed played/unplayed overlay for crisp visual contrast
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val splitX = size.width * displayFraction
                    drawRect(
                        color = ObsidianBackground.copy(alpha = 0.22f),
                        topLeft = Offset.Zero,
                        size = androidx.compose.ui.geometry.Size(splitX, size.height)
                    )
                    drawRect(
                        color = ObsidianBackground.copy(alpha = 0.48f),
                        topLeft = Offset(splitX, 0f),
                        size = androidx.compose.ui.geometry.Size(size.width - splitX, size.height)
                    )
                }
            }

            // Precision luminous violet playhead needle & handle
            Canvas(modifier = Modifier.fillMaxSize()) {
                val x = (size.width * displayFraction).coerceIn(2.dp.toPx(), size.width - 2.dp.toPx())

                // Soft violet glow behind needle
                drawLine(
                    color = VioletVibrant.copy(alpha = 0.35f),
                    start = Offset(x, 4.dp.toPx()),
                    end = Offset(x, size.height - 4.dp.toPx()),
                    strokeWidth = 8.dp.toPx()
                )

                // Crisp central needle
                drawLine(
                    color = TextPrimary,
                    start = Offset(x, 6.dp.toPx()),
                    end = Offset(x, size.height - 4.dp.toPx()),
                    strokeWidth = 2.5.dp.toPx()
                )

                // Top precision diamond cap
                val capWidth = 7.dp.toPx()
                val capHeight = 9.dp.toPx()
                val path = Path().apply {
                    moveTo(x - capWidth, 0f)
                    lineTo(x + capWidth, 0f)
                    lineTo(x + capWidth, capHeight * 0.55f)
                    lineTo(x, capHeight)
                    lineTo(x - capWidth, capHeight * 0.55f)
                    close()
                }
                drawPath(path = path, color = VioletGlow)

                // Bottom anchor dot
                drawCircle(
                    color = VioletVibrant,
                    radius = 4.dp.toPx(),
                    center = Offset(x, size.height - 4.dp.toPx())
                )
            }
        }

        // Precision ruler ticks underneath the filmstrip
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .padding(horizontal = 4.dp)
        ) {
            val tickCount = 40
            val step = size.width / tickCount
            for (i in 0..tickCount) {
                val isMajor = i % 5 == 0
                val tickH = if (isMajor) 9.dp.toPx() else 4.dp.toPx()
                val tickX = i * step
                drawLine(
                    color = if (isMajor) TextSecondary.copy(alpha = 0.55f) else TextMuted.copy(alpha = 0.35f),
                    start = Offset(tickX, 2.dp.toPx()),
                    end = Offset(tickX, 2.dp.toPx() + tickH),
                    strokeWidth = if (isMajor) 1.3.dp.toPx() else 1.dp.toPx()
                )
            }
        }
    }
}
