package app.untitledlauncher.system

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.provider.ContactsContract

/** The flashlight, turned on and off from search ("lampe", "flashlight"). */
object Torch {
    /** The back camera's flash, if the phone has one. */
    private fun camera(cm: CameraManager): String? = runCatching {
        cm.cameraIdList.firstOrNull { id ->
            val c = cm.getCameraCharacteristics(id)
            c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true && c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        }
    }.getOrNull()

    /** On if it was off, off if it was on: whether it's now on; null when there's no flash to use. */
    fun toggle(context: Context): Boolean? {
        val cm = context.getSystemService(CameraManager::class.java) ?: return null
        val id = camera(cm) ?: return null.also { Launch.cantOpen(context) }
        val next = !isOn(cm, id)
        return runCatching { cm.setTorchMode(id, next); next }.getOrElse { Launch.cantOpen(context); null }
    }

    /**
     * Whether it's on now, whoever turned it on (the quick settings, another app): Android tells
     * it as soon as it's listened to. On a thread of its own, the caller waiting for the answer,
     * a moment at most. Nothing is left listening.
     */
    private fun isOn(cm: CameraManager, id: String): Boolean {
        val told = java.util.concurrent.CompletableFuture<Boolean>()
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) { if (cameraId == id) told.complete(enabled) }
            override fun onTorchModeUnavailable(cameraId: String) { if (cameraId == id) told.complete(false) }
        }
        val thread = android.os.HandlerThread("torch").apply { start() }
        return try {
            cm.registerTorchCallback(callback, android.os.Handler(thread.looper))
            told.get(400, java.util.concurrent.TimeUnit.MILLISECONDS)
        } catch (_: Exception) {
            false
        } finally {
            runCatching { cm.unregisterTorchCallback(callback) }
            thread.quitSafely()
        }
    }
}

/** A contact's phone number by name, for "appeler Léa": only when contacts may be read. */
object Contacts {
    fun allowed(context: Context) = context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun number(context: Context, name: String): String? {
        if (!allowed(context)) return null
        val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI.buildUpon().appendPath(name).build()
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                null, null,
                "${ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY} DESC",
            )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull()
    }
}
