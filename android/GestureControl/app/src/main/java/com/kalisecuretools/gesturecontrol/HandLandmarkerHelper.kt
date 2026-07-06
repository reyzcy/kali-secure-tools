package com.kalisecuretools.gesturecontrol

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult

/**
 * Wraps MediaPipe's HandLandmarker in LIVE_STREAM mode for a CameraX ImageAnalysis pipeline.
 * Model asset path must point at an already-downloaded `hand_landmarker.task` file
 * (see [ModelDownloader]) since the model is not bundled in the APK.
 */
class HandLandmarkerHelper(
    private val context: Context,
    private val modelAbsolutePath: String,
    private val listener: LandmarkerListener,
) {
    private var handLandmarker: HandLandmarker? = null

    init {
        setup()
    }

    private fun setup() {
        val baseOptions = BaseOptions.builder()
            .setDelegate(Delegate.CPU)
            .setModelAssetPath(modelAbsolutePath)
            .build()

        val options = HandLandmarker.HandLandmarkerOptions.builder()
            .setBaseOptions(baseOptions)
            .setMinHandDetectionConfidence(DEFAULT_CONFIDENCE)
            .setMinTrackingConfidence(DEFAULT_CONFIDENCE)
            .setMinHandPresenceConfidence(DEFAULT_CONFIDENCE)
            .setNumHands(MAX_HANDS)
            .setRunningMode(RunningMode.LIVE_STREAM)
            .setResultListener(::onResult)
            .setErrorListener(::onError)
            .build()

        handLandmarker = HandLandmarker.createFromOptions(context, options)
    }

    fun detectLiveStream(imageProxy: ImageProxy, isFrontCamera: Boolean) {
        val frameTime = SystemClock.uptimeMillis()

        val bitmapBuffer = Bitmap.createBitmap(
            imageProxy.width, imageProxy.height, Bitmap.Config.ARGB_8888
        )
        imageProxy.use { bitmapBuffer.copyPixelsFromBuffer(it.planes[0].buffer) }

        val matrix = Matrix().apply {
            postRotate(imageProxy.imageInfo.rotationDegrees.toFloat())
            if (isFrontCamera) {
                postScale(-1f, 1f, imageProxy.width.toFloat(), imageProxy.height.toFloat())
            }
        }
        val rotated = Bitmap.createBitmap(
            bitmapBuffer, 0, 0, bitmapBuffer.width, bitmapBuffer.height, matrix, true
        )

        val mpImage: MPImage = BitmapImageBuilder(rotated).build()
        handLandmarker?.detectAsync(mpImage, frameTime)
    }

    fun close() {
        handLandmarker?.close()
        handLandmarker = null
    }

    private fun onResult(result: HandLandmarkerResult, input: MPImage) {
        listener.onResults(result)
    }

    private fun onError(error: RuntimeException) {
        listener.onError(error.message ?: "Unknown HandLandmarker error")
    }

    interface LandmarkerListener {
        fun onResults(result: HandLandmarkerResult)
        fun onError(message: String)
    }

    companion object {
        private const val DEFAULT_CONFIDENCE = 0.5f
        private const val MAX_HANDS = 2
    }
}
