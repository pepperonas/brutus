@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.pepperonas.brutus.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pepperonas.brutus.R
import com.pepperonas.brutus.ui.theme.rememberReducedMotion
import com.pepperonas.brutus.util.AlarmSound
import com.pepperonas.brutus.util.SoundPreviewPlayer
import com.pepperonas.brutus.util.rememberBrutusHaptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Compact 1-row M3 Expressive sound selector card used across Alarm Editor, Timer, and Sunrise
 * Settings. Shows the selected sound name + description, an inline play/stop preview button, and
 * opens [SoundPickerSheet] on tap — replacing huge walls of 10–27 inline chips.
 */
@Composable
internal fun SoundSelectorCard(
    title: String,
    selected: AlarmSound,
    isPlaying: Boolean,
    onOpenPicker: () -> Unit,
    onTogglePreview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberBrutusHaptics()
    val canPreview = selected != AlarmSound.SILENT
    val container by animateColorAsState(
        targetValue = if (isPlaying) cs.secondaryContainer else cs.surfaceContainerHigh,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "soundCardContainer",
    )

    Card(
        onClick = {
            haptics.tick()
            onOpenPicker()
        },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = container),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (isPlaying) cs.primary else cs.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = when {
                        isPlaying -> Icons.Default.GraphicEq
                        selected == AlarmSound.SILENT -> Icons.AutoMirrored.Filled.VolumeOff
                        else -> Icons.Default.MusicNote
                    },
                    contentDescription = null,
                    tint = if (isPlaying) cs.onPrimary else cs.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onSurfaceVariant,
                )
                Text(
                    text = stringResource(selected.labelRes),
                    style = MaterialTheme.typography.titleMedium,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isPlaying) stringResource(R.string.sound_playing)
                    else stringResource(selected.descriptionRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isPlaying) cs.primary else cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (canPreview) {
                Spacer(Modifier.width(8.dp))
                FilledTonalIconButton(
                    onClick = {
                        haptics.tick()
                        onTogglePreview()
                    },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = if (isPlaying) cs.primary else cs.surfaceContainerHighest,
                        contentColor = if (isPlaying) cs.onPrimary else cs.onSurfaceVariant,
                    ),
                ) {
                    val iconSpatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
                    val iconEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                    AnimatedContent(
                        targetState = isPlaying,
                        transitionSpec = {
                            (scaleIn(iconSpatial) + fadeIn(iconEffects)) togetherWith
                                (scaleOut(iconSpatial) + fadeOut(iconEffects))
                        },
                        label = "previewIcon",
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = stringResource(
                                if (playing) R.string.sound_preview_stop else R.string.sound_preview_play
                            ),
                        )
                    }
                }
            }
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = cs.onSurfaceVariant,
            )
        }
    }
}

private enum class SoundFilter { ALL, HARSH, GENTLE }

/**
 * Clean, categorized M3 Expressive bottom sheet for picking an [AlarmSound].
 * Shows every sound's description inline, supports Intense / Gentle filtering when both kinds are
 * present, previews on tap with a live pulsing equalizer badge, and stops audio when closed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SoundPickerSheet(
    title: String = stringResource(R.string.sound_picker_title),
    sounds: List<AlarmSound>,
    selected: AlarmSound,
    onSelect: (AlarmSound) -> Unit,
    onPreview: (AlarmSound) -> Unit,
    onStopPreview: () -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberBrutusHaptics()
    val hasHarsh = remember(sounds) { sounds.any { !it.gentle && it != AlarmSound.SILENT && it != AlarmSound.SYSTEM } }
    val hasGentle = remember(sounds) { sounds.any { it.gentle } }
    val showCategories = hasHarsh && hasGentle

    var filter by remember { mutableStateOf(SoundFilter.ALL) }
    var playingSound by remember { mutableStateOf<AlarmSound?>(null) }

    // Mirror SoundPreviewPlayer's auto-stop timer so the playing indicator settles automatically.
    LaunchedEffect(playingSound) {
        if (playingSound != null) {
            delay(SoundPreviewPlayer.PREVIEW_MS)
            playingSound = null
        }
    }

    DisposableEffect(Unit) {
        onDispose { onStopPreview() }
    }

    val visibleSounds = remember(sounds, filter) {
        when (filter) {
            SoundFilter.ALL -> sounds
            SoundFilter.HARSH -> sounds.filter { !it.gentle }
            SoundFilter.GENTLE -> sounds.filter { it.gentle || it == AlarmSound.SILENT || it == AlarmSound.SYSTEM }
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    ModalBottomSheet(
        onDismissRequest = {
            onStopPreview()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                AnimatedVisibility(
                    visible = playingSound != null,
                    enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) + scaleIn(MaterialTheme.motionScheme.fastSpatialSpec()),
                    exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) + scaleOut(MaterialTheme.motionScheme.fastSpatialSpec()),
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            haptics.tick()
                            playingSound = null
                            onStopPreview()
                        },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    ) {
                        Icon(
                            Icons.Default.Stop,
                            contentDescription = stringResource(R.string.sound_preview_stop),
                        )
                    }
                }
            }

            if (showCategories) {
                Spacer(Modifier.height(12.dp))
                val tabs = listOf(
                    SoundFilter.ALL to R.string.sound_category_all,
                    SoundFilter.HARSH to R.string.sound_category_harsh,
                    SoundFilter.GENTLE to R.string.sound_category_gentle,
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    tabs.forEachIndexed { index, (tab, labelRes) ->
                        SegmentedButton(
                            selected = filter == tab,
                            onClick = {
                                haptics.tick()
                                filter = tab
                            },
                            shape = SegmentedButtonDefaults.itemShape(index, tabs.size),
                            label = { Text(stringResource(labelRes), maxLines = 1) },
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
            ) {
                itemsIndexed(visibleSounds, key = { _, s -> s.id }) { index, snd ->
                    val isSelected = snd == selected
                    val isPlaying = playingSound == snd
                    SoundListItem(
                        sound = snd,
                        selected = isSelected,
                        isPlaying = isPlaying,
                        shape = groupedSegmentShape(index, visibleSounds.size),
                        onClick = {
                            haptics.tick()
                            onSelect(snd)
                            if (snd == AlarmSound.SILENT) {
                                playingSound = null
                                onStopPreview()
                            } else if (isPlaying) {
                                playingSound = null
                                onStopPreview()
                            } else {
                                playingSound = snd
                                onPreview(snd)
                            }
                        },
                        onConfirm = {
                            haptics.tap()
                            onSelect(snd)
                            onStopPreview()
                            scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
                        },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

@Composable
private fun SoundListItem(
    sound: AlarmSound,
    selected: Boolean,
    isPlaying: Boolean,
    shape: androidx.compose.ui.graphics.Shape,
    onClick: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val reduced = rememberReducedMotion()
    val container by animateColorAsState(
        targetValue = when {
            selected -> cs.secondaryContainer
            else -> cs.surfaceContainer
        },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "soundRowBg",
    )
    val pulseScale = if (isPlaying && !reduced) {
        val inf = rememberInfiniteTransition(label = "eqPulse")
        inf.animateFloat(
            initialValue = 0.88f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "eqScale",
        )
    } else null

    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = container),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isPlaying -> cs.primary
                            selected -> cs.primaryContainer
                            else -> cs.surfaceContainerHighest
                        }
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = when {
                        isPlaying -> Icons.Default.GraphicEq
                        sound == AlarmSound.SILENT -> Icons.AutoMirrored.Filled.VolumeOff
                        selected -> Icons.Default.Check
                        else -> Icons.AutoMirrored.Filled.VolumeUp
                    },
                    contentDescription = null,
                    tint = when {
                        isPlaying -> cs.onPrimary
                        selected -> cs.onPrimaryContainer
                        else -> cs.onSurfaceVariant
                    },
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer {
                            val s = pulseScale?.value ?: 1f
                            scaleX = s
                            scaleY = s
                        },
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(sound.labelRes),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (selected) cs.onSecondaryContainer else cs.onSurface,
                )
                Text(
                    text = stringResource(sound.descriptionRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) cs.onSecondaryContainer.copy(alpha = 0.8f) else cs.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected) {
                Spacer(Modifier.width(8.dp))
                FilledTonalIconButton(
                    onClick = onConfirm,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = cs.primary,
                        contentColor = cs.onPrimary,
                    ),
                ) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = stringResource(R.string.action_save),
                    )
                }
            }
        }
    }
}

/** Shared M3 Expressive grouped-list segment shape (large outer corners, small inner seams). */
@Composable
internal fun groupedSegmentShape(index: Int, count: Int): androidx.compose.ui.graphics.Shape {
    val outer = MaterialTheme.shapes.large
    val inner = MaterialTheme.shapes.extraSmall.topStart
    val first = index == 0
    val last = index == count - 1
    return outer.copy(
        topStart = if (first) outer.topStart else inner,
        topEnd = if (first) outer.topEnd else inner,
        bottomStart = if (last) outer.bottomStart else inner,
        bottomEnd = if (last) outer.bottomEnd else inner,
    )
}
