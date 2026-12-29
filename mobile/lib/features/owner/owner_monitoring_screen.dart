import 'package:material_ui/material_ui.dart';
import '../../core/widgets.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

class OwnerMonitoringScreen extends StatefulWidget {
  const OwnerMonitoringScreen({super.key});
  @override
  State<OwnerMonitoringScreen> createState() => _Monitor();
}

class _Monitor extends State<OwnerMonitoringScreen> {
  String? selected;
  @override
  Widget build(BuildContext context) => Scaffold(
      appBar: AppBar(title: const Text('VenueGuard'), actions: [
        Consumer(
            builder: (_, ref, child) => IconButton(
                tooltip: 'Refresh alerts and camera health',
                icon: const Icon(Icons.refresh),
                onPressed: () => ref.invalidate(resources)))
      ]),
      body: SafeArea(
          child: Remote('/owner/venues', (data) {
        if (rows(data).isEmpty)
          return const Center(child: Text('No assigned venues.'));
        final id =
                names(data).containsKey(selected) ? selected : data.first['id'],
            base = '/owner/venues/$id/monitoring',
            path = '$base/incidents';
        return Column(children: [
          Padding(
              padding: const EdgeInsets.all(14),
              child: Choice('Venue', names(data), id,
                  (v) => setState(() => selected = v))),
          Expanded(
              child: ListView(padding: const EdgeInsets.all(16), children: [
            const Panel([
              Text(
                  'Human review required. Simulated events are training observations. No live video is loaded.')
            ]),
            Remote(
                '$base/status',
                (s) => Panel([
                      const TitleText('Camera health'),
                      for (final c in rows(s['cameras']))
                        Text(
                            "${c['alias']} · ${c['areaLabel']} · ${c['simulated'] ? 'SIMULATED · ' : ''}${c['detectorStatus']} · ${localTime(c['lastHeartbeatAt'])}")
                    ])),
            Remote(
                path,
                (list) => Column(children: [
                      if (rows(list).isEmpty) const Text('No incidents.'),
                      for (final i in rows(list))
                        Panel([
                          TitleText(i['summaryLabel']),
                          Text(
                              "${i['simulated'] ? 'SIMULATED · ' : ''}${i['severity']} · ${i['areaLabel']} · ${i['status']}"),
                          Text(localTime(i['lastSeenAt'])),
                          if (i['status'] == 'NEW')
                            ActionButton('Acknowledge', (api) async {
                              await api.post("$path/${i['id']}/acknowledge",
                                  body: {'note': 'Reviewing on mobile'});
                              return 'Acknowledged';
                            }, refresh: [path]),
                          if (i['status'] != 'RESOLVED')
                            for (final resolution in ['BENIGN', 'UNDETERMINED'])
                              ActionButton('Resolve · $resolution',
                                  (api) async {
                                await api.post("$path/${i['id']}/resolve",
                                    body: {
                                      'resolution': resolution,
                                      'note': 'Reviewed on mobile'
                                    });
                                return 'Review saved';
                              }, refresh: [path])
                        ])
                    ]))
          ]))
        ]);
      })));
}
