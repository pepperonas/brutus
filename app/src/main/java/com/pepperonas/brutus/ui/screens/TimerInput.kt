@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.pepperonas.brutus.ui.screens

import androidx.compose.animation.animateColorAsState
import com.pepperonas.brutus.ui.theme.timerField
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pepperonas.brutus.ui.theme.RollingNumber

/** What a timer field shows ([text], may be empty while typing) and the value it stands for. */
internal data class TimerUnitInput(val text: String, val value: Int)

/**
 * Turns whatever the keyboard delivered into a field value: digits only, at most the last two
 * (a third typed digit overwrites, like a clock's input), clamped to [max].
 */
internal fun parseTimerUnit(raw: String, max: Int): TimerUnitInput {
    val digits = raw.filter { it.isDigit() }.takeLast(2)
    if (digits.isEmpty()) return TimerUnitInput("", 0)
    val value = digits.toInt()
    return if (value > max) TimerUnitInput(max.toString(), max) else TimerUnitInput(digits, value)
}

/**
 * One editable unit of the timer (hours, minutes or seconds), styled after the Material 3
 * time-input field: a filled container that turns primaryContainer while focused. Unfocused it
 * shows the rolling counter the steppers animate; tapping it opens the number keyboard with the
 * value selected, so typing replaces it. Two digits move on to [next].
 */
@Composable
internal fun TimerUnitField(
    value: Int,
    max: Int,
    label: String,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester = remember { FocusRequester() },
    next: FocusRequester? = null,
    onDone: () -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }
    var field by remember { mutableStateOf(TextFieldValue("%02d".format(value))) }
    // A stepper or a preset changed the value from outside: show it.
    if (parseTimerUnit(field.text, max).value != value) {
        val text = "%02d".format(value)
        field = TextFieldValue(text, if (focused) TextRange(0, text.length) else TextRange(text.length))
    }

    val colors = MaterialTheme.colorScheme
    val reduced = com.pepperonas.brutus.ui.theme.rememberReducedMotion()
    val container by animateColorAsState(
        if (focused) colors.primaryContainer else colors.surfaceContainerHighest,
        if (reduced) androidx.compose.animation.core.snap() else MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "timerFieldContainer",
    )
    val border by animateColorAsState(
        if (focused) colors.primary else androidx.compose.ui.graphics.Color.Transparent,
        if (reduced) androidx.compose.animation.core.snap() else MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "timerFieldBorder",
    )
    val content = if (focused) colors.onPrimaryContainer else colors.onSurface
    val textStyle = MaterialTheme.typography.timerField.copy(
        color = content,
        textAlign = TextAlign.Center,
    )

    BasicTextField(
        value = field,
        onValueChange = { incoming ->
            val before = field.text
            val parsed = parseTimerUnit(incoming.text, max)
            field = TextFieldValue(parsed.text, TextRange(parsed.text.length))
            if (parsed.value != value) onChange(parsed.value)
            // Only typing advances; a cursor move delivers the same text again.
            if (parsed.text.length == 2 && incoming.text != before) {
                // A complete entry hands over to the next unit, as in the Material time input.
                if (next != null) next.requestFocus() else onDone()
            }
        },
        singleLine = true,
        textStyle = textStyle,
        cursorBrush = SolidColor(content),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = if (next != null) ImeAction.Next else ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(
            onNext = { next?.requestFocus() },
            onDone = { onDone() },
        ),
        modifier = modifier
            .size(width = 96.dp, height = 80.dp)
            .focusRequester(focusRequester)
            .onFocusChanged { state ->
                if (state.isFocused == focused) return@onFocusChanged
                focused = state.isFocused
                val text = if (focused) field.text else "%02d".format(value)
                field = TextFieldValue(text, if (focused) TextRange(0, text.length) else TextRange(text.length))
            }
            .semantics { contentDescription = label },
        decorationBox = { inner ->
            Box(
                modifier = Modifier
                    .size(width = 96.dp, height = 80.dp)
                    .background(container, MaterialTheme.shapes.medium)
                    .border(2.dp, border, MaterialTheme.shapes.medium),
                contentAlignment = Alignment.Center,
            ) {
                if (focused) {
                    inner()
                } else {
                    // The text field stays in the tree (it owns focus and taps) but is invisible;
                    // the rolling counter is what the eye sees.
                    Box(Modifier.alpha(0f)) { inner() }
                    RollingNumber(value) { v -> Text("%02d".format(v), style = textStyle) }
                }
            }
        },
    )
}
