import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import '../../core/live.dart';
import '../../core/motion.dart';
import '../../core/widgets.dart';
import '../auth/auth_provider.dart';

class MatchCentre extends ConsumerWidget {
  const MatchCentre({super.key});
  @override
  Widget build(BuildContext context, WidgetRef ref) {
    listenForUpdates(ref, () => ref.invalidate(resources('/fixtures')));
    return Column(children: [
      FilledButton.icon(
          onPressed: () => Navigator.push(
              context, MaterialPageRoute(builder: (_) => const Agreement())),
          icon: const Icon(Icons.add),
          label: const Text('Organise a match')),
      Expanded(
          child: Feed(
              '/fixtures',
              (f) => Panel([
                    Text(f['status'].toString().replaceAll('_', ' ')),
                    MatchProgressBar(f['status'].toString()),
                    TitleText("${f['homeTeamName']} vs ${f['awayTeamName']}"),
                    Text("${localTime(f['startAt'])} · ${f['venueName']}"),
                    if (f['homeScore'] >= 0)
                      TitleText("${f['homeScore']} – ${f['awayScore']}"),
                    OutlinedButton(
                        onPressed: () => Navigator.push(context,
                            MaterialPageRoute(builder: (_) => Preparation(f))),
                        child: const Text('Lineups & check-in'))
                  ]),
              empty: 'No matches yet. Start with a venue booking.'))
    ]);
  }
}

class Agreement extends StatefulWidget {
  final Data? fixture, terms;
  const Agreement({super.key, this.fixture, this.terms});
  @override
  State<Agreement> createState() => _Agreement();
}

class _Agreement extends State<Agreement> {
  late String? home = widget.fixture?['homeTeamId'],
      away = widget.fixture?['awayTeamId'],
      booking = widget.terms?['bookingId'];
  late String size = widget.terms?['players']?.toString() ?? '',
      subs = widget.terms?['substitutes']?.toString() ?? '0',
      rules = widget.terms?['rules'] ?? '',
      scoring = widget.terms?['scoring'] ?? '',
      instructions = widget.terms?['instructions'] ?? '';
  late bool competitive = widget.terms?['competitive'] == true;
  @override
  Widget build(BuildContext context) => Scaffold(
      appBar: AppBar(title: const Text('Match agreement')),
      body: SafeArea(
          child: ListView(padding: const EdgeInsets.all(16), children: [
        Panel([
          const Text(
              'Venue, start and duration come from your confirmed booking. Changes reset both lineups and approvals.'),
          Remote(
              '/bookings/mine',
              (data) => Choice(
                  'Confirmed slot',
                  {
                    for (final b in rows(data)
                        .where((b) => b['bookingStatus'] == 'CONFIRMED'))
                      b['id'] as String:
                          "${b['bookingRef']} · ${localTime(b['startAt'])}"
                  },
                  booking,
                  (v) => setState(() => booking = v))),
          if (widget.fixture == null) ...[
            Remote(
                '/teams/mine',
                (data) => Choice(
                    'Your team',
                    names(rows(data)
                        .where((t) => t['canManage'] == true)
                        .toList()),
                    home,
                    (v) => setState(() => home = v))),
            Remote(
                '/teams?size=50',
                (data) => Choice('Opponent', names(data['items'])..remove(home),
                    away, (v) => setState(() => away = v)))
          ],
          Field('Players per side', size, (v) => size = v, numeric: true),
          Field('Substitutes per side', subs, (v) => subs = v, numeric: true),
          SwitchListTile(
              value: competitive,
              title: const Text('Competitive · unranked'),
              onChanged: (v) => setState(() => competitive = v)),
          Field('Match rules', rules, (v) => rules = v),
          Field('Scoring conditions', scoring, (v) => scoring = v),
          Field(
              'Additional instructions', instructions, (v) => instructions = v),
          ActionButton('Request approval', (api) async {
            FocusScope.of(context).unfocus();
            final players = int.tryParse(size.trim());
            final subCount = int.tryParse(subs.trim());
            if (booking == null || home == null || away == null) {
              return 'Select a confirmed booking, your team, and an opponent.';
            }
            if (players == null || players < 2 || players > 30) {
              return 'Enter players per side between 2 and 30.';
            }
            if (subCount == null || subCount < 0 || subCount > 20) {
              return 'Enter substitutes per side between 0 and 20.';
            }
            final data = {
              'bookingId': booking,
              'home': home,
              'away': away,
              'players': players,
              'substitutes': subCount,
              'competitive': competitive,
              'rules': rules,
              'scoring': scoring,
              'instructions': instructions,
              'version': widget.terms?['version'] ?? 0
            };
            if (widget.fixture == null) {
              await api.post('/preparation', body: data);
            } else {
              await api.put("/preparation/${widget.fixture!['id']}", data);
            }
            if (context.mounted) Navigator.pop(context);
            return 'Sent for approval.';
          }, refresh: [
            '/fixtures',
            if (widget.fixture != null) "/preparation/${widget.fixture!['id']}"
          ])
        ])
      ])));
}

class Preparation extends ConsumerStatefulWidget {
  final Data fixture;
  const Preparation(this.fixture, {super.key});
  @override
  ConsumerState<Preparation> createState() => _Preparation();
}

class _Preparation extends ConsumerState<Preparation> {
  bool scanning = false;
  String homeScore = '', awayScore = '';
  final played = <String>{};
  @override
  Widget build(BuildContext context) {
    final f = widget.fixture,
        path = "/preparation/${f['id']}",
        me = ref.watch(authProvider).valueOrNull?.userId;
    listenForUpdates(ref, () => ref.invalidate(resources(path)));
    return Scaffold(
        appBar: AppBar(title: const Text('Match day')),
        body: SafeArea(
            child: Remote(path, (p) {
          final lineup = rows(p['lineup']),
              managed = p['managed'] as List,
              version = p['version'],
              status = p['status'];
          final active = [
            'OPPONENT_CONFIRMED',
            'LINEUPS_CONFIRMED',
            'AWAITING_CHECK_IN',
            'READY_TO_START'
          ].contains(status);
          Widget action(String title, String key, [Data? data]) =>
              ActionButton(title, (api) async {
                await api
                    .post('$path/$key', body: {'version': version, ...?data});
                return 'Updated.';
              }, refresh: [path, '/fixtures']);
          return ListView(padding: const EdgeInsets.all(16), children: [
            Panel([
              TitleText("${p['sport']} · v$version"),
              Text(status.toString().replaceAll('_', ' ')),
              Text("${f['venueName']} · ${p['resource']} · ${p['approval']}"),
              Text("${localTime(f['startAt'])} – ${localTime(p['endAt'])}"),
              if (p['payment'] != null)
                Text("${formatInrPaise(p['pricePaise'])} · ${p['payment']}"),
              if (p['players'] != null)
                Text(
                    "${p['players']} starters + ${p['substitutes']} substitutes · ${p['competitive'] == true ? 'Competitive' : 'Recreational'}"),
              for (final k in ['rules', 'scoring', 'instructions'])
                if ((p[k] ?? '') != '') Text(p[k]),
              if (status == 'DRAFT' &&
                  version > 0 &&
                  managed.contains(f['awayTeamId']))
                action('Approve terms', 'approve'),
              if ((active || status == 'DRAFT') &&
                  managed.contains(f['homeTeamId']))
                OutlinedButton(
                    onPressed: () => Navigator.push(
                        context,
                        MaterialPageRoute(
                            builder: (_) => Agreement(fixture: f, terms: p))),
                    child: const Text('Set or revise terms')),
              if (active &&
                  lineup.any((l) =>
                      l['userId'] == me &&
                      l['participation'] == 'INVITED')) ...[
                action('Confirm participation', 'confirm'),
                action('Unavailable', 'decline')
              ],
              if (active &&
                  p['windowOpen'] == true &&
                  lineup.any((l) =>
                      l['userId'] == me &&
                      l['participation'] == 'CONFIRMED' &&
                      l['attendance'] == null)) ...[
                Text(
                    "PlayGrid Check-In · ${p['radius']} m. Uses one reading. Ask venue staff if GPS is unreliable."),
                if (scanning)
                  const Center(
                      child: CircularProgressIndicator(
                          semanticsLabel: 'Checking location')),
                ActionButton('Check in', (api) async {
                  setState(() => scanning = true);
                  try {
                    final fix = await device
                        .invokeMapMethod<String, dynamic>('checkIn');
                    if (fix == null) return 'Could not determine location.';
                    await api.post('$path/gps', body: {
                      ...fix,
                      'version': version,
                      'observedAt': DateTime.fromMillisecondsSinceEpoch(
                              fix['observedAt'],
                              isUtc: true)
                          .toIso8601String()
                    });
                    return 'Attendance verified.';
                  } on PlatformException catch (e) {
                    return e.message ??
                        'Enable precise location or ask venue staff.';
                  } finally {
                    if (mounted) setState(() => scanning = false);
                  }
                }, refresh: [path])
              ],
              if (status == 'READY_TO_START' && managed.isNotEmpty)
                action('Start match', 'start'),
              if (status == 'RESULT_PENDING' && p['submitted'] != null)
                const Text('Report submitted. Waiting for the other team.'),
              if ((['IN_PROGRESS', 'RESULT_PENDING'].contains(status) &&
                          p['submitted'] == null ||
                      p['participantDispute'] == true) &&
                  managed.length == 1) ...[
                const Text('Who played?',
                    style: TextStyle(fontWeight: FontWeight.bold)),
                Text(p['participantDispute'] == true
                    ? 'The lists differ. Confirm both teams again. Scores stay locked for review.'
                    : 'Select players from both sides. Leave unused substitutes unchecked.'),
                for (final side in ['home', 'away']) ...[
                  Text(f['${side}TeamName']),
                  for (final person in rows(p['eligible'])
                      .where((e) => e['teamId'] == f['${side}TeamId']))
                    CheckboxListTile(
                        title: Text(
                            "${person['name']}${person['substitute'] == true ? ' · Sub' : ''}"),
                        value: played.contains(person['userId']),
                        onChanged: (v) => setState(() {
                              if (v == true) {
                                played.add(person['userId']);
                              } else {
                                played.remove(person['userId']);
                              }
                            }))
                ],
                if (p['submitted'] == null) ...[
                  Field('Home score', homeScore, (v) => homeScore = v,
                      numeric: true),
                  Field('Away score', awayScore, (v) => awayScore = v,
                      numeric: true),
                ],
                ActionButton('Confirm result & participants', (api) async {
                  FocusScope.of(context).unfocus();
                  final hs = p['submitted']?['homeScore'] ??
                      int.tryParse(homeScore.trim());
                  final aw = p['submitted']?['awayScore'] ??
                      int.tryParse(awayScore.trim());
                  if (hs == null || aw == null || hs < 0 || aw < 0) {
                    return 'Enter valid non-negative scores for both teams.';
                  }
                  await api.post("/fixtures/${f['id']}/scores", body: {
                    'teamId': managed.first,
                    'playedUserIds': played.toList(),
                    'homeScore': hs,
                    'awayScore': aw
                  });
                  return 'Score submitted.';
                }, refresh: [path, '/fixtures'])
              ]
            ]),
            for (final side in ['home', 'away'])
              Builder(builder: (_) {
                final team = f['${side}TeamId'],
                    members = lineup.where((l) => l['teamId'] == team).toList();
                final checked = members
                    .where((l) =>
                        l['substitute'] != true && l['attendance'] != null)
                    .length;
                return Panel([
                  TitleText(f['${side}TeamName']),
                  if (p['players'] != null) ...[
                    Text("$checked/${p['players']} starters verified"),
                    LinearProgressIndicator(value: checked / p['players'])
                  ],
                  for (final l in members)
                    ListTile(
                        title: Text(l['name']),
                        subtitle: Text(
                            "${l['substitute'] == true ? 'Substitute' : 'Starter'} · ${l['attendance'] ?? l['participation']}"),
                        trailing: p['canAssist'] == true &&
                                active &&
                                p['windowOpen'] == true &&
                                l['attendance'] == null &&
                                l['participation'] == 'CONFIRMED'
                            ? IconButton(
                                icon: const Icon(Icons.verified_outlined),
                                tooltip: 'Verify in person',
                                onPressed: () {
                                  String reason = '';
                                  showDialog(
                                      context: context,
                                      builder: (ctx) => AlertDialog(
                                              title: const Text(
                                                  'Verify in person'),
                                              content: Field('Reason', reason,
                                                  (v) => reason = v),
                                              actions: [
                                                TextButton(
                                                    onPressed: () =>
                                                        Navigator.pop(ctx),
                                                    child:
                                                        const Text('Cancel')),
                                                ActionButton('Verify',
                                                    (api) async {
                                                  if (reason.trim().isEmpty) {
                                                    return 'Enter a short verification reason.';
                                                  }
                                                  await api.post('$path/assist',
                                                      body: {
                                                        'version': version,
                                                        'player': l['userId'],
                                                        'reason': reason.trim()
                                                      });
                                                  if (ctx.mounted)
                                                    Navigator.pop(ctx);
                                                  return 'Recorded.';
                                                }, refresh: [path])
                                              ]));
                                })
                            : null),
                  if (active && managed.contains(team))
                    Lineup(team, path, version, members,
                        key: ValueKey('$team-$version'))
                ]);
              })
          ]);
        })));
  }
}

class Lineup extends StatefulWidget {
  final String team, path;
  final int version;
  final List<Data> members;
  const Lineup(this.team, this.path, this.version, this.members, {super.key});
  @override
  State<Lineup> createState() => _Lineup();
}

class _Lineup extends State<Lineup> {
  late final picks = <String, String>{
    for (final l in widget.members)
      l['userId']: l['substitute'] == true ? 'sub' : 'start'
  };
  @override
  Widget build(BuildContext context) =>
      ExpansionTile(title: const Text('Select lineup'), children: [
        Remote(
            '/teams/${widget.team}',
            (data) => Column(children: [
                  for (final m in rows(data['activeMembers'])
                      .where((m) => m['permanent'] == true))
                    Choice(
                        m['displayName'],
                        const {
                          '': 'Off',
                          'start': 'Starter',
                          'sub': 'Substitute'
                        },
                        picks[m['userId']] ?? '',
                        (v) => setState(() => picks[m['userId']] = v))
                ])),
        ActionButton('Save lineup', (api) async {
          List<String> ids(String role) =>
              picks.keys.where((k) => picks[k] == role).toList();
          await api.put('${widget.path}/lineup', {
            'teamId': widget.team,
            'version': widget.version,
            'starters': ids('start'),
            'substitutes': ids('sub')
          });
          return 'Invitations sent.';
        }, refresh: [widget.path])
      ]);
}
