@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.pepperonas.brutus.ui.screens

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AlarmAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pepperonas.brutus.R
import com.pepperonas.brutus.data.AlarmEntity
import com.pepperonas.brutus.ui.theme.BrutusTheme
import com.pepperonas.brutus.ui.theme.rememberReducedMotion
import com.pepperonas.brutus.ui.theme.springPressed
import com.pepperonas.brutus.util.NextAlarmCalculator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Header, empty state and add button of the alarm list.

/** The Expressive medium FAB in brand red with spring press physics. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AddAlarmFab(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    MediumFloatingActionButton(
        onClick = onClick,
        interactionSource = interaction,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = modifier.springPressed(interaction),
    ) {
        Icon(
            Icons.Default.Add,
            contentDescription = stringResource(R.string.alarm_list_add),
            modifier = Modifier.size(FloatingActionButtonDefaults.MediumIconSize),
        )
    }
}

@Composable
internal fun NextAlarmHeader(next: AlarmEntity?, now: Long, loaded: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val reduced = rememberReducedMotion()
    val triggerMillis = remember(next, now) {
        next?.let { NextAlarmCalculator.upcoming(context, it, now) }
    }
    val countdownText = remember(triggerMillis, now) {
        triggerMillis?.let { NextAlarmCalculator.formatCountdown(context, now, it) }
    }
    val datePattern = stringResource(R.string.format_next_alarm_date)
    val dateText = remember(triggerMillis, datePattern) {
        triggerMillis?.let { formatTriggerDate(it, datePattern) }
    }
    val headerKey = when {
        countdownText != null -> countdownText to dateText
        loaded -> "none" to null
        else -> "loading" to null
    }

    val spatial = MaterialTheme.motionScheme.fastSpatialSpec<IntOffset>()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val fastEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    AnimatedContent(
        targetState = headerKey,
        transitionSpec = {
            if (reduced) {
                fadeIn(effects) togetherWith fadeOut(fastEffects)
            } else {
                (slideInVertically(spatial) { it / 4 } + fadeIn(effects)) togetherWith
                    (slideOutVertically(spatial) { -it / 4 } + fadeOut(fastEffects))
            }
        },
        modifier = modifier.padding(top = 24.dp, bottom = 16.dp),
        label = "nextAlarmHeader",
    ) { (primary, secondary) ->
        Column {
            when {
                primary == "loading" -> {
                    Spacer(Modifier.height(48.dp))
                }
                primary == "none" -> {
                    Text(
                        text = stringResource(R.string.alarm_list_no_alarm),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> {
                    Text(
                        text = stringResource(R.string.alarm_list_next_alarm),
                        style = MaterialTheme.typography.labelMedium,
                        letterSpacing = 2.sp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = primary,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (secondary != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = secondary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

internal fun formatTriggerDate(millis: Long, pattern: String): String {
    // Pattern comes from resources — German writes "Mo, 17. Aug, 06:30",
    // English "Mon, Aug 17, 06:30".
    val fmt = SimpleDateFormat(pattern, Locale.getDefault())
    return fmt.format(Date(millis))
}

@Composable
internal fun EmptyState(onCreate: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(cs.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.AlarmAdd,
                    contentDescription = null,
                    tint = cs.onPrimaryContainer,
                    modifier = Modifier.size(44.dp),
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.alarm_list_empty_title),
                style = MaterialTheme.typography.headlineMedium,
                color = cs.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.alarm_list_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = cs.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = onCreate,
                interactionSource = interaction,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .height(52.dp)
                    .springPressed(interaction),
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.IconSize),
                )
                Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
                Text(
                    stringResource(R.string.alarm_list_create),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Preview(name = "Empty dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
internal fun EmptyStatePreviewDark() {
    BrutusTheme(darkTheme = true) { EmptyState(onCreate = {}) }
}
