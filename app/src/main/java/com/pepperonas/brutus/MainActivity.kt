package com.pepperonas.brutus

import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pepperonas.brutus.ui.screens.HomeRequest
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import com.pepperonas.brutus.timer.TimerController
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.pepperonas.brutus.scheduler.Rescheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.pepperonas.brutus.ui.screens.HomeScreen
import com.pepperonas.brutus.ui.theme.BrutusTheme
import com.pepperonas.brutus.ui.theme.rememberUserDarkTheme
import com.pepperonas.brutus.viewmodel.AlarmViewModel

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: AlarmViewModel

    /** A shortcut or the quick-settings tile asked for something; HomeScreen clears it once done. */
    private var request by mutableStateOf<HomeRequest?>(null)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* granted or not, we proceed */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Every sound this app plays uses the alarm stream; the volume keys should reach it.
        volumeControlStream = android.media.AudioManager.STREAM_ALARM

        viewModel = ViewModelProvider(this)[AlarmViewModel::class.java]

        requestPermissions()
        if (savedInstanceState == null) request = HomeRequest.from(intent)

        setContent {
            val darkTheme = rememberUserDarkTheme()
            // Keep status & navigation bar icon contrast synced to the in-app theme choice
            // (not only the system dark-mode setting).
            DisposableEffect(darkTheme) {
                val barStyle = if (darkTheme) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
                onDispose {}
            }
            BrutusTheme(darkTheme = darkTheme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    HomeScreen(viewModel = viewModel, request = request, onRequestHandled = { request = null })
                }
            }
        }
    }

    /**
     * Force stop, a revoked-and-restored exact-alarm permission or a backup restore leave alarms
     * "on" in the list that AlarmManager no longer knows. Re-registering on every return to the
     * app is cheap and idempotent (fixed request codes, FLAG_UPDATE_CURRENT).
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        HomeRequest.from(intent)?.let { request = it }
    }

    /** A ringing timer stops on a volume key, as on a kitchen timer; otherwise the key sets volume. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            if (TimerController.snapshot(this).phase == TimerController.Phase.FINISHED) {
                TimerController.cancel(applicationContext)
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch(Dispatchers.IO) { Rescheduler.rescheduleAll(applicationContext) }
    }

    private fun requestPermissions() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
