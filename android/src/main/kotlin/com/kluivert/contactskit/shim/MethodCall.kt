package com.kluivert.contactskit.shim

/** One call from Dart. `method` is the part after the domain; `arguments` is the decoded JSON map. */
class MethodCall(val method: String, val arguments: Any?) {
    @Suppress("UNCHECKED_CAST")
    fun <T> argument(key: String): T? = (arguments as? Map<*, *>)?.get(key) as? T

    fun hasArgument(key: String): Boolean = (arguments as? Map<*, *>)?.containsKey(key) == true
}
