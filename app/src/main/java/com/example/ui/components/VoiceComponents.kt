package com.example.ui.components

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.VoiceLanguage
import com.example.ui.theme.LedBlue
import com.example.ui.theme.LedGreen
import com.example.ui.theme.LedRed
import com.example.ui.theme.LedYellow
import com.example.ui.theme.ThemeMode
import kotlin.math.cos
import kotlin.math.sin

val FourColorLedStops = listOf(
    LedGreen,
    LedRed,
    LedYellow,
    LedBlue,
    LedGreen
)

@Composable
fun RotatingLedBorderFrame(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    borderWidth: Dp = 3.dp,
    containerColor: Color = MaterialTheme.colorScheme.background,
    content: @Composable BoxScope.() -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "led_border_spin")
    val angleState = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "led_angle"
    )

    val ledColorInts = remember {
        intArrayOf(
            LedGreen.toArgb(),
            LedRed.toArgb(),
            LedYellow.toArgb(),
            LedBlue.toArgb(),
            LedGreen.toArgb()
        )
    }
    val ledPositions = remember { floatArrayOf(0f, 0.25f, 0.50f, 0.75f, 1f) }
    val shaderMatrix = remember { Matrix() }
    val glowPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
    }
    val rectBuffer = remember { RectF() }
    val sweepCache = remember { SweepShaderCache() }

    val innerRadius = (cornerRadius - 3.dp).coerceAtLeast(8.dp)

    Box(modifier = modifier) {
        // Inner content container: completely isolated from LED animation invalidations
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(7.dp)
                .clip(RoundedCornerShape(innerRadius))
                .background(containerColor),
            content = content
        )

        // Pure LED perimeter overlay: only draws thin perimeter strokes using cached SweepGradient
        Canvas(modifier = Modifier.matchParentSize()) {
            val glowPad = 7.dp.toPx()
            val strokePx = borderWidth.toPx()
            val radiusPx = cornerRadius.toPx()

            rectBuffer.set(
                glowPad,
                glowPad,
                (size.width - glowPad).coerceAtLeast(glowPad + 2f),
                (size.height - glowPad).coerceAtLeast(glowPad + 2f)
            )

            val sweep = sweepCache.getOrCreate(size.width, size.height, center.x, center.y, ledColorInts, ledPositions)
            drawIntoCanvas { canvas ->
                shaderMatrix.reset()
                shaderMatrix.setRotate(angleState.value, center.x, center.y)
                sweep.setLocalMatrix(shaderMatrix)
                glowPaint.shader = sweep

                // Soft outer neon bloom
                glowPaint.strokeWidth = strokePx * 3.0f
                glowPaint.alpha = 68
                canvas.nativeCanvas.drawRoundRect(rectBuffer, radiusPx, radiusPx, glowPaint)

                // Crisp bright LED border line
                glowPaint.strokeWidth = strokePx
                glowPaint.alpha = 255
                canvas.nativeCanvas.drawRoundRect(rectBuffer, radiusPx, radiusPx, glowPaint)
            }
        }
    }
}

@Composable
fun LanguageDotBadge(
    language: VoiceLanguage,
    modifier: Modifier = Modifier,
    showNativeName: Boolean = false
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = language.accentColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, language.accentColor.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(language.accentColor)
            )
            Text(
                text = if (showNativeName && language != VoiceLanguage.AUTO) {
                    "${language.shortBurmeseName} · ${language.nativeName}"
                } else {
                    language.burmeseName
                },
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = if (showNativeName) language.scriptFont else MaterialTheme.typography.labelLarge.fontFamily,
                    fontSize = 12.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun VoiceOrbButton(
    isRecording: Boolean,
    isBusy: Boolean,
    amplitude: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "mic_button"
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isLit = isPressed || isRecording || isBusy

    val infiniteTransition = rememberInfiniteTransition(label = "orb_led_anim")
    val spinAngleState = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isLit) 1600 else 4500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_spin"
    )

    val dynamicScale by animateFloatAsState(
        targetValue = when {
            isRecording -> 1.06f + (amplitude * 0.18f)
            isPressed -> 1.08f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 420f),
        label = "amp_scale"
    )

    val glowAlpha by animateFloatAsState(
        targetValue = if (isLit) 1f else 0.45f,
        animationSpec = tween(220),
        label = "glow_alpha"
    )

    val buttonColor by animateColorAsState(
        targetValue = when {
            isRecording -> LedRed
            isPressed -> LedGreen
            else -> MaterialTheme.colorScheme.primary
        },
        label = "btn_color"
    )

    val ledColorInts = remember {
        intArrayOf(
            LedGreen.toArgb(),
            LedRed.toArgb(),
            LedYellow.toArgb(),
            LedBlue.toArgb(),
            LedGreen.toArgb()
        )
    }
    val ledPositions = remember { floatArrayOf(0f, 0.25f, 0.50f, 0.75f, 1f) }
    val shaderMatrix = remember { Matrix() }
    val ringPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
    }
    val orbSweepCache = remember { SweepShaderCache() }

    Box(
        modifier = modifier.size(116.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(114.dp)
                .scale(dynamicScale)
        ) {
            val radius = size.minDimension / 2f
            val ringRadius = radius * 0.76f
            val spinAngle = spinAngleState.value

            val sweep = orbSweepCache.getOrCreate(
                size.width,
                size.height,
                center.x,
                center.y,
                ledColorInts,
                ledPositions
            )

            // Outer glowing bloom
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (isRecording) LedRed else LedGreen).copy(alpha = glowAlpha * 0.28f),
                        LedBlue.copy(alpha = glowAlpha * 0.14f),
                        Color.Transparent
                    )
                ),
                radius = radius
            )

            // Rotating 4-color SweepGradient LED ring around stationary circle
            drawIntoCanvas { canvas ->
                    shaderMatrix.reset()
                    shaderMatrix.setRotate(spinAngle, center.x, center.y)
                    sweep.setLocalMatrix(shaderMatrix)
                    ringPaint.shader = sweep

                    ringPaint.strokeWidth = if (isLit) 10.dp.toPx() else 4.5.dp.toPx()
                    ringPaint.alpha = (glowAlpha * 75).toInt()
                    canvas.nativeCanvas.drawCircle(center.x, center.y, ringRadius, ringPaint)

                    ringPaint.strokeWidth = if (isLit) 3.8.dp.toPx() else 2.2.dp.toPx()
                    ringPaint.alpha = (glowAlpha * 255).toInt()
                    canvas.nativeCanvas.drawCircle(center.x, center.y, ringRadius, ringPaint)
                }

            // Orbiting light dots (Green, Red, Yellow, Blue) when pressed or recording
            if (isLit) {
                val orbitColors = listOf(LedGreen, LedRed, LedYellow, LedBlue)
                val orbitRadius = radius * 0.90f
                orbitColors.forEachIndexed { index, dotColor ->
                    val rad = Math.toRadians((spinAngle + index * 90f).toDouble())
                    val cx = center.x + (cos(rad) * orbitRadius).toFloat()
                    val cy = center.y + (sin(rad) * orbitRadius).toFloat()
                    drawCircle(
                        color = dotColor.copy(alpha = 0.35f),
                        radius = 7.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = dotColor,
                        radius = 3.8.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                }
            }
        }

        Surface(
            onClick = { if (!isBusy) onClick() },
            enabled = !isBusy,
            interactionSource = interactionSource,
            modifier = Modifier
                .size(74.dp)
                .minimumInteractiveComponentSize()
                .testTag(testTag),
            shape = CircleShape,
            color = buttonColor,
            shadowElevation = if (isLit) 12.dp else 6.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                when {
                    isBusy -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(30.dp),
                            color = Color.White,
                            strokeWidth = 3.dp
                        )
                    }
                    isRecording -> {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = stringResource(R.string.action_stop_audio),
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = stringResource(R.string.mic_tap_to_speak),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LiveWaveformVisualizer(
    amplitude: Float,
    elapsedSeconds: Int,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "wave_phase")
    val phaseState = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    val barColors = listOf(LedGreen, LedRed, LedYellow, LedBlue)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.mic_listening),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                val barCount = 28
                val spacing = size.width / (barCount * 1.6f)
                val barWidth = (size.width - spacing * (barCount - 1)) / barCount
                val centerY = size.height / 2f
                val effectiveAmp = maxOf(0.18f, amplitude)

                val phase = phaseState.value
                for (i in 0 until barCount) {
                    val normPos = i.toFloat() / barCount
                    val envelope = sin(normPos * Math.PI).toFloat()
                    val wave = 0.55f + 0.45f * sin(phase + i * 0.45f)
                    val barHeight = (size.height * 0.88f * effectiveAmp * envelope * wave)
                        .coerceIn(8f, size.height)
                    val x = i * (barWidth + spacing)
                    drawRoundRect(
                        color = barColors[i % barColors.size],
                        topLeft = Offset(x, centerY - barHeight / 2f),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }

            val mins = elapsedSeconds / 60
            val secs = elapsedSeconds % 60
            Text(
                text = String.format("%d:%02d / 0:30", mins, secs),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AudioActionChip(
    isPlaying: Boolean,
    isSynthesizing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null
) {
    Surface(
        onClick = onClick,
        modifier = modifier.minimumInteractiveComponentSize(),
        shape = RoundedCornerShape(50),
        color = if (isPlaying) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.primary
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            when {
                isSynthesizing -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
                isPlaying -> {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = stringResource(R.string.action_stop_audio),
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
                else -> {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = stringResource(R.string.action_listen),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (label != null) {
                Text(
                    text = if (isPlaying) stringResource(R.string.action_stop_audio) else label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isPlaying) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimary
                    }
                )
            }
        }
    }
}

@Composable
fun SmallIconCopyButton(
    onCopy: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilledTonalIconButton(
        onClick = onCopy,
        modifier = modifier.minimumInteractiveComponentSize(),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
        )
    ) {
        Icon(
            imageVector = Icons.Rounded.ContentCopy,
            contentDescription = stringResource(R.string.action_copy),
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(18.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguagePickerBottomSheet(
    title: String,
    options: List<VoiceLanguage>,
    selectedLanguage: VoiceLanguage,
    onSelect: (VoiceLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            options.forEach { lang ->
                val isSelected = lang == selectedLanguage
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            onSelect(lang)
                            onDismiss()
                        }
                        .minimumInteractiveComponentSize(),
                    shape = RoundedCornerShape(18.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    },
                    border = if (isSelected) {
                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    } else null
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(lang.accentColor)
                            )
                            Column {
                                Text(
                                    text = lang.burmeseName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${lang.nativeName} · ${lang.englishName}",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = lang.scriptFont
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeModeBottomSheet(
    currentMode: ThemeMode,
    onSelectMode: (ThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    val entries = listOf(
        Triple(ThemeMode.SYSTEM, R.string.theme_system, Icons.Rounded.BrightnessAuto),
        Triple(ThemeMode.LIGHT, R.string.theme_light, Icons.Rounded.LightMode),
        Triple(ThemeMode.DARK, R.string.theme_dark, Icons.Rounded.DarkMode)
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.theme_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            entries.forEach { (mode, labelRes, icon) ->
                val selected = mode == currentMode
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            onSelectMode(mode)
                            onDismiss()
                        }
                        .minimumInteractiveComponentSize()
                        .testTag("theme_option_${mode.key}"),
                    shape = RoundedCornerShape(18.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    },
                    border = if (selected) {
                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    } else null
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

internal class SweepShaderCache {
    private var lastW: Float = -1f
    private var lastH: Float = -1f
    private var shader: SweepGradient? = null

    fun getOrCreate(
        w: Float,
        h: Float,
        cx: Float,
        cy: Float,
        colors: IntArray,
        positions: FloatArray
    ): SweepGradient {
        val current = shader
        if (current != null && lastW == w && lastH == h) {
            return current
        }
        val created = SweepGradient(cx, cy, colors, positions)
        lastW = w
        lastH = h
        shader = created
        return created
    }
}
