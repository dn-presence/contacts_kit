package com.kluivert.contactskit.shim

import android.content.Intent

class PluginRegistry {
    fun interface ActivityResultListener {
        fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?): Boolean
    }

    fun interface RequestPermissionsResultListener {
        fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray): Boolean
    }
}
