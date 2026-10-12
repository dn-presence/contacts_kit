/// The transport under [MethodChannel] and [EventChannel]: JSON over FFI.
///
/// Arguments go out as one JSON string. Every reply and stream event comes
/// back as a JSON string plus a type (0 for success, 1 for an error) and is
/// matched to its caller by token. Native always answers on the main thread,
/// and never from inside the call itself.
library;

import 'dart:async';
import 'dart:convert';

import 'contacts_kit_ffi_bindings.dart';
import 'debug.dart';
import 'services.dart';

abstract final class FfiChannel {
  static Future<dynamic> invoke(
    String method,
    Map<String, dynamic>? arguments,
  ) {
    if (!ContactsKitFFIBindings.isLoaded) {
      return Future.error(
        const MissingPluginException(
          'contacts_kit native library is not loaded. Run `dn pub get` so '
          'the plugin registrant calls ContactsKitFFIBindings.loadSymbols().',
        ),
      );
    }
    final completer = Completer<dynamic>();
    late final int token;
    token = ContactsKitFFIBindings.registerHandler((type, payload) {
      ContactsKitFFIBindings.removeHandler(token);
      if (completer.isCompleted) return;
      contactsKitLog('$method -> type=$type $payload');
      try {
        if (type == ContactsKitEventType.error) {
          completer.completeError(_decodeError(payload));
        } else {
          completer.complete(_decode(payload));
        }
      } catch (e) {
        completer.completeError(_decodeFailure(method, e));
      }
    }, oneShot: true);
    final rc = ContactsKitFFIBindings.invoke(token, method, _encode(arguments));
    contactsKitLog('invoke $method rc=$rc');
    if (rc != 0) {
      ContactsKitFFIBindings.removeHandler(token);
      completer.completeError(_unavailable(rc, method));
    }
    return completer.future;
  }

  static Stream<dynamic> listen(
    String channel,
    Map<String, dynamic>? arguments,
  ) {
    late final StreamController<dynamic> controller;
    int? token;
    controller = StreamController<dynamic>.broadcast(
      onListen: () {
        final t = ContactsKitFFIBindings.registerHandler((type, payload) {
          if (controller.isClosed) return;
          contactsKitLog('$channel event type=$type $payload');
          try {
            if (type == ContactsKitEventType.error) {
              controller.addError(_decodeError(payload));
            } else {
              controller.add(_decode(payload));
            }
          } catch (e) {
            controller.addError(_decodeFailure(channel, e));
          }
        });
        token = t;
        final rc = ContactsKitFFIBindings.listen(
          t,
          channel,
          _encode(arguments),
        );
        if (rc != 0) {
          ContactsKitFFIBindings.removeHandler(t);
          token = null;
          controller.addError(_unavailable(rc, channel));
        }
      },
      onCancel: () {
        final t = token;
        token = null;
        if (t != null) {
          ContactsKitFFIBindings.cancel(t);
          ContactsKitFFIBindings.removeHandler(t);
        }
      },
    );
    return controller.stream;
  }

  static String _encode(Map<String, dynamic>? arguments) =>
      jsonEncode(arguments, toEncodable: (o) => o.toString());

  static dynamic _decode(String payload) =>
      payload.isEmpty ? null : jsonDecode(payload);

  static PlatformException _decodeError(String payload) {
    dynamic decoded;
    try {
      decoded = jsonDecode(payload);
    } catch (_) {
      decoded = null;
    }
    if (decoded is Map) {
      return PlatformException(
        code: decoded['code']?.toString() ?? 'UNKNOWN',
        message: decoded['message']?.toString(),
        details: decoded['details'],
      );
    }
    return PlatformException(code: 'UNKNOWN', message: payload);
  }

  static PlatformException _decodeFailure(String what, Object error) =>
      PlatformException(
        code: 'DECODE_ERROR',
        message: 'Could not decode the native reply to "$what": $error',
      );

  static PlatformException _unavailable(int rc, String what) =>
      PlatformException(
        code: rc == -1 ? 'NATIVE_UNAVAILABLE' : 'NOT_IMPLEMENTED',
        message: rc == -1
            ? 'The native side of contacts_kit is not available for "$what".'
            : '"$what" is not implemented on this platform.',
      );
}
