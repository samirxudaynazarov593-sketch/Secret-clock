package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.security.Point2D
import kotlinx.coroutines.delay
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ClockScreen(
    use24Hour: Boolean,
    onToggleFormat: () -> Unit,
    onCheckGesture: (List<Point2D>) -> Boolean,
    onSecretGestureMatched: () -> Unit
) {
    val tashkentZone = remember { ZoneId.of("Asia/Tashkent") }
    var now by remember { mutableStateOf(ZonedDateTime.now(tashkentZone)) }

    LaunchedEffect(Unit) {
        while (true) {
            now = ZonedDateTime.now(tashkentZone)
            val remainderMs = 1000L - (System.currentTimeMillis() % 1000L)
            delay(remainderMs.coerceIn(50L, 1000L))
        }
    }

    val haptic = LocalHapticFeedback.current
    val invisibleStroke = remember { mutableStateListOf<Point2D>() }

    val timeMainFormatter = remember(use24Hour) {
        DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "hh:mm", Locale.ENGLISH)
    }
    val amPmFormatter = remember { DateTimeFormatter.ofPattern("a", Locale.ENGLISH) }
    val secondsFormatter = remember { DateTimeFormatter.ofPattern("ss", Locale.ENGLISH) }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH) }

    val primaryGlow = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val bgTop = MaterialTheme.colorScheme.background
    val bgBottom = MaterialTheme.colorScheme.surface
    val ringTrack = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)

    // Root container includes invisible full-screen gesture overlay
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
            .testTag("disguised_clock_screen")
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        invisibleStroke.clear()
                        invisibleStroke.add(Point2D(offset.x, offset.y))
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        invisibleStroke.add(Point2D(change.position.x, change.position.y))
                    },
                    onDragEnd = {
                        val snapshot = invisibleStroke.toList()
                        invisibleStroke.clear()
                        if (onCheckGesture(snapshot)) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSecretGestureMatched()
                        }
                    },
                    onDragCancel = {
                        invisibleStroke.clear()
                    }
                )
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        // Subtle ambient horological second arc
        Canvas(modifier = Modifier.size(320.dp)) {
            val strokePx = 2.5.dp.toPx()
            val inset = strokePx * 2f
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            drawCircle(
                color = primaryGlow.copy(alpha = 0.05f),
                radius = size.minDimension * 0.48f
            )
            drawArc(
                color = ringTrack,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx)
            )
            val sweep = (now.second / 60f) * 360f
            drawArc(
                color = primaryGlow.copy(alpha = 0.65f),
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top subtle location pill
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f),
                shape = RoundedCornerShape(50),
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Public,
                        contentDescription = "Timezone",
                        tint = secondaryColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Tashkent, Uzbekistan · UZT (UTC+5)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Center digital clock readout
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = now.format(timeMainFormatter),
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 72.sp,
                            lineHeight = 76.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.testTag("clock_time_text")
                    )
                    Column(
                        horizontalAlignment = Alignment.Start,
                        modifier = Modifier.padding(bottom = 10.dp)
                    ) {
                        if (!use24Hour) {
                            Text(
                                text = now.format(amPmFormatter),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = now.format(secondsFormatter),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = primaryGlow,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = now.format(dateFormatter),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("clock_date_text")
                )
            }

            // Bottom format toggle — behaves completely like a clean standard clock app
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onToggleFormat)
                    .testTag("clock_format_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = "Clock format",
                        tint = primaryGlow,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (use24Hour) "24-Hour Format" else "12-Hour Format",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
