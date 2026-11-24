package com.humayra.goddess.ui

import android.view.SurfaceView
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.humayra.goddess.avatar.FilamentAvatarController

@Composable
fun FilamentAvatarBox(ctrl: FilamentAvatarController, modifier: Modifier = Modifier, onTap: () -> Unit = {}, onHold: () -> Unit = {}) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, ctrl) {
        val obs = LifecycleEventObserver { _, ev ->
            if (ev == Lifecycle.Event.ON_RESUME) ctrl.resume() else if (ev == Lifecycle.Event.ON_PAUSE) ctrl.pause()
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs); ctrl.detach() }
    }
    AndroidView(modifier = modifier, factory = { ctx -> SurfaceView(ctx).apply { ctrl.attach(this, onTap, onHold) } })
}
