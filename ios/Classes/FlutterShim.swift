// The handful of Flutter types the handlers were written against. Keeping
// the names and shapes means every handler file from flutter_contacts
// compiles as-is once its `import Flutter` line is gone. ContactsKit.swift
// turns whatever a handler hands to its FlutterResult into a reply for Dart.

import Foundation

/// One call. `method` is the bit after the domain, e.g. "get" or "showPicker".
final class FlutterMethodCall {
    let method: String
    let arguments: Any?

    init(methodName: String, arguments: Any?) {
        method = methodName
        self.arguments = arguments
    }
}

/// What a handler calls, once, with its answer (or a FlutterError).
typealias FlutterResult = (Any?) -> Void

/// An error reply.
final class FlutterError: Error {
    let code: String
    let message: String?
    let details: Any?

    init(code: String, message: String?, details: Any?) {
        self.code = code
        self.message = message
        self.details = details
    }
}

/// Handlers answer with this when they don't know the method.
let FlutterMethodNotImplemented = NSObject()

/// Sends one event, or an error, to whoever is listening to a stream.
typealias FlutterEventSink = (Any?) -> Void

/// One of these per stream; it hears when Dart starts and stops listening.
protocol FlutterStreamHandler {
    func onListen(withArguments arguments: Any?, eventSink events: @escaping FlutterEventSink) -> FlutterError?
    func onCancel(withArguments arguments: Any?) -> FlutterError?
}
