package com.kluivert.contactskit

import android.app.Activity
import android.content.Intent
import com.kluivert.contactskit.shim.ActivityPluginBinding
import com.kluivert.contactskit.shim.PluginRegistry
import java.util.concurrent.CopyOnWriteArrayList

/**
 * What the ported handlers hold instead of Flutter's activity binding.
 *
 * `activity` is whatever the framework says is in front (via DNAppContext).
 * Results don't come from it, though: the DartNative embedding gives plugins
 * no activity-result or permission hooks, so [ContactsKitProxyActivity] shows
 * the dialogs and reports back here, and this object fans the answer out to
 * the listeners the handlers registered.
 */
object ContactsKitActivityBinding : ActivityPluginBinding {
    private val activityResultListeners = CopyOnWriteArrayList<PluginRegistry.ActivityResultListener>()
    private val permissionListeners = CopyOnWriteArrayList<PluginRegistry.RequestPermissionsResultListener>()

    // Looked up by name so this module builds without the framework on its classpath.
    private val appContextClass: Class<*>? by lazy {
        try { Class.forName("com.dartnative.DNAppContext") } catch (_: Throwable) { null }
    }

    override val activity: Activity?
        get() = try {
            appContextClass?.getMethod("activity")?.invoke(null) as? Activity
        } catch (_: Throwable) {
            null
        }

    override fun addActivityResultListener(listener: PluginRegistry.ActivityResultListener) {
        activityResultListeners.addIfAbsent(listener)
    }

    override fun removeActivityResultListener(listener: PluginRegistry.ActivityResultListener) {
        activityResultListeners.remove(listener)
    }

    override fun addRequestPermissionsResultListener(listener: PluginRegistry.RequestPermissionsResultListener) {
        permissionListeners.addIfAbsent(listener)
    }

    override fun removeRequestPermissionsResultListener(listener: PluginRegistry.RequestPermissionsResultListener) {
        permissionListeners.remove(listener)
    }

    fun dispatchActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        for (listener in activityResultListeners) {
            if (listener.onActivityResult(requestCode, resultCode, data)) return
        }
    }

    fun dispatchRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        for (listener in permissionListeners) {
            if (listener.onRequestPermissionsResult(requestCode, permissions, grantResults)) return
        }
    }
}
