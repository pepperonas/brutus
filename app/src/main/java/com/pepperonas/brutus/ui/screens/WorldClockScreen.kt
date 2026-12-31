@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.pepperonas.brutus.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFloatingActionButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.pepperonas.brutus.R
import com.pepperonas.brutus.ui.theme.BrutusTheme
import com.pepperonas.brutus.ui.theme.rememberReducedMotion
import com.pepperonas.brutus.ui.theme.springPressed
import com.pepperonas.brutus.util.WorldClockStore
import com.pepperonas.brutus.util.rememberBrutusHaptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val POPULAR_ZONES = listOf(
    "Europe/Berlin",
    "Europe/London",
    "Europe/Zurich",
    "Europe/Paris",
    "America/New_York",
    "America/Chicago",
    "America/Los_Angeles",
    "America/Sao_Paulo",
    "Asia/Dubai",
    "Asia/Kolkata",
    "Asia/Singapore",
    "Asia/Tokyo",
    "Asia/Seoul",
    "Australia/Sydney",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorldClockScreen() {
    val context = LocalContext.current
    val haptics = rememberBrutusHaptics()
    val reducedMotion = rememberReducedMotion()
    var zones by remember { mutableStateOf(WorldClockStore.load(context)) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showSheet by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val removedMessage = stringResource(R.string.world_removed)
    val undoLabel = stringResource(R.string.action_undo)
    val removeWithUndo: (String) -> Unit = { zone ->
        val index = zones.indexOf(zone)
        if (index >= 0) {
            haptics.warn()
            val updated = zones - zone
            zones = updated
            WorldClockStore.save(context, updated)
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                val result = snackbarHostState.showSnackbar(
                    message = removedMessage,
                    actionLabel = undoLabel,
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) {
                    val restored = zones.toMutableList()
                        .apply { add(index.coerceIn(0, size), zone) }
                    zones = restored
                    WorldClockStore.save(context, restored)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val localNow = remember(now) { ZonedDateTime.now() }
    val localTimeText = remember(localNow) {
        localNow.format(DateTimeFormatter.ofPattern("HH:mm"))
    }
    val localCity = remember {
        ZoneId.systemDefault().id.substringAfterLast('/').replace('_', ' ')
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            AnimatedVisibility(
                visible = zones.isNotEmpty(),
                enter = if (reducedMotion) fadeIn(MaterialTheme.motionScheme.fastEffectsSpec())
                else scaleIn(MaterialTheme.motionScheme.defaultSpatialSpec(), initialScale = 0.7f) +
                    fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
                exit = if (reducedMotion) fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
                else scaleOut(MaterialTheme.motionScheme.fastSpatialSpec(), targetScale = 0.7f) +
                    fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                val fabInteraction = remember { MutableInteractionSource() }
                MediumFloatingActionButton(
                    onClick = {
                        haptics.tap()
                        showSheet = true
                    },
                    interactionSource = fabInteraction,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.springPressed(fabInteraction),
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = stringResource(R.string.world_add),
                        modifier = Modifier.size(FloatingActionButtonDefaults.MediumIconSize),
                    )
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp, bottom = 16.dp),
            ) {
                Text(
                    text = stringResource(R.string.world_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.world_local_time, "$localTimeText · $localCity"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
            val fastEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
            val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()

            AnimatedContent(
                targetState = zones.isEmpty(),
                transitionSpec = {
                    val enter = if (reducedMotion) fadeIn(effects)
                    else fadeIn(effects) + scaleIn(spatial, initialScale = 0.96f)
                    enter togetherWith fadeOut(fastEffects)
                },
                modifier = Modifier.weight(1f),
                label = "worldEmptyOrList",
            ) { isEmpty ->
                if (isEmpty) {
                    val cs = MaterialTheme.colorScheme
                    val btnInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(CircleShape)
                                    .background(cs.secondaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Outlined.Public,
                                    contentDescription = null,
                                    tint = cs.onSecondaryContainer,
                                    modifier = Modifier.size(42.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                stringResource(R.string.world_empty),
                                style = MaterialTheme.typography.bodyLarge,
                                color = cs.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Button(
                                onClick = {
                                    haptics.tap()
                                    showSheet = true
                                },
                                interactionSource = btnInteraction,
                                shape = MaterialTheme.shapes.large,
                                modifier = Modifier
                                    .height(50.dp)
                                    .springPressed(btnInteraction),
                            ) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(ButtonDefaults.IconSize),
                                )
                                Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                                Text(stringResource(R.string.world_add))
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 104.dp),
                    ) {
                        items(zones, key = { it }) { zone ->
                            DismissableZoneCard(
                                zoneId = zone,
                                localNow = localNow,
                                modifier = Modifier.animateItem(),
                                onRemove = { removeWithUndo(zone) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSheet) {
        AddZoneSheet(
            alreadyAdded = zones.toSet(),
            onDismiss = { showSheet = false },
            onAdd = { zone ->
                haptics.tap()
                val updated = zones + zone
                zones = updated
                WorldClockStore.save(context, updated)
                showSheet = false
            },
        )
    }
}

@Composable
private fun DismissableZoneCard(
    zoneId: String,
    localNow: ZonedDateTime,
    modifier: Modifier = Modifier,
    onRemove: () -> Unit,
) {
    val haptics = rememberBrutusHaptics()
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onRemove()
                true
            } else {
                false
            }
        }
    )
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
                    .clip(MaterialTheme.shapes.large)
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
        ZoneCard(
            zoneId = zoneId,
            localNow = localNow,
            onRemove = onRemove,
        )
    }
}

@Composable
internal fun ZoneCard(
    zoneId: String,
    localNow: ZonedDateTime,
    modifier: Modifier = Modifier,
    onRemove: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val zoned = remember(zoneId, localNow) {
        try {
            localNow.withZoneSameInstant(ZoneId.of(zoneId))
        } catch (_: Exception) {
            null
        }
    }
    val city = zoneId.substringAfterLast('/').replace('_', ' ')
    val region = zoneId.substringBeforeLast('/')
    val offsetLabel = remember(zoned) { zoned?.offset?.toString() ?: "" }
    val time = remember(zoned) { zoned?.format(DateTimeFormatter.ofPattern("HH:mm")) ?: "--:--" }
    val datePattern = stringResource(R.string.format_world_clock_date)
    val date = remember(zoned, datePattern) {
        zoned?.format(DateTimeFormatter.ofPattern(datePattern, Locale.getDefault())) ?: ""
    }

    // Relative offset against local clock (+7 h, -6 h, Same time) + day delta (Tomorrow / Yesterday).
    val diffMinutes = remember(zoned, localNow) {
        if (zoned == null) 0 else (zoned.offset.totalSeconds - localNow.offset.totalSeconds) / 60
    }
    val diffLabel = when {
        diffMinutes == 0 -> stringResource(R.string.world_diff_same)
        diffMinutes % 60 == 0 -> {
            val h = diffMinutes / 60
            val sign = if (h > 0) "+" else ""
            stringResource(R.string.world_diff_hours, "$sign$h")
        }
        else -> {
            val sign = if (diffMinutes > 0) "+" else "-"
            val absMin = kotlin.math.abs(diffMinutes)
            val h = absMin / 60
            val m = absMin % 60
            stringResource(R.string.world_diff_hours, "$sign$h:%02d".format(m))
        }
    }
    val dayShift = remember(zoned, localNow) {
        zoned?.toLocalDate()?.compareTo(localNow.toLocalDate()) ?: 0
    }
    val dayLabel = when {
        dayShift > 0 -> stringResource(R.string.world_day_tomorrow)
        dayShift < 0 -> stringResource(R.string.world_day_yesterday)
        else -> null
    }

    val isDay = (zoned?.hour ?: 12) in 6..17

    Card(
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerHigh),
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth(),
    ) {
        // Two rows on purpose: beside the big clock and the remove button only ~105 dp are left on a
        // phone, too little for the names, the offset and the date (WorldClockCardLayoutTest).
        Column(modifier = Modifier.padding(start = 18.dp, top = 12.dp, bottom = 12.dp)) {
            Row(
                modifier = Modifier.padding(end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (isDay) cs.tertiaryContainer else cs.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isDay) Icons.Default.WbSunny else Icons.Default.DarkMode,
                        contentDescription = stringResource(
                            if (isDay) R.string.world_day else R.string.world_night
                        ),
                        tint = if (isDay) cs.onTertiaryContainer else cs.onSecondaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = city,
                        style = MaterialTheme.typography.titleLarge,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.world_region_offset, region, offsetLabel),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(R.string.world_remove),
                        tint = cs.onSurfaceVariant,
                    )
                }
            }
            Row(
                modifier = Modifier.padding(end = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // With very large type the date moves below the chip as a whole.
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = diffLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = cs.onSecondaryContainer,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.extraSmall)
                            .background(cs.secondaryContainer)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                    Text(
                        text = dayLabel ?: date,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (dayLabel != null) cs.primary else cs.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = time,
                    style = MaterialTheme.typography.displaySmall,
                    color = cs.onSurface,
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddZoneSheet(
    alreadyAdded: Set<String>,
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val allZones = remember { ZoneId.getAvailableZoneIds().sorted() }
    val popularAvailable = remember(allZones) {
        val set = allZones.toSet()
        POPULAR_ZONES.filter { it in set }
    }
    val filtered = remember(query, allZones, popularAvailable) {
        val q = query.trim().lowercase()
        if (q.isBlank()) popularAvailable
        else allZones.filter {
            it.lowercase().contains(q) || it.replace('_', ' ').lowercase().contains(q)
        }.take(60)
    }
    val localNow = remember { ZonedDateTime.now() }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetScope = rememberCoroutineScope()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                stringResource(R.string.world_add),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    decorationBox = { innerTextField ->
                        Box {
                            if (query.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.world_search_hint),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            }
                            innerTextField()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp),
                )
                AnimatedVisibility(
                    visible = query.isNotEmpty(),
                    enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) + scaleIn(MaterialTheme.motionScheme.fastSpatialSpec()),
                    exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) + scaleOut(MaterialTheme.motionScheme.fastSpatialSpec()),
                ) {
                    IconButton(
                        onClick = { query = "" },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = stringResource(R.string.world_clear_search),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            if (query.isBlank()) {
                Text(
                    text = stringResource(R.string.world_popular),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 14.dp, bottom = 6.dp, start = 4.dp),
                )
            } else {
                Spacer(modifier = Modifier.height(12.dp))
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                itemsIndexed(filtered, key = { _, z -> z }) { index, zone ->
                    val disabled = zone in alreadyAdded
                    val city = zone.substringAfterLast('/').replace('_', ' ')
                    val region = zone.substringBeforeLast('/', "")
                    val zoneTime = remember(zone, localNow) {
                        runCatching {
                            val z = localNow.withZoneSameInstant(ZoneId.of(zone))
                            z.format(DateTimeFormatter.ofPattern("HH:mm")) to z.offset.toString()
                        }.getOrNull()
                    }
                    Card(
                        shape = groupedSegmentShape(index, filtered.size),
                        colors = CardDefaults.cardColors(
                            containerColor = if (disabled) MaterialTheme.colorScheme.surfaceContainerLow
                            else MaterialTheme.colorScheme.surfaceContainer,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !disabled) {
                                    sheetScope.launch { sheetState.hide() }.invokeOnCompletion { onAdd(zone) }
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = city,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (disabled) MaterialTheme.colorScheme.onSurfaceVariant
                                    else MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (disabled) stringResource(R.string.world_already_added)
                                    else if (region.isNotEmpty() && zoneTime != null) "$region · UTC${zoneTime.second}"
                                    else zone,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (disabled) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            } else if (zoneTime != null) {
                                Text(
                                    text = zoneTime.first,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                if (filtered.isEmpty()) {
                    item {
                        Text(
                            stringResource(R.string.world_no_matches),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Previews
// ---------------------------------------------------------------------------

@Composable
private fun ZoneStack() {
    val now = ZonedDateTime.now()
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ZoneCard(zoneId = "Europe/Berlin", localNow = now, onRemove = {})
        ZoneCard(zoneId = "America/New_York", localNow = now, onRemove = {})
        ZoneCard(zoneId = "Asia/Tokyo", localNow = now, onRemove = {})
    }
}

@Preview(
    name = "Zones dark",
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES,
    showBackground = true,
)
@Composable
private fun ZonesPreviewDark() {
    BrutusTheme(darkTheme = true) { ZoneStack() }
}

@Preview(
    name = "Zones light",
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_NO,
    showBackground = true,
)
@Composable
private fun ZonesPreviewLight() {
    BrutusTheme(darkTheme = false) { ZoneStack() }
}

@Preview(
    name = "Zones dynamic",
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES,
    showBackground = true,
    wallpaper = androidx.compose.ui.tooling.preview.Wallpapers.RED_DOMINATED_EXAMPLE,
)
@Composable
private fun ZonesPreviewDynamic() {
    BrutusTheme(darkTheme = true) { ZoneStack() }
}
