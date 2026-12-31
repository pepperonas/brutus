package com.pepperonas.brutus.ui.alarm

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.pepperonas.brutus.R
import com.pepperonas.brutus.ui.theme.BrutusTheme
import com.pepperonas.brutus.ui.theme.mathProblem
import com.pepperonas.brutus.ui.theme.rememberReducedMotion
import com.pepperonas.brutus.util.ChallengeDifficulty
import com.pepperonas.brutus.util.rememberBrutusHaptics
import kotlin.random.Random

data class MathProblem(val a: Int, val b: Int, val operator: Char) {
    val answer: Int = when (operator) {
        '+' -> a + b
        '-' -> a - b
        '*' -> a * b
        else -> a + b
    }
    val display: String = "$a $operator $b = ?"
}

fun generateProblem(difficulty: Int): MathProblem = when (difficulty) {
    ChallengeDifficulty.MATH_EASY -> {
        val ops = listOf('+', '-')
        val op = ops.random()
        if (op == '-') {
            val a = Random.nextInt(8, 21)
            val b = Random.nextInt(0, a + 1)
            MathProblem(a, b, op)
        } else {
            MathProblem(Random.nextInt(1, 11), Random.nextInt(1, 11), op)
        }
    }
    ChallengeDifficulty.MATH_BRUTAL -> {
        val ops = listOf('+', '-', '*', '*')
        when (val op = ops.random()) {
            '*' -> MathProblem(Random.nextInt(11, 30), Random.nextInt(11, 30), op)
            '-' -> {
                val a = Random.nextInt(500, 2000)
                val b = Random.nextInt(100, a)
                MathProblem(a, b, op)
            }
            else -> MathProblem(Random.nextInt(500, 2000), Random.nextInt(500, 2000), op)
        }
    }
    else -> {
        val ops = listOf('+', '-', '*')
        when (val op = ops.random()) {
            '*' -> MathProblem(Random.nextInt(10, 50), Random.nextInt(2, 20), op)
            '-' -> {
                val a = Random.nextInt(50, 200)
                val b = Random.nextInt(10, a)
                MathProblem(a, b, op)
            }
            else -> MathProblem(Random.nextInt(50, 500), Random.nextInt(50, 500), op)
        }
    }
}

/**
 * Math gate with its own on-screen keypad — no system keyboard popping over the alarm.
 * Every key morphs squarer under the finger with crisp tick haptics; solved problems slide cleanly
 * to the next; wrong answers wobble with reject haptics.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MathChallenge(
    totalRequired: Int = 3,
    difficulty: Int = ChallengeDifficulty.MATH_HARD,
    onComplete: () -> Unit,
) {
    var solvedCount by remember { mutableIntStateOf(0) }
    var problem by remember { mutableStateOf(generateProblem(difficulty)) }
    var userInput by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }
    val haptics = rememberBrutusHaptics()
    val reducedMotion = rememberReducedMotion()

    var wrongCount by remember { mutableIntStateOf(0) }
    val wobble = remember { Animatable(0f) }
    LaunchedEffect(wrongCount) {
        if (wrongCount == 0) return@LaunchedEffect
        haptics.reject()
        if (reducedMotion) return@LaunchedEffect
        wobble.snapTo(0f)
        wobble.animateTo(
            0f,
            spring(dampingRatio = WRONG_ANSWER_DAMPING, stiffness = Spring.StiffnessMediumLow),
            initialVelocity = WRONG_ANSWER_KICK,
        )
    }

    val submit: () -> Unit = {
        if (userInput.toIntOrNull() == problem.answer) {
            haptics.success()
            solvedCount++
            userInput = ""
            showError = false
            if (solvedCount >= totalRequired) onComplete()
            else problem = generateProblem(difficulty)
        } else {
            showError = true
            userInput = ""
            wrongCount++
        }
    }

    val readoutBg by animateColorAsState(
        targetValue = if (showError) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
        else Color.White.copy(alpha = 0.08f),
        animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "mathReadoutBg",
    )
    val readoutBorder by animateColorAsState(
        targetValue = if (showError) MaterialTheme.colorScheme.error
        else if (userInput.isNotEmpty()) Color.White.copy(alpha = 0.25f)
        else Color.Transparent,
        animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "mathReadoutBorder",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.math_title),
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White,
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = stringResource(
                R.string.math_progress,
                minOf(solvedCount + 1, totalRequired),
                totalRequired,
                stringResource(ChallengeDifficulty.mathLabel(difficulty)),
            ),
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White.copy(alpha = 0.7f),
        )

        Spacer(modifier = Modifier.height(16.dp))

        val slideSpec = MaterialTheme.motionScheme.fastSpatialSpec<IntOffset>()
        val fadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        AnimatedContent(
            targetState = problem,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(fadeSpec) togetherWith fadeOut(fadeSpec)
                } else {
                    (slideInHorizontally(slideSpec) { it / 3 } + fadeIn(fadeSpec)) togetherWith
                        (slideOutHorizontally(slideSpec) { -it / 3 } + fadeOut(fadeSpec))
                }
            },
            label = "mathProblemSlide",
        ) { currentProblem ->
            Text(
                text = currentProblem.display,
                style = MaterialTheme.typography.mathProblem,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Answer readout
        Box(
            modifier = Modifier
                .graphicsLayer { translationX = wobble.value }
                .fillMaxWidth(0.62f)
                .background(readoutBg, MaterialTheme.shapes.medium)
                .border(1.5.dp, readoutBorder, MaterialTheme.shapes.medium)
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = userInput.ifEmpty { "—" },
                style = MaterialTheme.typography.displaySmall,
                color = when {
                    showError -> MaterialTheme.colorScheme.error
                    userInput.isEmpty() -> Color.White.copy(alpha = 0.28f)
                    else -> Color.White
                },
            )
        }

        Text(
            text = if (showError) stringResource(R.string.math_wrong) else " ",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 6.dp, bottom = 6.dp),
        )

        NumberPad(
            onDigit = { d ->
                if (userInput.length < 7) {
                    haptics.tick()
                    userInput += d
                    showError = false
                }
            },
            onBackspace = {
                if (userInput.isNotEmpty()) {
                    haptics.tick()
                    userInput = userInput.dropLast(1)
                }
            },
            onSubmit = submit,
            submitEnabled = userInput.isNotEmpty(),
        )
    }
}

@Composable
private fun NumberPad(
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onSubmit: () -> Unit,
    submitEnabled: Boolean,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf("123", "456", "789").forEach { rowKeys ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowKeys.forEach { key ->
                    KeypadButton(
                        modifier = Modifier.weight(1f),
                        onClick = { onDigit(key) },
                    ) {
                        Text(key.toString(), style = MaterialTheme.typography.headlineSmall)
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            KeypadButton(modifier = Modifier.weight(1f), onClick = onBackspace) {
                Icon(
                    Icons.AutoMirrored.Filled.Backspace,
                    contentDescription = stringResource(R.string.action_delete),
                )
            }
            KeypadButton(modifier = Modifier.weight(1f), onClick = { onDigit('0') }) {
                Text("0", style = MaterialTheme.typography.headlineSmall)
            }
            KeypadButton(
                modifier = Modifier.weight(1f),
                onClick = onSubmit,
                enabled = submitEnabled,
                primary = true,
            ) {
                Icon(Icons.Default.Check, contentDescription = stringResource(R.string.math_check))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun KeypadButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    enabled: Boolean = true,
    primary: Boolean = false,
    content: @Composable () -> Unit,
) {
    val reduced = rememberReducedMotion()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (pressed) 10.dp else 22.dp,
        animationSpec = if (reduced) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "keyCorner",
    )
    val colors = if (primary) {
        ButtonDefaults.buttonColors()
    } else {
        ButtonDefaults.buttonColors(
            containerColor = Color.White.copy(alpha = 0.1f),
            contentColor = Color.White,
            disabledContainerColor = Color.White.copy(alpha = 0.04f),
            disabledContentColor = Color.White.copy(alpha = 0.3f),
        )
    }
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = colors,
        shape = RoundedCornerShape(corner),
        interactionSource = interaction,
        contentPadding = ButtonDefaults.TextButtonContentPadding,
        modifier = modifier.height(56.dp),
    ) {
        content()
    }
}

@Preview(name = "Math keypad", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun MathChallengePreview() {
    BrutusTheme(darkTheme = true) {
        MathChallenge(totalRequired = 3, onComplete = {})
    }
}

/** Spring of the "wrong answer" wobble: low damping so it visibly swings a few times. */
internal const val WRONG_ANSWER_DAMPING = 0.25f

/** Initial sideways velocity (px/s) of the wobble. */
internal const val WRONG_ANSWER_KICK = 2400f
