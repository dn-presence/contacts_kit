Pod::Spec.new do |s|
  s.name             = 'contacts_kit'
  s.version          = '0.1.0'
  s.summary          = 'Contacts for DartNative: the Contacts framework over FFI.'
  s.description      = <<-DESC
Native side of contacts_kit for iOS: the flutter_contacts handlers (CRUD,
permissions, groups, accounts, native dialogs, change listeners) on the
Contacts and ContactsUI frameworks, exposed to Dart as C entry points.
                       DESC
  s.homepage         = 'https://github.com/edkluivert/contacts_kit'
  s.license          = { :type => 'MIT', :file => '../LICENSE' }
  s.author           = { 'Kluivert' => 'team@funkash.com' }
  s.source           = { :path => '.' }

  s.source_files     = 'Classes/**/*.swift'
  s.swift_version    = '5.9'
  s.platform         = :ios, '14.0'
  s.frameworks       = 'Contacts', 'ContactsUI'
  s.resource_bundles = { 'contacts_kit_privacy' => ['Resources/PrivacyInfo.xcprivacy'] }

  s.pod_target_xcconfig = {
    'DEFINES_MODULE' => 'YES',
    'EXCLUDED_ARCHS[sdk=iphonesimulator*]' => 'i386'
  }
end
