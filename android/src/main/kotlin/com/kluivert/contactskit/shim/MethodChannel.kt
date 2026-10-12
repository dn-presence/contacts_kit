package com.kluivert.contactskit.shim

/** The handlers only ever touch [Result], so that is all there is here. */
class MethodChannel {
    interface Result {
        fun success(result: Any?)

        fun error(errorCode: String, errorMessage: String?, errorDetails: Any?)

        fun notImplemented()
    }
}
