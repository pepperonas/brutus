package com.pepperonas.brutus.ui.alarm

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pepperonas.brutus.R
import com.pepperonas.brutus.ui.theme.BrutusDarkRed
import com.pepperonas.brutus.ui.theme.BrutusRedBright
import com.pepperonas.brutus.ui.theme.alarmClock
import com.pepperonas.brutus.ui.theme.rememberReducedMotion
import com.pepperonas.brutus.util.ChallengeDifficulty
import com.pepperonas.brutus.util.ChallengeFlags
import com.pepperonas.brutus.util.rememberBrutusHaptics
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AlarmScreen(
    challengeFlags: Int,
    qrCodeData: String,
    mathProblemCount: Int,
    shakeCount: Int,
    snoozeEnabled: Boolean,
    hardcoreMode: Boolean = false,
    ultraHardcoreMode: Boolean = false,
    isFollowup: Boolean = false,
    followupSeq: Int = 0,
    mathDifficulty: Int = ChallengeDifficulty.MATH_HARD,
    shakeSensitivity: Int = ChallengeDifficulty.SHAKE_NORMAL,
    onDismiss: () -> Unit,
    onSnooze: () -> Unit,
) {
    var currentTime by remember { mutableStateOf(getCurrentTime()) }
    val active = remember(challengeFlags) {
        val list = ChallengeFlags.activeList(challengeFlags)
        list.ifEmpty { listOf(ChallengeFlags.MATH) }
    }
    // Saveable: rotating or folding the phone must not restart the math problems.
    var currentIndex by rememberSaveable { mutableIntStateOf(0) }
    // QR step swapped for math because there is no camera (denied or broken).
    var qrAsMath by rememberSaveable { mutableStateOf(false) }
    val allDone = currentIndex >= active.size
    val haptics = rememberBrutusHaptics()

    LaunchedEffect(currentIndex, allDone) {
        if (currentIndex > 0 || allDone) {
            if (allDone) haptics.success() else haptics.tap()
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            currentTime = getCurrentTime()
            delay(1000)
        }
    }

    // Breathing brand gradient: read only inside drawBehind so it repaints without recomposing.
    val reducedMotion = rememberReducedMotion()
    val breathe: State<Float> = if (reducedMotion) {
        remember { mutableFloatStateOf(0.3f) }
    } else {
        rememberInfiniteTransition(label = "alarmBreathe").animateFloat(
            initialValue = 0.22f,
            targetValue = 0.40f,
            animationSpec = infiniteRepeatable(
                tween(2500, easing = FastOutSlowInEasing),
                RepeatMode.Reverse,
            ),
            label = "breatheAlpha",
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black, BrutusDarkRed.copy(alpha = breathe.value), Color.Black)
                    )
                )
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = currentTime,
                    style = MaterialTheme.typography.alarmClock,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.alarm_banner),
                    style = MaterialTheme.typography.titleLarge,
                    color = BrutusRedBright,
                    letterSpacing = 8.sp,
                )

                if (hardcoreMode || ultraHardcoreMode) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .background(
                                MaterialTheme.colorScheme.primary,
                                CircleShape,
                            )
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    ) {
                        Icon(
                            imageVector = if (ultraHardcoreMode) Icons.Default.Whatshot else Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = stringResource(
                                if (ultraHardcoreMode) R.string.alarm_badge_ultra_hardcore
                                else R.string.alarm_badge_hardcore
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary,
                            letterSpacing = 1.5.sp,
                        )
                    }
                }

                if (isFollowup && followupSeq > 0) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.alarm_followup, followupSeq),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                        letterSpacing = 1.sp,
                    )
                }

                if (active.size > 1) {
                    Spacer(modifier = Modifier.height(14.dp))
                    ChallengeProgressDots(total = active.size, current = currentIndex)
                    Text(
                        text = stringResource(
                            R.string.alarm_challenge_progress,
                            minOf(currentIndex + 1, active.size),
                            active.size,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }

            // Challenge area: direction-aware step-forward transition into the next challenge or done state.
            val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
            val fastEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
            val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
            val slideSpatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
            AnimatedContent(
                targetState = currentIndex,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(effects) togetherWith fadeOut(fastEffects)
                    } else {
                        (slideInHorizontally(slideSpatial) { it / 4 } +
                            fadeIn(effects) +
                            scaleIn(spatial, initialScale = 0.94f)) togetherWith
                            (slideOutHorizontally(slideSpatial) { -it / 4 } + fadeOut(fastEffects))
                    }
                },
                label = "challengeTransition",
            ) { idx ->
                if (idx < active.size) {
                    when (active[idx]) {
                        ChallengeFlags.MATH -> MathChallenge(
                            totalRequired = mathProblemCount,
                            difficulty = mathDifficulty,
                            onComplete = { currentIndex++ },
                        )
                        ChallengeFlags.SHAKE -> ShakeChallenge(
                            requiredShakes = shakeCount,
                            sensitivity = shakeSensitivity,
                            onComplete = { currentIndex++ },
                        )
                        ChallengeFlags.QR -> if (qrAsMath) {
                            MathChallenge(
                                totalRequired = mathProblemCount,
                                difficulty = mathDifficulty,
                                onComplete = { currentIndex++ },
                            )
                        } else {
                            QrChallenge(
                                expectedQrData = qrCodeData,
                                onComplete = { currentIndex++ },
                                onUseMathInstead = { qrAsMath = true },
                            )
                        }
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(32.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(40.dp),
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.alarm_done),
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color.White,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.alarm_good_morning),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AnimatedVisibility(
                    visible = allDone,
                    enter = if (reducedMotion) fadeIn(effects)
                    else scaleIn(MaterialTheme.motionScheme.fastSpatialSpec(), initialScale = 0.72f) +
                        fadeIn(effects),
                ) {
                    DismissButton(onDismiss = onDismiss)
                }

                // Once all challenges are solved, hide snooze smoothly so Stop Alarm owns the moment.
                AnimatedVisibility(
                    visible = snoozeEnabled && !allDone,
                    enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeIn(effects),
                    exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeOut(fastEffects),
                ) {
                    Column {
                        Spacer(modifier = Modifier.height(12.dp))
                        SwipeToSnoozeButton(onSnooze = onSnooze)
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

/**
 * The emotional payoff button — a big primary CTA whose shape relaxes under
 * the finger (pill → squircle) with a spatial spring.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DismissButton(onDismiss: () -> Unit) {
    val reduced = rememberReducedMotion()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (pressed) 12.dp else 32.dp,
        animationSpec = if (reduced) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "dismissCorner",
    )
    Button(
        onClick = onDismiss,
        interactionSource = interaction,
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp),
        shape = RoundedCornerShape(corner),
    ) {
        Text(
            text = stringResource(R.string.alarm_stop),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** M3 Expressive morphing pill indicators: active challenge widens into a pill on a spring. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ChallengeProgressDots(total: Int, current: Int) {
    val reduced = rememberReducedMotion()
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(total) { i ->
            val target = when {
                i < current -> MaterialTheme.colorScheme.tertiary
                i == current -> MaterialTheme.colorScheme.primary
                else -> Color.White.copy(alpha = 0.22f)
            }
            val color by animateColorAsState(
                target,
                if (reduced) snap() else MaterialTheme.motionScheme.defaultEffectsSpec(),
                label = "dot",
            )
            val width by animateDpAsState(
                if (i == current) 28.dp else 10.dp,
                if (reduced) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
                label = "dotWidth",
            )
            Box(
                modifier = Modifier
                    .width(width)
                    .height(10.dp)
                    .background(color, CircleShape),
            )
        }
    }
}

private fun getCurrentTime(): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
