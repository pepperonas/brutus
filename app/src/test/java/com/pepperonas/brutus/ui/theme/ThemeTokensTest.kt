package com.pepperonas.brutus.ui.theme

import org.junit.Test
import java.io.File
import kotlin.test.assertTrue

/**
 * Sizes and corners come from the theme, never from a screen. Before the M3 Expressive pass
 * 25 `fontSize = N.sp` and 22 `RoundedCornerShape(N.dp)` were scattered over the screens, so
 * the scale in Type.kt/Shape.kt described an app that did not exist.
 *
 * Computed corners (press morphs, pills from a measured height) stay allowed: they are motion,
 * not a second shape scale.
 */
class ThemeTokensTest {

    private val sources = File("src/main/java").walkTopDown()
        .filter { it.extension == "kt" && "/ui/theme/" !in it.invariantSeparatorsPath }
        .toList()

    private fun offenders(pattern: Regex): List<String> = sources.flatMap { file ->
        file.readLines().mapIndexedNotNull { i, line ->
            val code = line.substringBefore("//")
            if (pattern.containsMatchIn(code)) "${file.name}:${i + 1}: ${line.trim()}" else null
        }
    }

    @Test
    fun `the scan actually sees the screens`() {
        assertTrue(sources.size > 30, "found only ${sources.size} files — wrong working directory?")
        assertTrue(sources.any { it.name == "TimerScreen.kt" })
    }

    @Test
    fun `no screen sets a literal font size`() {
        val bad = offenders(Regex("""fontSize\s*=\s*\d"""))
        assertTrue(bad.isEmpty(), "use a typography role or a named numeral in Type.kt:\n" + bad.joinToString("\n"))
    }

    @Test
    fun `no screen builds a literal corner shape`() {
        val bad = offenders(Regex("""RoundedCornerShape\(\s*(size\s*=\s*)?\d+(\.\d+)?\.dp\s*\)"""))
        assertTrue(bad.isEmpty(), "use MaterialTheme.shapes or CircleShape:\n" + bad.joinToString("\n"))
    }

    @Test
    fun `every switch shows its state with a check, not only with colour`() {
        val bad = offenders(Regex("""(?<![A-Za-z])Switch\("""))
        assertTrue(bad.isEmpty(), "use BrutusSwitch:\n" + bad.joinToString("\n"))
    }
}
