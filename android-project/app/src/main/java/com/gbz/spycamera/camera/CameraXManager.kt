package com.gbz.spycamera.camera

import android.content.Context
import android.util.Size
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.gbz.spycamera.domain.CameraControls
import com.gbz.spycamera.domain.CameraLens
import com.gbz.spycamera.domain.VideoProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Manages the Android CameraX lifecycle, front/rear lens switching, torch, zoom,
 * tap-to-focus metering, exposure compensation, and YUV frame delivery for H.264 encoding.
 */
class CameraXManager(private val context: Context) {
    private var cameraProvider: ProcessCameraProvider? = null
    private var activeCamera: Camera? = null
    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    private val _controls = MutableStateFlow(CameraControls())
    val controls: StateFlow<CameraControls> = _controls.asStateFlow()

    fun bindCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        lens: CameraLens,
        profile: VideoProfile,
        onFrame: ((ImageProxy) -> Unit)? = null,
        onError: (String) -> Unit = {}
    ) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            runCatching {
                val provider = future.get()
                cameraProvider = provider
                provider.unbindAll()

                val selector = if (lens == CameraLens.FRONT) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                val resolutionSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(profile.width, profile.height),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
                        )
                    )
                    .build()

                val preview = Preview.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .build()
                    .also { it.surfaceProvider = previewView.surfaceProvider }

                val useCases = mutableListOf<androidx.camera.core.UseCase>(preview)

                if (onFrame != null) {
                    val analysis = ImageAnalysis.Builder()
                        .setResolutionSelector(resolutionSelector)
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                        .build()
                    analysis.setAnalyzer(analysisExecutor) { proxy ->
                        onFrame(proxy)
                    }
                    useCases.add(analysis)
                }

                val camera = provider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    *useCases.toTypedArray()
                )
                activeCamera = camera

                val zoomState = camera.cameraInfo.zoomState.value
                val exposureState = camera.cameraInfo.exposureState
                _controls.value = CameraControls(
                    lens = lens,
                    torchEnabled = false,
                    zoomRatio = zoomState?.zoomRatio ?: 1.0f,
                    maxZoomRatio = (zoomState?.maxZoomRatio ?: 4.0f).coerceAtMost(8.0f),
                    exposureIndex = exposureState.exposureCompensationIndex,
                    minExposure = exposureState.exposureCompensationRange.lower,
                    maxExposure = exposureState.exposureCompensationRange.upper,
                    hasFlash = camera.cameraInfo.hasFlashUnit()
                )
            }.onFailure { err ->
                onError(err.localizedMessage ?: "Failed to bind CameraX")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun setTorch(enabled: Boolean) {
        val cam = activeCamera ?: return
        if (cam.cameraInfo.hasFlashUnit()) {
            cam.cameraControl.enableTorch(enabled)
            _controls.value = _controls.value.copy(torchEnabled = enabled)
        }
    }

    fun setZoom(ratio: Float) {
        val cam = activeCamera ?: return
        val clamped = ratio.coerceIn(1.0f, _controls.value.maxZoomRatio)
        cam.cameraControl.setZoomRatio(clamped)
        _controls.value = _controls.value.copy(zoomRatio = clamped)
    }

    fun setExposure(index: Int) {
        val cam = activeCamera ?: return
        val state = cam.cameraInfo.exposureState
        if (state.isExposureCompensationSupported) {
            val clamped = index.coerceIn(
                state.exposureCompensationRange.lower,
                state.exposureCompensationRange.upper
            )
            cam.cameraControl.setExposureCompensationIndex(clamped)
            _controls.value = _controls.value.copy(exposureIndex = clamped)
        }
    }

    fun focusAt(previewView: PreviewView, x: Float, y: Float) {
        val cam = activeCamera ?: return
        val factory = previewView.meteringPointFactory
        val point = factory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
            .setAutoCancelDuration(3, TimeUnit.SECONDS)
            .build()
        cam.cameraControl.startFocusAndMetering(action)
    }

    fun unbind() {
        cameraProvider?.unbindAll()
        activeCamera = null
    }

    fun release() {
        unbind()
        analysisExecutor.shutdown()
    }
}
