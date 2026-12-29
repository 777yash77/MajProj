# PlayGrid Mobile (Flutter, Android-First)

Connects to the **exact same** Spring Boot `/api/v1` backend and API schema as the Next.js web client. Zero business rules (booking conflicts, pricing, Elo, membership caps, VenueGuard auth) are duplicated on the device.

## Environment URLs
- **Android Emulator:** `http://10.0.2.2:8080/api/v1` (default)
- **Physical Android Device (same Wi-Fi LAN):** pass `--dart-define=PLAYGRID_API_BASE_URL=http://<PC_LAN_IP>:8080/api/v1`
- **Token storage:** `flutter_secure_storage` (never plaintext `SharedPreferences`).

## Commands (requires Flutter SDK 3.x + Android SDK)
```powershell
cd mobile
flutter pub get
flutter analyze
flutter test
flutter run --dart-define=PLAYGRID_API_BASE_URL=http://10.0.2.2:8080/api/v1
flutter build apk --debug --dart-define=PLAYGRID_API_BASE_URL=http://10.0.2.2:8080/api/v1
```

## Current Feature Parity Note
- **Implemented in mobile code:** Auth login/logout/refresh with secure storage, Home, Discover venues, Play open challenges, Community district feed, Profile, Notifications inbox, and Owner/Security-only VenueGuard cameras/incidents acknowledge/resolve screens.
- **Web-only in MVP:** Full venue calendar/walk-in creation, staff permissions editor, zone polygon editor, series agreement version editing, CSV exports, and platform admin moderation console.
- **Background push (FCM):** Optional config-gated via `--dart-define=PLAYGRID_FCM_ENABLED=false` (not enabled without live credentials).
