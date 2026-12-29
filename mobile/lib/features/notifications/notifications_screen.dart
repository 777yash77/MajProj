import 'package:material_ui/material_ui.dart';
import '../../core/widgets.dart';
import '../../core/live.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

class NotificationsScreen extends ConsumerWidget {
  const NotificationsScreen({super.key});
  @override
  Widget build(BuildContext context, WidgetRef ref) {
    listenForUpdates(ref, () => ref.invalidate(resources('/notifications')));
    return Scaffold(
        appBar: AppBar(title: const Text('Notifications')),
        body: SafeArea(
            child: Feed(
                '/notifications',
                (n) => Panel([
                      TitleText(n['title']),
                      Text(n['body']),
                      Text(
                          "${n['simulated'] == true ? 'SIMULATED · ' : ''}${n['severity']} · ${localTime(n['createdAt'])}"),
                      if (n['read'] != true)
                        ActionButton('Mark read', (api) async {
                          await api.post("/notifications/${n['id']}/read");
                          return 'Marked read';
                        }, refresh: const ['/notifications'])
                    ]),
                empty: 'You’re all caught up.')));
  }
}
