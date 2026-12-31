package com.pepperonas.brutus.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.pepperonas.brutus.ui.theme.BrutusTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v2.8.0 squeezed city, region, offset chip and date into the ~105 dp left of the big clock: the date
 * wrapped letter by letter and the UTC offset was cut off. Measures the real card at phone widths.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WorldClockCardLayoutTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    // The evening of the field report: New York same day, Tokyo already tomorrow.
    private val now = ZonedDateTime.of(2026, 12, 31, 18, 29, 0, 0, ZoneId.of("Europe/Berlin"))
    private val zones = listOf("America/New_York", "Europe/Berlin", "Asia/Tokyo", "America/Los_Angeles", "Asia/Kolkata")

    private fun assertEveryTextFits(fontScale: Float = 1f) {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                BrutusTheme(darkTheme = true) {
                    Column(Modifier.padding(16.dp), Arrangement.spacedBy(12.dp)) {
                        zones.forEach { ZoneCard(zoneId = it, localNow = now, onRemove = {}) }
                    }
                }
            }
        }
        rule.waitForIdle()
        // Set BRUTUS_CARD_EXPORT=<file.png> to look at the rendered cards.
        System.getenv("BRUTUS_CARD_EXPORT")?.let { path ->
            val view = rule.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            rule.runOnUiThread { view.draw(Canvas(bitmap)) }
            File("$path-${view.width}-$fontScale.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }

        val nodes = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).fetchSemanticsNodes()
        assertTrue(nodes.size >= zones.size * 5, "only ${nodes.size} texts found")
        nodes.forEach { node ->
            val text = node.config[SemanticsProperties.Text].joinToString()
            val results = mutableListOf<TextLayoutResult>()
            rule.runOnUiThread { node.config[SemanticsActions.GetTextLayoutResult].action!!(results) }
            val layout = results.single()
            assertEquals(1, layout.lineCount, "'$text' wraps")
            val needed = layout.multiParagraph.intrinsics.maxIntrinsicWidth
            assertTrue(needed <= layout.size.width + 1f, "'$text' is cut off: needs $needed px, has ${layout.size.width}")
        }
    }

    @Test
    @Config(qualifiers = "de-w385dp-h900dp-xhdpi")
    fun `every text of the card fits on one line in German`() = assertEveryTextFits()

    @Test
    @Config(qualifiers = "en-w360dp-h900dp-xhdpi")
    fun `every text of the card fits on one line on a narrow phone`() = assertEveryTextFits()

    @Test
    @Config(qualifiers = "de-w385dp-h1200dp-xhdpi")
    fun `every text of the card fits on one line with large type`() = assertEveryTextFits(fontScale = 1.3f)
}
