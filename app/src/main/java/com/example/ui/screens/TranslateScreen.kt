package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.VoiceLanguage
import com.example.model.VoiceTranslationResult
import com.example.ui.VoiceUiState
import com.example.ui.components.AudioActionChip
import com.example.ui.components.LanguageDotBadge
import com.example.ui.components.LanguagePickerBottomSheet
import com.example.ui.components.LiveWaveformVisualizer
import com.example.ui.components.RotatingLedBorderFrame
import com.example.ui.components.SmallIconCopyButton
import com.example.ui.components.VoiceOrbButton

@Composable
fun TranslateScreen(
    uiState: VoiceUiState,
    sourceLanguage: VoiceLanguage,
    targetLanguage: VoiceLanguage,
    showAllFourLanguages: Boolean,
    history: List<VoiceTranslationResult>,
    hasMicPermission: Boolean,
    playingItemId: String?,
    synthesizingItemId: String?,
    onSelectSourceLanguage: (VoiceLanguage) -> Unit,
    onSelectTargetLanguage: (VoiceLanguage) -> Unit,
    onSwapLanguages: () -> Unit,
    onToggleShowAllFour: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onMicClick: () -> Unit,
    onCancelRecording: () -> Unit,
    onSpeakText: (itemId: String, text: String, language: VoiceLanguage, phonetic: String) -> Unit,
    onSelectHistoryItem: (VoiceTranslationResult) -> Unit,
    onClearHistory: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showSourcePicker by remember { mutableStateOf(false) }
    var showTargetPicker by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val copiedMsg = stringResource(R.string.copied_toast)

    fun copyToClipboard(text: String) {
        clipboard.setText(AnnotatedString(text))
        Toast.makeText(context, copiedMsg, Toast.LENGTH_SHORT).show()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Language Selector Pill Row
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            tonalElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                LanguagePillButton(
                    language = sourceLanguage,
                    onClick = { showSourcePicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("source_language_button")
                )

                FilledTonalIconButton(
                    onClick = onSwapLanguages,
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("swap_languages_button"),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = stringResource(R.string.action_swap_languages),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                LanguagePillButton(
                    language = targetLanguage,
                    onClick = { showTargetPicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("target_language_button")
                )
            }
        }

        // Translation Page Frame surrounded by Rotating 4-Color LED Light (Green-Red-Yellow-Blue)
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!hasMicPermission) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f))
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.mic_permission_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = stringResource(R.string.mic_permission_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Button(
                                    onClick = onRequestMicPermission,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("grant_mic_button")
                                ) {
                                    Icon(Icons.Rounded.Mic, contentDescription = null)
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Text(stringResource(R.string.action_grant_mic))
                                }
                            }
                        }
                    }
                }

                when (uiState) {
                    is VoiceUiState.Recording -> {
                        item {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LiveWaveformVisualizer(
                                    amplitude = uiState.amplitude,
                                    elapsedSeconds = uiState.elapsedSeconds
                                )
                                TextButton(
                                    onClick = onCancelRecording,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null)
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text(stringResource(R.string.action_stop_audio))
                                }
                            }
                        }
                    }

                    is VoiceUiState.Translating -> {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(24.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(28.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        strokeWidth = 3.dp
                                    )
                                    Column {
                                        Text(
                                            text = stringResource(R.string.mic_translating),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = "ထိုင်း · ပအိုဝ်း · မြန်မာ · ရှမ်း",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    is VoiceUiState.Error -> {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = uiState.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.error
                                    )

                                    if (uiState.message.contains("App Check", ignoreCase = true)) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "App Check Debug Secret:",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        text = com.example.DEFAULT_APPCHECK_DEBUG_SECRET,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                                FilledTonalIconButton(
                                                    onClick = {
                                                        copyToClipboard(com.example.DEFAULT_APPCHECK_DEBUG_SECRET)
                                                    },
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.ContentCopy,
                                                        contentDescription = "Copy debug token",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(
                                            onClick = onDismissError,
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Text(stringResource(R.string.action_retry))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    is VoiceUiState.Success -> {
                        val result = uiState.result
                        item {
                            TranslationResultCards(
                                result = result,
                                showAllFour = showAllFourLanguages,
                                playingItemId = playingItemId,
                                synthesizingItemId = synthesizingItemId,
                                onToggleShowAllFour = onToggleShowAllFour,
                                onSpeakText = onSpeakText,
                                onCopyText = ::copyToClipboard
                            )
                        }
                    }

                    VoiceUiState.Idle -> {
                        item {
                            HeroEmptyStateCard()
                        }
                    }
                }

                if (history.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.label_history),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = onClearHistory,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(4.dp))
                                Text(stringResource(R.string.label_clear_history))
                            }
                        }
                    }

                    items(history.take(8), key = { it.id }) { item ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onSelectHistoryItem(item) },
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        LanguageDotBadge(language = item.detectedSourceLanguage)
                                        Text("→", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        LanguageDotBadge(language = item.targetLanguage)
                                    }
                                    Text(
                                        text = item.sourceTranscript,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = item.detectedSourceLanguage.scriptFont
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.targetTranslation,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontFamily = item.targetLanguage.scriptFont,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                val audioId = "hist_${item.id}_${item.targetLanguage.code}"
                                AudioActionChip(
                                    isPlaying = playingItemId == audioId,
                                    isSynthesizing = synthesizingItemId == audioId,
                                    onClick = {
                                        onSpeakText(
                                            audioId,
                                            item.targetTranslation,
                                            item.targetLanguage,
                                            item.targetPhonetic
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }

        // Bottom Voice Orb Dock
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.background.copy(alpha = 0.96f),
            tonalElevation = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                VoiceOrbButton(
                    isRecording = uiState is VoiceUiState.Recording,
                    isBusy = uiState is VoiceUiState.Translating,
                    amplitude = (uiState as? VoiceUiState.Recording)?.amplitude ?: 0f,
                    onClick = onMicClick,
                    testTag = "mic_button"
                )
                Text(
                    text = when (uiState) {
                        is VoiceUiState.Recording -> stringResource(R.string.mic_listening)
                        is VoiceUiState.Translating -> stringResource(R.string.mic_translating)
                        else -> stringResource(R.string.mic_tap_to_speak)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = if (uiState is VoiceUiState.Recording) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }

    if (showSourcePicker) {
        LanguagePickerBottomSheet(
            title = "ပြောမည့်ဘာသာစကား ရွေးပါ",
            options = VoiceLanguage.selectableSources,
            selectedLanguage = sourceLanguage,
            onSelect = onSelectSourceLanguage,
            onDismiss = { showSourcePicker = false }
        )
    }

    if (showTargetPicker) {
        LanguagePickerBottomSheet(
            title = "ဘာသာပြန်မည့် ဘာသာစကား ရွေးပါ",
            options = VoiceLanguage.selectableTargets,
            selectedLanguage = targetLanguage,
            onSelect = onSelectTargetLanguage,
            onDismiss = { showTargetPicker = false }
        )
    }
}

@Composable
private fun LanguagePillButton(
    language: VoiceLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.minimumInteractiveComponentSize(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(language.accentColor)
                )
                Column {
                    Text(
                        text = language.shortBurmeseName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = language.nativeName,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = language.scriptFont
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun HeroEmptyStateCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        tonalElevation = 3.dp
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_ai_translator_cartoon),
                    contentDescription = stringResource(R.string.app_name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0xCC071614)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = Color(0xFFFFBE4D),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.subtitle_tagline),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFFFFDFB0)
                        )
                    }
                    Text(
                        text = stringResource(R.string.empty_history_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.empty_history_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VoiceLanguage.selectableTargets.forEach { lang ->
                        LanguageDotBadge(
                            language = lang,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TranslationResultCards(
    result: VoiceTranslationResult,
    showAllFour: Boolean,
    playingItemId: String?,
    synthesizingItemId: String?,
    onToggleShowAllFour: () -> Unit,
    onSpeakText: (itemId: String, text: String, language: VoiceLanguage, phonetic: String) -> Unit,
    onCopyText: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Source Transcript Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LanguageDotBadge(language = result.detectedSourceLanguage, showNativeName = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        val srcAudioId = "src_${result.id}"
                        AudioActionChip(
                            isPlaying = playingItemId == srcAudioId,
                            isSynthesizing = synthesizingItemId == srcAudioId,
                            onClick = {
                                onSpeakText(
                                    srcAudioId,
                                    result.sourceTranscript,
                                    result.detectedSourceLanguage,
                                    result.sourcePhonetic
                                )
                            }
                        )
                        SmallIconCopyButton(onCopy = { onCopyText(result.sourceTranscript) })
                    }
                }

                Text(
                    text = result.sourceTranscript,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = result.detectedSourceLanguage.scriptFont,
                        lineHeight = 30.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (result.sourcePhonetic.isNotBlank()) {
                    Text(
                        text = result.sourcePhonetic,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 2. Primary Target Translation Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LanguageDotBadge(language = result.targetLanguage, showNativeName = true)
                    SmallIconCopyButton(onCopy = { onCopyText(result.targetTranslation) })
                }

                Text(
                    text = result.targetTranslation,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = result.targetLanguage.scriptFont,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 36.sp
                    ),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )

                if (result.targetPhonetic.isNotBlank()) {
                    Text(
                        text = "${stringResource(R.string.label_pronunciation)}: ${result.targetPhonetic}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }

                if (result.culturalNote.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                    ) {
                        Text(
                            text = result.culturalNote,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                val targetAudioId = "result_${result.id}_${result.targetLanguage.code}"
                AudioActionChip(
                    isPlaying = playingItemId == targetAudioId,
                    isSynthesizing = synthesizingItemId == targetAudioId,
                    label = stringResource(R.string.action_listen),
                    onClick = {
                        onSpeakText(
                            targetAudioId,
                            result.targetTranslation,
                            result.targetLanguage,
                            result.targetPhonetic
                        )
                    },
                    modifier = Modifier.testTag("listen_primary_button")
                )
            }
        }

        // 3. Toggle & All-4-Languages Breakdown
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.label_all_four_languages),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Switch(
                    checked = showAllFour,
                    onCheckedChange = { onToggleShowAllFour() },
                    modifier = Modifier.testTag("show_all_four_switch")
                )
            }
        }

        AnimatedVisibility(
            visible = showAllFour,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                VoiceLanguage.selectableTargets
                    .filter { it != result.targetLanguage }
                    .forEach { lang ->
                        val entry = result.allTranslations[lang]
                        if (entry != null && entry.text.isNotBlank()) {
                            val cardAudioId = "all_${result.id}_${lang.code}"
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    lang.accentColor.copy(alpha = 0.25f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        LanguageDotBadge(language = lang, showNativeName = true)
                                        Text(
                                            text = entry.text,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = lang.scriptFont,
                                                lineHeight = 26.sp
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (entry.phonetic.isNotBlank()) {
                                            Text(
                                                text = entry.phonetic,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        AudioActionChip(
                                            isPlaying = playingItemId == cardAudioId,
                                            isSynthesizing = synthesizingItemId == cardAudioId,
                                            onClick = {
                                                onSpeakText(
                                                    cardAudioId,
                                                    entry.text,
                                                    lang,
                                                    entry.phonetic
                                                )
                                            }
                                        )
                                        SmallIconCopyButton(onCopy = { onCopyText(entry.text) })
                                    }
                                }
                            }
                        }
                    }
            }
        }
    }
}
