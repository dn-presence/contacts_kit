/// flutter_contacts for DartNative.
///
/// The `FlutterContacts` API, models and vCard support of
/// [flutter_contacts](https://pub.dev/packages/flutter_contacts) 2.6.0,
/// with the platform channels replaced by an FFI channel into the same
/// Swift and Kotlin handlers (see README "How the port works").
library;

export 'src/channel/contacts_kit_ffi_bindings.dart' show ContactsKitFFIBindings;
export 'src/channel/debug.dart' show contactsKitVerbose;
export 'src/channel/services.dart' show PlatformException;
export 'src/flutter_contacts.dart';
