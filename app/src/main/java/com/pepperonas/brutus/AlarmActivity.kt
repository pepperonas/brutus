package com.pepperonas.brutus

import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import com.pepperonas.brutus.data.AlarmDatabase
import com.pepperonas.brutus.scheduler.AlarmScheduler
import com.pepperonas.brutus.service.AlarmService
import com.pepperonas.brutus.ui.alarm.AlarmScreen
import com.pepperonas.brutus.ui.theme.BrutusTheme
import com.pepperonas.brutus.util.ChallengeDifficulty
import com.pepperonas.brutus.util.ChallengeFlags
import com.pepperonas.brutus.util.GlobalQrStore
import com.pepperonas.brutus.util.HardcoreAudioGuard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmActivity : ComponentActivity() {

    private var alarmId: Long = -1
    private var hardcoreActive: Boolean = false
    private var audioGuard: HardcoreAudioGuard? = null

    /** Bumped per alarm shown, so a takeover starts its challenge chain from scratch. */
    private var session = 0

    /** Set once the user dismissed or snoozed — then leaving is not "the alarm lost the screen". */
    private var leaving = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Back does nothing while it rings: the challenge must be solved. A callback, not an
        // onBackPressed override — with predictive back (Android 13+) that override is skipped
        // and Back would simply close the alarm screen.
        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = Unit
        })

        setupLockScreen()
        showAlarm(intent)
    }

    /**
     * A second alarm that fires while this one is on screen arrives here (the activity is
     * singleInstance). Without this the screen kept showing the first alarm's challenges, and
     * Snooze snoozed the wrong alarm while the new one's challenge was skipped entirely.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        audioGuard?.detach()
        audioGuard = null
        hardcoreActive = false
        showAlarm(intent)
    }

    private fun showAlarm(intent: Intent) {
        val sessionKey = ++session
        alarmId = intent.getLongExtra("alarm_id", -1)
        val isFollowup = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_FOLLOWUP, false)
        val followupSeq = intent.getIntExtra(AlarmScheduler.EXTRA_FOLLOWUP_SEQ, 0)

        val db = AlarmDatabase.getInstance(applicationContext)
        val dao = db.alarmDao()

        CoroutineScope(Dispatchers.IO).launch {
            val alarm = dao.getById(alarmId)
            val flags = alarm?.challengeFlags ?: ChallengeFlags.MATH
            val qrData = GlobalQrStore.get(applicationContext)
            val mathCount = alarm?.mathProblemCount ?: 3
            val shakeCount = alarm?.shakeCount ?: 30
            val snoozeEnabled = (alarm?.snoozeDuration ?: 5) > 0
            val hardcoreMode = alarm?.hardcoreMode == true
            val ultraHardcoreMode = alarm?.ultraHardcoreMode == true
            val mathDifficulty = alarm?.mathDifficulty ?: ChallengeDifficulty.MATH_HARD
            val shakeSensitivity = alarm?.shakeSensitivity ?: ChallengeDifficulty.SHAKE_NORMAL
            hardcoreActive = alarm?.hardcoreEffective == true

            runOnUiThread {
                if (sessionKey != session) return@runOnUiThread // superseded by a newer alarm
                if (hardcoreActive) {
                    audioGuard = HardcoreAudioGuard(applicationContext).also { it.attach() }
                }
                setContent {
                    BrutusTheme(darkTheme = true) {
                        Surface(modifier = Modifier.fillMaxSize()) {
                          key(sessionKey) {
                            AlarmScreen(
                                challengeFlags = flags,
                                qrCodeData = qrData,
                                mathProblemCount = mathCount,
                                shakeCount = shakeCount,
                                snoozeEnabled = snoozeEnabled,
                                hardcoreMode = hardcoreMode,
                                ultraHardcoreMode = ultraHardcoreMode,
                                isFollowup = isFollowup,
                                followupSeq = followupSeq,
                                mathDifficulty = mathDifficulty,
                                shakeSensitivity = shakeSensitivity,
                                onDismiss = { stopAlarm() },
                                onSnooze = { snoozeAlarm() }
                            )
                          }
                        }
                    }
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (hardcoreActive && (event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ||
                event.keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
                event.keyCode == KeyEvent.KEYCODE_VOLUME_MUTE)) {
            audioGuard?.clampToMax()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    @Suppress("DEPRECATION")
    private fun setupLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(KeyguardManager::class.java)
            km.requestDismissKeyguard(this, null)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    /**
     * On an unlocked phone the alarm notification is a pinned heads-up that covers the clock. While
     * this screen is in front the service swaps it for a quiet one, and back when the screen leaves.
     */
    override fun onResume() {
        super.onResume()
        tellService(AlarmService.ACTION_SCREEN_SHOWN)
    }

    override fun onPause() {
        if (!leaving && !isFinishing) tellService(AlarmService.ACTION_SCREEN_HIDDEN)
        super.onPause()
    }

    private fun tellService(action: String) {
        try {
            startService(Intent(this, AlarmService::class.java).setAction(action))
        } catch (e: IllegalStateException) {
            // The service is not running (the alarm already ended) — nothing to swap.
        }
    }

    private fun stopAlarm() {
        leaving = true
        val intent = Intent(this, AlarmService::class.java).apply {
            action = AlarmService.ACTION_STOP
        }
        startService(intent)
        finishAndRemoveTask()
    }

    private fun snoozeAlarm() {
        leaving = true
        val intent = Intent(this, AlarmService::class.java).apply {
            action = AlarmService.ACTION_SNOOZE
            putExtra("alarm_id", alarmId)
        }
        startService(intent)
        finishAndRemoveTask()
    }

    override fun onDestroy() {
        audioGuard?.detach()
        audioGuard = null
        super.onDestroy()
    }
}
