package com.kluivert.contactskit

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle

/**
 * A see-through activity that exists only to receive answers.
 *
 * Android delivers picker, editor and creator results, and the permission
 * decision, through Activity callbacks. The DartNative embedding doesn't pass
 * those on to plugins, so this activity starts the dialog, waits for the
 * callback, forwards it to [ContactsKitActivityBinding] and finishes.
 */
class ContactsKitProxyActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return
        val requestCode = intent.getIntExtra(EXTRA_REQUEST_CODE, 0)
        when (intent.getStringExtra(EXTRA_MODE)) {
            MODE_ACTIVITY -> {
                @Suppress("DEPRECATION")
                val target = intent.getParcelableExtra<Intent>(EXTRA_INTENT)
                if (target == null) {
                    finish()
                    return
                }
                try {
                    startActivityForResult(target, requestCode)
                } catch (_: Exception) {
                    ContactsKitActivityBinding.dispatchActivityResult(requestCode, RESULT_CANCELED, null)
                    finish()
                }
            }
            MODE_PERMISSIONS -> {
                val permissions = intent.getStringArrayExtra(EXTRA_PERMISSIONS)
                if (permissions == null || permissions.isEmpty() || Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
                    finish()
                    return
                }
                requestPermissions(permissions, requestCode)
            }
            else -> finish()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        ContactsKitActivityBinding.dispatchActivityResult(requestCode, resultCode, data)
        finish()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        ContactsKitActivityBinding.dispatchRequestPermissionsResult(requestCode, permissions, grantResults)
        finish()
    }

    companion object {
        private const val EXTRA_MODE = "mode"
        private const val EXTRA_INTENT = "intent"
        private const val EXTRA_PERMISSIONS = "permissions"
        private const val EXTRA_REQUEST_CODE = "requestCode"
        private const val MODE_ACTIVITY = "activity"
        private const val MODE_PERMISSIONS = "permissions"

        /** Starts [target]; its result ends up with the binding's listeners. */
        fun startForResult(context: Context, target: Intent, requestCode: Int) {
            context.startActivity(
                Intent(context, ContactsKitProxyActivity::class.java)
                    .putExtra(EXTRA_MODE, MODE_ACTIVITY)
                    .putExtra(EXTRA_INTENT, target)
                    .putExtra(EXTRA_REQUEST_CODE, requestCode)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }

        /** Shows the permission dialog; the answer ends up with the binding's listeners. */
        fun requestPermissions(context: Context, permissions: Array<String>, requestCode: Int) {
            context.startActivity(
                Intent(context, ContactsKitProxyActivity::class.java)
                    .putExtra(EXTRA_MODE, MODE_PERMISSIONS)
                    .putExtra(EXTRA_PERMISSIONS, permissions)
                    .putExtra(EXTRA_REQUEST_CODE, requestCode)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}
