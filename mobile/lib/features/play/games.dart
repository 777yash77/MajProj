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
      size = '1',
      radius = '25',
      mode = 'FREE_AGENT';
  bool partner = false;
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
                        Choice(
                            'How are you joining?',
                            const {
                              'FREE_AGENT': 'Join alone (free agent)',
                              'GROUP': 'Bring a group',
                              'TEAM': 'Full team'
                            },
                            mode,
                            (v) => setState(() {
                              mode = v;
                              if (v != 'TEAM' && intent == 'RANKED') {
                                intent = 'FRIENDLY';
                              }
                            })),
                        if (mode == 'FREE_AGENT')
                          Text(
                              '$s is played in full sides, not 1v1. Joining alone puts you in a pickup pool to form teams.'),
                        Field('Players per side', sideSize, (v) => sideSize = v,
                            numeric: true),
                        if (mode == 'GROUP')
                          Field('Group size (2+)', size, (v) => size = v,
                              numeric: true),
                        if (mode == 'TEAM')
                          Remote(
                              '/teams/mine',
                              (data) => Choice('Team', names(data), team,
                                  (v) => setState(() => team = v))),
                        Choice(
                            'Play style',
                            mode == 'TEAM'
                                ? const {
                                    'FRIENDLY': 'Recreational',
                                    'RANKED': 'Competitive (Ranked)'
                                  }
                                : const {
                                    'FRIENDLY': 'Recreational',
                                    'PRACTICE': 'Practice'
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
                        if (mode == 'TEAM' && team == null)
                          return 'Select a team first.';
                        final parsedSide = int.tryParse(sideSize);
                        final parsedRadius = int.tryParse(radius);
                        final parsedGroup = int.tryParse(size) ?? 1;
                        if (parsedSide == null || parsedSide < 2 || parsedSide > 30) {
                          return 'Enter players per side between 2 and 30.';
                        }
                        if (mode == 'GROUP' && (parsedGroup < 2 || parsedGroup > parsedSide)) {
                          return 'Group size must be between 2 and $parsedSide.';
                        }
                        if (parsedRadius == null || parsedRadius < 1) {
                          return 'Enter a valid radius in km.';
                        }
                        final result =
                            await api.post('/play-now/requests', body: {
                          'sportFormatId': id,
                          'playersPerSide': parsedSide,
                          'entryMode': mode,
                          'intent': mode != 'TEAM' && intent == 'RANKED' ? 'FRIENDLY' : intent,
                          'districtId': p['districtId'],
                          'maxRadiusKm': parsedRadius,
                          'windowStartAt': utc(date, start),
                          'windowEndAt': utc(date, end),
                          'maxPricePerPersonPaise': money(amount),
                          if (mode == 'GROUP') 'groupSize': parsedGroup,
                          if (mode == 'TEAM') 'teamId': team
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
