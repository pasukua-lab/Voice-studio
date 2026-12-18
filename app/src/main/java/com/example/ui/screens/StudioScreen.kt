package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ModelDownloadStatus
import com.example.model.findKokoroVoice
import com.example.model.formatDurationMs
import com.example.model.formatWeightMultiplier
import com.example.tts.PlaybackStatus
import com.example.ui.MainUiState
import com.example.ui.components.BlendRatioStackedBar
import com.example.ui.components.StudioScreenHeader
import com.example.ui.components.VoiceDropdownField
import com.example.ui.components.WaveformVisualizer
import com.example.ui.theme.StudioMonoStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun StudioScreen(
    uiState: MainUiState,
    onScriptChange: (String) -> Unit,
    onClearScript: () -> Unit,
    onPasteScript: (String?) -> Unit,
    onToggleBlending: (Boolean) -> Unit,
    onToggleBlendingExpanded: () -> Unit,
    onSelectSingleVoice: (String) -> Unit,
    onUpdateSlotVoice: (Int, String) -> Unit,
    onUpdateSlotWeight: (Int, Float) -> Unit,
    onAddThirdVoice: () -> Unit,
    onRemoveThirdVoice: () -> Unit,
    onOpenSavePreset: () -> Unit,
    onUpdateSpeed: (Float) -> Unit,
    onResetSpeed: () -> Unit,
    onGenerateAndPlay: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onExportWav: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        val isWideLayout = maxWidth >= 720.dp

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = if (isWideLayout) 1040.dp else 600.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            StudioScreenHeader(
                title = stringResource(R.string.studio_header_title),
                subtitle = stringResource(R.string.studio_header_subtitle),
                trailingBadge = {
                    ModelBadgePill(modelStatus = uiState.modelStatus)
                },
            )

            ActiveVoiceBadgeCard(
                badgeText = uiState.activeVoiceBadgeText,
                canSaveMix = uiState.canSaveCurrentMix,
                onSaveMixClick = onOpenSavePreset,
            )

            if (isWideLayout) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1.1f),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        ScriptInputCard(
                            text = uiState.scriptText,
                            maxCharacters = uiState.maxCharacters,
                            onTextChange = onScriptChange,
                            onClear = onClearScript,
                            onPaste = onPasteScript,
                        )
                        VoiceBlendingPanel(
                            uiState = uiState,
                            onToggleBlending = onToggleBlending,
                            onToggleExpanded = onToggleBlendingExpanded,
                            onSelectSingleVoice = onSelectSingleVoice,
                            onUpdateSlotVoice = onUpdateSlotVoice,
                            onUpdateSlotWeight = onUpdateSlotWeight,
                            onAddThirdVoice = onAddThirdVoice,
                            onRemoveThirdVoice = onRemoveThirdVoice,
                        )
                    }

                    Column(
                        modifier = Modifier.weight(0.9f),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        AudioControlsCard(
                            uiState = uiState,
                            onUpdateSpeed = onUpdateSpeed,
                            onResetSpeed = onResetSpeed,
                            onGenerateAndPlay = onGenerateAndPlay,
                            onPause = onPause,
                            onStop = onStop,
                            onExportWav = onExportWav,
                        )
                    }
                }
            } else {
                ScriptInputCard(
                    text = uiState.scriptText,
                    maxCharacters = uiState.maxCharacters,
                    onTextChange = onScriptChange,
                    onClear = onClearScript,
                    onPaste = onPasteScript,
                )

                VoiceBlendingPanel(
                    uiState = uiState,
                    onToggleBlending = onToggleBlending,
                    onToggleExpanded = onToggleBlendingExpanded,
                    onSelectSingleVoice = onSelectSingleVoice,
                    onUpdateSlotVoice = onUpdateSlotVoice,
                    onUpdateSlotWeight = onUpdateSlotWeight,
                    onAddThirdVoice = onAddThirdVoice,
                    onRemoveThirdVoice = onRemoveThirdVoice,
                )

                AudioControlsCard(
                    uiState = uiState,
                    onUpdateSpeed = onUpdateSpeed,
                    onResetSpeed = onResetSpeed,
                    onGenerateAndPlay = onGenerateAndPlay,
                    onPause = onPause,
                    onStop = onStop,
                    onExportWav = onExportWav,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ModelBadgePill(modelStatus: ModelDownloadStatus) {
    val (label, containerColor, contentColor) = when (modelStatus) {
        ModelDownloadStatus.READY -> Triple(
            "Kokoro Ready",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )
        ModelDownloadStatus.DOWNLOADING -> Triple(
            "Downloading…",
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
        )
        ModelDownloadStatus.NOT_DOWNLOADED -> Triple(
            "Preview Engine",
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(999.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun ActiveVoiceBadgeCard(
    badgeText: String,
    canSaveMix: Boolean,
    onSaveMixClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_voice_badge"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = "Active voice configuration",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (canSaveMix) {
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = onSaveMixClick,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("studio_save_blend_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.save_current_blend))
                }
            }
        }
    }
}

@Composable
private fun ScriptInputCard(
    text: String,
    maxCharacters: Int,
    onTextChange: (String) -> Unit,
    onClear: () -> Unit,
    onPaste: (String?) -> Unit,
) {
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val pasteDescription = stringResource(R.string.cd_paste_text)
    val clearDescription = stringResource(R.string.cd_clear_text)

    ElevatedCard(
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.studio_script_label),
                    style = MaterialTheme.typography.titleMedium,
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.studio_char_counter, text.length, maxCharacters),
                        style = StudioMonoStyle,
                        color = if (text.length >= maxCharacters) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("character_counter"),
                    )
                }
            }

            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                placeholder = { Text(stringResource(R.string.studio_script_placeholder)) },
                minLines = 4,
                maxLines = 7,
                textStyle = MaterialTheme.typography.bodyLarge,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("script_text_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = { onPaste(clipboardManager.getText()?.text) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = pasteDescription }
                        .testTag("paste_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentPaste,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_paste))
                }

                Spacer(modifier = Modifier.width(10.dp))

                TextButton(
                    onClick = onClear,
                    enabled = text.isNotEmpty(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = clearDescription }
                        .testTag("clear_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Clear,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_clear))
                }
            }
        }
    }
}

@Composable
private fun VoiceBlendingPanel(
    uiState: MainUiState,
    onToggleBlending: (Boolean) -> Unit,
    onToggleExpanded: () -> Unit,
    onSelectSingleVoice: (String) -> Unit,
    onUpdateSlotVoice: (Int, String) -> Unit,
    onUpdateSlotWeight: (Int, Float) -> Unit,
    onAddThirdVoice: () -> Unit,
    onRemoveThirdVoice: () -> Unit,
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (uiState.isBlendingExpanded) 180f else 0f,
        animationSpec = spring(),
        label = "blendingChevronRotation",
    )
    val expandDescription = stringResource(R.string.cd_expand_blending)
    val slotColors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
    )

    ElevatedCard(
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable(onClick = onToggleExpanded)
                    .semantics { contentDescription = expandDescription }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("blending_panel_header"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.blending_panel_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = if (uiState.isBlendingEnabled) {
                                "${uiState.blendSlots.size}-voice weighted embedding"
                            } else {
                                "Single speaker selection"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.rotate(chevronRotation),
                )
            }

            AnimatedVisibility(
                visible = uiState.isBlendingExpanded,
                enter = expandVertically(spring()) + fadeIn(),
                exit = shrinkVertically(spring()) + fadeOut(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.enable_voice_blending),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = uiState.isBlendingEnabled,
                            onCheckedChange = onToggleBlending,
                            modifier = Modifier
                                .semantics { contentDescription = "Enable Voice Blending" }
                                .testTag("blending_toggle_switch"),
                        )
                    }

                    if (!uiState.isBlendingEnabled) {
                        val voice = findKokoroVoice(uiState.singleVoiceId)
                        VoiceDropdownField(
                            label = stringResource(R.string.single_voice_label),
                            selectedVoiceId = uiState.singleVoiceId,
                            onVoiceSelected = onSelectSingleVoice,
                            accentColor = MaterialTheme.colorScheme.primary,
                            testTagName = "single_voice_dropdown",
                        )
                        Text(
                            text = "${voice.accent} • ${voice.gender} • ${voice.styleTag}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        BlendRatioStackedBar(slots = uiState.blendSlots)

                        uiState.blendSlots.forEachIndexed { index, slot ->
                            val voiceInfo = findKokoroVoice(slot.voiceId)
                            val slotColor = slotColors[index % slotColors.size]
                            val percent = (slot.weight * 100f).roundToInt()
                            val sliderDesc = stringResource(
                                R.string.cd_voice_weight_slider,
                                voiceInfo.displayName,
                            )

                            OutlinedCard(
                                colors = CardDefaults.outlinedCardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        VoiceDropdownField(
                                            label = stringResource(R.string.voice_slot_label, index + 1),
                                            selectedVoiceId = slot.voiceId,
                                            onVoiceSelected = { newId -> onUpdateSlotVoice(index, newId) },
                                            accentColor = slotColor,
                                            testTagName = "blend_voice_dropdown_$index",
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (index == 2 && uiState.blendSlots.size == 3) {
                                            IconButton(
                                                onClick = onRemoveThirdVoice,
                                                modifier = Modifier.testTag("remove_voice_button_$index"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.RemoveCircleOutline,
                                                    contentDescription = stringResource(R.string.cd_remove_voice, index + 1),
                                                    tint = MaterialTheme.colorScheme.error,
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${voiceInfo.accent} • ${voiceInfo.styleTag}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Surface(
                                            color = slotColor.copy(alpha = 0.18f),
                                            shape = RoundedCornerShape(6.dp),
                                        ) {
                                            Text(
                                                text = "$percent% • ${formatWeightMultiplier(slot.weight)}",
                                                style = StudioMonoStyle,
                                                color = slotColor,
                                                modifier = Modifier
                                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                                                    .testTag("blend_ratio_label_$index"),
                                            )
                                        }
                                    }

                                    Slider(
                                        value = slot.weight,
                                        onValueChange = { value -> onUpdateSlotWeight(index, value) },
                                        valueRange = 0f..1f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = slotColor,
                                            activeTrackColor = slotColor,
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .semantics { contentDescription = sliderDesc }
                                            .testTag("blend_weight_slider_$index"),
                                    )
                                }
                            }
                        }

                        if (uiState.blendSlots.size < 3) {
                            OutlinedButton(
                                onClick = onAddThirdVoice,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("add_third_voice_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.add_third_voice))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioControlsCard(
    uiState: MainUiState,
    onUpdateSpeed: (Float) -> Unit,
    onResetSpeed: () -> Unit,
    onGenerateAndPlay: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onExportWav: () -> Unit,
) {
    val engine = uiState.engineState
    val playbackFraction = when {
        engine.status == PlaybackStatus.SYNTHESIZING -> engine.synthesisProgress
        engine.totalDurationMs > 0L ->
            (engine.elapsedMs.toFloat() / engine.totalDurationMs.toFloat()).coerceIn(0f, 1f)
        else -> 0f
    }

    val speedSliderDesc = stringResource(R.string.cd_speed_slider)
    val resetSpeedDesc = stringResource(R.string.cd_reset_speed)
    val progressDesc = stringResource(R.string.cd_playback_progress)

    ElevatedCard(
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.playback_controls_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                PlaybackStatusChip(status = engine.status, synthesisProgress = engine.synthesisProgress)
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WaveformVisualizer(
                        amplitudes = engine.waveformAmplitudes,
                        progress = playbackFraction,
                        status = engine.status,
                    )

                    LinearProgressIndicator(
                        progress = { playbackFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .semantics { contentDescription = progressDesc }
                            .testTag("playback_progress_bar"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = formatDurationMs(engine.elapsedMs),
                            style = StudioMonoStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("elapsed_duration_text"),
                        )
                        Text(
                            text = formatDurationMs(engine.totalDurationMs),
                            style = StudioMonoStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("total_duration_text"),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.speed_label),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.2f×", uiState.speed),
                                style = StudioMonoStyle,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                                    .testTag("speed_value_label"),
                            )
                        }
                    }

                    TextButton(
                        onClick = onResetSpeed,
                        enabled = uiState.speed != 1.0f,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = resetSpeedDesc }
                            .testTag("reset_speed_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.action_reset))
                    }
                }

                Slider(
                    value = uiState.speed,
                    onValueChange = onUpdateSpeed,
                    valueRange = 0.5f..2.0f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = speedSliderDesc }
                        .testTag("speed_slider"),
                )
            }

            val isSynthesizing = engine.status == PlaybackStatus.SYNTHESIZING
            val isPlaying = engine.status == PlaybackStatus.PLAYING
            val isPaused = engine.status == PlaybackStatus.PAUSED
            val canStop = isSynthesizing || isPlaying || isPaused

            Button(
                onClick = onGenerateAndPlay,
                enabled = !isSynthesizing && uiState.scriptText.isNotBlank(),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("generate_play_button"),
            ) {
                if (isSynthesizing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.5.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(stringResource(R.string.action_synthesizing))
                } else {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isPaused) {
                            stringResource(R.string.action_resume)
                        } else {
                            stringResource(R.string.action_generate_play)
                        },
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = onPause,
                    enabled = isPlaying,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("pause_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Pause,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.action_pause),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                FilledTonalButton(
                    onClick = onStop,
                    enabled = canStop,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("stop_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.action_stop),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                OutlinedButton(
                    onClick = onExportWav,
                    enabled = uiState.scriptText.isNotBlank(),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1.25f)
                        .heightIn(min = 48.dp)
                        .testTag("export_wav_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.action_export_wav),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaybackStatusChip(
    status: PlaybackStatus,
    synthesisProgress: Float,
) {
    val (label, bg, fg) = when (status) {
        PlaybackStatus.IDLE -> Triple(
            "READY",
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PlaybackStatus.SYNTHESIZING -> Triple(
            "SYNTH ${(synthesisProgress * 100).roundToInt()}%",
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
        )
        PlaybackStatus.PLAYING -> Triple(
            "PLAYING",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )
        PlaybackStatus.PAUSED -> Triple(
            "PAUSED",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(6.dp),
    ) {
        Text(
            text = label,
            style = StudioMonoStyle,
            color = fg,
            modifier = Modifier
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .testTag("playback_status_chip"),
        )
    }
}
