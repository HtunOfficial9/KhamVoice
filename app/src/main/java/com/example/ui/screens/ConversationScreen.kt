package com.example.ui.screens

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.VoiceLanguage
import com.example.ui.ActiveMicTarget
import com.example.ui.ConversationTurn
import com.example.ui.VoiceUiState
import com.example.ui.components.AudioActionChip
import com.example.ui.components.LanguageDotBadge
import com.example.ui.components.LanguagePickerBottomSheet
import com.example.ui.components.LiveWaveformVisualizer
import com.example.ui.components.RotatingLedBorderFrame
import com.example.ui.components.SweepShaderCache
import com.example.ui.theme.LedBlue
import com.example.ui.theme.LedGreen
import com.example.ui.theme.LedRed
import com.example.ui.theme.LedYellow

@Composable
fun ConversationScreen(
    uiState: VoiceUiState,
    activeMicTarget: ActiveMicTarget?,
    personALanguage: VoiceLanguage,
    personBLanguage: VoiceLanguage,
    turns: List<ConversationTurn>,
    playingItemId: String?,
    synthesizingItemId: String?,
    onSelectPersonALanguage: (VoiceLanguage) -> Unit,
    onSelectPersonBLanguage: (VoiceLanguage) -> Unit,
    onSpeakAsPersonA: () -> Unit,
    onSpeakAsPersonB: () -> Unit,
    onPlayTurn: (itemId: String, text: String, language: VoiceLanguage, phonetic: String) -> Unit,
    onClearConversation: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pickingPersonA by remember { mutableStateOf(false) }
    var pickingPersonB by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Conversation Header Bar
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PersonLangChip(
                    roleLabel = stringResource(R.string.person_a),
                    language = personALanguage,
                    onClick = { pickingPersonA = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("person_a_lang_button")
                )

                Text(
                    text = "⇄",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )

                PersonLangChip(
                    roleLabel = stringResource(R.string.person_b),
                    language = personBLanguage,
                    onClick = { pickingPersonB = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("person_b_lang_button")
                )

                if (turns.isNotEmpty()) {
                    IconButton(
                        onClick = onClearConversation,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = stringResource(R.string.label_clear_history)
                        )
                    }
                }
            }
        }

        // Conversation Timeline inside Rotating 4-Color LED Frame
        RotatingLedBorderFrame(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            cornerRadius = 28.dp,
            borderWidth = 3.dp,
            containerColor = MaterialTheme.colorScheme.background
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (uiState is VoiceUiState.Recording) {
                    item {
                        LiveWaveformVisualizer(
                            amplitude = uiState.amplitude,
                            elapsedSeconds = uiState.elapsedSeconds
                        )
                    }
                }

                if (uiState is VoiceUiState.Translating) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                Text(
                                    text = stringResource(R.string.mic_translating),
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                        }
                    }
                }

                if (uiState is VoiceUiState.Error) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = uiState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                if (turns.isEmpty() && uiState !is VoiceUiState.Recording && uiState !is VoiceUiState.Translating) {
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 24.dp),
                            shape = RoundedCornerShape(26.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f))
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = stringResource(R.string.tab_conversation),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = stringResource(R.string.conversation_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                items(turns, key = { it.id }) { turn ->
                    val bubbleAlign = if (turn.isPersonA) Alignment.CenterStart else Alignment.CenterEnd
                    val containerColor = if (turn.isPersonA) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
                    }
                    val itemId = "conv_${turn.id}"

                    Box(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            modifier = Modifier
                                .align(bubbleAlign)
                                .fillMaxWidth(0.88f),
                            shape = RoundedCornerShape(22.dp),
                            color = containerColor,
                            border = BorderStroke(
                                1.dp,
                                turn.listenerLanguage.accentColor.copy(alpha = 0.4f)
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LanguageDotBadge(language = turn.listenerLanguage, showNativeName = true)
                                    AudioActionChip(
                                        isPlaying = playingItemId == itemId,
                                        isSynthesizing = synthesizingItemId == itemId,
                                        onClick = {
                                            onPlayTurn(
                                                itemId,
                                                turn.translatedText,
                                                turn.listenerLanguage,
                                                turn.translatedPhonetic
                                            )
                                        }
                                    )
                                }

                                Text(
                                    text = turn.originalText,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = turn.speakerLanguage.scriptFont
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Text(
                                    text = turn.translatedText,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = turn.listenerLanguage.scriptFont,
                                        fontWeight = FontWeight.Bold,
                                        lineHeight = 30.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                if (turn.translatedPhonetic.isNotBlank()) {
                                    Text(
                                        text = turn.translatedPhonetic,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Dual Face-to-Face Voice Mic Buttons with 4-Color LED Glow on Press/Recording
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val isRecordingA = uiState is VoiceUiState.Recording && activeMicTarget == ActiveMicTarget.PERSON_A
            val isRecordingB = uiState is VoiceUiState.Recording && activeMicTarget == ActiveMicTarget.PERSON_B
            val isTranslating = uiState is VoiceUiState.Translating

            DualMicButton(
                roleLabel = stringResource(R.string.person_a),
                language = personALanguage,
                isRecording = isRecordingA,
                enabled = !isTranslating && !isRecordingB,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                onClick = onSpeakAsPersonA,
                modifier = Modifier
                    .weight(1f)
                    .testTag("person_a_mic_button")
            )

            DualMicButton(
                roleLabel = stringResource(R.string.person_b),
                language = personBLanguage,
                isRecording = isRecordingB,
                enabled = !isTranslating && !isRecordingA,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface,
                onClick = onSpeakAsPersonB,
                modifier = Modifier
                    .weight(1f)
                    .testTag("person_b_mic_button")
            )
        }
    }

    if (pickingPersonA) {
        LanguagePickerBottomSheet(
            title = "${stringResource(R.string.person_a)} ဘာသာစကား",
            options = VoiceLanguage.selectableTargets,
            selectedLanguage = personALanguage,
            onSelect = onSelectPersonALanguage,
            onDismiss = { pickingPersonA = false }
        )
    }

    if (pickingPersonB) {
        LanguagePickerBottomSheet(
            title = "${stringResource(R.string.person_b)} ဘာသာစကား",
            options = VoiceLanguage.selectableTargets,
            selectedLanguage = personBLanguage,
            onSelect = onSelectPersonBLanguage,
            onDismiss = { pickingPersonB = false }
        )
    }
}

@Composable
private fun PersonLangChip(
    roleLabel: String,
    language: VoiceLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.minimumInteractiveComponentSize(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = roleLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(language.accentColor)
                    )
                    Text(
                        text = language.shortBurmeseName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun DualMicButton(
    roleLabel: String,
    language: VoiceLanguage,
    isRecording: Boolean,
    enabled: Boolean,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isLit = isPressed || isRecording

    val infiniteTransition = rememberInfiniteTransition(label = "dual_mic_led")
    val angleState = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dual_spin"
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
    val ledPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
    }
    val rectBuffer = remember { RectF() }
    val sweepCache = remember { SweepShaderCache() }

    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .height(70.dp)
            .minimumInteractiveComponentSize()
            .drawBehind {
                if (isLit) {
                    val sweep = sweepCache.getOrCreate(
                        size.width,
                        size.height,
                        center.x,
                        center.y,
                        ledColorInts,
                        ledPositions
                    )
                    drawIntoCanvas { canvas ->
                        shaderMatrix.reset()
                        shaderMatrix.setRotate(angleState.value, center.x, center.y)
                        sweep.setLocalMatrix(shaderMatrix)
                        ledPaint.shader = sweep
                        val radiusPx = 22.dp.toPx()
                        rectBuffer.set(0f, 0f, size.width, size.height)

                        ledPaint.strokeWidth = 8.dp.toPx()
                        ledPaint.alpha = 85
                        canvas.nativeCanvas.drawRoundRect(rectBuffer, radiusPx, radiusPx, ledPaint)

                        ledPaint.strokeWidth = 3.5.dp.toPx()
                        ledPaint.alpha = 255
                        canvas.nativeCanvas.drawRoundRect(rectBuffer, radiusPx, radiusPx, ledPaint)
                    }
                }
            }
            .padding(2.dp),
        shape = RoundedCornerShape(22.dp),
        color = if (isRecording) LedRed else containerColor,
        shadowElevation = if (isLit) 10.dp else 4.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                contentDescription = roleLabel,
                tint = if (isRecording) Color.White else contentColor,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.size(10.dp))
            Column {
                Text(
                    text = if (isRecording) stringResource(R.string.action_stop_audio) else language.shortBurmeseName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isRecording) Color.White else contentColor
                )
                Text(
                    text = roleLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = (if (isRecording) Color.White else contentColor).copy(alpha = 0.85f)
                )
            }
        }
    }
}
