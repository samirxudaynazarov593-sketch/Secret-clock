package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.security.OneDollarRecognizer
import com.example.security.Point2D
import com.example.ui.components.PatternGrid
import kotlinx.coroutines.delay

@Composable
fun SetupScreen(
    onSetupComplete: (patternDigits: List<Int>, rawGesturePoints: List<Point2D>) -> Unit
) {
    var step by remember { mutableIntStateOf(0) } // 0 = pattern, 1 = gesture
    var firstPattern by remember { mutableStateOf<List<Int>?>(null) }
    var patternPrompt by remember { mutableStateOf("Connect at least 4 dots to create your vault pattern") }
    var patternError by remember { mutableStateOf(false) }

    val drawnPoints = remember { mutableStateListOf<Point2D>() }
    var gestureError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(patternError) {
        if (patternError) {
            delay(850)
            patternError = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = CircleShape,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (step == 0) Icons.Outlined.Lock else Icons.Outlined.Gesture,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Text(
                        text = "Step ${step + 1} of 2",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = "Secret Clock",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { if (step == 0) 0.5f else 1f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Spacer(modifier = Modifier.height(24.dp))

            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f),
                label = "setup_step"
            ) { currentStep ->
                if (currentStep == 0) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (firstPattern == null) "Create Unlock Pattern" else "Confirm Unlock Pattern",
                                style = MaterialTheme.typography.headlineMedium,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = patternPrompt,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (patternError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }

                        PatternGrid(
                            modifier = Modifier
                                .widthIn(max = 320.dp)
                                .padding(vertical = 8.dp),
                            isError = patternError,
                            onPatternComplete = { digits ->
                                if (digits.size < 4) {
                                    patternError = true
                                    patternPrompt = "Pattern too short — connect at least 4 dots"
                                    return@PatternGrid
                                }
                                val initial = firstPattern
                                if (initial == null) {
                                    firstPattern = digits
                                    patternError = false
                                    patternPrompt = "Draw the same pattern again to confirm"
                                } else if (initial == digits) {
                                    patternError = false
                                    step = 1
                                } else {
                                    patternError = true
                                    patternPrompt = "Patterns did not match — try again"
                                }
                            }
                        )

                        Box(
                            modifier = Modifier.height(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (firstPattern != null) {
                                TextButton(
                                    onClick = {
                                        firstPattern = null
                                        patternError = false
                                        patternPrompt = "Connect at least 4 dots to create your vault pattern"
                                    },
                                    modifier = Modifier.testTag("reset_pattern_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Redraw First Pattern")
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Draw Secret Gesture",
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Draw a single continuous symbol (like \"Z\") on the clock to reveal your pattern lock.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        val strokeColor = MaterialTheme.colorScheme.primary
                        val guideColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(24.dp)
                                )
                                .testTag("gesture_setup_canvas")
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { offset ->
                                            gestureError = null
                                            drawnPoints.clear()
                                            drawnPoints.add(Point2D(offset.x, offset.y))
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            drawnPoints.add(Point2D(change.position.x, change.position.y))
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (drawnPoints.isEmpty()) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Gesture,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Draw here in one continuous stroke",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                    )
                                }
                            }

                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stepX = size.width / 4f
                                val stepY = size.height / 4f
                                for (i in 1..3) {
                                    drawLine(
                                        color = guideColor,
                                        start = Offset(stepX * i, 0f),
                                        end = Offset(stepX * i, size.height),
                                        strokeWidth = 1.dp.toPx()
                                    )
                                    drawLine(
                                        color = guideColor,
                                        start = Offset(0f, stepY * i),
                                        end = Offset(size.width, stepY * i),
                                        strokeWidth = 1.dp.toPx()
                                    )
                                }

                                if (drawnPoints.size >= 2) {
                                    val path = Path().apply {
                                        moveTo(drawnPoints.first().x, drawnPoints.first().y)
                                        for (i in 1 until drawnPoints.size) {
                                            lineTo(drawnPoints[i].x, drawnPoints[i].y)
                                        }
                                    }
                                    drawPath(
                                        path = path,
                                        color = strokeColor,
                                        style = Stroke(
                                            width = 7.dp.toPx(),
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round
                                        )
                                    )
                                    drawCircle(
                                        color = strokeColor,
                                        radius = 6.dp.toPx(),
                                        center = Offset(drawnPoints.first().x, drawnPoints.first().y)
                                    )
                                }
                            }
                        }

                        if (gestureError != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = gestureError!!,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.VisibilityOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = "Finishing setup automatically disguises this app's icon and name to \"Clock\".",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    drawnPoints.clear()
                                    gestureError = null
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("clear_gesture_button")
                            ) {
                                Text("Clear")
                            }
                            Button(
                                onClick = {
                                    val snapshot = drawnPoints.toList()
                                    val pattern = firstPattern
                                    if (pattern == null) {
                                        step = 0
                                        return@Button
                                    }
                                    if (!OneDollarRecognizer.isStrokeValid(snapshot)) {
                                        gestureError = "Draw a larger, clearer single stroke first"
                                        return@Button
                                    }
                                    onSetupComplete(pattern, snapshot)
                                },
                                modifier = Modifier
                                    .weight(1.4f)
                                    .height(50.dp)
                                    .testTag("save_setup_button")
                            ) {
                                Text("Save & Activate", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}
