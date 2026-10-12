// The iOS entry points Dart looks up over FFI.
//
// Every reply and stream event goes back through a single dispatcher slot the
// framework knows about, always on the main thread and never from inside the
// Dart call that started it. That is what keeps a hot restart from calling a
// pointer that no longer exists.

import Foundation
import UIKit

private func dnLog(_ msg: String) { print("[ContactsKit] \(msg)") }

// MARK: - Dispatcher slot

// Lives on the heap so its address never changes. The framework holds a
// pointer to it and zeroes it the moment a hot restart starts.
private let _dispatcherSlot: UnsafeMutablePointer<Int64> = {
    let p = UnsafeMutablePointer<Int64>.allocate(capacity: 1)
    p.pointee = 0
    return p
}()
private var _slotRegistered = false

private typealias Dispatch = @convention(c) (Int64, Int32, UnsafePointer<CChar>) -> Void

/// Hands `(token, type, payload)` to Dart on the next main-loop turn. The
/// slot is read fresh each time, so after a hot restart the event is simply
/// dropped rather than sent to a dead pointer.
func contactsKitFireToDart(token: Int64, type: Int32, payload: String) {
    DispatchQueue.main.async {
        let addr = _dispatcherSlot.pointee
        guard addr != 0 else { return }
        payload.withCString { cStr in
            unsafeBitCast(addr, to: Dispatch.self)(token, type, cStr)
        }
    }
}

@_cdecl("ContactsKitSetDispatcher")
public func ContactsKitSetDispatcher(_ callbackPtr: Int64) {
    if _slotRegistered {
        ContactsKitPlugin.shared.resetAll()
    }
    _dispatcherSlot.pointee = callbackPtr
    if !_slotRegistered {
        _slotRegistered = true
        typealias RegFn = @convention(c) (UnsafeMutablePointer<Int64>) -> Void
        if let sym = dlsym(UnsafeMutableRawPointer(bitPattern: -2), "DNRegisterAsyncDispatcherSlot") {
            unsafeBitCast(sym, to: RegFn.self)(_dispatcherSlot)
        } else {
            dnLog("DNRegisterAsyncDispatcherSlot not found; hot restart safety off")
        }
    }
}

// MARK: - Reply

/// Turns a handler's answer into JSON and sends it under the caller's token.
enum Reply {
    static func send(token: Int64, value: Any?) {
        if let error = value as? FlutterError {
            let payload: [String: Any] = [
                "code": error.code,
                "message": error.message ?? NSNull(),
                "details": error.details ?? NSNull(),
            ]
            contactsKitFireToDart(token: token, type: 1, payload: encode(payload))
        } else if let object = value as? NSObject, object === FlutterMethodNotImplemented {
            contactsKitFireToDart(token: token, type: 1,
                                  payload: encode(["code": "notImplemented", "message": NSNull(), "details": NSNull()]))
        } else {
            contactsKitFireToDart(token: token, type: 0, payload: encode(value))
        }
    }

    static func encode(_ value: Any?) -> String {
        guard let value = value else { return "null" }
        if let data = try? JSONSerialization.data(withJSONObject: value, options: [.fragmentsAllowed]),
           let text = String(data: data, encoding: .utf8) {
            return text
        }
        return "null"
    }

    static func decode(_ json: String?) -> Any? {
        guard let json = json, !json.isEmpty, json != "null",
              let data = json.data(using: .utf8)
        else { return nil }
        return try? JSONSerialization.jsonObject(with: data, options: [.fragmentsAllowed])
    }
}

// MARK: - Plugin (port of FlutterContactsPlugin.swift + ListenerPlugin.swift)

final class ContactsKitPlugin {
    static let shared = ContactsKitPlugin()

    private lazy var handlers: [String: HandlerProtocol] = [
        "crud": CrudHandler(),
        "accounts": AccountsHandler(),
        "groups": GroupsHandler(),
        "permissions": PermissionsHandler(),
        "native": NativeHandler(),
    ]

    private let simpleListener = ListenerHandler(isDetailed: false)
    private let detailedListener = ListenerHandler(isDetailed: true)
    private var simpleToken: Int64 = 0
    private var detailedToken: Int64 = 0

    /// A new Dart session has started; nobody is listening to the old tokens.
    func resetAll() {
        if simpleToken != 0 { cancel(token: simpleToken) }
        if detailedToken != 0 { cancel(token: detailedToken) }
    }

    /// Sends "domain.method" to its handler on a background queue, exactly as
    /// the original plugin does. 2 means the domain is unknown.
    func invoke(token: Int64, method: String, arguments: Any?) -> Int32 {
        let parts = method.split(separator: ".", maxSplits: 1)
        guard parts.count == 2, let handler = handlers[String(parts[0])] else { return 2 }
        let call = FlutterMethodCall(methodName: String(parts[1]), arguments: arguments)
        DispatchQueue.global(qos: .userInitiated).async {
            handler.handle(call) { value in Reply.send(token: token, value: value) }
        }
        return 0
    }

    func listen(token: Int64, channel: String, arguments: Any?) -> Int32 {
        let handler: ListenerHandler
        switch channel {
        case "flutter_contacts/simple_listener":
            if simpleToken != 0 { cancel(token: simpleToken) }
            simpleToken = token
            handler = simpleListener
        case "flutter_contacts/detailed_listener":
            if detailedToken != 0 { cancel(token: detailedToken) }
            detailedToken = token
            handler = detailedListener
        default:
            return 2
        }
        if let error = handler.onListen(withArguments: arguments, eventSink: { value in
            Reply.send(token: token, value: value)
        }) {
            Reply.send(token: token, value: error)
        }
        return 0
    }

    func cancel(token: Int64) -> Int32 {
        if token == simpleToken {
            simpleToken = 0
            _ = simpleListener.onCancel(withArguments: nil)
        } else if token == detailedToken {
            detailedToken = 0
            _ = detailedListener.onCancel(withArguments: nil)
        }
        return 0
    }
}

// Straight from FlutterContactsPlugin.swift: a handler, and a router over a map of them.
protocol HandlerProtocol {
    func handle(_ call: FlutterMethodCall, result: @escaping FlutterResult)
}

typealias MethodHandler = (FlutterMethodCall, @escaping FlutterResult) -> Void

class MethodRouter: HandlerProtocol {
    private let handlers: [String: MethodHandler]

    init(_ handlers: [String: MethodHandler]) {
        self.handlers = handlers
    }

    func handle(_ call: FlutterMethodCall, result: @escaping FlutterResult) {
        handlers[call.method]?(call, result) ?? result(FlutterMethodNotImplemented)
    }
}

// MARK: - C entry points

@_cdecl("ContactsKitInvoke")
public func ContactsKitInvoke(_ token: Int64, _ method: UnsafePointer<CChar>, _ args: UnsafePointer<CChar>?) -> Int32 {
    let name = String(cString: method)
    let arguments = args.map { Reply.decode(String(cString: $0)) } ?? nil
    return ContactsKitPlugin.shared.invoke(token: token, method: name, arguments: arguments)
}

@_cdecl("ContactsKitListen")
public func ContactsKitListen(_ token: Int64, _ channel: UnsafePointer<CChar>, _ args: UnsafePointer<CChar>?) -> Int32 {
    let name = String(cString: channel)
    let arguments = args.map { Reply.decode(String(cString: $0)) } ?? nil
    return ContactsKitPlugin.shared.listen(token: token, channel: name, arguments: arguments)
}

@_cdecl("ContactsKitCancel")
public func ContactsKitCancel(_ token: Int64) -> Int32 {
    ContactsKitPlugin.shared.cancel(token: token)
}
