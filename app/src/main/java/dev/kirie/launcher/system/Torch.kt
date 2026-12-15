package dev.kirie.launcher.system

import android.content.Context
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast

/**
 * Switches the phone's torch from the home screen. Needs no permission: [CameraManager.setTorchMode]
 * is open to any app. The torch's state is followed with a callback, so a gesture turns it off again
 * even when it was switched on from quick settings.
 */
object Torch {
    private const val TAG = "KirieTorch"

    @Volatile private var on = false
    private var cameraId: String? = null
    private var manager: CameraManager? = null

    private val callback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(id: String, enabled: Boolean) {
            if (id == cameraId) on = enabled
        }
    }

    /** Looks up the flash camera and starts following its state. Safe to call more than once. */
    private fun ensure(context: Context): CameraManager? {
        manager?.let { return it }
        val cm = context.applicationContext.getSystemService(CameraManager::class.java) ?: return null
        cameraId = try {
            cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (e: Exception) {
            Log.w(TAG, "Can't list cameras", e)
            null
        }
        cm.registerTorchCallback(callback, Handler(Looper.getMainLooper()))
        manager = cm
        return cm
    }

    /** Starts following the torch early, so the first toggle already knows whether it is on. */
    fun prepare(context: Context) {
        ensure(context)
    }

    fun toggle(context: Context) {
        val cm = ensure(context)
        val id = cameraId
        if (cm == null || id == null) {
            Toast.makeText(context, "This phone has no torch", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            cm.setTorchMode(id, !on)
        } catch (e: CameraAccessException) {
            Log.w(TAG, "Can't switch the torch", e)
            Toast.makeText(context, "Torch is busy: the camera is in use", Toast.LENGTH_SHORT).show()
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Can't switch the torch", e)
        }
    }
}
