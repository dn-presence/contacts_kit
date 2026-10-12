package com.kluivert.contactskit

import android.util.Log
import io.flutter.embedding.engine.plugins.FlutterPlugin

/**
 * The entry point Android registers from the pubspec `pluginClass`. Its one
 * real job is `System.loadLibrary`, because that is what makes JNI_OnLoad run
 * and wire the C entry points to the bridge.
 */
class ContactsKitPlugin : FlutterPlugin {
    override fun onAttachedToEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        try {
            System.loadLibrary("contacts_kit")
        } catch (e: UnsatisfiedLinkError) {
            Log.e("ContactsKit", "Failed to load libcontacts_kit.so: ${e.message}")
        }
        ContactsKitBridge.attach(binding.applicationContext)
    }

    override fun onDetachedFromEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        ContactsKitBridge.detach()
    }
}
