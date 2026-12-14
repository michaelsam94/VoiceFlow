package com.michaelsam94.voiceflow.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.michaelsam94.voiceflow.audio.AudioPlaybackState
import com.michaelsam94.voiceflow.data.local.AiEngineUsed
import com.michaelsam94.voiceflow.ui.theme.LocalInkVoiceColors
import java.util.Locale
import kotlin.math.max
import kotlin.math.sin

@Composable
fun RuledPaperCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    accentBarColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val semantic = LocalInkVoiceColors.current
    val shape = MaterialTheme.shapes.medium
    val border = BorderStroke(1.dp, semantic.hairlineBorder)

    val cardContent: @Composable () -> Unit = {
        Row(modifier = Modifier.fillMaxWidth()) {
            if (accentBarColor != null) {
                Canvas(
                    modifier = Modifier
                        .width(4.dp)
                        .height(44.dp)
                        .padding(top = 12.dp)
                ) {
                    drawRoundRect(
                        color = accentBarColor,
                        cornerRadius = CornerRadius(4.dp.toPx())
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(16.dp),
                content = content
            )
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = border,
            tonalElevation = 1.dp,
            content = cardContent
        )
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = border,
            tonalElevation = 1.dp,
            content = cardContent
        )
    }
}

@Composable
fun EngineProvenanceBadge(
    engine: AiEngineUsed,
    modifier: Modifier = Modifier
) {
    val semantic = LocalInkVoiceColors.current
    val (bg, fg, icon) = when (engine) {
        AiEngineUsed.ON_DEVICE_NANO -> Triple(
            semantic.sageContainer,
            semantic.onSageContainer,
            Icons.Filled.Memory
        )
        AiEngineUsed.CLOUD_HYDROGEN, AiEngineUsed.CLOUD_FLASH_LITE -> Triple(
            semantic.ochreContainer,
            semantic.ochreAccent,
            Icons.Filled.CloudDone
        )
        AiEngineUsed.UNPROCESSED -> Triple(
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Outlined.Description
        )
    }

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = engine.displayLabel,
                style = MaterialTheme.typography.labelSmall,
                color = fg
            )
        }
    }
}

@Composable
fun InkWaveformVisualizer(
    isRecording: Boolean,
    amplitude: Float,
    modifier: Modifier = Modifier
) {
    val barCount = 30
    val bars = remember { mutableStateListOf(*Array(barCount) { 0.14f }) }
    val smoothAmp by animateFloatAsState(
        targetValue = if (isRecording) amplitude else 0.08f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "waveform_amp"
    )

    LaunchedEffect(isRecording, amplitude) {
        if (isRecording) {
            val next = (0.14f + amplitude * 0.86f).coerceIn(0.12f, 1f)
            bars.removeAt(0)
            bars.add(next)
        } else {
            for (i in 0 until barCount) {
                bars[i] = 0.12f + 0.06f * sin(i * 0.6f)
            }
        }
    }

    val activeColor = MaterialTheme.colorScheme.primary
    val mutedColor = MaterialTheme.colorScheme.outline

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
    ) {
        val totalWidth = size.width
        val step = totalWidth / barCount
        val barWidth = (step * 0.56f).coerceAtLeast(3.dp.toPx())
        val centerY = size.height / 2f

        for (i in 0 until barCount) {
            val fraction = if (isRecording) {
                max(bars[i], smoothAmp * (0.5f + 0.5f * ((i % 4) / 3f)))
            } else {
                bars[i]
            }.coerceIn(0.1f, 1f)
            val barHeight = size.height * fraction
            val x = i * step + (step - barWidth) / 2f
            drawRoundRect(
                color = if (isRecording) activeColor else mutedColor.copy(alpha = 0.55f),
                topLeft = Offset(x, centerY - barHeight / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f)
            )
        }
    }
}

@Composable
fun AudioPlaybackStrip(
    filePath: String,
    playbackState: AudioPlaybackState,
    onTogglePlay: (String) -> Unit,
    onSeek: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isCurrent = playbackState.activePath == filePath
    val isPlaying = isCurrent && playbackState.isPlaying
    val position = if (isCurrent) playbackState.positionMs else 0
    val duration = if (isCurrent && playbackState.durationMs > 0) playbackState.durationMs else 1

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, LocalInkVoiceColors.current.hairlineBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onTogglePlay(filePath) },
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("audio_play_pause_button")
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Pause recording" else "Play recording"
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                Slider(
                    value = position.toFloat().coerceIn(0f, duration.toFloat()),
                    onValueChange = { if (isCurrent) onSeek(it.toInt()) },
                    valueRange = 0f..duration.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isCurrent) {
                    "${formatDurationMs(position.toLong())} / ${formatDurationMs(duration.toLong())}"
                } else {
                    "Local Tape"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
