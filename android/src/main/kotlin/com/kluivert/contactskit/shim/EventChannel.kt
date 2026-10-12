package com.kluivert.contactskit.shim

/** What the change listener needs: a sink to push into, and the start/stop callbacks. */
class EventChannel {
    interface EventSink {
        fun success(event: Any?)

        fun error(errorCode: String, errorMessage: String?, errorDetails: Any?)

        fun endOfStream()
    }

    interface StreamHandler {
        fun onListen(arguments: Any?, events: EventSink?)

        fun onCancel(arguments: Any?)
    }
}
