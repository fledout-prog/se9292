package com.example.capturetrigger.uvc

import android.content.Context
import android.os.Environment
import android.util.Log
import android.view.Surface
import com.jiangdg.ausbc.CameraClient
import com.jiangdg.ausbc.callback.ICameraStateCallBack
import com.jiangdg.ausbc.camera.bean.CameraRequest
import com.jiangdg.ausbc.MultiCameraClient
import com.jiangdg.ausbc.callback.ICaptureCallBack
import java.io.File

class UvcCameraManager(private val context: Context) {
    private var mCameraClient: CameraClient? = null
    private val TAG = "UVC_LOG"

    fun openCamera(surface: Surface) {
        mCameraClient?.closeCamera()

        val request = CameraRequest.Builder()
            .setPreviewWidth(640)  // Prova risoluzione bassa per test
            .setPreviewHeight(480)
            .setRenderMode(CameraRequest.RenderMode.NORMAL)
            .setAspectRatioShow(true)
            .create()

        mCameraClient = CameraClient.newBuilder(context)
            .setCameraRequest(request)
            .setCameraStateCallback(object : ICameraStateCallBack {
                override fun onCameraState(self: MultiCameraClient.ICamera, code: ICameraStateCallBack.State, msg: String?) {
                    // CORREZIONE QUI: Aggiunto l'handling esaustivo degli stati
                    when (code) {
                        ICameraStateCallBack.State.OPENED -> {
                            Log.d(TAG, "!!! CAMERA APERTA !!!")
                            mCameraClient?.getCameraStrategy()?.startPreview(request, surface)
                        }
                        ICameraStateCallBack.State.ERROR -> {
                            Log.e(TAG, "ERRORE CAMERA: $msg")
                        }
                        ICameraStateCallBack.State.CLOSED -> {
                            Log.d(TAG, "CAMERA CHIUSA")
                        }
                        else -> {
                            // Gestisce eventuali altri stati (come START_PREVIEW, ecc.)
                            Log.d(TAG, "Altro stato: $code")
                        }
                    }
                }
            }).build()

        // Avvio apertura
        try {
            mCameraClient?.openCamera(null)
        } catch (e: Exception) {
            Log.e(TAG, "Eccezione durante openCamera: ${e.message}")
        }
    }

    fun capturePhoto() {
        val storageDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
        val file = File(storageDir, "FOTO_${System.currentTimeMillis()}.jpg")

        mCameraClient?.captureImage(object : ICaptureCallBack {
            override fun onBegin() { Log.d(TAG, "Inizio scatto...") }
            override fun onError(error: String?) { Log.e(TAG, "Errore scatto: $error") }
            override fun onComplete(path: String?) { Log.d(TAG, "FOTO SALVATA IN: $path") }
        }, file.absolutePath)
    }

    fun closeCamera() {
        mCameraClient?.closeCamera()
        mCameraClient = null
    }
}