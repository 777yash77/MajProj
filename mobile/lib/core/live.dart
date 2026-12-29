import 'dart:async';
import 'dart:convert';
import 'package:dio/dio.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import '../features/auth/auth_provider.dart';

const device = MethodChannel('playgrid/device');

/// One authenticated connection for all active consumers. Re-fetch through normal scoped endpoints.
final liveUpdates = StreamProvider.autoDispose<String>((ref) async* {
  final api = ref.watch(apiClientProvider);
  final user = ref.watch(authProvider.select((s) => s.valueOrNull?.userId));
  if (user == null) return;
  final cancel = CancelToken();
  ref.onDispose(cancel.cancel);
  while (!cancel.isCancelled) {
    try {
      final response = await api.dio.get<ResponseBody>('/notifications/stream',
          cancelToken: cancel,
          options: Options(
              responseType: ResponseType.stream,
              headers: {'Accept': 'text/event-stream'},
              receiveTimeout: Duration.zero));
      await for (final line in response.data!.stream
          .cast<List<int>>()
          .transform(utf8.decoder)
          .transform(const LineSplitter())) {
        if (cancel.isCancelled) return;
        if (line.startsWith('event:')) yield line;
      }
    } catch (_) {
      if (cancel.isCancelled) return;
    }
    await Future<void>.delayed(const Duration(seconds: 5));
  }
});

void listenForUpdates(WidgetRef ref, void Function() refresh) {
  ref.listen(liveUpdates, (_, event) {
    if (event.hasValue) refresh();
  });
}
