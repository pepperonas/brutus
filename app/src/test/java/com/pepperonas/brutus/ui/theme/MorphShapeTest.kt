package com.pepperonas.brutus.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** The alarm card's morph must start and end exactly on the theme shapes and pass smoothly between. */
@RunWith(RobolectricTestRunner::class)
class MorphShapeTest {

    private val from = RoundedCornerShape(24.dp)
    private val to = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp, bottomEnd = 8.dp, bottomStart = 32.dp)
    private val size = Size(400f, 200f)

    private fun corners(t: Float): List<Float> {
        val o = MorphShape(from, to) { t }.createOutline(size, LayoutDirection.Ltr, Density(1f))
        val r = assertIs<Outline.Rounded>(o).roundRect
        return listOf(r.topLeftCornerRadius.x, r.topRightCornerRadius.x, r.bottomRightCornerRadius.x, r.bottomLeftCornerRadius.x)
    }

    @Test
    fun `the ends are the theme shapes`() {
        assertEquals(listOf(24f, 24f, 24f, 24f), corners(0f))
        assertEquals(listOf(32f, 32f, 8f, 32f), corners(1f))
    }

    @Test
    fun `halfway is halfway, corner by corner`() {
        assertEquals(listOf(28f, 28f, 16f, 28f), corners(0.5f))
    }

    @Test
    fun `a spring overshoot never draws a corner past the ends`() {
        assertEquals(corners(1f), corners(1.2f))
        assertEquals(corners(0f), corners(-0.2f))
    }
}
