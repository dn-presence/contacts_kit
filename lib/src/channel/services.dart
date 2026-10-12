/// The three things the ported files took from `package:flutter/services.dart`:
/// [MethodChannel], [EventChannel] and [PlatformException]. Same names, same
/// call shapes, but underneath it is FFI rather than a platform channel.
///
/// Every `api/*.dart` file imports this instead of Flutter. Nothing else in
/// them changed.
library;

import 'dart:async';

import 'ffi_channel.dart';

/// Thrown when the native side reports an error.
class PlatformException implements Exception {
  const PlatformException({required this.code, this.message, this.details});

  final String code;
  final String? message;
  final dynamic details;

  @override
  String toString() => 'PlatformException($code, $message, $details)';
}

/// Thrown when the native library is not loaded on this platform.
class MissingPluginException implements Exception {
  const MissingPluginException([this.message]);

  final String? message;

  @override
  String toString() => 'MissingPluginException($message)';
}

/// A call that answers once. [name] is kept so the ported code reads the
/// same; every call lands on the same native dispatcher regardless.
class MethodChannel {
  const MethodChannel(this.name);

  final String name;

  Future<T?> invokeMethod<T>(String method, [dynamic arguments]) async {
    final result = await FfiChannel.invoke(
      method,
      arguments as Map<String, dynamic>?,
    );
    return result as T?;
  }
}

/// A native stream: starts when someone listens, stops when the last
/// listener leaves. Same contract as Flutter's.
class EventChannel {
  const EventChannel(this.name);

  final String name;

  Stream<dynamic> receiveBroadcastStream([dynamic arguments]) =>
      FfiChannel.listen(name, arguments as Map<String, dynamic>?);
}
