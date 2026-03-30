package com.example.capturetrigger.capture

import android.content.Context
import com.example.capturetrigger.camera.ExternalCameraController
import com.example.capturetrigger.camera.FakeCameraController
import com.example.capturetrigger.data.CounterRepository

class CaptureOrchestrator(
    private val context: Context
) {
    private val counterRepository = CounterRepository(context)
    private val cameraController: ExternalCameraController = FakeCameraController(context)

    @Volatile
    private var captureInProgress = false

    suspend fun ensureStarted() {
        cameraController.initialize(previewEnabled = false)
    }

    suspend fun onTriggerReceived() {
        if (captureInProgress) return

        captureInProgress = true
        try {
            if (!cameraController.isReady()) {
                cameraController.prepareCamera()
            }

            val jpegBytes = cameraController.captureStill()

            val nextCounter = counterRepository.getNextCounterValueForCommittedCapture()
            val identity = CaptureIdentityBuilder.build(nextCounter, System.currentTimeMillis())

            val watermarkedBytes = WatermarkRenderer.applyWatermark(
                jpegBytes,
                identity.watermarkText
            )

            PhotoSaver.saveToGallery(context, watermarkedBytes, identity.fileName)

            counterRepository.commitCounter(nextCounter)
        } finally {
            captureInProgress = false
        }
    }

    fun release() {
        cameraController.releaseCamera()
    }
}