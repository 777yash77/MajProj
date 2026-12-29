import 'package:flutter_test/flutter_test.dart';
import 'package:playgrid_mobile/core/api/api_client.dart';
import 'package:playgrid_mobile/features/auth/auth_provider.dart';

void main() {
  test('formatInrPaise formats whole rupees and fractional paise cleanly', () {
    expect(formatInrPaise(160000), '₹1600');
    expect(formatInrPaise(80000), '₹800');
    expect(formatInrPaise(49950), '₹499.50');
  });

  test('AuthUser role checks gate VenueGuard access accurately', () {
    const player = AuthUser(
      userId: 'u1',
      publicPlayerId: 'PG-P-1',
      email: 'p@test.local',
      displayName: 'Player',
      roles: ['PLAYER'],
    );
    const owner = AuthUser(
      userId: 'u2',
      publicPlayerId: 'PG-P-2',
      email: 'o@test.local',
      displayName: 'Owner',
      roles: ['PLAYER', 'VENUE_OWNER'],
    );
    expect(player.canAccessVenueGuard, isFalse);
    expect(owner.canAccessVenueGuard, isTrue);
  });
}
