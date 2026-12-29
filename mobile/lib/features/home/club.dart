import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import '../../core/widgets.dart';
import '../auth/auth_provider.dart';

class ClubRoom extends ConsumerStatefulWidget {
  const ClubRoom({super.key});
  @override
  ConsumerState<ClubRoom> createState() => _Room();
}

class _Room extends ConsumerState<ClubRoom> {
  String name = '';
  String? district, format;
  @override
  Widget build(BuildContext context) {
    final userId = ref.watch(authProvider).valueOrNull?.userId;
    return Scaffold(
        appBar: AppBar(title: const Text('My teams')),
        body: SafeArea(
            child: ListView(padding: const EdgeInsets.all(16), children: [
          Remote(
              '/teams/mine',
              (data) => Column(children: [
                    if (rows(data).isEmpty)
                      const Panel([
                        Text(
                            'No memberships yet. Search for a team or register as captain.')
                      ]),
                    for (final team in rows(data))
                      Panel([
                        TitleText(team['name']),
                        Text(
                            "${team['publicTeamId']} · ${team['permanentMemberCount']} members · ${team['eloRating']} Elo"),
                        Text(
                            "${team['stats']['wins']} wins · ${team['stats']['draws']} draws · ${team['stats']['losses']} losses"),
                        if (team['canManage'] == true) Requests(team['id']),
                        if (team['captainUserId'] == userId)
                          Remote(
                              "/teams/${team['id']}",
                              (t) => ExpansionTile(
                                      title: const Text('Administrators'),
                                      children: [
                                        for (final m in rows(t['activeMembers'])
                                            .where((m) =>
                                                m['permanent'] == true &&
                                                m['role'] != 'CAPTAIN'))
                                          ListTile(
                                              title: Text(m['displayName']),
                                              subtitle: Text(m['role']),
                                              trailing: ActionButton(
                                                  m['role'] == 'CO_CAPTAIN'
                                                      ? 'Revoke'
                                                      : 'Appoint', (api) async {
                                                await api.post(
                                                    "/teams/${team['id']}/co-captain",
                                                    body: {
                                                      'userId': m['userId'],
                                                      'promote': m['role'] !=
                                                          'CO_CAPTAIN'
                                                    });
                                                return 'Role updated.';
                                              }, refresh: [
                                                "/teams/${team['id']}"
                                              ]))
                                      ]))
                      ])
                  ])),
          Panel([
            const TitleText('Create a team'),
            const Text('Register a team you are authorised to captain.'),
            Field('Team name', name, (v) => name = v),
            Remote(
                '/sports/formats',
                (list) => Choice(
                    'Sport',
                    names(rows(list)
                        .where((f) => f['teamBased'] == true)
                        .toList()),
                    format,
                    (v) => setState(() => format = v))),
            Remote(
                '/districts',
                (list) => Choice('District', names(list), district,
                    (v) => setState(() => district = v))),
            ActionButton('Create team', (api) async {
              if (name.trim().isEmpty || format == null || district == null)
                return 'Complete all three fields.';
              final team = await api.post('/teams', body: {
                'name': name.trim(),
                'sportFormatId': format,
                'districtId': district
              });
              return "${team['name']} created.";
            }, refresh: const ['/teams/mine'])
          ])
        ])));
  }
}

class Requests extends StatelessWidget {
  final String id;
  const Requests(this.id, {super.key});
  @override
  Widget build(BuildContext context) {
    final path = '/teams/$id/invitations';
    return ExpansionTile(title: const Text('Membership requests'), children: [
      Remote(path, (data) {
        final requests = rows(data).where(
            (r) => r['kind'] == 'APPLICATION' && r['status'] == 'PENDING');
        return Column(children: [
          if (requests.isEmpty) const Text('All requests reviewed.'),
          for (final r in requests)
            Panel([
              Remote("/players/${r['userId']}",
                  (p) => Text("${p['displayName']} · ${p['publicPlayerId']}")),
              Text(r['message'] ?? ''),
              Wrap(spacing: 8, children: [
                for (final accept in [true, false])
                  ActionButton(accept ? 'Approve' : 'Decline', (api) async {
                    await api.post("/teams/invitations/${r['id']}/respond",
                        body: {'accept': accept});
                    return 'Decision saved.';
                  }, refresh: [path, '/teams/mine'])
              ])
            ])
        ]);
      })
    ]);
  }
}
