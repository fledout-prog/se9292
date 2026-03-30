package com.example.capturetrigger.uvc

import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.util.Log
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.jiangdg.usb.USBMonitor
import com.jiangdg.uvc.UVCCamera

class UvcCameraManager(
    private val context: Context,
    private val surfaceView: SurfaceView,
    private val listener: Listener
) {

    interface Listener {
        fun onStatusChanged(status: String)
    }

    companion object {
        private const val TAG = "UvcCameraManager"
    }

    private var usbMonitor: USBMonitor? = null
    private var currentDevice: UsbDevice? = null
    private var uvcCamera: UVCCamera? = null

    private var previewSurface: Surface? = null
    private var surfaceReady = false
    private var previewRequested = false
    private var previewRunning = false
    private var registered = false

    init {
        surfaceView.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) {
                previewSurface = holder.surface
                surfaceReady = holder.surface?.isValid == true
                notifyStatus("Surface pronta")
                tryStartPreview()
            }

            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                previewSurface = holder.surface
                surfaceReady = holder.surface?.isValid == true
                notifyStatus("Surface changed ${width}x${height}")
                tryStartPreview()
            }

            override fun surfaceDestroyed(holder: SurfaceHolder) {
                notifyStatus("Surface distrutta")
                surfaceReady = false
                stopPreview()
                previewSurface = null
            }
        })

        val s = surfaceView.holder.surface
        if (s != null && s.isValid) {
            previewSurface = s
            surfaceReady = true
        }

        usbMonitor = USBMonitor(context, object : USBMonitor.OnDeviceConnectListener {
            override fun onAttach(device: UsbDevice?) {
                if (device == null) return
                notifyStatus("USB attach: ${describeDevice(device)}")
            }

            override fun onDetach(device: UsbDevice?) {
                notifyStatus("USB detach")
                if (device != null && currentDevice?.deviceId == device.deviceId) {
                    stopPreview()
                    closeCamera()
                    currentDevice = null
                }
            }

            override fun onConnect(
                device: UsbDevice?,
                ctrlBlock: USBMonitor.UsbControlBlock?,
                createNew: Boolean
            ) {
                if (device == null || ctrlBlock == null) return

                try {
                    currentDevice = device
                    notifyStatus("Permesso OK, apro camera...")
                    openCamera(ctrlBlock)
                    tryStartPreview()
                } catch (t: Throwable) {
                    Log.e(TAG, "openCamera failed", t)
                    notifyStatus("Errore apertura camera: ${t.message}")
                    closeCamera()
                }
            }

            override fun onDisconnect(device: UsbDevice?, ctrlBlock: USBMonitor.UsbControlBlock?) {
                notifyStatus("Camera disconnessa")
                stopPreview()
                closeCamera()
            }

            override fun onCancel(device: UsbDevice?) {
                notifyStatus("Permesso USB negato/annullato")
            }
        })
    }

    fun start() {
        if (!registered) {
            usbMonitor?.register()
            registered = true
            notifyStatus("USBMonitor registrato")
        }
        logUsbDevices()
    }

    fun stop() {
        previewRequested = false
        stopPreview()
        closeCamera()

        if (registered) {
            usbMonitor?.unregister()
            registered = false
            notifyStatus("USBMonitor rimosso")
        }
    }

    fun requestPreview() {
        previewRequested = true
        notifyStatus("Richiesta preview...")

        if (uvcCamera != null) {
            tryStartPreview()
            return
        }

        requestPermissionForFirstCamera()
    }

    fun closePreviewOnly() {
        previewRequested = false
        stopPreview()
        notifyStatus("Preview fermata")
    }

    private fun requestPermissionForFirstCamera() {
        val monitor = usbMonitor ?: return
        val devices = monitor.deviceList

        if (devices.isEmpty()) {
            notifyStatus("Nessun device USB trovato")
            return
        }

        val cam = devices.firstOrNull { isLikelyCamera(it) }
        if (cam == null) {
            notifyStatus("Nessuna camera UVC trovata")
            return
        }

        currentDevice = cam
        notifyStatus("Richiedo permesso a ${describeDevice(cam)}")
        monitor.requestPermission(cam)
    }

    private fun openCamera(ctrlBlock: USBMonitor.UsbControlBlock) {
        closeCamera()

        val camera = UVCCamera()
        camera.open(ctrlBlock)

        var ok = false
        val tries = listOf(
            Triple(640, 480, UVCCamera.DEFAULT_PREVIEW_MODE),
            Triple(640, 480, UVCCamera.FRAME_FORMAT_MJPEG),
            Triple(1280, 720, UVCCamera.DEFAULT_PREVIEW_MODE),
            Triple(1280, 720, UVCCamera.FRAME_FORMAT_MJPEG)
        )

        var lastError: Throwable? = null

        for ((w, h, fmt) in tries) {
            try {
                camera.setPreviewSize(w, h, 1, 30, fmt, 1.0f)
                notifyStatus("Preview config OK: ${w}x${h}, fmt=$fmt")
                ok = true
                break
            } catch (t: Throwable) {
                lastError = t
                Log.w(TAG, "setPreviewSize failed: ${w}x${h}, fmt=$fmt", t)
            }
        }

        if (!ok) {
            throw RuntimeException("setPreviewSize fallita: ${lastError?.message}")
        }

        uvcCamera = camera
        previewRunning = false
        notifyStatus("Camera aperta")
    }

    private fun tryStartPreview() {
        val camera = uvcCamera
        val surface = previewSurface

        if (!previewRequested) {
            notifyStatus("Preview non richiesta")
            return
        }

        if (camera == null) {
            notifyStatus("Camera nulla")
            return
        }

        if (!surfaceReady) {
            notifyStatus("Surface non pronta")
            return
        }

        if (surface == null || !surface.isValid) {
            notifyStatus("Surface non valida")
            return
        }

        if (previewRunning) {
            notifyStatus("Preview già attiva")
            return
        }

        try {
            notifyStatus("Avvio preview...")
            camera.setPreviewDisplay(surface)
            try {
                camera.updateCameraParams()
            } catch (_: Throwable) {
            }
            camera.startPreview()
            previewRunning = true
            notifyStatus("PREVIEW AVVIATA")
        } catch (t: Throwable) {
            Log.e(TAG, "startPreview failed", t)
            previewRunning = false
            notifyStatus("Errore preview: ${t.message}")
        }
    }

    private fun stopPreview() {
        if (!previewRunning) return
        try {
            uvcCamera?.stopPreview()
        } catch (_: Throwable) {
        }
        previewRunning = false
    }

    private fun closeCamera() {
        try {
            uvcCamera?.stopPreview()
        } catch (_: Throwable) {
        }

        try {
            uvcCamera?.destroy()
        } catch (_: Throwable) {
        }

        uvcCamera = null
        previewRunning = false
    }

    private fun logUsbDevices() {
        val devices = usbMonitor?.deviceList ?: emptyList()
        if (devices.isEmpty()) {
            notifyStatus("Nessun device USB trovato")
            return
        }

        val msg = buildString {
            append("USB trovati:\n")
            devices.forEach { append(describeDevice(it)).append('\n') }
        }.trim()

        notifyStatus(msg)
    }

    private fun isLikelyCamera(device: UsbDevice): Boolean {
        if (device.deviceClass == UsbConstants.USB_CLASS_VIDEO) return true

        for (i in 0 until device.interfaceCount) {
            val intf = device.getInterface(i)
            if (intf.interfaceClass == UsbConstants.USB_CLASS_VIDEO) return true
        }

        return false
    }

    private fun describeDevice(device: UsbDevice): String {
        val classes = mutableListOf<Int>()
        for (i in 0 until device.interfaceCount) {
            classes.add(device.getInterface(i).interfaceClass)
        }
        return "VID=${device.vendorId} PID=${device.productId} class=${device.deviceClass} interfaces=$classes"
    }

    private fun notifyStatus(msg: String) {
        listener.onStatusChanged(msg)
        Log.d(TAG, msg)
    }
}