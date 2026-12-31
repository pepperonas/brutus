@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.pepperonas.brutus

import android.app.KeyguardManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pepperonas.brutus.data.AlarmDatabase
import com.pepperonas.brutus.scheduler.AlarmScheduler
import com.pepperonas.brutus.ui.theme.BrutusTheme
import com.pepperonas.brutus.ui.theme.rememberReducedMotion
import com.pepperonas.brutus.ui.theme.springPressed
import com.pepperonas.brutus.ui.theme.sunriseClock
import com.pepperonas.brutus.util.AppSettings
import com.pepperonas.brutus.util.SoundPreviewPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pre-alarm "Sunrise" — fires up to [AlarmScheduler.SUNRISE_LEAD_MIN] minutes before
 * the main alarm. Smoothly ramps screen brightness and dawn gradient from 0 to 1.
 */
class SunriseActivity : ComponentActivity() {

    private var soundPlayer: SoundPreviewPlayer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setupLockScreen()

        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1)
        val mainTriggerAt = intent.getLongExtra(EXTRA_MAIN_TRIGGER_AT, 0L)
        getSystemService(android.app.NotificationManager::class.java)
            .cancel(notificationIdForSunrise(alarmId))

        soundPlayer = SoundPreviewPlayer(this).also {
            it.play(AppSettings.sunriseSound(this))
        }

        val canStopMain = mutableStateOf(false)
        CoroutineScope(Dispatchers.IO).launch {
            val alarm = AlarmDatabase.getInstance(applicationContext).alarmDao().getById(alarmId)
            canStopMain.value = alarm != null && !alarm.hardcoreEffective
        }

        setContent {
            BrutusTheme(darkTheme = true) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SunriseScreen(
                        mainTriggerAt = mainTriggerAt,
                        canStopMain = canStopMain.value,
                        onSkip = { finish() },
                        onMainTime = { finish() },
                        onCancelMain = {
                            if (alarmId != -1L) {
                                CoroutineScope(Dispatchers.IO).launch {
                                    val dao = AlarmDatabase.getInstance(applicationContext).alarmDao()
                                    val alarm = dao.getById(alarmId)
                                    if (alarm != null && !alarm.hardcoreEffective) {
                                        AlarmScheduler.cancel(applicationContext, alarm)
                                        dao.setEnabled(alarmId, false)
                                        com.pepperonas.brutus.widget.NextAlarmWidget.refresh(applicationContext)
                                    }
                                }
                            }
                            finish()
                        },
                        onBrightnessChange = { fraction ->
                            window.attributes = window.attributes.apply {
                                screenBrightness = fraction.coerceIn(0.05f, 1f)
                            }
                        },
                    )
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun setupLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            getSystemService(KeyguardManager::class.java).requestDismissKeyguard(this, null)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.attributes = window.attributes.apply { screenBrightness = 0.05f }
    }

    override fun onDestroy() {
        soundPlayer?.stop()
        soundPlayer = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_ALARM_ID = "alarm_id"
        const val EXTRA_MAIN_TRIGGER_AT = "main_trigger_at"

        fun notificationIdForSunrise(alarmId: Long): Int = 3000 + (alarmId.toInt() and 0xFFFF)
    }
}

@Composable
private fun SunriseScreen(
    mainTriggerAt: Long,
    canStopMain: Boolean,
    onSkip: () -> Unit,
    onMainTime: () -> Unit,
    onCancelMain: () -> Unit,
    onBrightnessChange: (Float) -> Unit,
) {
    val totalMs = AlarmScheduler.SUNRISE_LEAD_MIN * 60_000L
    val startedAt = remember { System.currentTimeMillis() }
    var rawProgress by remember { mutableFloatStateOf(0f) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val reduced = rememberReducedMotion()

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            val elapsed = (nowMillis - startedAt).coerceAtLeast(0L)
            rawProgress = (elapsed.toFloat() / totalMs).coerceIn(0f, 1f)
            onBrightnessChange(rawProgress)
            if (mainTriggerAt > 0L && nowMillis >= mainTriggerAt) {
                onMainTime()
                break
            }
            delay(500L)
        }
    }

    // Smooth continuous glide between 500 ms ticks so the dawn gradient warms seamlessly.
    val warmthState = animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(520, easing = LinearEasing),
        label = "sunriseWarmth",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val warmth = warmthState.value
                val bgTop = Color(
                    red = 0.05f + 0.9f * warmth,
                    green = 0.03f + 0.45f * warmth,
                    blue = 0.05f + 0.10f * warmth,
                )
                val bgBottom = Color(
                    red = 0.02f + 0.30f * warmth,
                    green = 0.01f + 0.15f * warmth,
                    blue = 0.03f + 0.05f * warmth,
                )
                drawRect(Brush.verticalGradient(listOf(bgTop, bgBottom)))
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
            Spacer(modifier = Modifier.height(32.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Default.WbSunny,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f + 0.3f * rawProgress),
                    modifier = Modifier.size(32.dp),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.sunrise_title),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 6.sp,
                    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f + 0.3f * rawProgress),
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = formatNow(nowMillis),
                    style = MaterialTheme.typography.sunriseClock,
                    color = Color.White.copy(alpha = 0.65f + 0.35f * rawProgress),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (mainTriggerAt > 0L)
                        stringResource(
                            R.string.sunrise_countdown,
                            remaining(mainTriggerAt, nowMillis),
                        )
                    else stringResource(R.string.sunrise_running),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.6f),
                )
                Spacer(modifier = Modifier.height(24.dp))
                LinearWavyProgressIndicator(
                    progress = { warmthState.value },
                    modifier = Modifier.fillMaxWidth(0.7f),
                    color = MaterialTheme.colorScheme.tertiary,
                    trackColor = Color.White.copy(alpha = 0.14f),
                    amplitude = if (reduced) { _ -> 0f }
                    else WavyProgressIndicatorDefaults.indicatorAmplitude,
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AnimatedVisibility(
                    visible = canStopMain,
                    enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                        fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
                ) {
                    val stopInteraction = remember { MutableInteractionSource() }
                    Button(
                        onClick = onCancelMain,
                        interactionSource = stopInteraction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .springPressed(stopInteraction),
                        shape = MaterialTheme.shapes.large,
                    ) {
                        Text(
                            stringResource(R.string.sunrise_stop_alarm),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Button(
                    onClick = onSkip,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.White.copy(alpha = 0.72f),
                    ),
                    shape = MaterialTheme.shapes.large,
                ) {
                    Text(
                        stringResource(R.string.sunrise_close),
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

private fun formatNow(millis: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))

private fun remaining(target: Long, now: Long): String {
    val secs = ((target - now) / 1000L).coerceAtLeast(0L)
    val mm = secs / 60
    val ss = secs % 60
    return "%d:%02d".format(mm, ss)
}
