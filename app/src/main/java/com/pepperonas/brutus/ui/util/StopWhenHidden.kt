package com.pepperonas.brutus.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Calls [onStop] when this part of the UI leaves the screen (tab switch, sheet closed) and when the
 * app goes to the background. For sound previews: a tone nobody can see must not keep playing.
 */
@Composable
fun StopWhenHidden(onStop: () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val stop by rememberUpdatedState(onStop)
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) stop()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            stop()
        }
    }
}
