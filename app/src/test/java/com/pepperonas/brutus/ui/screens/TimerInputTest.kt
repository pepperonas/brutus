package com.pepperonas.brutus.ui.screens

import org.junit.Test
import kotlin.test.assertEquals

/**
 * The timer's hour/minute/second fields accept typed digits. Whatever the keyboard delivers
 * (a paste, a third digit, a stray character) must end as a value the timer can start with.
 */
class TimerInputTest {

    @Test
    fun `a single digit is taken as typed`() {
        assertEquals(TimerUnitInput("7", 7), parseTimerUnit("7", max = 59))
    }

    @Test
    fun `two digits form the value`() {
        assertEquals(TimerUnitInput("45", 45), parseTimerUnit("45", max = 59))
    }

    @Test
    fun `an empty field counts as zero but stays empty while typing`() {
        assertEquals(TimerUnitInput("", 0), parseTimerUnit("", max = 59))
    }

    @Test
    fun `non-digits are dropped`() {
        assertEquals(TimerUnitInput("12", 12), parseTimerUnit("1-2,", max = 59))
        assertEquals(TimerUnitInput("", 0), parseTimerUnit(" .", max = 59))
    }

    @Test
    fun `a third digit keeps the last two, like an overwrite`() {
        // Field shows "05", the cursor sits at the end and the user types 3: "053" → "53".
        assertEquals(TimerUnitInput("53", 53), parseTimerUnit("053", max = 59))
    }

    @Test
    fun `values above the unit maximum are clamped`() {
        assertEquals(TimerUnitInput("59", 59), parseTimerUnit("75", max = 59))
        assertEquals(TimerUnitInput("23", 23), parseTimerUnit("99", max = 23))
    }

    @Test
    fun `a long paste keeps the last two digits`() {
        assertEquals(TimerUnitInput("34", 34), parseTimerUnit("1234", max = 59))
    }
}
