@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.pepperonas.brutus.ui.screens

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pepperonas.brutus.R
import com.pepperonas.brutus.ui.theme.BrutusTheme
import com.pepperonas.brutus.ui.theme.rememberReducedMotion
import com.pepperonas.brutus.ui.theme.stopwatchReadout
import com.pepperonas.brutus.util.rememberBrutusHaptics
import com.pepperonas.brutus.viewmodel.StopwatchViewModel
import kotlinx.coroutines.launch

@Composable
fun StopwatchScreen(viewModel: StopwatchViewModel = viewModel()) {
    val running = viewModel.running
    val laps = viewModel.laps
    val elapsed = viewModel.elapsed
    val haptics = rememberBrutusHaptics()
    val reducedMotion = rememberReducedMotion()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resetMessage = stringResource(R.string.stopwatch_reset_undo)
    val undoLabel = stringResource(R.string.action_undo)
    val canLapOrReset = running || elapsed > 0L || laps.isNotEmpty()

    val lapOrResetWithUndo: () -> Unit = {
        val wasReset = !viewModel.running &&
            (viewModel.elapsed > 0L || viewModel.laps.isNotEmpty())
        if (wasReset) haptics.warn() else haptics.tap()
        viewModel.lapOrReset()
        if (wasReset) {
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                val result = snackbarHostState.showSnackbar(
                    message = resetMessage,
                    actionLabel = undoLabel,
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) viewModel.undoReset()
            }
        }
    }

    // Compute split deltas to highlight fastest & slowest laps once >= 2 laps exist.
    val lapSplits = remember(laps.size) {
        laps.indices.map { i ->
            val prev = if (i + 1 < laps.size) laps[i + 1] else 0L
            laps[i] - prev
        }
    }
    val fastestSplit = if (lapSplits.size >= 2) lapSplits.minOrNull() else null
    val slowestSplit = if (lapSplits.size >= 2) lapSplits.maxOrNull() else null

    val hasLaps = laps.isNotEmpty()
    val heroHeight by animateDpAsState(
        targetValue = if (hasLaps) 120.dp else 248.dp,
        animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "stopwatchHeroHeight",
    )
    val ringAccent by animateColorAsState(
        targetValue = if (running) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "stopwatchRingColor",
    )
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.stopwatch_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp, bottom = 12.dp),
            )

            // Hero readout: shows an expressive sweeping 60-second circular dial when spacious,
            // smoothly compacting into a clean header readout once laps appear.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight)
                    .drawBehind {
                        if (!hasLaps && size.height >= 160.dp.toPx()) {
                            val strokePx = 6.dp.toPx()
                            val diameter = minOf(size.width, size.height) - strokePx * 2
                            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                            val arcSize = Size(diameter, diameter)
                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round),
                            )
                            val sweep = if (reducedMotion) {
                                if (elapsed > 0L) 360f else 0f
                            } else {
                                ((elapsed % 60_000L) / 60_000f) * 360f
                            }
                            if (sweep > 0f) {
                                drawArc(
                                    color = ringAccent,
                                    startAngle = -90f,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                                )
                            }
                        }
                    },
            ) {
                Text(
                    text = formatStopwatch(elapsed),
                    style = MaterialTheme.typography.stopwatchReadout,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Expressive button group: pressed button widens, neighbour yields on a spring.
            val lapInteraction = remember { MutableInteractionSource() }
            val startInteraction = remember { MutableInteractionSource() }
            ButtonGroup(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FilledTonalButton(
                    onClick = lapOrResetWithUndo,
                    enabled = canLapOrReset,
                    shape = MaterialTheme.shapes.large,
                    interactionSource = lapInteraction,
                    modifier = Modifier
                        .weight(1f)
                        .animateWidth(lapInteraction)
                        .height(64.dp),
                ) {
                    Icon(
                        imageVector = if (running) Icons.Default.Flag else Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(ButtonDefaults.IconSize),
                    )
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                    RollingLabel(stringResource(if (running) R.string.stopwatch_lap else R.string.stopwatch_reset))
                }
                Button(
                    onClick = {
                        haptics.tap()
                        viewModel.startStop()
                    },
                    shape = MaterialTheme.shapes.large,
                    interactionSource = startInteraction,
                    modifier = Modifier
                        .weight(1f)
                        .animateWidth(startInteraction)
                        .height(64.dp),
                ) {
                    Icon(
                        imageVector = if (running) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(ButtonDefaults.IconSize),
                    )
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                    RollingLabel(stringResource(if (running) R.string.stopwatch_stop else R.string.stopwatch_start))
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Column headers appear smoothly with the first lap so split vs. total reads immediately.
            AnimatedVisibility(
                visible = hasLaps,
                enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                    fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
                exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) +
                    fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.stopwatch_col_lap),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = stringResource(R.string.stopwatch_col_split),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 16.dp),
                    )
                    Text(
                        text = stringResource(R.string.stopwatch_col_total),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (hasLaps) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    itemsIndexed(laps, key = { index, _ -> laps.size - index }) { index, time ->
                        val number = laps.size - index
                        val diff = lapSplits[index]
                        val tag = when {
                            fastestSplit != null && diff == fastestSplit && fastestSplit != slowestSplit -> LapTag.FASTEST
                            slowestSplit != null && diff == slowestSplit && fastestSplit != slowestSplit -> LapTag.SLOWEST
                            else -> LapTag.NONE
                        }
                        LapRow(
                            number = number,
                            diff = diff,
                            total = time,
                            tag = tag,
                            shape = groupedSegmentShape(index, laps.size),
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }
}

private enum class LapTag { NONE, FASTEST, SLOWEST }

/** Tonal grouped-list lap entry — newest lap springs in at the top via animateItem(). */
@Composable
private fun LapRow(
    number: Int,
    diff: Long,
    total: Long,
    tag: LapTag = LapTag.NONE,
    shape: androidx.compose.ui.graphics.Shape = MaterialTheme.shapes.medium,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val numStyle = MaterialTheme.typography.bodyLarge
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.stopwatch_lap_number, number),
                    style = MaterialTheme.typography.bodyLarge,
                    color = cs.onSurfaceVariant,
                )
                if (tag != LapTag.NONE) {
                    val isFast = tag == LapTag.FASTEST
                    Text(
                        text = stringResource(if (isFast) R.string.stopwatch_fastest else R.string.stopwatch_slowest),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isFast) cs.onTertiaryContainer else cs.onErrorContainer,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (isFast) cs.tertiaryContainer else cs.errorContainer)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                text = "+" + formatStopwatch(diff),
                style = numStyle,
                color = when (tag) {
                    LapTag.FASTEST -> cs.tertiary
                    LapTag.SLOWEST -> cs.error
                    LapTag.NONE -> cs.onSurfaceVariant
                },
                modifier = Modifier.padding(end = 16.dp),
            )
            Text(
                text = formatStopwatch(total),
                style = numStyle,
                fontWeight = FontWeight.Medium,
                color = cs.onSurface,
            )
        }
    }
}

// internal (not private) so unit tests can pin the readout format.
internal fun formatStopwatch(ms: Long): String {
    val totalMs = ms.coerceAtLeast(0)
    val hours = totalMs / 3_600_000L
    val minutes = (totalMs / 60_000L) % 60
    val seconds = (totalMs / 1000L) % 60
    val centis = (totalMs / 10L) % 100
    return if (hours > 0)
        "%02d:%02d:%02d.%02d".format(hours, minutes, seconds, centis)
    else
        "%02d:%02d.%02d".format(minutes, seconds, centis)
}

// ---------------------------------------------------------------------------
// Previews
// ---------------------------------------------------------------------------

@Composable
private fun LapStack() {
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        LapRow(number = 3, diff = 31_450L, total = 95_780L, shape = groupedSegmentShape(0, 3))
        LapRow(number = 2, diff = 30_120L, total = 64_330L, tag = LapTag.FASTEST, shape = groupedSegmentShape(1, 3))
        LapRow(number = 1, diff = 34_210L, total = 34_210L, tag = LapTag.SLOWEST, shape = groupedSegmentShape(2, 3))
    }
}

@Preview(name = "Laps dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun LapsPreviewDark() {
    BrutusTheme(darkTheme = true) { LapStack() }
}

@Preview(name = "Laps light", uiMode = Configuration.UI_MODE_NIGHT_NO, showBackground = true)
@Composable
private fun LapsPreviewLight() {
    BrutusTheme(darkTheme = false) { LapStack() }
}

@Preview(
    name = "Laps dynamic",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    showBackground = true,
    wallpaper = androidx.compose.ui.tooling.preview.Wallpapers.RED_DOMINATED_EXAMPLE,
)
@Composable
private fun LapsPreviewDynamic() {
    BrutusTheme(darkTheme = true) { LapStack() }
}
