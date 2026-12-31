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
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.pepperonas.brutus.R
import com.pepperonas.brutus.data.AlarmEntity
import com.pepperonas.brutus.ui.theme.BrutusSwitch
import com.pepperonas.brutus.ui.theme.BrutusTheme
import com.pepperonas.brutus.ui.theme.rememberEnabledCardShape
import com.pepperonas.brutus.ui.theme.rememberReducedMotion
import com.pepperonas.brutus.ui.theme.springPressed
import com.pepperonas.brutus.util.rememberBrutusHaptics

// The alarm cards of the list: swipe-to-delete wrapper, the card itself, weekday strip and chips.

/** Swipe-to-delete wrapper: drag the card off to the left, undo via snackbar. */
@Composable
internal fun DismissableAlarmCard(
    alarm: AlarmEntity,
    isNext: Boolean,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onCopy: () -> Unit,
    onTest: () -> Unit = {},
    onClick: () -> Unit,
) {
    val haptics = rememberBrutusHaptics()
    val cardShape = rememberEnabledCardShape(alarm.enabled)
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
                true
            } else {
                false
            }
        }
    )
    // A tick when releasing would now delete — and again if the finger pulls back out of it.
    LaunchedEffect(dismissState.targetValue) {
        if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) haptics.tap()
    }
    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            val errorContainer = MaterialTheme.colorScheme.errorContainer
            fun fraction(): Float =
                if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart)
                    dismissState.progress.coerceIn(0f, 1f) else 0f
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(cardShape)
                    .drawBehind { drawRect(errorContainer.copy(alpha = (fraction() * 2.5f).coerceIn(0f, 1f))) },
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier
                        .padding(end = 28.dp)
                        .graphicsLayer {
                            val f = fraction()
                            val armed = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
                            val scale = if (armed) 1.25f else 0.6f + 0.4f * (f * 2f).coerceAtMost(1f)
                            scaleX = scale
                            scaleY = scale
                            alpha = (f * 4f).coerceIn(0f, 1f)
                        },
                )
            }
        },
    ) {
        AlarmCard(
            alarm = alarm,
            isNext = isNext,
            onToggle = onToggle,
            onDelete = onDelete,
            onCopy = onCopy,
            onTest = onTest,
            onClick = onClick,
            shape = cardShape,
        )
    }
}

/**
 * Clean M3 Expressive alarm card:
 * - Tonal container & morphing corners encode enabled state smoothly.
 * - Label & "Next" badge sit cleanly above the hero time.
 * - Destructive Delete and secondary Copy/Test actions live inside the overflow menu (away from
 *   the Toggle Switch to prevent sleepy accidental deletes), while swipe-to-delete remains fast.
 * - One-shot alarms stay compact by hiding the empty 7-day strip.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AlarmCard(
    alarm: AlarmEntity,
    isNext: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onCopy: () -> Unit,
    onTest: () -> Unit = {},
    onClick: () -> Unit,
    shape: Shape = rememberEnabledCardShape(alarm.enabled),
) {
    val cs = MaterialTheme.colorScheme
    val reduced = rememberReducedMotion()
    val dim = !alarm.enabled
    val interaction = remember { MutableInteractionSource() }
    var cardMenuOpen by remember { mutableStateOf(false) }

    val colorSpec = if (reduced) snap<Color>() else MaterialTheme.motionScheme.defaultEffectsSpec()
    val enabledContainer = lerp(cs.surfaceContainerHigh, cs.primaryContainer, 0.42f)
    val containerColor by animateColorAsState(
        targetValue = if (alarm.enabled) enabledContainer else cs.surfaceContainerLow,
        animationSpec = colorSpec,
        label = "cardColor",
    )
    val timeColor by animateColorAsState(
        targetValue = if (alarm.enabled) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.58f),
        animationSpec = colorSpec,
        label = "timeColor",
    )
    val subColor by animateColorAsState(
        targetValue = if (alarm.enabled) lerp(cs.onSurfaceVariant, cs.onPrimaryContainer, 0.45f)
        else cs.onSurfaceVariant.copy(alpha = 0.5f),
        animationSpec = colorSpec,
        label = "subColor",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isNext && alarm.enabled) 2.dp else 0.dp,
        animationSpec = if (reduced) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "nextBorderWidth",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isNext && alarm.enabled) cs.primary else Color.Transparent,
        animationSpec = colorSpec,
        label = "nextBorderColor",
    )

    Card(
        onClick = onClick,
        interactionSource = interaction,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = shape,
        border = if (borderWidth > 0.dp) BorderStroke(borderWidth, borderColor) else null,
        modifier = Modifier
            .fillMaxWidth()
            .springPressed(interaction),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            // Top metadata row: alarm label + "Next" badge (only rendered when relevant).
            val hasTopMeta = alarm.label.isNotBlank() || (isNext && alarm.enabled)
            if (hasTopMeta) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (alarm.label.isNotBlank()) {
                        Text(
                            text = alarm.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = timeColor.copy(alpha = if (dim) 0.7f else 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                    AnimatedVisibility(
                        visible = isNext && alarm.enabled,
                        enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
                            scaleIn(MaterialTheme.motionScheme.fastSpatialSpec(), initialScale = 0.8f),
                        exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                            scaleOut(MaterialTheme.motionScheme.fastSpatialSpec(), targetScale = 0.8f),
                    ) {
                        Text(
                            text = stringResource(R.string.alarm_card_next_badge),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onPrimary,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(cs.primary)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            // Main row: Hero time (+ schedule summary for one-shot / daily) & Switch + Menu.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = alarm.timeString(),
                        style = MaterialTheme.typography.displayMedium,
                        color = timeColor,
                    )
                    // Avoid repeating "Mon, Tue, Wed..." right above the visual 7-day strip;
                    // show concise schedule text for one-shot or every-day alarms.
                    val scheduleSummary = when (alarm.repeatDays) {
                        0 -> stringResource(R.string.repeat_once)
                        0b1111111 -> stringResource(R.string.repeat_daily)
                        else -> null
                    }
                    if (scheduleSummary != null) {
                        Text(
                            text = scheduleSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = subColor,
                        )
                    }
                }

                BrutusSwitch(
                    checked = alarm.enabled,
                    onCheckedChange = { onToggle() },
                )

                Box {
                    IconButton(onClick = { cardMenuOpen = true }) {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = stringResource(R.string.alarm_card_more),
                            tint = subColor,
                        )
                    }
                    DropdownMenu(
                        expanded = cardMenuOpen,
                        onDismissRequest = { cardMenuOpen = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.alarm_card_test)) },
                            leadingIcon = { Icon(Icons.Default.PlayArrow, contentDescription = null) },
                            onClick = {
                                cardMenuOpen = false
                                onTest()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.alarm_card_copy)) },
                            leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                            onClick = {
                                cardMenuOpen = false
                                onCopy()
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(R.string.alarm_card_delete),
                                    color = cs.error,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = null,
                                    tint = cs.error,
                                )
                            },
                            onClick = {
                                cardMenuOpen = false
                                onDelete()
                            },
                        )
                    }
                }
            }

            // Visual weekday strip — hidden smoothly for one-shot alarms so they read cleaner.
            AnimatedVisibility(
                visible = alarm.repeatDays != 0,
                enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                    fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
                exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) +
                    fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                Column {
                    Spacer(modifier = Modifier.height(12.dp))
                    WeekdayStrip(
                        repeatDays = alarm.repeatDays,
                        enabled = alarm.enabled,
                        inactiveColor = subColor,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Info chips with crisp Material icons: mode, sunrise, challenge, snooze, sound
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (alarm.ultraHardcoreMode) {
                    InfoChip(
                        text = stringResource(R.string.chip_ultra_hardcore),
                        icon = Icons.Default.Whatshot,
                        container = cs.error,
                        content = cs.onError,
                        dim = dim,
                    )
                } else if (alarm.hardcoreMode) {
                    InfoChip(
                        text = stringResource(R.string.chip_hardcore),
                        icon = Icons.Default.Lock,
                        container = cs.errorContainer,
                        content = cs.onErrorContainer,
                        dim = dim,
                    )
                }
                if (alarm.sunriseEnabled) {
                    InfoChip(
                        text = stringResource(R.string.chip_sunrise),
                        icon = Icons.Default.WbSunny,
                        container = cs.tertiaryContainer,
                        content = cs.onTertiaryContainer,
                        dim = dim,
                    )
                }
                val ctx = LocalContext.current
                InfoChip(
                    text = alarm.challengeName(ctx),
                    icon = Icons.Default.Extension,
                    container = cs.secondaryContainer,
                    content = cs.onSecondaryContainer,
                    dim = dim,
                )
                if (alarm.snoozeDuration > 0) {
                    InfoChip(
                        text = stringResource(R.string.chip_snooze, alarm.snoozeDuration),
                        icon = Icons.Default.Snooze,
                        container = cs.surfaceContainerHighest,
                        content = cs.onSurfaceVariant,
                        dim = dim,
                    )
                }
                InfoChip(
                    text = stringResource(R.string.chip_sound, alarm.soundName(ctx)),
                    icon = Icons.Default.MusicNote,
                    container = cs.surfaceContainerHighest,
                    content = cs.onSurfaceVariant,
                    dim = dim,
                )
            }
        }
    }
}

/** Full-width weekday strip — always a single row, each day gets an equal slice with smooth color transitions. */
@Composable
internal fun WeekdayStrip(
    repeatDays: Int,
    enabled: Boolean,
    inactiveColor: Color,
) {
    val cs = MaterialTheme.colorScheme
    val reduced = rememberReducedMotion()
    val spec = if (reduced) snap<Color>() else MaterialTheme.motionScheme.defaultEffectsSpec()
    val labels = stringArrayResource(R.array.weekday_short)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val isOn = (repeatDays and (1 shl index)) != 0
            val textColor by animateColorAsState(
                targetValue = when {
                    !enabled -> inactiveColor.copy(alpha = 0.5f)
                    isOn -> cs.onPrimary
                    else -> inactiveColor
                },
                animationSpec = spec,
                label = "dayText",
            )
            val bg by animateColorAsState(
                targetValue = when {
                    isOn && enabled -> cs.primary
                    isOn -> cs.primary.copy(alpha = 0.25f)
                    else -> Color.Transparent
                },
                animationSpec = spec,
                label = "dayBg",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(bg)
                    .padding(vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isOn) FontWeight.Bold else FontWeight.Normal,
                    color = textColor,
                )
            }
        }
    }
}

@Composable
internal fun InfoChip(
    text: String,
    container: Color,
    content: Color,
    dim: Boolean = false,
    icon: ImageVector? = null,
) {
    val reduced = rememberReducedMotion()
    val spec = if (reduced) snap<Color>() else MaterialTheme.motionScheme.defaultEffectsSpec()
    val alpha = if (dim) 0.55f else 1f
    val animContainer by animateColorAsState(container.copy(alpha = alpha), spec, label = "chipBg")
    val animContent by animateColorAsState(content.copy(alpha = alpha), spec, label = "chipFg")

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(MaterialTheme.shapes.extraSmall)
            .background(animContainer)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = animContent,
                modifier = Modifier.size(13.dp),
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = animContent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

internal val previewNextAlarm = AlarmEntity(
    id = 1, hour = 6, minute = 30, label = "Frühschicht",
    repeatDays = 0b0011111, ultraHardcoreMode = true, sunriseEnabled = true,
)

internal val previewAlarm = AlarmEntity(
    id = 2, hour = 9, minute = 15, repeatDays = 0b1100000, hardcoreMode = true,
)

internal val previewDisabledAlarm = AlarmEntity(
    id = 3, hour = 14, minute = 0, label = "Powernap", enabled = false,
)

@Composable
internal fun CardStack() {
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AlarmCard(previewNextAlarm, isNext = true, {}, {}, {}, {}, {})
        AlarmCard(previewAlarm, isNext = false, {}, {}, {}, {}, {})
        AlarmCard(previewDisabledAlarm, isNext = false, {}, {}, {}, {}, {})
    }
}

@Preview(name = "Cards dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
internal fun AlarmCardsPreviewDark() {
    BrutusTheme(darkTheme = true) { CardStack() }
}

@Preview(name = "Cards light", uiMode = Configuration.UI_MODE_NIGHT_NO, showBackground = true)
@Composable
internal fun AlarmCardsPreviewLight() {
    BrutusTheme(darkTheme = false) { CardStack() }
}

@Preview(
    name = "Cards dynamic",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    showBackground = true,
    wallpaper = androidx.compose.ui.tooling.preview.Wallpapers.RED_DOMINATED_EXAMPLE,
)
@Composable
internal fun AlarmCardsPreviewDynamic() {
    BrutusTheme(darkTheme = true) { CardStack() }
}
