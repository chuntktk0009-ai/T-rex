package com.example.renderer3d

import android.view.TextureView
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.DinoAnimationState

@Composable
fun Dino3DCanvas(
    baseAnimation: DinoAnimationState,
    oneShotTrigger: Pair<DinoAnimationState, Long>?,
    onDinoTapped: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isInPreview = LocalInspectionMode.current
    var renderer by remember { mutableStateOf<DinoGlbRenderer?>(null) }

    LaunchedEffect(baseAnimation, renderer) {
        renderer?.setBaseAnimationState(baseAnimation)
    }

    LaunchedEffect(oneShotTrigger, renderer) {
        if (oneShotTrigger != null) {
            renderer?.playOneShot(oneShotTrigger.first)
        }
    }

    DisposableEffect(lifecycleOwner, renderer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> renderer?.start()
                Lifecycle.Event.ON_PAUSE -> renderer?.stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            renderer?.release()
            renderer = null
        }
    }

    Box(
        modifier = modifier
            .semantics { contentDescription = "Nhân vật khủng long 3D Dino tương tác" }
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onDinoTapped() })
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { _, dragAmount ->
                    renderer?.addYawDelta(dragAmount * 0.45f)
                }
            }
    ) {
        if (!isInPreview) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    TextureView(ctx).apply {
                        isOpaque = false
                        val glbRenderer = DinoGlbRenderer(context.applicationContext, isOverlayMode = false)
                        if (glbRenderer.attachTo(this)) {
                            glbRenderer.setBaseAnimationState(baseAnimation)
                            glbRenderer.start()
                            renderer = glbRenderer
                        } else {
                            glbRenderer.release()
                        }
                    }
                }
            )
        }
    }
}
