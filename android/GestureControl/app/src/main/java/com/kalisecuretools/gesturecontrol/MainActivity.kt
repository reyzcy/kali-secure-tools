package com.kalisecuretools.gesturecontrol

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import com.kalisecuretools.gesturecontrol.databinding.ActivityMainBinding
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity(), HandLandmarkerHelper.LandmarkerListener {

    private lateinit var binding: ActivityMainBinding
    private lateinit var cameraExecutor: ExecutorService

    private var handLandmarkerHelper: HandLandmarkerHelper? = null
    private var gestureController: GestureController? = null
    private val isFrontCamera = true

    private val requestCameraPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startPipeline() else showPermissionDenied()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        cameraExecutor = Executors.newSingleThreadExecutor()

        binding.panZoomView.setImageBitmap(SampleContent.generateBitmap())
        binding.retryButton.setOnClickListener {
            binding.retryButton.visibility = android.view.View.GONE
            requestCameraIfNeeded()
        }

        gestureController = GestureController(
            onPan = { dx, dy -> binding.panZoomView.panBy(dx, dy) },
            onZoom = { factor -> binding.panZoomView.zoomBy(factor) },
        )

        requestCameraIfNeeded()
    }

    private fun requestCameraIfNeeded() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED
        ) {
            startPipeline()
        } else {
            binding.statusText.setText(R.string.status_requesting_permission)
            requestCameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    private fun showPermissionDenied() {
        binding.statusText.setText(R.string.status_permission_denied)
        binding.retryButton.visibility = android.view.View.VISIBLE
    }

    private fun startPipeline() {
        binding.statusText.setText(R.string.status_downloading_model)
        lifecycleScope.launch {
            try {
                val modelFile = ModelDownloader.ensureModelDownloaded(this@MainActivity)
                handLandmarkerHelper = HandLandmarkerHelper(
                    context = this@MainActivity,
                    modelAbsolutePath = modelFile.absolutePath,
                    listener = this@MainActivity,
                )
                binding.statusText.setText(R.string.status_ready)
                startCamera()
            } catch (t: Throwable) {
                binding.statusText.setText(R.string.status_download_failed)
                binding.retryButton.visibility = android.view.View.VISIBLE
            }
        }
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()

            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(binding.cameraPreview.surfaceProvider)
            }

            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .build()
                .also {
                    it.setAnalyzer(cameraExecutor) { imageProxy ->
                        handLandmarkerHelper?.detectLiveStream(imageProxy, isFrontCamera)
                    }
                }

            val cameraSelector = if (isFrontCamera) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
                CameraSelector.DEFAULT_BACK_CAMERA
            }

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(this, cameraSelector, preview, analysis)
            } catch (e: Exception) {
                binding.statusText.text = getString(R.string.status_camera_error, e.message)
            }
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onResults(result: HandLandmarkerResult) {
        val hands = result.landmarks().map { hand -> hand.map { NormalizedPoint(it.x(), it.y()) } }
        runOnUiThread { gestureController?.process(hands) }
    }

    override fun onError(message: String) {
        runOnUiThread { binding.statusText.text = message }
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
        handLandmarkerHelper?.close()
    }
}
