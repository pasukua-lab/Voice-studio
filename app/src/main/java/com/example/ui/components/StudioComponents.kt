package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.KOKORO_VOICES
import com.example.model.VoiceBlendSlot
import com.example.model.findKokoroVoice
import com.example.tts.PlaybackStatus
import com.example.ui.theme.StudioMonoStyle

@Composable
fun StudioScreenHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailingBadge: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailingBadge != null) {
            Spacer(modifier = Modifier.width(12.dp))
            trailingBadge()
        }
    }
}

@Composable
fun WaveformVisualizer(
    amplitudes: List<Float>,
    progress: Float,
    status: PlaybackStatus,
    modifier: Modifier = Modifier,
) {
    val activeStartColor = MaterialTheme.colorScheme.primary
    val activeEndColor = MaterialTheme.colorScheme.secondary
    val inactiveColor = MaterialTheme.colorScheme.outlineVariant
    val synthesizingColor = MaterialTheme.colorScheme.tertiary

    val statusText = when (status) {
        PlaybackStatus.IDLE -> "Idle waveform"
        PlaybackStatus.SYNTHESIZING -> "Synthesizing audio waveform"
        PlaybackStatus.PLAYING -> "Playing audio waveform"
        PlaybackStatus.PAUSED -> "Paused audio waveform"
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .semantics { contentDescription = statusText }
    ) {
        val bars = amplitudes.ifEmpty { List(36) { 0.2f } }
        val totalBars = bars.size
        val slotWidth = size.width / totalBars
        val barWidth = (slotWidth * 0.56f).coerceAtLeast(3f)
        val centerY = size.height / 2f

        bars.forEachIndexed { index, rawAmp ->
            val fraction = (index + 0.5f) / totalBars.toFloat()
            val amp = rawAmp.coerceIn(0.10f, 1.0f)
            val barHeight = (size.height * 0.88f * amp).coerceAtLeast(6f)
            val left = index * slotWidth + (slotWidth - barWidth) / 2f
            val top = centerY - barHeight / 2f

            val color = when (status) {
                PlaybackStatus.SYNTHESIZING -> {
                    if (fraction <= progress) synthesizingColor else inactiveColor
                }
                PlaybackStatus.PLAYING, PlaybackStatus.PAUSED -> {
                    if (fraction <= progress) {
                        if (fraction < 0.6f) activeStartColor else activeEndColor
                    } else {
                        inactiveColor.copy(alpha = 0.7f)
                    }
                }
                PlaybackStatus.IDLE -> inactiveColor.copy(alpha = 0.55f)
            }

            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@Composable
fun BlendRatioStackedBar(
    slots: List<VoiceBlendSlot>,
    modifier: Modifier = Modifier,
) {
    val slotColors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
    )
    val total = slots.sumOf { it.weight.toDouble() }.toFloat().takeIf { it > 0f } ?: 1f

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        slots.forEachIndexed { index, slot ->
            val fraction = (slot.weight / total).coerceAtLeast(0.02f)
            Box(
                modifier = Modifier
                    .weight(fraction)
                    .height(10.dp)
                    .background(slotColors[index % slotColors.size])
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceDropdownField(
    label: String,
    selectedVoiceId: String,
    onVoiceSelected: (String) -> Unit,
    accentColor: Color,
    testTagName: String,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedVoice = findKokoroVoice(selectedVoiceId)

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = "${selectedVoice.displayName} (${selectedVoice.id})",
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(label) },
            leadingIcon = {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
            },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
            },
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .testTag(testTagName),
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            KOKORO_VOICES.forEach { voice ->
                val isSelected = voice.id == selectedVoiceId
                DropdownMenuItem(
                    text = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = voice.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                )
                                Text(
                                    text = "${voice.accent} • ${voice.gender} • ${voice.styleTag}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    text = voice.id,
                                    style = StudioMonoStyle,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    },
                    onClick = {
                        onVoiceSelected(voice.id)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
fun SavePresetDialog(
    formulaPreview: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var presetName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.dialog_save_preset_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = formulaPreview,
                        style = StudioMonoStyle,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(12.dp),
                    )
                }
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it.take(40) },
                    singleLine = true,
                    label = { Text(stringResource(R.string.dialog_preset_name_label)) },
                    placeholder = { Text(stringResource(R.string.dialog_preset_name_hint)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preset_name_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(presetName) },
                enabled = presetName.trim().isNotEmpty(),
                modifier = Modifier.testTag("confirm_save_preset_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_save_preset_button"),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
