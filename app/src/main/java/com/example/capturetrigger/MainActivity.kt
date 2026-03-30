package com.example.capturetrigger

import android.os.Bundle
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import com.example.capturetrigger.uvc.UvcCameraManager

class MainActivity : AppCompatActivity() {
    private lateinit var uvcManager: UvcCameraManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        uvcManager = UvcCameraManager(this)
        val sView = findViewById<SurfaceView>(R.id.surfaceView)
        val btn = findViewById<Button>(R.id.btnCapture)

        sView.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) {
                // Aspettiamo un attimo che il sistema carichi i driver nativi
                sView.postDelayed({ uvcManager.openCamera(holder.surface) }, 500)
            }
            override fun surfaceChanged(holder: SurfaceHolder, f: Int, w: Int, h: Int) {}
            override fun surfaceDestroyed(holder: SurfaceHolder) { uvcManager.closeCamera() }
        })

        btn.setOnClickListener { uvcManager.capturePhoto() }
    }
}