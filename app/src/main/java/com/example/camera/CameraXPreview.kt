package com.example.camera

import android.view.ViewGroup
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Lifecycle-safe live rear camera preview backed by CameraX.
 * Uses TextureView (COMPATIBLE mode) so Compose circular scope overlays ALWAYS composite
 * cleanly over the camera stream without SurfaceView black-hole artifacts.
 * Supports smooth hardware optical/digital zoom via [zoomRatio].
 */
@Composable
fun CameraXPreview(
    modifier: Modifier = Modifier,
    zoomRatio: Float = 1f,
    onCameraReady: () -> Unit = {},
    onCameraError: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
    }

    LaunchedEffect(boundCamera, zoomRatio) {
        val cam = boundCamera ?: return@LaunchedEffect
        try {
            val state = cam.cameraInfo.zoomState.value
            val minZ = state?.minZoomRatio ?: 1f
            val maxZ = state?.maxZoomRatio ?: 4f
            cam.cameraControl.setZoomRatio(zoomRatio.coerceIn(minZ, maxZ))
        } catch (_: Throwable) {
            // Safely ignore zoom failures on devices without zoom control
        }
    }

    DisposableEffect(lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var providerRef: ProcessCameraProvider? = null
        val executor = ContextCompat.getMainExecutor(context)
        providerFuture.addListener({
            try {
                val cameraProvider = providerFuture.get()
                providerRef = cameraProvider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val selector = CameraSelector.DEFAULT_BACK_CAMERA
                if (cameraProvider.hasCamera(selector)) {
                    cameraProvider.unbindAll()
                    boundCamera = cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview)
                    onCameraReady()
                } else {
                    onCameraError("Rear camera not available on this device")
                }
            } catch (e: Exception) {
                onCameraError(e.message ?: "Camera unavailable")
            }
        }, executor)

        onDispose {
            boundCamera = null
            try {
                providerRef?.unbindAll()
            } catch (_: Throwable) {
                // Safe cleanup
            }
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}
