package com.pepperonas.brutus.util

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import android.view.HapticFeedbackConstants

/**
 * Lightweight wrapper around Android's [HapticFeedback] that maps Brutus's
 * common interaction kinds to the right tactile primitive.
 *
 * - [tick]     — ultra-light detent for steppers, chips, tabs, keypad keys
 * - [tap]      — short crisp tick for a binary toggle / button press
 * - [success]  — slightly heavier confirmation for completing a step
 * - [reject]   — double-tap rejection for invalid input (wrong answer / QR)
 * - [warn]     — long press equivalent for destructive / cautious actions
 */
class BrutusHaptics(
    private val view: android.view.View,
    private val composeHaptics: HapticFeedback,
) {
    fun tick() {
        val code = if (Build.VERSION.SDK_INT >= 34) {
            HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(code)
    }

    fun tap() {
        if (Build.VERSION.SDK_INT >= 30) {
            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        } else {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        }
    }

    fun success() {
        if (Build.VERSION.SDK_INT >= 30) {
            view.performHapticFeedback(HapticFeedbackConstants.GESTURE_END)
        } else {
            composeHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    fun reject() {
        if (Build.VERSION.SDK_INT >= 30) {
            view.performHapticFeedback(HapticFeedbackConstants.REJECT)
        } else {
            composeHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    fun warn() {
        composeHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }
}

@Composable
fun rememberBrutusHaptics(): BrutusHaptics {
    val view = LocalView.current
    val compose = LocalHapticFeedback.current
    return remember(view, compose) { BrutusHaptics(view, compose) }
}
