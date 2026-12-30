import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import '../../core/widgets.dart';

import '../onboarding/setup.dart';

class Play extends StatelessWidget {
  const Play({super.key});
  @override
  Widget build(BuildContext context) =>
      ListView(padding: const EdgeInsets.all(16), children: [
        const TitleText('Play Now'),
        for (final s in sports.entries)
          ListTile(
              leading: SportIcon(s.key),
              title: Text(s.key),
              trailing: const Icon(Icons.chevron_right),
              onTap: () => context.push('/games/${s.key}')),
        Remote(
            '/play-now/proposals/mine',
            (data) => Panel([
                  const TitleText('Proposals'),
                  if (rows(data).isEmpty) const Text('No active proposals.'),
                  for (final p in rows(data)) ...[
                    Text(
                        "${p['format']} · ${p['venueName'] ?? 'Venue pending'} · ${localTime(p['startAt'])} · ${formatInrPaise(p['sharePaise'])} · ${p['decision']}"),
                    if (p['decision'] == 'PENDING')
                      for (final decision in ['accept', 'decline'])
                        ActionButton(decision, (api) async {
                          await api.post(
                              "/play-now/proposals/${p['id']}/$decision",
                              body: {
                                'expectedMaterialVersion': p['materialVersion']
                              });
                          return 'Response saved.';
                        }, refresh: const ['/play-now/proposals/mine'])
                  ]
                ])),
        Remote(
            '/challenges',
            (data) => Panel([
                  const TitleText('Team challenges'),
                  if (rows(data).isEmpty) const Text('No open challenges.'),
                  for (final c in rows(data))
                    Text(
                        "${c['hostTeamName']} · ${c['status']} · ${formatInrPaise(c['opponentSharePaise'])} · ${localTime(c['startAt'])}")
                ]))
      ]);
}

class Games extends ConsumerStatefulWidget {
  final String sport;
  const Games(this.sport, {super.key});
  @override
  ConsumerState<Games> createState() => _Games();
}

class _Games extends ConsumerState<Games> {
  String? format, team;
  String player = '',
      booking = '',
      date = tomorrow(),
      start = '18:00',
      end = '19:00',
      amount = '200',
      place = '',
      intent = 'FRIENDLY',
      sideSize = '5',
      radius = '25';
  bool partner = false;

  List<int> _presetsFor(String sport) => switch (sport.toUpperCase()) {
        'CRICKET' => const [6, 8, 11],
        'FOOTBALL' => const [5, 7, 11],
        'BASKETBALL' => const [3, 5],
        'VOLLEYBALL' => const [6],
        'HOCKEY' => const [6, 11],
        _ => const [5, 7, 11],
      };

  @override
  void initState() {
    super.initState();
    if (!individual.contains(widget.sport)) {
      sideSize = '${_presetsFor(widget.sport).first}';
    }
  }
  @override
  Widget build(BuildContext context) {
    final s = widget.sport, court = individual.contains(s);
    return Scaffold(
        appBar: AppBar(title: Text(s)),
        body: SafeArea(
            child: ListView(padding: const EdgeInsets.all(16), children: [
          if (court)
            Remote(
                '/courts/players?sport=$s',
                (data) => Panel([
                      const TitleText('Compatible players'),
                      if (rows(data).isEmpty)
                        const Text(
                            'No compatible players. Save an open invitation or change preferences.'),
                      Choice(
                          'Invitation',
                          {
                            '': 'Open invitation',
                            for (final p in rows(data))
                              p['userId'] as String:
                                  "${p['name']} · ${p['distanceKm']} km"
                          },
                          player,
                          (v) => setState(() => player = v)),
                      TextButton(
                          onPressed: () => context.push('/setup'),
                          child: const Text('Edit preferences'))
                    ])),
          Remote(
              settingsPath,
              (p) => Remote('/sports/formats', (formats) {
                    final options = rows(formats)
                        .where((f) => f['code'].startsWith(s))
                        .toList();
                    if (options.isEmpty)
                      return const Text('No configured format.');
                    final pref = rows(p['sports'])
                        .where((entry) => entry['code'] == s)
                        .firstOrNull;
                    final preferredMode = pref?['mode'] ??
                        (pref?['goal'] == 'PARTNER' ? 'DOUBLES' : null);
                    final preferred = options
                        .where((option) =>
                            preferredMode != null &&
                            option['code'].endsWith(preferredMode))
                        .firstOrNull;
                    final id =
                        format ?? preferred?['id'] ?? options.first['id'];
                    final doubles = options.any(
                        (o) => o['id'] == id && o['code'].endsWith('DOUBLES'));
                    return Panel([
                      if (court)
                        Choice('Singles or doubles', names(options), id,
                            (v) => setState(() => format = v)),
                      if (court) ...[
                        if (doubles)
                          SwitchListTile(
                              value: partner,
                              title: const Text(
                                  'First joiner is my doubles partner'),
                              onChanged: (v) => setState(() => partner = v)),
                        Remote(
                            '/bookings/mine',
                            (data) => Choice(
                                'Reservation',
                                {
                                  '': 'Propose a court',
                                  for (final b in rows(data).where(
                                      (b) => b['bookingStatus'] == 'CONFIRMED'))
                                    b['id'] as String: b['bookingRef'] as String
                                },
                                booking,
                                (v) => setState(() => booking = v))),
                        if (doubles)
                          const Text(
                              'After a direct invitation is accepted, remaining doubles seats are open to other players.'),
                        if (booking == '')
                          Field('Public court name', place, (v) => place = v)
                      ] else ...[
                        // Team sports: NO solo/group pickup — teams only, team leaders schedule (max 3 active teams across sports).
                        Container(
                          padding: const EdgeInsets.all(12),
                          decoration: BoxDecoration(
                            color: const Color(0xff191621),
                            borderRadius: BorderRadius.circular(14),
                          ),
                          child: Row(
                            children: [
                              const Icon(Icons.shield_outlined,
                                  color: Color(0xffffab98), size: 22),
                              const SizedBox(width: 10),
                              Expanded(
                                child: Text(
                                  '${sportLabel(s)} is a team sport. Join a local team (max 3 active teams) and let your team leader schedule matches.',
                                  style: const TextStyle(
                                    color: Colors.white,
                                    fontSize: 12.5,
                                    height: 1.35,
                                  ),
                                ),
                              ),
                            ],
                          ),
                        ),
                        Wrap(
                          spacing: 6,
                          runSpacing: 6,
                          children: [
                            for (final pSize in _presetsFor(s))
                              ChoiceChip(
                                label: Text('${pSize}v$pSize'),
                                selected: sideSize == '$pSize',
                                onSelected: (_) =>
                                    setState(() => sideSize = '$pSize'),
                              ),
                          ],
                        ),
                        Field('Players per side', sideSize,
                            (v) => setState(() => sideSize = v),
                            numeric: true),
                        Remote('/teams/mine', (data) {
                          final allMine = rows(data);
                          final permCount = allMine
                              .where((t) => t['myRole'] != 'GUEST')
                              .length;
                          final activeSportId = options.first['sportId'];
                          bool matchesSport(Data t) {
                            if (activeSportId != null && t['sportId'] != null) {
                              return t['sportId'] == activeSportId;
                            }
                            if (t['sportCode'] != null) {
                              return '${t['sportCode']}'.toUpperCase() ==
                                  s.toUpperCase();
                            }
                            return t['sportFormatId'] == id;
                          }

                          final sportTeams =
                              allMine.where(matchesSport).toList();
                          final ledTeams = sportTeams
                              .where((t) => t['canManage'] == true)
                              .toList();
                          final memberOnly = sportTeams
                              .where((t) => t['canManage'] != true)
                              .toList();
                          final selectedId =
                              ledTeams.any((t) => t['id'] == team)
                                  ? team
                                  : (ledTeams.isNotEmpty
                                      ? ledTeams.first['id'] as String
                                      : null);
                          if (selectedId != team) {
                            WidgetsBinding.instance.addPostFrameCallback((_) {
                              if (mounted && selectedId != team) {
                                setState(() => team = selectedId);
                              }
                            });
                          }
                          if (ledTeams.isNotEmpty) {
                            return Column(
                              crossAxisAlignment: CrossAxisAlignment.stretch,
                              children: [
                                Text(
                                  'Your eligible team ($permCount/3 active teams)',
                                  style: const TextStyle(
                                      fontWeight: FontWeight.w800,
                                      fontSize: 13),
                                ),
                                const SizedBox(height: 6),
                                Choice(
                                  'Team (Leader only)',
                                  {
                                    for (final t in ledTeams)
                                      t['id'] as String:
                                          "${t['name']} · ${t['myRole'] ?? 'LEADER'}"
                                  },
                                  selectedId,
                                  (v) => setState(() => team = v),
                                ),
                              ],
                            );
                          }
                          if (memberOnly.isNotEmpty) {
                            return Container(
                              padding: const EdgeInsets.all(12),
                              decoration: BoxDecoration(
                                color: Colors.amber.withValues(alpha: 0.14),
                                borderRadius: BorderRadius.circular(12),
                                border: Border.all(
                                    color: Colors.amber.withValues(alpha: 0.5)),
                              ),
                              child: Text(
                                "Only your team leader (Admin, Co-Admin, or Captain) can schedule matches for ${memberOnly.map((t) => t['name']).join(', ')}.",
                                style: const TextStyle(fontSize: 12.5),
                              ),
                            );
                          }
                          return Container(
                            padding: const EdgeInsets.all(12),
                            decoration: BoxDecoration(
                              borderRadius: BorderRadius.circular(12),
                              border: Border.all(
                                  color: Theme.of(context)
                                      .colorScheme
                                      .primary
                                      .withValues(alpha: 0.45)),
                            ),
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Text(
                                  'Join a local ${sportLabel(s)} team first ($permCount/3 active teams).',
                                  style: const TextStyle(
                                      fontWeight: FontWeight.w800,
                                      fontSize: 13),
                                ),
                                const SizedBox(height: 4),
                                const Text(
                                  'Solo play is not available for team sports. Find a local squad or create a team if you have room.',
                                  style: TextStyle(fontSize: 12.5),
                                ),
                                const SizedBox(height: 8),
                                OutlinedButton(
                                  onPressed: () => context.push('/more/Teams'),
                                  child: const Text('Browse / Manage teams'),
                                ),
                              ],
                            ),
                          );
                        }),
                        Choice(
                            'Play style',
                            const {
                              'FRIENDLY': 'Friendly (Casual)',
                              'RANKED': 'Ranked (District Elo)',
                              'PRACTICE': 'Practice',
                            },
                            intent,
                            (v) => setState(() => intent = v)),
                        Field('Radius (km)', radius, (v) => radius = v,
                            numeric: true)
                      ],
                      if (booking == '') ...[
                        Field('Date · YYYY-MM-DD', date, (v) => date = v),
                        Field('Start · HH:mm IST', start, (v) => start = v),
                        Field('End · HH:mm IST', end, (v) => end = v),
                        Field(
                            court
                                ? 'Total shared cost (₹)'
                                : 'Maximum per player (₹)',
                            amount,
                            (v) => amount = v,
                            numeric: true)
                      ],
                      ActionButton(court ? 'Send invitation' : 'Save request',
                          (api) async {
                        if (court) {
                          await api.post('/courts', body: {
                            'formatId': id,
                            'partner': doubles && partner,
                            if (player != '') 'invitedId': player,
                            if (booking != '')
                              'bookingId': booking
                            else ...{
                              'place': place,
                              'startAt': utc(date, start),
                              'endAt': utc(date, end),
                              'totalPaise': money(amount)
                            }
                          });
                          return 'Invitation saved. Payment is coordinated directly.';
                        }
                        if (team == null) {
                          return 'Join or lead a ${sportLabel(s)} team first (max 3 active teams across sports).';
                        }
                        final parsedSide = int.tryParse(sideSize);
                        final parsedRadius = int.tryParse(radius);
                        if (parsedSide == null || parsedSide < 2 || parsedSide > 30) {
                          return 'Enter players per side between 2 and 30.';
                        }
                        if (parsedRadius == null || parsedRadius < 1) {
                          return 'Enter a valid radius in km.';
                        }
                        final result =
                            await api.post('/play-now/requests', body: {
                          'sportFormatId': id,
                          'playersPerSide': parsedSide,
                          'entryMode': 'TEAM',
                          'intent': intent,
                          'districtId': p['districtId'],
                          'maxRadiusKm': parsedRadius,
                          'windowStartAt': utc(date, start),
                          'windowEndAt': utc(date, end),
                          'maxPricePerPersonPaise': money(amount),
                          'teamId': team
                        });
                        return "Saved · ${result['matchingOpenChallenges'].length} open games · estimate ${formatInrPaise(result['budgetEstimate']['perPersonMaxPaise'])} each.";
                      }, refresh: const ['/courts'])
                    ]);
                  })),
          if (court)
            Remote(
                '/courts',
                (data) => Column(
                    children: rows(data)
                        .where((g) => g['sport'] == s)
                        .map((g) => CourtCard(g, key: ValueKey(g['id'])))
                        .toList()))
        ])));
  }
}

class CourtCard extends StatefulWidget {
  final Data g;
  const CourtCard(this.g, {super.key});
  @override
  State<CourtCard> createState() => _CourtCard();
}

class _CourtCard extends State<CourtCard> {
  String home = '', away = '';
  @override
  Widget build(BuildContext context) {
    final g = widget.g;
    ActionButton act(String title, String action) =>
        ActionButton(title, (api) async {
          final result = await api.post("/courts/${g['id']}/$action",
              body: action == 'scores'
                  ? {'home': int.parse(home), 'away': int.parse(away)}
                  : null);
          return result['status'];
        }, refresh: const ['/courts', '/courts/record']);
    return Panel([
      TitleText("${g['format']} · ${g['status']}"),
      Text(
          "${g['place']} · ${g['host']}\n${localTime(g['startAt'])} – ${localTime(g['endAt'])}"),
      Text(
          "${g['joined']}/${g['seats']} · ${g['side']} · Direct share ${formatInrPaise(g['sharePaise'])} of ${formatInrPaise(g['totalPaise'])}"),
      if (g['status'] == 'OPEN' && g['hosting'] == true)
        act('Close invitation', 'cancel'),
      if (g['mine'] == false)
        act('Agree and join', "join?expectedJoined=${g['joined']}"),
      if (g['mine'] == false && g['direct'] == true)
        act('Decline invitation', 'decline'),
      if (g['status'] == 'AGREED' && g['attended'] == false)
        act('Confirm attendance', 'attend'),
      if (g['attended'] == true && g['status'] != 'VERIFIED') ...[
        Field('Home score', home, (v) => home = v, numeric: true),
        Field('Away score', away, (v) => away = v, numeric: true),
        act('Submit result', 'scores')
      ],
      if (g['status'] == 'VERIFIED') TitleText(g['score'])
    ]);
  }
}
