package com.pepperonas.brutus.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/**
 * A shape between two theme shapes: corner by corner, [fraction] 0 = [from], 1 = [to]. Lets a
 * component change form (M3 Expressive shape morph) while both ends stay on the theme's scale.
 */
class MorphShape(
    private val from: CornerBasedShape,
    private val to: CornerBasedShape,
    private val fraction: () -> Float,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val t = fraction().coerceIn(0f, 1f)
        fun mix(a: Float, b: Float) = a + (b - a) * t
        return RoundedCornerShape(
            topStart = mix(from.topStart.toPx(size, density), to.topStart.toPx(size, density)),
            topEnd = mix(from.topEnd.toPx(size, density), to.topEnd.toPx(size, density)),
            bottomEnd = mix(from.bottomEnd.toPx(size, density), to.bottomEnd.toPx(size, density)),
            bottomStart = mix(from.bottomStart.toPx(size, density), to.bottomStart.toPx(size, density)),
        ).createOutline(size, layoutDirection, density)
    }
}

/**
 * An alarm card's form follows its state: off = the plain large card, on = rounder, softer —
 * the switch is not the only thing that tells. Springs from the motion scheme; with reduced
 * motion the form changes at once.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun rememberEnabledCardShape(enabled: Boolean): Shape {
    val reduced = rememberReducedMotion()
    val progress = animateFloatAsState(
        targetValue = if (enabled) 1f else 0f,
        animationSpec = if (reduced) androidx.compose.animation.core.snap()
        else MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "cardMorph",
    )
    val from = MaterialTheme.shapes.large
    val to = MaterialTheme.shapes.extraLarge
    return androidx.compose.runtime.remember(from, to, progress) {
        MorphShape(from, to) { progress.value }
    }
}
