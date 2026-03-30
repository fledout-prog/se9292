package com.example.capturetrigger

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.view.SurfaceView
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import com.example.capturetrigger.uvc.UvcCameraManager

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var surfaceView: SurfaceView
    private lateinit var uvcCameraManager: UvcCameraManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNeededPermissions()
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvStatus)
        surfaceView = findViewById(R.id.surfacePreview)

        uvcCameraManager = UvcCameraManager(
            context = this,
            surfaceView = surfaceView,
            listener = object : UvcCameraManager.Listener {
                override fun onStatusChanged(status: String) {
                    runOnUiThread {
                        tvStatus.text = status
                    }
                }
            }
        )

        uvcCameraManager.start()

        findViewById<Button>(R.id.btnOpenUvc).setOnClickListener {
            uvcCameraManager.requestPreview()
        }

        findViewById<Button>(R.id.btnCloseUvc).setOnClickListener {
            uvcCameraManager.closePreviewOnly()
        }
    }

    override fun onDestroy() {
        uvcCameraManager.stop()
        super.onDestroy()
    }

    private fun requestNeededPermissions() {
        val permissions = mutableListOf(Manifest.permission.CAMERA)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        ActivityCompat.requestPermissions(this, permissions.toTypedArray(), 1001)
    }
}