import 'package:flutter_riverpod/flutter_riverpod.dart';
import '../../core/api/api_client.dart';

class AuthUser {
  final String userId;
  final String publicPlayerId;
  final String email;
  final String displayName;
  final List<String> roles;

  const AuthUser({
    required this.userId,
    required this.publicPlayerId,
    required this.email,
    required this.displayName,
    required this.roles,
  });

  factory AuthUser.fromJson(Map<String, dynamic> j) => AuthUser(
        userId: j['userId'] as String,
        publicPlayerId: j['publicPlayerId'] as String,
        email: j['email'] as String,
        displayName: j['displayName'] as String,
        roles: (j['roles'] as List<dynamic>).map((e) => e.toString()).toList(),
      );

  bool hasRole(String r) => roles.contains(r);
  bool get canAccessVenueGuard =>
      hasRole('VENUE_OWNER') || hasRole('VENUE_SECURITY');
}

final apiClientProvider = Provider<ApiClient>((ref) {
  final api = ApiClient();
  ref.onDispose(() => api.dio.close(force: true));
  return api;
});

class AuthNotifier extends StateNotifier<AsyncValue<AuthUser?>> {
  final ApiClient api;
  AuthNotifier(this.api) : super(const AsyncValue.loading()) {
    _restore();
  }

  Future<void> _restore() async {
    final token = await api.readAccessToken();
    if (token == null) {
      state = const AsyncValue.data(null);
      return;
    }
    try {
      final me = await api.get('/me') as Map<String, dynamic>;
      state = AsyncValue.data(AuthUser.fromJson(me));
    } on PlayGridApiException catch (e) {
      if (e.statusCode == 401) await api.clearTokens();
      state = const AsyncValue.data(null);
    }
  }

  Future<void> login(String email, String password, {String? name}) async {
    state = const AsyncValue.loading();
    try {
      final res = await api
          .post(name == null ? '/auth/login' : '/auth/register', body: {
        if (name != null) ...{
          'displayName': name.trim(),
          'adultConfirmed': true
        },
        'email': email.trim(),
        'password': password,
        'clientType': 'MOBILE',
      }) as Map<String, dynamic>;
      await api.saveTokens(
          res['accessToken'] as String, res['refreshToken'] as String);
      state = AsyncValue.data(
          AuthUser.fromJson(res['user'] as Map<String, dynamic>));
    } catch (e, st) {
      state = AsyncValue.error(e, st);
      rethrow;
    }
  }

  Future<void> logout() async {
    try {
      final rt = await api.readRefreshToken();
      await api.post('/auth/logout',
          body: {'refreshToken': rt, 'clientType': 'MOBILE'});
    } catch (_) {}
    await api.clearTokens();
    state = const AsyncValue.data(null);
  }
}

final authProvider = StateNotifierProvider<AuthNotifier, AsyncValue<AuthUser?>>(
  (ref) => AuthNotifier(ref.watch(apiClientProvider)),
);
