package com.pepperonas.brutus.viewmodel

import android.app.Application
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pepperonas.brutus.timer.TimerController
import com.pepperonas.brutus.util.AlarmSound
import com.pepperonas.brutus.util.SoundPreviewPlayer
import com.pepperonas.brutus.util.TimerSoundStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class TimerState { IDLE, RUNNING, PAUSED, FINISHED }

/**
 * The screen's view of the timer. The timer itself lives in [TimerController] (persisted, woken by
 * AlarmManager, rung by a service), so it keeps running when the app is left or killed; this
 * ViewModel mirrors it — including changes made from the notification — and runs the ticker that
 * repaints the countdown.
 *
 * [now] is injectable for unit tests; @JvmOverloads keeps the (Application)
 * constructor the AndroidViewModelFactory instantiates via reflection.
 */
class TimerViewModel @JvmOverloads constructor(
    application: Application,
    private val now: () -> Long = SystemClock::elapsedRealtime,
) : AndroidViewModel(application) {

    var hours by mutableIntStateOf(0)
    var minutes by mutableIntStateOf(5)
    var seconds by mutableIntStateOf(0)

    var state by mutableStateOf(TimerState.IDLE)
        private set
    var endAt by mutableLongStateOf(0L)      // elapsedRealtime end
        private set
    var remaining by mutableLongStateOf(0L)  // ms left (when paused / idle)
        private set
    var totalDurationMs by mutableLongStateOf(0L) // denominator for the progress ring (grows on +1 min)
        private set
    var tick by mutableLongStateOf(0L)
        private set

    var selectedSound by mutableStateOf(TimerSoundStore.get(application))
        private set

    val player = SoundPreviewPlayer(application)
    private var tickerJob: Job? = null

    init {
        mirror()
        // Pause/resume/cancel from the notification (or the timer ringing) while the screen is open.
        viewModelScope.launch { TimerController.changes(application).collect { mirror() } }
    }

    private fun mirror() {
        val s = TimerController.snapshot(getApplication())
        when (s.phase) {
            TimerController.Phase.RUNNING -> {
                endAt = s.endAt
                tick = now()
                if (totalDurationMs < s.remaining) totalDurationMs = s.remaining
                if (state != TimerState.RUNNING) {
                    state = TimerState.RUNNING
                    startTicker()
                }
            }
            TimerController.Phase.PAUSED -> {
                remaining = s.remaining
                if (totalDurationMs < s.remaining) totalDurationMs = s.remaining
                state = TimerState.PAUSED
                stopTicker()
            }
            TimerController.Phase.FINISHED -> {
                remaining = 0L
                state = TimerState.FINISHED
                stopTicker()
            }
            TimerController.Phase.IDLE -> if (state != TimerState.IDLE) {
                state = TimerState.IDLE
                remaining = 0L
                stopTicker()
            }
        }
    }

    val liveRemaining: Long
        get() = when (state) {
            TimerState.RUNNING -> (endAt - tick).coerceAtLeast(0L)
            else -> remaining
        }

    fun selectSound(sound: AlarmSound) {
        player.stop()
        selectedSound = sound
        TimerSoundStore.set(getApplication(), sound)
        player.audition(sound)
    }

    fun start() {
        player.stop()
        val totalMs = (hours * 3600L + minutes * 60L + seconds) * 1000L
        if (totalMs <= 0L) return
        tick = now()
        endAt = tick + totalMs
        remaining = totalMs
        totalDurationMs = totalMs
        state = TimerState.RUNNING
        TimerController.start(getApplication(), totalMs, tick)
        startTicker()
    }

    /** Adds [deltaMs] (default +1 min) to a running or paused timer and updates AlarmManager. */
    fun addTime(deltaMs: Long = 60_000L) {
        when (state) {
            TimerState.RUNNING -> {
                tick = now()
                val newRemaining = (endAt - tick).coerceAtLeast(0L) + deltaMs
                endAt = tick + newRemaining
                remaining = newRemaining
                totalDurationMs = maxOf(totalDurationMs + deltaMs, newRemaining)
                TimerController.start(getApplication(), newRemaining, tick)
            }
            TimerState.PAUSED -> {
                remaining += deltaMs
                totalDurationMs = maxOf(totalDurationMs + deltaMs, remaining)
                TimerController.paused(getApplication(), remaining, now())
            }
            else -> Unit
        }
    }

    fun pause() {
        remaining = (endAt - now()).coerceAtLeast(0L)
        state = TimerState.PAUSED
        stopTicker()
        TimerController.paused(getApplication(), remaining, now())
    }

    fun resume() {
        tick = now()
        endAt = tick + remaining
        state = TimerState.RUNNING
        TimerController.start(getApplication(), remaining, tick)
        startTicker()
    }

    // Snapshot of a mid-flight timer killed by cancel() — feeds the undo
    // snackbar. Stopping a FINISHED timer is not undoable (nothing left to
    // resume; resurrecting the alarm sound would be hostile).
    private var cancelSnapshot: Pair<Long, Boolean>? = null // remaining ms, wasRunning

    fun cancel() {
        cancelSnapshot = when (state) {
            TimerState.RUNNING ->
                (endAt - now()).coerceAtLeast(0L) to true
            TimerState.PAUSED -> remaining to false
            else -> null
        }
        player.stop()
        stopTicker()
        state = TimerState.IDLE
        remaining = 0L
        TimerController.cancel(getApplication())
    }

    /** True right after cancel() aborted a running/paused countdown. */
    val lastCancelUndoable: Boolean get() = cancelSnapshot != null

    /** Restores the countdown aborted by the last cancel(), resuming if it ran. */
    fun undoCancel() {
        val (rem, wasRunning) = cancelSnapshot ?: return
        cancelSnapshot = null
        if (rem <= 0L) return
        remaining = rem
        if (wasRunning) {
            resume()
        } else {
            state = TimerState.PAUSED
            TimerController.paused(getApplication(), rem, now())
        }
    }

    private fun startTicker() {
        stopTicker()
        tickerJob = viewModelScope.launch {
            while (state == TimerState.RUNNING) {
                tick = now()
                if (tick >= endAt) {
                    state = TimerState.FINISHED
                    remaining = 0L
                    // The ring service plays the tone (also when the app is closed); AlarmManager
                    // fires at the same instant — fired() is idempotent, whoever comes first rings.
                    TimerController.fired(getApplication())
                    break
                }
                delay(100L)
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    override fun onCleared() {
        player.stop()
        super.onCleared()
    }
}
