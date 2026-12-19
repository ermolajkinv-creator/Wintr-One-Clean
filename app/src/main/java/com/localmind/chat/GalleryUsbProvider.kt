package com.localmind.chat

import android.app.Activity
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.ParcelFileDescriptor

/** Only Android's authorized adb shell may supply a stream to a visible, armed import. */
class GalleryUsbProvider : ContentProvider() {
    override fun onCreate(): Boolean {
        val app = context?.applicationContext as? Application ?: return false
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            private var started = 0
            override fun onActivityStarted(activity: Activity) {
                if (activity is MainActivity && ++started == 1) GalleryUsbReceive.setVisible(true)
            }
            override fun onActivityStopped(activity: Activity) {
                if (activity is MainActivity && --started == 0) GalleryUsbReceive.setVisible(false)
            }
            override fun onActivityCreated(activity: Activity, state: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
        return true
    }

    private fun checkShell() {
        // Process.SHELL_UID is public starting with API 29; LocalMind also supports 26–28.
        if (Binder.getCallingUid() != 2000) throw SecurityException("Только авторизованный ADB")
    }
    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        checkShell()
        return when (method) {
            "session" -> GalleryUsbReceive.describe()
            "offer" -> GalleryUsbReceive.offer(arg, extras?.getString("file"), extras?.getLong("bytes") ?: 0L)
            else -> throw UnsupportedOperationException()
        }
    }
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        checkShell()
        return GalleryUsbReceive.open(uri, mode)
    }
    override fun query(uri: Uri, projection: Array<String>?, selection: String?,
                       selectionArgs: Array<String>?, sortOrder: String?): Cursor? = throw UnsupportedOperationException()
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException()
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?): Int =
        throw UnsupportedOperationException()
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?): Int = throw UnsupportedOperationException()
}
