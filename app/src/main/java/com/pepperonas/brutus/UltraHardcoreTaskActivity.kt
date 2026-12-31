@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.pepperonas.brutus

import android.app.NotificationManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pepperonas.brutus.scheduler.AlarmScheduler
import com.pepperonas.brutus.service.AlarmService
import com.pepperonas.brutus.ui.alarm.StepChallenge
import com.pepperonas.brutus.ui.theme.BrutusDarkRed
import com.pepperonas.brutus.ui.theme.BrutusTheme
import com.pepperonas.brutus.ui.theme.rememberReducedMotion
import com.pepperonas.brutus.ui.theme.springPressed
import com.pepperonas.brutus.util.UltraHardcoreStore
import com.pepperonas.brutus.util.rememberBrutusHaptics
import kotlinx.coroutines.delay

/**
 * Anti-snooze task screen launched from the Ultra Hardcore reminder notification.
 * Completing the step challenge cancels both pending follow-up alarms and clears
 * the persistent notification.
 */
class UltraHardcoreTaskActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1)
        val required = if (alarmId != -1L) UltraHardcoreStore.stepTarget(this, alarmId)
        else UltraHardcoreStore.DEFAULT_STEP_TARGET

        setContent {
            BrutusTheme(darkTheme = true) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    var done by remember { mutableStateOf(false) }
                    val haptics = rememberBrutusHaptics()
                    val reduced = rememberReducedMotion()

                    LaunchedEffect(done) {
                        if (done) {
                            haptics.success()
                            if (alarmId != -1L) {
                                AlarmScheduler.cancelAllFollowups(applicationContext, alarmId)
                                UltraHardcoreStore.clearAllFor(applicationContext, alarmId)
                                val nm = getSystemService(NotificationManager::class.java)
                                nm.cancel(AlarmService.notificationIdForUltraHardcore(alarmId))
                                delay(1800L)
                                finish()
                            }
                        }
                    }

                    val breathe: State<Float> = if (reduced) {
                        remember { mutableFloatStateOf(0.3f) }
                    } else {
                        rememberInfiniteTransition(label = "uhcBreathe").animateFloat(
                            initialValue = 0.20f,
                            targetValue = 0.36f,
                            animationSpec = infiniteRepeatable(
                                tween(2600, easing = FastOutSlowInEasing),
                                RepeatMode.Reverse,
                            ),
                            label = "uhcAlpha",
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawBehind {
                                drawRect(
                                    Brush.verticalGradient(
                                        listOf(Color.Black, BrutusDarkRed.copy(alpha = breathe.value), Color.Black)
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
                            Header()

                            val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
                            val fastEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                            val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
                            AnimatedContent(
                                targetState = done,
                                transitionSpec = {
                                    val enter = if (reduced) fadeIn(effects)
                                    else fadeIn(effects) + scaleIn(spatial, initialScale = 0.9f)
                                    enter togetherWith fadeOut(fastEffects)
                                },
                                label = "uhcDoneTransition",
                            ) { isDone ->
                                if (isDone) {
                                    Success()
                                } else {
                                    StepChallenge(
                                        requiredSteps = required,
                                        onComplete = { done = true },
                                    )
                                }
                            }

                            BottomBar(
                                done = done,
                                onCancel = { finish() },
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Header() {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.uhc_title),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                letterSpacing = 4.sp,
                color = MaterialTheme.colorScheme.error,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.uhc_stop_realarms),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
        }
    }

    @Composable
    private fun Success() {
        Column(
            modifier = Modifier.padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(42.dp),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.uhc_done),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.uhc_done_body),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
            )
        }
    }

    @Composable
    private fun BottomBar(done: Boolean, onCancel: () -> Unit) {
        val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        val fastEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        Column(modifier = Modifier.fillMaxWidth()) {
            AnimatedContent(
                targetState = done,
                transitionSpec = { fadeIn(effects) togetherWith fadeOut(fastEffects) },
                label = "uhcBottomBar",
            ) { isDone ->
                if (!isDone) {
                    Button(
                        onClick = onCancel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.White.copy(alpha = 0.6f),
                        ),
                        shape = MaterialTheme.shapes.large,
                    ) {
                        Text(
                            text = stringResource(R.string.uhc_later),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                } else {
                    val closeInteraction = remember { MutableInteractionSource() }
                    Button(
                        onClick = onCancel,
                        interactionSource = closeInteraction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .springPressed(closeInteraction),
                        shape = MaterialTheme.shapes.large,
                    ) {
                        Text(
                            stringResource(R.string.action_close),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    companion object {
        const val EXTRA_ALARM_ID = "alarm_id"
    }
}
