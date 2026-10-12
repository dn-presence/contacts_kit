import 'package:dartnative/dartnative.dart';

/// Flip this on to see every call, reply and stream event in the dn run log.
bool contactsKitVerbose = false;

void contactsKitLog(String message) {
  if (contactsKitVerbose) dnLog('[contacts_kit] $message');
}
