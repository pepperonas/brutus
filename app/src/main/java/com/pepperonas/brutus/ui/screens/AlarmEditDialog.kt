@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.pepperonas.brutus.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.pepperonas.brutus.R
import com.pepperonas.brutus.TestAlarmActivity
import com.pepperonas.brutus.data.AlarmEntity
import com.pepperonas.brutus.ui.theme.rememberReducedMotion
import com.pepperonas.brutus.ui.theme.springPressed
import com.pepperonas.brutus.util.AlarmSound
import com.pepperonas.brutus.util.ChallengeDifficulty
import com.pepperonas.brutus.util.ChallengeFlags
import com.pepperonas.brutus.util.GlobalQrStore
import com.pepperonas.brutus.util.NextAlarmCalculator
import com.pepperonas.brutus.util.QrGenerator
import com.pepperonas.brutus.util.SoundPreviewPlayer
import com.pepperonas.brutus.util.rememberBrutusHaptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class AlarmEditResult(
    val hour: Int,
    val minute: Int,
    val label: String,
    val repeatDays: Int,
    val challengeFlags: Int,
    val snoozeDuration: Int,
    val soundId: Int,
    val mathProblemCount: Int,
    val shakeCount: Int,
    val hardcoreMode: Boolean,
    val ultraHardcoreMode: Boolean,
    val mathDifficulty: Int,
    val shakeSensitivity: Int,
    val sunriseEnabled: Boolean,
)

private const val MASK_WEEKDAYS = 0b0011111
private const val MASK_WEEKEND = 0b1100000
private const val MASK_EVERYDAY = 0b1111111

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AlarmEditDialog(
    existingAlarm: AlarmEntity?,
    onDismiss: () -> Unit,
    onSave: (AlarmEditResult) -> Unit,
    onPreviewSound: (AlarmSound) -> Unit,
    onStopPreview: () -> Unit,
) {
    val timePickerState = rememberTimePickerState(
        initialHour = existingAlarm?.hour ?: 7,
        initialMinute = existingAlarm?.minute ?: 0,
        is24Hour = true,
    )
    var label by remember { mutableStateOf(existingAlarm?.label ?: "") }
    var repeatDays by remember { mutableIntStateOf(existingAlarm?.repeatDays ?: 0) }
    var challengeFlags by remember {
        mutableIntStateOf(ChallengeFlags.sanitize(existingAlarm?.challengeFlags ?: ChallengeFlags.MATH))
    }
    var snoozeDuration by remember { mutableIntStateOf(existingAlarm?.snoozeDuration ?: 5) }
    var soundId by remember {
        mutableIntStateOf(AlarmSound.fromId(existingAlarm?.soundId ?: AlarmSound.KLAXON.id).id)
    }
    var mathProblemCount by remember { mutableIntStateOf(existingAlarm?.mathProblemCount ?: 3) }
    var shakeCount by remember { mutableIntStateOf(existingAlarm?.shakeCount ?: 30) }
    var hardcoreMode by remember { mutableStateOf(existingAlarm?.hardcoreMode ?: false) }
    var ultraHardcoreMode by remember { mutableStateOf(existingAlarm?.ultraHardcoreMode ?: false) }
    var mathDifficulty by remember {
        mutableIntStateOf(existingAlarm?.mathDifficulty ?: ChallengeDifficulty.MATH_HARD)
    }
    var shakeSensitivity by remember {
        mutableIntStateOf(existingAlarm?.shakeSensitivity ?: ChallengeDifficulty.SHAKE_NORMAL)
    }
    var sunriseEnabled by remember { mutableStateOf(existingAlarm?.sunriseEnabled ?: false) }

    var showSoundSheet by remember { mutableStateOf(false) }
    var previewPlaying by remember { mutableStateOf(false) }
    var minOneHint by remember { mutableStateOf(false) }

    LaunchedEffect(previewPlaying) {
        if (previewPlaying) {
            delay(SoundPreviewPlayer.PREVIEW_MS)
            previewPlaying = false
        }
    }
    LaunchedEffect(minOneHint) {
        if (minOneHint) {
            delay(2500L)
            minOneHint = false
        }
    }

    val ctx = LocalContext.current
    val haptics = rememberBrutusHaptics()
    val reduced = rememberReducedMotion()
    val qrCodeData = remember { GlobalQrStore.get(ctx) }
    val qrBitmap = remember(qrCodeData) { QrGenerator.generateBitmap(qrCodeData) }

    val days = stringArrayResource(R.array.weekday_short)
    val snoozeOptions = listOf(0, 2, 5, 10, 15)
    val qrEnabled = ChallengeFlags.has(challengeFlags, ChallengeFlags.QR)
    val mathEnabled = ChallengeFlags.has(challengeFlags, ChallengeFlags.MATH)
    val shakeEnabled = ChallengeFlags.has(challengeFlags, ChallengeFlags.SHAKE)

    fun cameraGranted() = ContextCompat.checkSelfPermission(
        ctx, Manifest.permission.CAMERA,
    ) == PackageManager.PERMISSION_GRANTED
    var cameraOk by remember { mutableStateOf(cameraGranted()) }
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> cameraOk = granted }

    val activityRecognitionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* runtime answer handled when the task screen opens */ }

    val shareQr: () -> Unit = {
        if (!QrGenerator.shareQr(ctx, qrCodeData)) {
            Toast.makeText(ctx, R.string.toast_share_failed, Toast.LENGTH_SHORT).show()
        }
    }
    val launchTest: () -> Unit = {
        previewPlaying = false
        onStopPreview()
        val flags = ChallengeFlags.sanitize(challengeFlags)
        val i = Intent(ctx, TestAlarmActivity::class.java).apply {
            putExtra(TestAlarmActivity.EXTRA_CHALLENGE_FLAGS, flags)
            putExtra(TestAlarmActivity.EXTRA_QR_DATA, qrCodeData)
            putExtra(TestAlarmActivity.EXTRA_SOUND_ID, soundId)
            putExtra(TestAlarmActivity.EXTRA_MATH_COUNT, mathProblemCount)
            putExtra(TestAlarmActivity.EXTRA_SHAKE_COUNT, shakeCount)
            putExtra(TestAlarmActivity.EXTRA_SNOOZE_ENABLED, snoozeDuration > 0)
            putExtra(TestAlarmActivity.EXTRA_HARDCORE, hardcoreMode)
            putExtra(TestAlarmActivity.EXTRA_ULTRA_HARDCORE, ultraHardcoreMode)
            putExtra(TestAlarmActivity.EXTRA_MATH_DIFFICULTY, mathDifficulty)
            putExtra(TestAlarmActivity.EXTRA_SHAKE_SENSITIVITY, shakeSensitivity)
        }
        ctx.startActivity(i)
    }
    val saveQr: () -> Unit = {
        val uri = QrGenerator.savePng(ctx, qrCodeData)
        if (uri != null) {
            Toast.makeText(ctx, R.string.toast_qr_saved, Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(ctx, R.string.toast_save_failed, Toast.LENGTH_SHORT).show()
        }
    }
    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) saveQr()
        else Toast.makeText(ctx, R.string.toast_storage_permission, Toast.LENGTH_SHORT).show()
    }
    val onSaveQrClick: () -> Unit = {
        val needsPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            saveQr()
        }
    }

    // Live countdown preview ("Alarm in 7 hours, 15 minutes") updating as the user moves the dial.
    val liveCountdown = remember(timePickerState.hour, timePickerState.minute, repeatDays) {
        val now = System.currentTimeMillis()
        val draft = AlarmEntity(
            hour = timePickerState.hour,
            minute = timePickerState.minute,
            repeatDays = repeatDays,
            enabled = true,
        )
        NextAlarmCalculator.upcoming(ctx, draft, now)
            ?.let { NextAlarmCalculator.formatCountdown(ctx, now, it) }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetScope = rememberCoroutineScope()
    val closeSheet: () -> Unit = {
        previewPlaying = false
        onStopPreview()
        sheetScope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    val expandEnter = if (reduced) fadeIn(MaterialTheme.motionScheme.fastEffectsSpec())
    else expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
        fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec())
    val expandExit = if (reduced) fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
    else shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) +
        fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())

    var typeTime by rememberSaveable { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = {
            previewPlaying = false
            onStopPreview()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding(),
        ) {
            // Sheet top header: title + live countdown preview, dial/keyboard toggle, and Close button.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            when {
                                existingAlarm == null -> R.string.edit_title_new
                                existingAlarm.id == 0L -> R.string.edit_title_copy
                                else -> R.string.edit_title_edit
                            }
                        ),
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    if (liveCountdown != null) {
                        Text(
                            text = liveCountdown,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                IconButton(
                    onClick = {
                        haptics.tick()
                        typeTime = !typeTime
                    },
                ) {
                    Icon(
                        if (typeTime) Icons.Default.Schedule else Icons.Default.Keyboard,
                        contentDescription = stringResource(
                            if (typeTime) R.string.edit_time_dial else R.string.edit_time_keyboard
                        ),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = closeSheet) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Scrollable form body; Save button stays pinned below.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 12.dp),
            ) {
                // Smooth morph between analog dial and keyboard entry.
                val pickerFastEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                val pickerEffects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
                val pickerSpatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
                AnimatedContent(
                    targetState = typeTime,
                    transitionSpec = {
                        val enter = if (reduced) fadeIn(pickerFastEffects)
                        else fadeIn(pickerEffects) +
                            scaleIn(pickerSpatial, initialScale = 0.94f)
                        enter togetherWith fadeOut(pickerFastEffects)
                    },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    label = "timePickerMode",
                ) { keyboard ->
                    if (keyboard) {
                        TimeInput(state = timePickerState)
                    } else {
                        TimePicker(state = timePickerState)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                TextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(R.string.edit_label)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Repeat days: 1-tap quick presets + 48dp minimum touch target weekday pills.
                Text(stringResource(R.string.edit_repeat), style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val quickMasks = listOf(
                        MASK_WEEKDAYS to R.string.edit_repeat_weekdays,
                        MASK_WEEKEND to R.string.edit_repeat_weekend,
                        MASK_EVERYDAY to R.string.edit_repeat_everyday,
                    )
                    quickMasks.forEach { (mask, labelRes) ->
                        val active = repeatDays == mask
                        FilterChip(
                            selected = active,
                            onClick = {
                                haptics.tick()
                                repeatDays = if (active) 0 else mask
                            },
                            label = { Text(stringResource(labelRes)) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val pillSpec = if (reduced) snap<Color>() else MaterialTheme.motionScheme.defaultEffectsSpec()
                    days.forEachIndexed { index, day ->
                        val selected = (repeatDays and (1 shl index)) != 0
                        val bg by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            animationSpec = pillSpec,
                            label = "dayPill",
                        )
                        val fg by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = pillSpec,
                            label = "dayPillText",
                        )
                        val pillInteraction = remember { MutableInteractionSource() }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .springPressed(pillInteraction)
                                .clip(MaterialTheme.shapes.small)
                                .background(bg)
                                .clickable(
                                    interactionSource = pillInteraction,
                                    indication = null,
                                ) {
                                    haptics.tick()
                                    repeatDays = repeatDays xor (1 shl index)
                                },
                        ) {
                            Text(
                                text = day,
                                color = fg,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Compact M3 Sound selector card — opens the categorized SoundPickerSheet.
                val currentSound = remember(soundId) { AlarmSound.fromId(soundId) }
                SoundSelectorCard(
                    title = stringResource(R.string.edit_sound),
                    selected = currentSound,
                    isPlaying = previewPlaying,
                    onOpenPicker = {
                        previewPlaying = false
                        onStopPreview()
                        showSoundSheet = true
                    },
                    onTogglePreview = {
                        if (previewPlaying) {
                            previewPlaying = false
                            onStopPreview()
                        } else {
                            previewPlaying = true
                            onPreviewSound(currentSound)
                        }
                    },
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Challenges (multi-select; at least one must remain active)
                Text(stringResource(R.string.edit_modes), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = stringResource(R.string.edit_modes_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))

                fun toggleChallenge(mask: Int) {
                    val next = challengeFlags xor mask
                    if (next == 0) {
                        haptics.reject()
                        minOneHint = true
                        return
                    }
                    haptics.tick()
                    minOneHint = false
                    challengeFlags = next
                    if (mask == ChallengeFlags.QR && ChallengeFlags.has(next, ChallengeFlags.QR) && !cameraGranted()) {
                        cameraLauncher.launch(Manifest.permission.CAMERA)
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChallengeChip(stringResource(R.string.challenge_math), Icons.Default.Calculate, challengeFlags, ChallengeFlags.MATH) {
                        toggleChallenge(ChallengeFlags.MATH)
                    }
                    ChallengeChip(stringResource(R.string.challenge_shake), Icons.Default.Vibration, challengeFlags, ChallengeFlags.SHAKE) {
                        toggleChallenge(ChallengeFlags.SHAKE)
                    }
                    ChallengeChip(stringResource(R.string.challenge_qr), Icons.Default.QrCodeScanner, challengeFlags, ChallengeFlags.QR) {
                        toggleChallenge(ChallengeFlags.QR)
                    }
                }

                AnimatedVisibility(visible = minOneHint, enter = expandEnter, exit = expandExit) {
                    Text(
                        text = stringResource(R.string.edit_challenge_min_one),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }

                AnimatedVisibility(visible = qrEnabled && !cameraOk, enter = expandEnter, exit = expandExit) {
                    Text(
                        stringResource(R.string.edit_qr_camera_needed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }

                val chainNames = remember(challengeFlags, ctx) {
                    ChallengeFlags.activeList(challengeFlags).map { flag ->
                        ctx.getString(ChallengeFlags.labelOf(flag))
                    }
                }
                AnimatedVisibility(visible = chainNames.size > 1, enter = expandEnter, exit = expandExit) {
                    Text(
                        text = stringResource(
                            R.string.edit_chain_order,
                            chainNames.joinToString("  →  "),
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }

                AnimatedVisibility(visible = mathEnabled, enter = expandEnter, exit = expandExit) {
                    Column {
                        Spacer(modifier = Modifier.height(12.dp))
                        CountStepper(
                            label = stringResource(R.string.edit_math_count),
                            value = mathProblemCount,
                            onChange = { mathProblemCount = it },
                            min = 1,
                            max = 10,
                            step = 1,
                            suffix = "",
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        DifficultyChips(
                            title = stringResource(R.string.edit_math_difficulty),
                            options = listOf(
                                ChallengeDifficulty.MATH_EASY,
                                ChallengeDifficulty.MATH_HARD,
                                ChallengeDifficulty.MATH_BRUTAL,
                            ),
                            selected = mathDifficulty,
                            label = { ChallengeDifficulty.mathLabel(it) },
                            description = ChallengeDifficulty.mathDescription(mathDifficulty),
                            onSelect = { mathDifficulty = it },
                        )
                    }
                }

                AnimatedVisibility(visible = shakeEnabled, enter = expandEnter, exit = expandExit) {
                    Column {
                        Spacer(modifier = Modifier.height(12.dp))
                        CountStepper(
                            label = stringResource(R.string.edit_shake_count),
                            value = shakeCount,
                            onChange = { shakeCount = it },
                            min = 10,
                            max = 100,
                            step = 5,
                            suffix = "",
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        DifficultyChips(
                            title = stringResource(R.string.edit_shake_sensitivity),
                            options = listOf(
                                ChallengeDifficulty.SHAKE_LIGHT,
                                ChallengeDifficulty.SHAKE_NORMAL,
                                ChallengeDifficulty.SHAKE_HARD,
                            ),
                            selected = shakeSensitivity,
                            label = { ChallengeDifficulty.shakeLabel(it) },
                            description = ChallengeDifficulty.shakeDescription(shakeSensitivity),
                            onSelect = { shakeSensitivity = it },
                        )
                    }
                }

                AnimatedVisibility(visible = qrEnabled, enter = expandEnter, exit = expandExit) {
                    Column(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.edit_qr_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = stringResource(R.string.edit_qr_content_description),
                            modifier = Modifier
                                .size(200.dp)
                                .clip(MaterialTheme.shapes.medium),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.edit_qr_id, qrCodeData.takeLast(8)),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilledTonalButton(onClick = onSaveQrClick) {
                                Icon(Icons.Outlined.SaveAlt, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                                Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                                Text(stringResource(R.string.edit_qr_save))
                            }
                            FilledTonalButton(onClick = shareQr) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                                Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                                Text(stringResource(R.string.action_share))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(stringResource(R.string.edit_snooze), style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    snoozeOptions.forEachIndexed { index, minutes ->
                        SegmentedButton(
                            selected = snoozeDuration == minutes,
                            onClick = {
                                haptics.tick()
                                snoozeDuration = minutes
                            },
                            shape = SegmentedButtonDefaults.itemShape(index, snoozeOptions.size),
                        ) {
                            Text(
                                if (minutes == 0) stringResource(R.string.edit_snooze_off)
                                else stringResource(R.string.edit_snooze_minutes, minutes),
                                maxLines = 1,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Sunrise pre-alarm toggle
                ModeToggleRow(
                    title = stringResource(R.string.edit_sunrise_title),
                    danger = false,
                    description = stringResource(R.string.edit_sunrise_description),
                    checked = sunriseEnabled,
                    icon = Icons.Default.WbSunny,
                    onCheckedChange = {
                        haptics.tap()
                        sunriseEnabled = it
                    },
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Hardcore Mode toggle
                ModeToggleRow(
                    title = stringResource(R.string.edit_hardcore_title),
                    danger = true,
                    description = stringResource(R.string.edit_hardcore_description),
                    checked = hardcoreMode || ultraHardcoreMode,
                    enabled = !ultraHardcoreMode,
                    icon = Icons.Default.Lock,
                    onCheckedChange = {
                        haptics.tap()
                        hardcoreMode = it
                    },
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Ultra Hardcore Mode toggle
                ModeToggleRow(
                    title = stringResource(R.string.edit_ultra_hardcore_title),
                    danger = true,
                    description = stringResource(R.string.edit_ultra_hardcore_description),
                    checked = ultraHardcoreMode,
                    icon = Icons.Default.Whatshot,
                    onCheckedChange = {
                        haptics.warn()
                        ultraHardcoreMode = it
                        if (it) {
                            hardcoreMode = true
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                                ContextCompat.checkSelfPermission(
                                    ctx, Manifest.permission.ACTIVITY_RECOGNITION,
                                ) != PackageManager.PERMISSION_GRANTED
                            ) {
                                activityRecognitionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                            }
                        }
                    },
                )

                Spacer(modifier = Modifier.height(20.dp))

                FilledTonalButton(
                    onClick = launchTest,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.edit_test_modes))
                }

                Spacer(modifier = Modifier.height(8.dp))
            }

            // Pinned Save CTA (outside scroll container)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 8.dp, bottom = 28.dp),
            ) {
                val saveInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = {
                        haptics.success()
                        previewPlaying = false
                        onStopPreview()
                        val result = AlarmEditResult(
                            hour = timePickerState.hour,
                            minute = timePickerState.minute,
                            label = label,
                            repeatDays = repeatDays,
                            challengeFlags = ChallengeFlags.sanitize(challengeFlags),
                            snoozeDuration = snoozeDuration,
                            soundId = soundId,
                            mathProblemCount = mathProblemCount,
                            shakeCount = shakeCount,
                            hardcoreMode = hardcoreMode || ultraHardcoreMode,
                            ultraHardcoreMode = ultraHardcoreMode,
                            mathDifficulty = mathDifficulty,
                            shakeSensitivity = shakeSensitivity,
                            sunriseEnabled = sunriseEnabled,
                        )
                        sheetScope.launch { sheetState.hide() }.invokeOnCompletion { onSave(result) }
                    },
                    interactionSource = saveInteraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .springPressed(saveInteraction),
                    shape = MaterialTheme.shapes.large,
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                    Text(
                        text = stringResource(
                            if (existingAlarm != null && existingAlarm.id != 0L) R.string.action_save
                            else R.string.edit_create_alarm
                        ),
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
            }
        }
    }

    if (showSoundSheet) {
        SoundPickerSheet(
            title = stringResource(R.string.edit_sound),
            sounds = AlarmSound.entries,
            selected = AlarmSound.fromId(soundId),
            onSelect = { snd -> soundId = snd.id },
            onPreview = onPreviewSound,
            onStopPreview = onStopPreview,
            onDismiss = { showSoundSheet = false },
        )
    }
}
