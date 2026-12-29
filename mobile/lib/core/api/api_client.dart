import 'package:dio/dio.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import '../config.dart';

class PlayGridApiException implements Exception {
  final int statusCode;
  final String code;
  final String message;

  PlayGridApiException(this.statusCode, this.code, this.message);

  @override
  String toString() => '[$code] $message';
}

/// Shared Dio API client backed by flutter_secure_storage (never plaintext SharedPreferences).
/// Handles Bearer access JWT injection and automatic rotating refresh-token renewal.
class ApiClient {
  static const _kAccess = 'pg_access_token';
  static const _kRefresh = 'pg_refresh_token';

  int _session = 0;
  Future<String?>? _refreshing;
  final Dio dio;
  final FlutterSecureStorage storage;

  ApiClient({Dio? customDio, FlutterSecureStorage? customStorage})
      : dio = customDio ??
            Dio(BaseOptions(
              baseUrl: AppConfig.apiBaseUrl,
              connectTimeout: const Duration(seconds: 8),
              receiveTimeout: const Duration(seconds: 12),
              headers: {'Content-Type': 'application/json'},
            )),
        storage = customStorage ?? const FlutterSecureStorage() {
    dio.interceptors.add(InterceptorsWrapper(
      onRequest: (options, handler) async {
        options.extra.putIfAbsent('session', () => _session);
        final token = await storage.read(key: _kAccess);
        if (options.extra['session'] != _session) {
          return handler.reject(DioException(
              requestOptions: options, type: DioExceptionType.cancel));
        }
        if (token != null && token.isNotEmpty) {
          options.headers['Authorization'] = 'Bearer $token';
        }
        handler.next(options);
      },
      onError: (err, handler) async {
        final status = err.response?.statusCode;
        final path = err.requestOptions.path;
        if (status == 401 &&
            err.requestOptions.extra['session'] == _session &&
            err.requestOptions.extra['retried'] != true &&
            !path.contains('/auth/register') &&
            !path.contains('/auth/login') &&
            !path.contains('/auth/refresh')) {
          err.requestOptions.extra['retried'] = true;
          final existing = await readAccessToken();
          final renewed =
              err.requestOptions.headers['Authorization'] != 'Bearer $existing'
                  ? existing
                  : await (_refreshing ??=
                      _tryRefresh().whenComplete(() => _refreshing = null));
          if (renewed != null &&
              err.requestOptions.extra['session'] == _session) {
            err.requestOptions.headers['Authorization'] = 'Bearer $renewed';
            try {
              final clone = await dio.fetch(err.requestOptions);
              return handler.resolve(clone);
            } catch (_) {}
          }
        }
        handler.next(err);
      },
    ));
  }

  Future<void> saveTokens(String access, String refresh,
      {bool rotating = false}) async {
    if (!rotating) _session++;
    await storage.write(key: _kAccess, value: access);
    await storage.write(key: _kRefresh, value: refresh);
  }

  Future<void> clearTokens() async {
    _session++;
    await storage.delete(key: _kAccess);
    await storage.delete(key: _kRefresh);
  }

  Future<String?> readAccessToken() => storage.read(key: _kAccess);
  Future<String?> readRefreshToken() => storage.read(key: _kRefresh);

  Future<String?> _tryRefresh() async {
    final refresh = await storage.read(key: _kRefresh);
    if (refresh == null || refresh.isEmpty) return null;
    try {
      final res = await dio.post(
        '/auth/refresh',
        data: {'refreshToken': refresh, 'clientType': 'MOBILE'},
      );
      final data = res.data as Map<String, dynamic>;
      final access = data['accessToken'] as String?;
      final nextRefresh = data['refreshToken'] as String?;
      if (access != null &&
          nextRefresh != null &&
          await readRefreshToken() == refresh) {
        await saveTokens(access, nextRefresh, rotating: true);
        return access;
      }
    } on DioException catch (e) {
      if (e.response?.statusCode == 401 && await readRefreshToken() == refresh)
        await clearTokens();
    }
    return null;
  }

  Future<dynamic> get(String path, {Map<String, dynamic>? query}) async {
    try {
      final res = await dio.get(path, queryParameters: query);
      return res.data;
    } on DioException catch (e) {
      throw _mapError(e);
    }
  }

  Future<dynamic> post(String path, {Object? body}) async {
    try {
      final res = await dio.post(path, data: body);
      return res.data;
    } on DioException catch (e) {
      throw _mapError(e);
    }
  }

  Future<dynamic> put(String path, Object body) async {
    try {
      return (await dio.put(path, data: body)).data;
    } on DioException catch (e) {
      throw _mapError(e);
    }
  }

  PlayGridApiException _mapError(DioException e) {
    final status = e.response?.statusCode ?? 0;
    final data = e.response?.data;
    if (data is Map) {
      return PlayGridApiException(
        status,
        (data['code'] ?? data['title'] ?? 'HTTP_$status').toString(),
        (data['detail'] ?? data['message'] ?? e.message ?? 'Request failed')
            .toString(),
      );
    }
    return PlayGridApiException(status, 'NETWORK_ERROR',
        'Unable to reach PlayGrid. Check your connection and retry.');
  }
}

String formatInrPaise(num paise) {
  final rupees = paise ~/ 100;
  final rem = (paise.toInt().abs()) % 100;
  return rem == 0 ? '₹$rupees' : '₹$rupees.${rem.toString().padLeft(2, '0')}';
}
