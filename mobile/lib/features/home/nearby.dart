import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import '../../core/widgets.dart';
import 'explore.dart';

class Nearby extends ConsumerWidget {
  final Data settings, preference;
  const Nearby(this.settings, this.preference, {super.key});
  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final districts = ref.watch(resources('/districts'));
    final formats = ref.watch(resources('/sports/formats'));
    if (districts.hasError || formats.hasError)
      return Panel([
        const Text('Could not load local sports.'),
        OutlinedButton(
            onPressed: () {
              ref.invalidate(resources('/districts'));
              ref.invalidate(resources('/sports/formats'));
            },
            child: const Text('Retry'))
      ]);
    if (!districts.hasValue || !formats.hasValue)
      return const LinearProgressIndicator();
    final origin = rows(districts.value)
        .where((d) => d['id'] == settings['districtId'])
        .firstOrNull;
    if (origin == null)
      return const Panel([Text('Select your district in preferences.')]);
    final options = rows(formats.value)
        .where((f) =>
            f['code'].startsWith(preference['code']) &&
            (preference['mode'] == null ||
                f['code'].endsWith(preference['mode'])))
        .toList();
    final radius = preference['radiusKm'] ?? settings['radiusKm'];
    final path =
        "/venues?lat=${origin['centerLat']}&lon=${origin['centerLon']}&radiusKm=$radius";
    return Remote(path, (data) {
      final venues = rows(data);
      final places = <Widget>[];
      for (final v in venues) {
        for (final r in rows(v['resources'])) {
          final matches =
              options.where((f) => r['sportFormatIds'].contains(f['id']));
          if (matches.isEmpty) continue;
          places.add(ListTile(
              contentPadding: EdgeInsets.zero,
              title: Text(v['name']),
              subtitle: Text(
                  "${r['name']} · ${v['distanceKm']} km · ${formatInrPaise(r['basePricePerHourPaise'])}/hr"),
              trailing: const Icon(Icons.calendar_today_outlined),
              onTap: () async {
                final Data? format = matches.length == 1
                    ? matches.first
                    : await showModalBottomSheet<Data>(
                        context: context,
                        builder: (sheet) => SafeArea(
                                child: ListView(shrinkWrap: true, children: [
                              for (final f in matches)
                                ListTile(
                                    title: Text(f['name']),
                                    onTap: () => Navigator.pop(sheet, f))
                            ])));
                if (format != null && context.mounted)
                  Navigator.push(
                      context,
                      MaterialPageRoute(
                          builder: (_) => Reserve(v, r, format['id'])));
              }));
          if (places.length >= 3) break;
        }
        if (places.length >= 3) break;
      }
      return Panel([
        const TitleText('Nearby venues'),
        Text("Within $radius km of ${origin['name']} centre"),
        if (places.isEmpty)
          const Text('No venues for this format within your radius.'),
        ...places
      ]);
    });
  }
}
