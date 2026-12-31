@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.pepperonas.brutus.ui.screens

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pepperonas.brutus.R
import com.pepperonas.brutus.ui.theme.BrutusTheme
import com.pepperonas.brutus.ui.theme.rememberReducedMotion
import com.pepperonas.brutus.ui.theme.springPressed
import com.pepperonas.brutus.ui.theme.timerReadout
import com.pepperonas.brutus.util.AlarmSound
import com.pepperonas.brutus.util.SoundPreviewPlayer
import com.pepperonas.brutus.util.rememberBrutusHaptics
import com.pepperonas.brutus.viewmodel.TimerState
import com.pepperonas.brutus.viewmodel.TimerViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TimerScreen(viewModel: TimerViewModel = viewModel()) {
    val state = viewModel.state
    val liveRemaining = viewModel.liveRemaining
    val selectedSound = viewModel.selectedSound
    val haptics = rememberBrutusHaptics()
    val reducedMotion = rememberReducedMotion()

    var showSoundSheet by remember { mutableStateOf(false) }
    var previewPlaying by remember { mutableStateOf(false) }

    LaunchedEffect(previewPlaying) {
        if (previewPlaying) {
            delay(SoundPreviewPlayer.PREVIEW_MS)
            previewPlaying = false
        }
    }

    // The preview player lives in the shared view model; leaving the tab or the app silences it.
    com.pepperonas.brutus.ui.util.StopWhenHidden {
        previewPlaying = false
        viewModel.player.stop()
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val cancelledMessage = stringResource(R.string.timer_cancelled)
    val undoLabel = stringResource(R.string.action_undo)
    val cancelWithUndo: () -> Unit = {
        val undoable = viewModel.state == TimerState.RUNNING ||
            viewModel.state == TimerState.PAUSED
        if (undoable) haptics.warn() else haptics.tap()
        viewModel.cancel()
        if (undoable) {
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                val result = snackbarHostState.showSnackbar(
                    message = cancelledMessage,
                    actionLabel = undoLabel,
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) viewModel.undoCancel()
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.timer_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp, bottom = 12.dp),
            )

            // Smooth M3 Expressive transition between setup and live countdown ring.
            val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
            val fastEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
            val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
            AnimatedContent(
                targetState = state == TimerState.IDLE,
                transitionSpec = {
                    val enter = if (reducedMotion) fadeIn(effects)
                    else fadeIn(effects) + scaleIn(spatial, initialScale = 0.92f)
                    val exit = if (reducedMotion) fadeOut(fastEffects)
                    else fadeOut(fastEffects) + scaleOut(spatial, targetScale = 0.96f)
                    enter togetherWith exit
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                label = "timerIdleOrActive",
            ) { isIdle ->
                if (isIdle) {
                    val currentTotalSeconds = viewModel.hours * 3600 + viewModel.minutes * 60 + viewModel.seconds
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Spacer(modifier = Modifier.height(8.dp))
                            TimerConfigurator(
                                hours = viewModel.hours,
                                minutes = viewModel.minutes,
                                seconds = viewModel.seconds,
                                onHours = { viewModel.hours = it },
                                onMinutes = { viewModel.minutes = it },
                                onSeconds = { viewModel.seconds = it },
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            QuickPresets(selectedSeconds = currentTotalSeconds) { total ->
                                haptics.tick()
                                viewModel.hours = total / 3600
                                viewModel.minutes = (total / 60) % 60
                                viewModel.seconds = total % 60
                            }
                            Spacer(modifier = Modifier.height(24.dp))
                            SoundSelectorCard(
                                title = stringResource(R.string.timer_end_sound),
                                selected = selectedSound,
                                isPlaying = previewPlaying,
                                onOpenPicker = {
                                    previewPlaying = false
                                    viewModel.player.stop()
                                    showSoundSheet = true
                                },
                                onTogglePreview = {
                                    if (previewPlaying) {
                                        previewPlaying = false
                                        viewModel.player.stop()
                                    } else {
                                        previewPlaying = true
                                        viewModel.player.audition(selectedSound)
                                    }
                                },
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        val startInteraction = remember { MutableInteractionSource() }
                        Button(
                            onClick = {
                                haptics.tap()
                                previewPlaying = false
                                viewModel.start()
                            },
                            enabled = currentTotalSeconds > 0,
                            interactionSource = startInteraction,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .springPressed(startInteraction),
                            shape = MaterialTheme.shapes.large,
                        ) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(ButtonDefaults.IconSize),
                            )
                            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                            Text(
                                stringResource(R.string.timer_start),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                } else {
                    val configuredMs = (viewModel.hours * 3600L + viewModel.minutes * 60L + viewModel.seconds) * 1000L
                    val totalMs = maxOf(viewModel.totalDurationMs, configuredMs, liveRemaining)
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Spacer(modifier = Modifier.weight(0.6f))
                        TimerRing(
                            remainingMs = liveRemaining,
                            totalMs = totalMs,
                            state = state,
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        AnimatedVisibility(
                            visible = state == TimerState.RUNNING || state == TimerState.PAUSED,
                            enter = fadeIn(effects) + scaleIn(spatial, initialScale = 0.85f),
                            exit = fadeOut(fastEffects) + scaleOut(spatial, targetScale = 0.85f),
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    haptics.tap()
                                    viewModel.addTime(60_000L)
                                },
                                shape = CircleShape,
                            ) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(ButtonDefaults.IconSize),
                                )
                                Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                                Text(
                                    stringResource(R.string.timer_add_minute),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        // Expressive button group: pressed button widens, neighbour yields on a spring.
                        val abortInteraction = remember { MutableInteractionSource() }
                        val mainInteraction = remember { MutableInteractionSource() }
                        ButtonGroup(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            FilledTonalButton(
                                onClick = cancelWithUndo,
                                shape = MaterialTheme.shapes.large,
                                interactionSource = abortInteraction,
                                modifier = Modifier
                                    .weight(1f)
                                    .animateWidth(abortInteraction)
                                    .height(64.dp),
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(ButtonDefaults.IconSize),
                                )
                                Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                                Text(
                                    stringResource(R.string.timer_abort),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                            val (mainLabel, mainIcon, mainAction) = when (state) {
                                TimerState.RUNNING -> Triple(
                                    stringResource(R.string.timer_pause),
                                    Icons.Default.Pause,
                                    {
                                        haptics.tap()
                                        viewModel.pause()
                                    },
                                )
                                TimerState.PAUSED -> Triple(
                                    stringResource(R.string.timer_resume),
                                    Icons.Default.PlayArrow,
                                    {
                                        haptics.tap()
                                        viewModel.resume()
                                    },
                                )
                                else -> Triple(
                                    stringResource(R.string.timer_stop),
                                    Icons.Default.Stop,
                                    {
                                        haptics.tap()
                                        viewModel.cancel()
                                    },
                                )
                            }
                            Button(
                                onClick = mainAction,
                                shape = MaterialTheme.shapes.large,
                                interactionSource = mainInteraction,
                                modifier = Modifier
                                    .weight(1f)
                                    .animateWidth(mainInteraction)
                                    .height(64.dp),
                            ) {
                                Icon(
                                    mainIcon,
                                    contentDescription = null,
                                    modifier = Modifier.size(ButtonDefaults.IconSize),
                                )
                                Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                                RollingLabel(mainLabel)
                            }
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                }
            }
        }
    }

    if (showSoundSheet) {
        SoundPickerSheet(
            title = stringResource(R.string.timer_end_sound),
            sounds = AlarmSound.gentleSounds(),
            selected = selectedSound,
            onSelect = { snd -> viewModel.selectSound(snd) },
            onPreview = { snd -> viewModel.player.audition(snd) },
            onStopPreview = { viewModel.player.stop() },
            onDismiss = { showSoundSheet = false },
        )
    }
}

/**
 * Live countdown inside an M3 Expressive wavy ring: the wave rolls while active, smoothly flattens
 * when paused, and flips to error tones with a calm pulse when finished.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TimerRing(remainingMs: Long, totalMs: Long, state: TimerState) {
    val finished = state == TimerState.FINISHED
    val paused = state == TimerState.PAUSED
    val reducedMotion = rememberReducedMotion()

    val raw = if (totalMs > 0) (remainingMs.toFloat() / totalMs).coerceIn(0f, 1f) else 0f
    val fraction by animateFloatAsState(
        targetValue = raw,
        animationSpec = tween(120, easing = LinearEasing),
        label = "timerRing",
    )
    val ringColor by animateColorAsState(
        targetValue = when {
            finished -> MaterialTheme.colorScheme.error
            paused -> MaterialTheme.colorScheme.secondary
            else -> MaterialTheme.colorScheme.primary
        },
        animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "timerRingColor",
    )
    // Wave smoothly flattens when paused or finished — classic M3 Expressive feedback.
    val waveFactor by animateFloatAsState(
        targetValue = if (state == TimerState.RUNNING && !reducedMotion) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "timerWaveAmplitude",
    )
    val finishPulse = if (finished && !reducedMotion) {
        val inf = rememberInfiniteTransition(label = "timerFinishedPulse")
        inf.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.05f,
            animationSpec = infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "timerPulseScale",
        )
    } else null

    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(280.dp)) {
        CircularWavyProgressIndicator(
            progress = { fraction },
            modifier = Modifier.size(280.dp),
            color = ringColor,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            amplitude = { p -> WavyProgressIndicatorDefaults.indicatorAmplitude(p) * waveFactor },
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                val s = finishPulse?.value ?: 1f
                scaleX = s
                scaleY = s
            },
        ) {
            Text(
                text = formatCountdown(remainingMs),
                style = MaterialTheme.typography.timerReadout,
                color = if (finished) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            AnimatedVisibility(
                visible = paused || finished,
                enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                Text(
                    text = stringResource(
                        if (finished) R.string.timer_status_finished else R.string.timer_status_paused
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (finished) MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .clip(CircleShape)
                        .background(
                            if (finished) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.secondaryContainer
                        )
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun TimerConfigurator(
    hours: Int,
    minutes: Int,
    seconds: Int,
    onHours: (Int) -> Unit,
    onMinutes: (Int) -> Unit,
    onSeconds: (Int) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val hoursFocus = remember { FocusRequester() }
    val minutesFocus = remember { FocusRequester() }
    val secondsFocus = remember { FocusRequester() }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TimeUnitStepper(
            stringResource(R.string.timer_unit_hours), stringResource(R.string.timer_field_hours),
            hours, 0, 23, onHours, hoursFocus, next = minutesFocus,
        )
        Text(
            text = ":",
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
        )
        TimeUnitStepper(
            stringResource(R.string.timer_unit_minutes), stringResource(R.string.timer_field_minutes),
            minutes, 0, 59, onMinutes, minutesFocus, next = secondsFocus,
        )
        Text(
            text = ":",
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
        )
        TimeUnitStepper(
            stringResource(R.string.timer_unit_seconds), stringResource(R.string.timer_field_seconds),
            seconds, 0, 59, onSeconds, secondsFocus, next = null,
            onDone = { focusManager.clearFocus() },
        )
    }
}

/** +/- buttons around a typeable field: tap the number to enter it, or step it with tactile ticks. */
@Composable
private fun TimeUnitStepper(
    label: String,
    fullName: String,
    value: Int,
    min: Int,
    max: Int,
    onChange: (Int) -> Unit,
    focusRequester: FocusRequester,
    next: FocusRequester?,
    onDone: () -> Unit = {},
) {
    val haptics = rememberBrutusHaptics()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilledTonalIconButton(
            onClick = {
                if (value + 1 <= max) {
                    haptics.tick()
                    onChange(value + 1)
                }
            },
            enabled = value < max,
        ) {
            Icon(Icons.Default.Add, contentDescription = stringResource(R.string.action_increase, fullName))
        }
        TimerUnitField(
            value = value,
            max = max,
            label = fullName,
            onChange = onChange,
            focusRequester = focusRequester,
            next = next,
            onDone = onDone,
        )
        FilledTonalIconButton(
            onClick = {
                if (value - 1 >= min) {
                    haptics.tick()
                    onChange(value - 1)
                }
            },
            enabled = value > min,
        ) {
            Icon(Icons.Default.Remove, contentDescription = stringResource(R.string.action_decrease, fullName))
        }
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickPresets(selectedSeconds: Int, onPick: (Int) -> Unit) {
    val presets = listOf(60, 180, 300, 600, 900, 1800)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        presets.forEach { s ->
            FilterChip(
                selected = selectedSeconds == s,
                onClick = { onPick(s) },
                label = { Text(labelForPreset(s)) },
            )
        }
    }
}

// internal (not private) so unit tests can pin the preset labels and the readout.
internal fun labelForPreset(seconds: Int): String = when {
    seconds % 60 != 0 -> "${seconds}s"
    seconds < 60 -> "${seconds}s"
    else -> "${seconds / 60}m"
}

internal fun formatCountdown(ms: Long): String {
    val total = ms.coerceAtLeast(0)
    val hours = total / 3_600_000L
    val minutes = (total / 60_000L) % 60
    val seconds = (total / 1000L) % 60
    return if (hours > 0)
        "%02d:%02d:%02d".format(hours, minutes, seconds)
    else
        "%02d:%02d".format(minutes, seconds)
}

// ---------------------------------------------------------------------------
// Previews
// ---------------------------------------------------------------------------

@Preview(name = "Ring dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun TimerRingPreviewDark() {
    BrutusTheme(darkTheme = true) {
        TimerRing(remainingMs = 154_000L, totalMs = 300_000L, state = TimerState.RUNNING)
    }
}

@Preview(name = "Ring light", uiMode = Configuration.UI_MODE_NIGHT_NO, showBackground = true)
@Composable
private fun TimerRingPreviewLight() {
    BrutusTheme(darkTheme = false) {
        TimerRing(remainingMs = 154_000L, totalMs = 300_000L, state = TimerState.PAUSED)
    }
}

@Preview(
    name = "Ring dynamic",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    showBackground = true,
    wallpaper = androidx.compose.ui.tooling.preview.Wallpapers.RED_DOMINATED_EXAMPLE,
)
@Composable
private fun TimerRingPreviewDynamic() {
    BrutusTheme(darkTheme = true) {
        TimerRing(remainingMs = 30_000L, totalMs = 300_000L, state = TimerState.RUNNING)
    }
}

/**
 * A button label that rolls to its new text (Pause → Resume, Start → Stop) instead of swapping:
 * the old word slides up and out, the new one springs in from below (fades when animations are off).
 */
@Composable
internal fun RollingLabel(text: String) {
    val reduced = rememberReducedMotion()
    val spatial = MaterialTheme.motionScheme.fastSpatialSpec<IntOffset>()
    val effects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            val transform = if (reduced) {
                fadeIn(effects) togetherWith fadeOut(effects)
            } else {
                (slideInVertically(spatial) { it / 2 } + fadeIn(effects)) togetherWith
                    (slideOutVertically(spatial) { -it / 2 } + fadeOut(effects))
            }
            transform using SizeTransform(clip = false)
        },
        label = "rollingLabel",
    ) { Text(it, style = MaterialTheme.typography.titleMedium) }
}
