@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.pepperonas.brutus.ui.screens

import android.content.res.Configuration
import com.pepperonas.brutus.ui.theme.timerReadout
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.animation.togetherWith
import androidx.compose.material3.ButtonGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pepperonas.brutus.ui.theme.BrutusTheme
import com.pepperonas.brutus.ui.theme.rememberReducedMotion
import com.pepperonas.brutus.util.AlarmSound
import com.pepperonas.brutus.viewmodel.TimerState
import com.pepperonas.brutus.viewmodel.TimerViewModel
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import com.pepperonas.brutus.R

@Composable
fun TimerScreen(viewModel: TimerViewModel = viewModel()) {
    // All countdown state (incl. the ticking loop and the finish sound) lives in
    // the ViewModel so a running timer survives bottom-nav tab switches.
    val state = viewModel.state
    val liveRemaining = viewModel.liveRemaining
    val selectedSound = viewModel.selectedSound

    // The preview player lives in the shared view model; leaving the tab or the app silences it.
    com.pepperonas.brutus.ui.util.StopWhenHidden { viewModel.player.stop() }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val cancelledMessage = stringResource(R.string.timer_cancelled)
    val undoLabel = stringResource(R.string.action_undo)
    // Aborting a live countdown is undoable — the snackbar resumes it with
    // the remaining time intact. Stopping a FINISHED timer is not.
    val cancelWithUndo: () -> Unit = {
        val undoable = viewModel.state == TimerState.RUNNING ||
            viewModel.state == TimerState.PAUSED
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

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            // Typing a duration brings up the keyboard; the Start button rides above it.
            .imePadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.timer_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp, bottom = 16.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        if (state == TimerState.IDLE) {
            // Everything above the Start button scrolls; the button itself stays put. With eight gentle
            // sounds the tone picker grew by two rows and, without this, squeezed Start to a sliver on
            // a 1080×2400 phone (v2.5.0).
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TimerConfigurator(
                    hours = viewModel.hours, minutes = viewModel.minutes, seconds = viewModel.seconds,
                    onHours = { viewModel.hours = it },
                    onMinutes = { viewModel.minutes = it },
                    onSeconds = { viewModel.seconds = it },
                )
                Spacer(modifier = Modifier.height(32.dp))
                QuickPresets { total ->
                    viewModel.hours = (total / 3600)
                    viewModel.minutes = ((total / 60) % 60)
                    viewModel.seconds = (total % 60)
                }
                Spacer(modifier = Modifier.height(24.dp))
                TimerSoundPicker(
                    selected = selectedSound,
                    onSelect = { snd -> viewModel.selectSound(snd) },
                    onStopPreview = { viewModel.player.stop() }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = { viewModel.start() },
                enabled = (viewModel.hours + viewModel.minutes + viewModel.seconds) > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = MaterialTheme.shapes.large,
            ) {
                Text(stringResource(R.string.timer_start), style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(24.dp))
        } else {
            val totalMs = (viewModel.hours * 3600L + viewModel.minutes * 60L + viewModel.seconds) * 1000L
            Spacer(modifier = Modifier.height(16.dp))
            TimerRing(
                remainingMs = liveRemaining,
                totalMs = totalMs,
                finished = state == TimerState.FINISHED,
            )

            Spacer(modifier = Modifier.weight(1f))

            // Expressive button group: the pressed button widens, its neighbour yields on a spring.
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
                    Text(stringResource(R.string.timer_abort), style = MaterialTheme.typography.titleMedium)
                }
                val (mainLabel, mainAction) = when (state) {
                    TimerState.RUNNING ->
                        stringResource(R.string.timer_pause) to { viewModel.pause() }
                    TimerState.PAUSED ->
                        stringResource(R.string.timer_resume) to { viewModel.resume() }
                    else ->
                        stringResource(R.string.timer_stop) to { viewModel.cancel() }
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
                    RollingLabel(mainLabel)
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 8.dp)
    )
    }
}

/**
 * Live countdown inside a wavy ring: the wave rolls while time drains, the
 * remaining fraction empties the ring, and the whole thing flips to error
 * tones the moment the timer fires.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TimerRing(remainingMs: Long, totalMs: Long, finished: Boolean) {
    val raw = if (totalMs > 0) (remainingMs.toFloat() / totalMs).coerceIn(0f, 1f) else 0f
    // The view model updates every 100 ms; a short linear glide turns those steps into a
    // continuously draining ring.
    val fraction by androidx.compose.animation.core.animateFloatAsState(
        targetValue = raw,
        animationSpec = androidx.compose.animation.core.tween(120, easing = androidx.compose.animation.core.LinearEasing),
        label = "timerRing",
    )
    val ringColor by animateColorAsState(
        targetValue = if (finished) MaterialTheme.colorScheme.error
        else MaterialTheme.colorScheme.primary,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "timerRingColor"
    )
    // The rolling wave is decoration — flatten it when animations are off.
    val reducedMotion = rememberReducedMotion()
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(280.dp)) {
        CircularWavyProgressIndicator(
            progress = { fraction },
            modifier = Modifier.size(280.dp),
            color = ringColor,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            amplitude = if (reducedMotion) { _ -> 0f }
            else WavyProgressIndicatorDefaults.indicatorAmplitude,
        )
        Text(
            text = formatCountdown(remainingMs),
            style = MaterialTheme.typography.timerReadout,
            color = if (finished) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimerSoundPicker(
    selected: AlarmSound,
    onSelect: (AlarmSound) -> Unit,
    onStopPreview: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.timer_end_sound),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AlarmSound.gentleSounds().forEach { snd ->
                FilterChip(
                    selected = selected == snd,
                    onClick = { onSelect(snd) },
                    label = { Text(stringResource(snd.labelRes)) },
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(
                    R.string.edit_sound_hint,
                    stringResource(selected.descriptionRes)
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onStopPreview) {
                Text(stringResource(R.string.edit_stop_preview))
            }
        }
    }
}

@Composable
private fun TimerConfigurator(
    hours: Int, minutes: Int, seconds: Int,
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
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        TimeUnitStepper(
            stringResource(R.string.timer_unit_hours), stringResource(R.string.timer_field_hours),
            hours, 0, 23, onHours, hoursFocus, next = minutesFocus,
        )
        TimeUnitStepper(
            stringResource(R.string.timer_unit_minutes), stringResource(R.string.timer_field_minutes),
            minutes, 0, 59, onMinutes, minutesFocus, next = secondsFocus,
        )
        TimeUnitStepper(
            stringResource(R.string.timer_unit_seconds), stringResource(R.string.timer_field_seconds),
            seconds, 0, 59, onSeconds, secondsFocus, next = null,
            onDone = { focusManager.clearFocus() },
        )
    }
}

/** +/- buttons around a typeable field: tap the number to enter it, or step it. */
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
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilledTonalIconButton(
            onClick = { if (value + 1 <= max) onChange(value + 1) },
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
            onClick = { if (value - 1 >= min) onChange(value - 1) },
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
private fun QuickPresets(onPick: (Int) -> Unit) {
    val presets = listOf(60, 180, 300, 600, 900, 1800)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        presets.forEach { s ->
            AssistChip(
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
        TimerRing(remainingMs = 154_000L, totalMs = 300_000L, finished = false)
    }
}

@Preview(name = "Ring light", uiMode = Configuration.UI_MODE_NIGHT_NO, showBackground = true)
@Composable
private fun TimerRingPreviewLight() {
    BrutusTheme(darkTheme = false) {
        TimerRing(remainingMs = 154_000L, totalMs = 300_000L, finished = false)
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
        TimerRing(remainingMs = 30_000L, totalMs = 300_000L, finished = false)
    }
}

/**
 * A button label that rolls to its new text (Pause → Resume, Start → Stop) instead of swapping:
 * the old word slides up and out, the new one springs in from below.
 */
@Composable
internal fun RollingLabel(text: String) {
    val spatial = MaterialTheme.motionScheme.fastSpatialSpec<androidx.compose.ui.unit.IntOffset>()
    val effects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    androidx.compose.animation.AnimatedContent(
        targetState = text,
        transitionSpec = {
            (androidx.compose.animation.slideInVertically(spatial) { it / 2 } + androidx.compose.animation.fadeIn(effects)) togetherWith
                (androidx.compose.animation.slideOutVertically(spatial) { -it / 2 } + androidx.compose.animation.fadeOut(effects))
        },
        label = "rollingLabel",
    ) { Text(it, style = MaterialTheme.typography.titleMedium) }
}
