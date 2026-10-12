package com.kluivert.contactskit.shim

import android.app.Activity
import com.kluivert.contactskit.shim.PluginRegistry

/**
 * The slice of Flutter's activity binding the handlers use (a copy in this
 * package: the engine's own classes exist at runtime and must not be shadowed). contacts_kit
 * implements it in [com.kluivert.contactskit.ContactsKitActivityBinding]:
 * the activity is the host's, and the results come from the proxy activity.
 */
interface ActivityPluginBinding {
    /** The app's activity, or null when none is in the foreground. */
    val activity: Activity?

    fun addActivityResultListener(listener: PluginRegistry.ActivityResultListener)

    fun removeActivityResultListener(listener: PluginRegistry.ActivityResultListener)

    fun addRequestPermissionsResultListener(listener: PluginRegistry.RequestPermissionsResultListener)

    fun removeRequestPermissionsResultListener(listener: PluginRegistry.RequestPermissionsResultListener)
}
