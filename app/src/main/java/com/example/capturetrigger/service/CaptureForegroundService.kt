package com.example.capturetrigger.service

import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.IBinder
import com.example.capturetrigger.capture.CaptureOrchestrator
import com.example.capturetrigger.usb.UsbTriggerManager
import com.example.capturetrigger.util.NotificationUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class CaptureForegroundService : Service() {

    private lateinit var orchestrator: CaptureOrchestrator
    private lateinit var usbTriggerManager: UsbTriggerManager

    private val serviceJob = Job()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)

    override fun onCreate() {
        super.onCreate()
        NotificationUtils.createNotificationChannel(this)
        orchestrator = CaptureOrchestrator(applicationContext)

        startForeground(
            NotificationUtils.NOTIFICATION_ID,
            NotificationUtils.buildServiceNotification(this, "Service attivo")
        )

        usbTriggerManager = UsbTriggerManager(applicationContext, object : UsbTriggerManager.Listener {
            override fun onTriggerReceived() {
                updateNotification("TRIGGER ricevuto")
                serviceScope.launch {
                    orchestrator.onTriggerReceived()
                }
            }

            override fun onUsbStatusChanged(status: String) {
                updateNotification(status)
            }
        })

        usbTriggerManager.start()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ServiceActions.ACTION_START -> {
                serviceScope.launch {
                    orchestrator.ensureStarted()
                }
                updateNotification("Avvio service")
                usbTriggerManager.rescanAndConnect()
            }

            ServiceActions.ACTION_TRIGGER_CAPTURE -> {
                updateNotification("Trigger manuale")
                serviceScope.launch {
                    orchestrator.onTriggerReceived()
                }
            }

            ServiceActions.ACTION_USB_RESCAN -> {
                updateNotification("Scansione USB...")
                usbTriggerManager.rescanAndConnect()
            }

            ServiceActions.ACTION_STOP -> {
                stopSelf()
            }
        }

        return START_STICKY
    }

    override fun onDestroy() {
        usbTriggerManager.stop()
        orchestrator.release()
        serviceJob.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun updateNotification(text: String) {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(
            NotificationUtils.NOTIFICATION_ID,
            NotificationUtils.buildServiceNotification(this, text)
        )
    }
}