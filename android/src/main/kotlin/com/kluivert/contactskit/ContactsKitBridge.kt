package com.kluivert.contactskit

import android.content.Context
import android.os.Handler
import android.os.Looper
import co.quis.flutter_contacts.accounts.AccountsHandler
import co.quis.flutter_contacts.blockednumbers.BlockedNumbersHandler
import co.quis.flutter_contacts.crud.CrudHandler
import co.quis.flutter_contacts.groups.GroupsHandler
import co.quis.flutter_contacts.listeners.ListenerHandler
import co.quis.flutter_contacts.native.NativeHandler
import co.quis.flutter_contacts.permissions.PermissionsHandler
import co.quis.flutter_contacts.profile.ProfileHandler
import co.quis.flutter_contacts.ringtones.RingtoneHandler
import co.quis.flutter_contacts.sim.SimHandler
import com.kluivert.contactskit.shim.EventChannel
import com.kluivert.contactskit.shim.MethodCall
import com.kluivert.contactskit.shim.MethodChannel
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors

/**
 * The Kotlin side. This is FlutterContactsPlugin.kt and ListenerPlugin.kt
 * folded into one object: contacts_kit.cpp calls in, the handlers do the
 * work, and [fireToDart] carries every answer back under its token.
 *
 * Answers always go out on the main thread, and only if the Dart session
 * that asked is still the one running (the generation stamp check). After a
 * hot restart the old answers are dropped instead of hitting a dead pointer.
 */
object ContactsKitBridge {
    const val TYPE_SUCCESS = 0
    const val TYPE_ERROR = 1

    private val main = Handler(Looper.getMainLooper())
    private val executor = Executors.newCachedThreadPool()
    private var handlers: Map<String, co.quis.flutter_contacts.common.Handler> = emptyMap()
    private var simpleListener: ListenerHandler? = null
    private var detailedListener: ListenerHandler? = null
    private var simpleToken = 0L
    private var detailedToken = 0L

    fun attach(context: Context) {
        val binding = ContactsKitActivityBinding
        // The handlers register their result listeners when they are handed
        // the binding, so every handler that shows a dialog gets it here.
        val permissions = PermissionsHandler(context, executor, binding)
        permissions.setActivityBinding(binding)
        val native = NativeHandler(context, executor, binding)
        native.setActivityBinding(binding)
        val ringtones = RingtoneHandler(context, executor)
        ringtones.setActivityBinding(binding)
        handlers = mapOf(
            "crud" to CrudHandler(context, executor),
            "accounts" to AccountsHandler(context, executor),
            "groups" to GroupsHandler(context, executor),
            "permissions" to permissions,
            "native" to native,
            "ringtones" to ringtones,
            "profile" to ProfileHandler(context, executor),
            "blockedNumbers" to BlockedNumbersHandler(context, executor),
            "sim" to SimHandler(context, executor),
        )
        simpleListener = ListenerHandler(context, executor, false)
        detailedListener = ListenerHandler(context, executor, true)
    }

    fun detach() {
        resetAll()
        handlers = emptyMap()
    }

    // The one pointer into Dart, and the session it belongs to.

    @Volatile private var dispatcherPtr: Long = 0L
    @Volatile private var dispatcherGen: Long = 0L
    private var hadSession = false

    @JvmStatic
    fun setDispatcher(ptr: Long) {
        if (hadSession) resetAll()
        hadSession = true
        dispatcherPtr = ptr
        dispatcherGen = nativeIsolateGen()
    }

    @JvmStatic external fun nativeIsolateGen(): Long
    @JvmStatic external fun nativeDeliver(ptr: Long, token: Long, type: Int, payload: ByteArray)

    fun fireToDart(token: Long, type: Int, payload: String) {
        main.post {
            if (dispatcherGen != nativeIsolateGen()) return@post
            val ptr = dispatcherPtr
            if (ptr == 0L) return@post
            nativeDeliver(ptr, token, type, payload.toByteArray(Charsets.UTF_8))
        }
    }

    private fun resetAll() {
        if (simpleToken != 0L) cancel(simpleToken)
        if (detailedToken != 0L) cancel(detailedToken)
    }

    // In from Dart

    /** 0 means the call was taken and the reply follows later; 2 means no such domain. */
    @JvmStatic
    fun invoke(token: Long, methodBytes: ByteArray, argsBytes: ByteArray): Int {
        val method = String(methodBytes, Charsets.UTF_8)
        val parts = method.split(".", limit = 2)
        if (parts.size != 2) return 2
        val handler = handlers[parts[0]] ?: return 2
        val arguments = decodeMap(String(argsBytes, Charsets.UTF_8))
        handler.handle(MethodCall(parts[1], arguments), ResultTo(token))
        return 0
    }

    @JvmStatic
    fun listen(token: Long, channelBytes: ByteArray, argsBytes: ByteArray): Int {
        val channel = String(channelBytes, Charsets.UTF_8)
        val handler: ListenerHandler
        when (channel) {
            "flutter_contacts/simple_listener" -> {
                if (simpleToken != 0L) cancel(simpleToken)
                simpleToken = token
                handler = simpleListener ?: return -1
            }
            "flutter_contacts/detailed_listener" -> {
                if (detailedToken != 0L) cancel(detailedToken)
                detailedToken = token
                handler = detailedListener ?: return -1
            }
            else -> return 2
        }
        handler.onListen(decodeMap(String(argsBytes, Charsets.UTF_8)), SinkTo(token))
        return 0
    }

    @JvmStatic
    fun cancel(token: Long): Int {
        when (token) {
            simpleToken -> { simpleToken = 0L; simpleListener?.onCancel(null) }
            detailedToken -> { detailedToken = 0L; detailedListener?.onCancel(null) }
        }
        return 0
    }

    private class ResultTo(private val token: Long) : MethodChannel.Result {
        override fun success(result: Any?) = fireToDart(token, TYPE_SUCCESS, encode(result))

        override fun error(errorCode: String, errorMessage: String?, errorDetails: Any?) =
            fireToDart(token, TYPE_ERROR, encodeError(errorCode, errorMessage, errorDetails))

        override fun notImplemented() = fireToDart(token, TYPE_ERROR, encodeError("notImplemented", null, null))
    }

    private class SinkTo(private val token: Long) : EventChannel.EventSink {
        override fun success(event: Any?) = fireToDart(token, TYPE_SUCCESS, encode(event))

        override fun error(errorCode: String, errorMessage: String?, errorDetails: Any?) =
            fireToDart(token, TYPE_ERROR, encodeError(errorCode, errorMessage, errorDetails))

        override fun endOfStream() {}
    }

    // JSON on the wire, both ways.

    fun encode(value: Any?): String = when (value) {
        null -> "null"
        is Map<*, *> -> JSONObject(value.mapKeys { it.key.toString() }).toString()
        is List<*> -> JSONArray(value).toString()
        is Boolean, is Number -> value.toString()
        is String -> JSONObject.quote(value)
        else -> JSONObject.quote(value.toString())
    }

    private fun encodeError(code: String, message: String?, details: Any?): String {
        val payload = JSONObject()
        payload.put("code", code)
        payload.put("message", message ?: JSONObject.NULL)
        payload.put("details", details ?: JSONObject.NULL)
        return payload.toString()
    }

    fun decodeMap(json: String?): Map<String, Any?>? {
        if (json.isNullOrEmpty() || json == "null") return null
        return try { toMap(JSONObject(json)) } catch (_: Exception) { null }
    }

    private fun toMap(obj: JSONObject): Map<String, Any?> {
        val map = LinkedHashMap<String, Any?>()
        for (key in obj.keys()) map[key] = fromJson(obj.get(key))
        return map
    }

    private fun fromJson(value: Any?): Any? = when (value) {
        null, JSONObject.NULL -> null
        is JSONObject -> toMap(value)
        is JSONArray -> (0 until value.length()).map { fromJson(value.get(it)) }
        else -> value
    }
}
