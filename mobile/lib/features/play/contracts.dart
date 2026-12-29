import 'package:material_ui/material_ui.dart';
import '../../core/widgets.dart';

class ContractsScreen extends StatefulWidget {
  const ContractsScreen({super.key});
  @override
  State<ContractsScreen> createState() => _ContractsState();
}

class _ContractsState extends State<ContractsScreen> {
  bool mineOnly = false;
  String sport = '';
  @override
  Widget build(BuildContext context) {
    final params = <String>[];
    if (mineOnly) params.add('mineOnly=true');
    if (sport.isNotEmpty) params.add('sportCode=$sport');
    final path = '/contracts${params.isEmpty ? '' : '?${params.join('&')}'}';
    return Scaffold(
        appBar: AppBar(title: const Text('Open Contracts')),
        body: SafeArea(
            child: ListView(padding: const EdgeInsets.all(16), children: [
          Wrap(spacing: 8, children: [
            ChoiceChip(
                label: const Text('Marketplace'),
                selected: !mineOnly,
                onSelected: (_) => setState(() => mineOnly = false)),
            ChoiceChip(
                label: const Text('My contracts'),
                selected: mineOnly,
                onSelected: (_) => setState(() => mineOnly = true)),
          ]),
          const SizedBox(height: 8),
          Choice(
              'Sport filter',
              const {
                '': 'All sports',
                'CRICKET': 'Cricket',
                'FOOTBALL': 'Football',
                'VOLLEYBALL': 'Volleyball',
                'BASKETBALL': 'Basketball',
                'HOCKEY': 'Hockey',
                'TENNIS': 'Tennis',
                'BADMINTON': 'Badminton',
                'TABLE_TENNIS': 'Table Tennis',
              },
              sport,
              (v) => setState(() => sport = v)),
          const SizedBox(height: 8),
          const Text(
              'Product acknowledgements only — direct UPI coordination outside PlayGrid.'),
          const SizedBox(height: 12),
          Remote(path, (data) {
            final list = rows(data);
            if (list.isEmpty) {
              return const Panel([
                TitleText('No matching contracts'),
                Text('Publish a contract from web or widen your filters.'),
              ]);
            }
            return Column(children: [
              for (final c in list)
                Panel([
                  TitleText(c['title'] ?? 'Contract'),
                  Text(
                      "${c['contractRef']} · ${c['sportCode']} · ${c['matchCount']} match(es) · ${c['playersPerSide']}v${c['playersPerSide']}"),
                  Text(
                      "${c['actionLabel']} · Status: ${c['status']} · v${c['currentVersion']}"),
                  Text(
                      "Opp share: ${formatInrPaise(c['opponentSharePaise'] ?? 0)} · ${c['venueConfirmed'] == true ? 'Venue booked' : 'Venue flexible'}"),
                ])
            ]);
          })
        ])));
  }
}
