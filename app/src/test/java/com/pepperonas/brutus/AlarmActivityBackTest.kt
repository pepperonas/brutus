package com.pepperonas.brutus

import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.pepperonas.brutus.data.AlarmDatabase
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import java.io.File
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Predictive back is on for the whole app (Android 13+). There an `onBackPressed()` override is
 * no longer called — the alarm screen blocked Back that way, so turning the flag on alone would
 * have let Back close a ringing alarm. It now blocks through a dispatcher callback.
 */
@RunWith(RobolectricTestRunner::class)
class AlarmActivityBackTest {

    @After
    fun tearDown() = AlarmDatabase.resetInstanceForTests()

    @Test
    fun `back does not leave a ringing alarm`() {
        // An alarm usually rings over the lock screen; the shadow also needs that for requestDismissKeyguard.
        val keyguard = ApplicationProvider.getApplicationContext<android.content.Context>()
            .getSystemService(android.app.KeyguardManager::class.java)
        org.robolectric.Shadows.shadowOf(keyguard).setKeyguardLocked(true)
        val intent = Intent(ApplicationProvider.getApplicationContext(), AlarmActivity::class.java)
            .putExtra("alarm_id", -1L)
        val activity = Robolectric.buildActivity(AlarmActivity::class.java, intent).setup().get()

        activity.onBackPressedDispatcher.onBackPressed()

        assertFalse(activity.isFinishing, "Back closed the alarm screen")
        assertTrue(activity.onBackPressedDispatcher.hasEnabledCallbacks())
    }

    @Test
    fun `predictive back is switched on in the manifest`() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertTrue("android:enableOnBackInvokedCallback=\"true\"" in manifest)
    }
}
