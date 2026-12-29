/// Runtime configuration injected via --dart-define (never hard-code credentials).
/// Android emulator reaches host machine localhost via http://10.0.2.2:8080/api/v1.
/// Physical device on LAN should pass --dart-define=PLAYGRID_API_BASE_URL=http://<LAN_IP>:8080/api/v1.
class AppConfig {
  static const String apiBaseUrl = String.fromEnvironment(
    'PLAYGRID_API_BASE_URL',
    defaultValue: 'http://10.0.2.2:8080/api/v1',
  );

  static String get backendOrigin =>
      apiBaseUrl.replaceFirst(RegExp(r'/api/v1/?$'), '');

  static const bool fcmEnabled = bool.fromEnvironment(
    'PLAYGRID_FCM_ENABLED',
    defaultValue: false,
  );
}
