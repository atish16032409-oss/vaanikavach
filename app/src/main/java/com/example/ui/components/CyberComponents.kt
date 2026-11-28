package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.VaaniTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun VaaniTopHeader(
    title: String,
    subtitle: String,
    badgeText: String,
    badgeColor: Color,
    isUsingCustomApiKey: Boolean = false,
    onSettingsClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                VaaniTheme.colors.safeContainer,
                                VaaniTheme.colors.cyberContainer
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = "VaaniKavach Shield Emblem",
                    tint = VaaniTheme.colors.safeBright,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            PulsingStatusPill(
                text = badgeText,
                accentColor = badgeColor,
                isPulsing = true
            )
            if (onSettingsClick != null) {
                Spacer(modifier = Modifier.width(6.dp))
                Box {
                    Surface(
                        shape = CircleShape,
                        color = VaaniTheme.colors.surfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (isUsingCustomApiKey) VaaniTheme.colors.cyber else VaaniTheme.colors.border
                        )
                    ) {
                        IconButton(
                            onClick = onSettingsClick,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("gemini_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = "Gemini API Key Settings",
                                tint = if (isUsingCustomApiKey) VaaniTheme.colors.cyber else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    if (isUsingCustomApiKey) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(VaaniTheme.colors.safeBright)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GeminiApiSettingsDialog(
    currentApiKey: String,
    onDismiss: () -> Unit,
    onSaveApiKey: (String) -> Unit,
    onUseBuiltInEngine: () -> Unit
) {
    var apiKeyInput by remember(currentApiKey) { mutableStateOf(currentApiKey) }
    var showKey by remember { mutableStateOf(false) }
    val usingCustom = currentApiKey.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = Icons.Filled.Key,
                contentDescription = "Gemini API Key Settings",
                tint = VaaniTheme.colors.cyber
            )
        },
        title = {
            Text(
                text = "Gemini AI Engine Settings",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (usingCustom) VaaniTheme.colors.cyberContainer else VaaniTheme.colors.safeContainer,
                    border = BorderStroke(
                        1.dp,
                        if (usingCustom) VaaniTheme.colors.cyber.copy(alpha = 0.5f)
                        else VaaniTheme.colors.safe.copy(alpha = 0.5f)
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = if (usingCustom) "ACTIVE: CUSTOM GEMINI API KEY" else "ACTIVE: BUILT-IN ENVIRONMENT ENGINE",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (usingCustom) VaaniTheme.colors.cyber else VaaniTheme.colors.safeBright
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (usingCustom) {
                                "VaaniKavach is calling Gemini directly with your saved API key."
                            } else {
                                "Using VaaniKavach's built-in Firebase AI Logic engine (no API key needed). Paste your own Gemini API key below if you want to override it."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gemini_api_key_input"),
                    label = { Text("Paste Gemini API Key (Optional)") },
                    placeholder = { Text("AIzaSy…") },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showKey) "Hide API key" else "Show API key"
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VaaniTheme.colors.cyber,
                        unfocusedBorderColor = VaaniTheme.colors.border
                    )
                )

                if (usingCustom || apiKeyInput.isNotBlank()) {
                    OutlinedButton(
                        onClick = onUseBuiltInEngine,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("use_builtin_engine_button"),
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, VaaniTheme.colors.safe.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = "Use Built-in Environment Engine",
                            color = VaaniTheme.colors.safeBright
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveApiKey(apiKeyInput) },
                modifier = Modifier.testTag("save_gemini_key_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VaaniTheme.colors.cyber,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                )
            ) {
                Text("Save Settings", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun PulsingStatusPill(
    text: String,
    accentColor: Color,
    isPulsing: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = if (isPulsing) 0.35f else 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = accentColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = pulseAlpha))
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun CyberCard(
    modifier: Modifier = Modifier,
    borderColor: Color = VaaniTheme.colors.border,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            content = content
        )
    }
}

@Composable
fun AcousticWaveformCanvas(
    isActive: Boolean,
    audioLevel: Float,
    waveColor: Color,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "waveform")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    val safeLevel = if (audioLevel.isFinite()) audioLevel else 0.3f
    val animatedLevel by animateFloatAsState(
        targetValue = if (isActive) safeLevel.coerceIn(0.28f, 1f) else 0.12f,
        animationSpec = spring(stiffness = 220f),
        label = "waveAmplitude"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
    ) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val barCount = 28
        val gap = 4.dp.toPx()
        val totalGap = gap * (barCount - 1)
        val barWidth = ((size.width - totalGap) / barCount).coerceAtLeast(3f)
        val centerY = size.height / 2f

        for (i in 0 until barCount) {
            val normalizedPos = (i.toFloat() / (barCount - 1)) * 2f - 1f
            val envelope = (1f - abs(normalizedPos) * 0.65f).coerceIn(0.2f, 1f)
            val oscillation = if (isActive) {
                (sin(phase + i * 0.55f) * 0.5f + 0.5f) * 0.72f + 0.28f
            } else {
                0.22f + (sin(i * 0.8f) * 0.1f + 0.1f)
            }
            val minBarPx = 6.dp.toPx().coerceAtMost(size.height)
            val barHeight = (size.height * 0.88f * envelope * oscillation * animatedLevel)
                .coerceIn(minBarPx, size.height)
            val x = i * (barWidth + gap)
            val topY = centerY - barHeight / 2f
            val barAlpha = if (isActive) {
                (0.45f + 0.55f * envelope).coerceIn(0f, 1f)
            } else {
                0.28f
            }

            drawRoundRect(
                color = waveColor.copy(alpha = barAlpha),
                topLeft = Offset(x, topY),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun RiskScoreRing(
    score: Int,
    accentColor: Color,
    size: Dp = 84.dp,
    modifier: Modifier = Modifier
) {
    val sweepFraction by animateFloatAsState(
        targetValue = (score.coerceIn(0, 100) / 100f),
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 140f),
        label = "riskSweep"
    )
    val trackColor = VaaniTheme.colors.surfaceHigh

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 7.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = accentColor,
                startAngle = -90f,
                sweepAngle = 360f * sweepFraction,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$score%",
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                color = accentColor,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "RISK",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

fun formatCallDuration(totalSeconds: Int): String {
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    return "%02d:%02d".format(mins, secs)
}
