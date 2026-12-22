package co.quis.flutter_contacts.common

import android.content.Context
import android.os.Looper
import android.util.Log
import com.kluivert.contactskit.shim.MethodCall
import com.kluivert.contactskit.shim.MethodChannel
import java.util.concurrent.ExecutorService

abstract class BaseHandler(
    protected val context: Context,
    protected val executor: ExecutorService,
) : Handler {
    protected val mainHandler = android.os.Handler(Looper.getMainLooper())

    /** Error code for a [SecurityException]; blocked-number handlers report `security_error`. */
    protected open val securityErrorCode = "flutter_contacts_error"

    override fun handle(
        call: MethodCall,
        result: MethodChannel.Result,
    ) {
        executor.execute {
            runCatching { handleImpl(call, result) }
                .onFailure { error ->
                    Log.w("FlutterContacts", "Failed to handle ${call.method}", error)
                    mainHandler.post {
                        result.error(
                            if (error is SecurityException) securityErrorCode else "flutter_contacts_error",
                            "Failed to handle ${call.method}: ${error.message ?: error.javaClass.simpleName}",
                            null,
                        )
                    }
                }
        }
    }

    /**
     * Implement this method to handle the actual method call logic. Results should be sent with
     * [postResult], which delivers them on the main thread.
     */
    protected abstract fun handleImpl(
        call: MethodCall,
        result: MethodChannel.Result,
    )

    protected fun postResult(
        result: MethodChannel.Result,
        value: Any?,
    ) {
        // Called here and not posted: the result turns [value] into JSON, which for a large
        // address book must not run on the main thread, and then posts the answer to it itself.
        result.success(value)
    }

    protected fun postError(
        result: MethodChannel.Result,
        message: String,
        code: String = "flutter_contacts_error",
        details: Any? = null,
    ) {
        mainHandler.post { result.error(code, message, details) }
    }
}
