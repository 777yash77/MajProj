import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import '../../core/widgets.dart';
import '../auth/auth_provider.dart';

import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import '../../main.dart' show themeMode;
import '../onboarding/setup.dart';
import '../play/games.dart';
import '../play/contracts.dart';
import 'explore.dart';
import 'messages.dart';
import 'nearby.dart';
import 'club.dart';

class ShellScreen extends ConsumerStatefulWidget {
  const ShellScreen({super.key});
  @override
  ConsumerState<ShellScreen> createState() => _Shell();
}

class _Shell extends ConsumerState<ShellScreen> {
  int index = 0;
  @override
  Widget build(BuildContext context) {
    final u = ref.watch(authProvider).valueOrNull;
    if (u == null)
      return const Scaffold(body: Center(child: CircularProgressIndicator()));
    final owner = u.hasRole('VENUE_OWNER') || u.hasRole('VENUE_STAFF');
    final security = u.canAccessVenueGuard;
    return Scaffold(
        appBar: AppBar(
            title: const Text('PlayGrid',
                style: TextStyle(
                    fontWeight: FontWeight.w900,
                    fontStyle: FontStyle.italic,
                    letterSpacing: -1)),
            actions: [
              if (owner)
                IconButton(
                    tooltip: 'Venue operations',
                    icon: const Icon(Icons.business_outlined),
                    onPressed: () => Navigator.push(context,
                        MaterialPageRoute(builder: (_) => const Desk()))),
              IconButton(
                  tooltip: 'Contracts',
                  icon: const Icon(Icons.handshake_outlined),
                  onPressed: () => Navigator.push(
                      context,
                      MaterialPageRoute(
                          builder: (_) => const ContractsScreen()))),
              IconButton(
                  tooltip: 'Notifications',
                  icon: const Icon(Icons.notifications_outlined),
                  onPressed: () => context.push('/notifications')),
              if (security)
                IconButton(
                    tooltip: 'VenueGuard',
                    icon: const Icon(Icons.shield_outlined),
                    onPressed: () => context.push('/owner/monitoring')),
              IconButton(
                  tooltip: 'Switch theme',
                  icon: const Icon(Icons.contrast),
                  onPressed: () {
                    final next = !ref.read(themeMode);
                    ref.read(themeMode.notifier).state = next;
                    const FlutterSecureStorage()
                        .write(key: 'theme', value: next ? 'dark' : 'light');
                  })
            ]),
        body: SafeArea(
            child: switch (index) {
          0 => const Home(),
          1 => const Venues(),
          2 => const Play(),
          3 => const Messages(),
          _ => const Profile()
        }),
        bottomNavigationBar: NavigationBar(
            selectedIndex: index,
            onDestinationSelected: (i) => setState(() => index = i),
            destinations: const [
              NavigationDestination(
                  icon: Icon(Icons.home_outlined), label: 'Home'),
              NavigationDestination(
                  icon: Icon(Icons.explore_outlined), label: 'Explore'),
              NavigationDestination(icon: Icon(Icons.bolt), label: 'Play'),
              NavigationDestination(
                  icon: Icon(Icons.chat_bubble_outline), label: 'Messages'),
              NavigationDestination(
                  icon: Icon(Icons.person_outline), label: 'Profile')
            ]));
  }
}

class Home extends ConsumerStatefulWidget {
  const Home({super.key});
  @override
  ConsumerState<Home> createState() => _Home();
}

class _Home extends ConsumerState<Home> {
  String? selected;
  @override
  Widget build(BuildContext context) => Remote(settingsPath, (raw) {
        final p = raw as Data;
        if (!p['completed'] || rows(p['sports']).isEmpty)
          return Remote('/districts', (d) => Wizard(p, rows(d)));
        final choices = rows(p['sports']);
        final sport = choices.any((s) => s['code'] == selected)
            ? selected!
            : choices.first['code'] as String;
        final court = individual.contains(sport);
        final active = choices.firstWhere((s) => s['code'] == sport);
        return RefreshIndicator(
            onRefresh: () async {
              ref.invalidate(resources);
            },
            child: ListView(padding: const EdgeInsets.all(16), children: [
              ClipRRect(
                  borderRadius: BorderRadius.circular(14),
                  child: Container(
                      padding: const EdgeInsets.all(18),
                      decoration: BoxDecoration(
                          color: Color(0xff101820),
                          image: DecorationImage(
                              image: ResizeImage(
                                  AssetImage('assets/$sport.webp'),
                                  width: 384),
                              fit: BoxFit.cover,
                              alignment: Alignment(.15, 0),
                              opacity: .55)),
                      child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          spacing: 14,
                          children: [
                            Text("Hi, ${p['firstName']}",
                                style: const TextStyle(
                                    color: Colors.white,
                                    fontSize: 24,
                                    fontWeight: FontWeight.w900)),
                            const Text('YOUR GAME.',
                                style: TextStyle(
                                    color: Color(0xffc5f542),
                                    fontStyle: FontStyle.italic,
                                    fontSize: 30,
                                    fontWeight: FontWeight.w900)),
                            FilledButton.icon(
                                style: FilledButton.styleFrom(
                                    backgroundColor: const Color(0xffc5f542),
                                    foregroundColor: const Color(0xff101820)),
                                onPressed: () => context.push('/games/$sport'),
                                icon: const Icon(Icons.bolt),
                                label: const Text('Play Now'))
                          ]))),
              const SizedBox(height: 12),
              Wrap(
                  spacing: 6,
                  children: choices
                      .map((s) => ChoiceChip(
                          label: Text(s['code']),
                          avatar: SportIcon(s['code'], size: 19),
                          selected: sport == s['code'],
                          onSelected: (_) =>
                              setState(() => selected = s['code'])))
                      .toList()),
              Wrap(spacing: 10, children: [
                ActionChip(
                    label: const Text('Contracts'),
                    onPressed: () => Navigator.push(
                        context,
                        MaterialPageRoute(
                            builder: (_) => const ContractsScreen()))),
                for (final s in [
                  'Bookings',
                  'Teams',
                  'Feed',
                  'Messages',
                  'Rankings',
                  'Matches'
                ])
                  ActionChip(
                      label: Text(s), onPressed: () => context.push('/more/$s'))
              ]),
              const SizedBox(height: 12),
              if (active['goal'] == 'CREATE')
                FilledButton(
                    onPressed: () => Navigator.push(context,
                        MaterialPageRoute(builder: (_) => const ClubRoom())),
                    child: const Text('Create a team')),
              if (court) Nearby(p, active),
              Remote(
                  court
                      ? '/courts/players?sport=$sport'
                      : '/discovery/teams?sport=$sport&open=true',
                  (data) => Panel([
                        TitleText(
                            court ? 'Compatible players' : 'Recruiting teams'),
                        if (rows(data).isEmpty)
                          const Text('No matches in range yet.'),
                        for (final item in rows(data).take(3))
                          Text(
                              "${item['name']} · ${item['reason'] ?? "${item['distanceKm']} km"}"),
                        OutlinedButton(
                            onPressed: () => context
                                .push(court ? '/games/$sport' : '/more/Teams'),
                            child: Text(
                                court ? 'Court invitations' : 'Find a team'))
                      ])),
              if (!court) Nearby(p, active),
              Remote(
                  '/fixtures',
                  (data) => Panel([
                        const TitleText('Upcoming matches'),
                        ...rows(data)
                            .where((f) => DateTime.parse(f['startAt'])
                                .isAfter(DateTime.now()))
                            .take(3)
                            .map((f) => Text(
                                "${f['homeTeamName']} vs ${f['awayTeamName']} · ${localTime(f['startAt'])}")),
                        TextButton(
                            onPressed: () => context.push('/more/Matches'),
                            child: const Text('Review fixtures'))
                      ])),
              Remote(
                  '/notifications?unreadOnly=true&limit=3',
                  (data) => Panel([
                        const TitleText('Unread alerts'),
                        if (rows(data).isEmpty)
                          const Text('You’re all caught up.'),
                        for (final n in rows(data))
                          Text(
                              "${n['simulated'] == true ? 'SIMULATED · ' : ''}${n['title']}")
                      ])),
            ]));
      });
}

class Profile extends ConsumerWidget {
  const Profile({super.key});
  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final u = ref.watch(authProvider).requireValue!;
    return ListView(padding: const EdgeInsets.all(16), children: [
      Panel([
        TitleText(u.displayName),
        Text(u.publicPlayerId),
        Text(u.email),
        FilledButton(
            onPressed: () => context.push('/setup'),
            child: const Text('Edit sport preferences'))
      ]),
      Remote(
          '/players/${u.userId}',
          (p) => Panel([
                const TitleText('Player profile'),
                if (p['isBetaBot'] == true)
                  const Align(
                    alignment: Alignment.centerLeft,
                    child: Chip(
                      label:
                          Text('Beta Bot User', style: TextStyle(fontSize: 11)),
                      visualDensity: VisualDensity.compact,
                    ),
                  ),
                Text(p['bio'] ?? ''),
                Text("${p['sportsCsv']} · ${p['positionsCsv']}"),
                Text((p['activeTeams'] as List).join(' · ')),
                Text(p['stats'] == null
                    ? 'Stats private'
                    : "Verified appearances · ${p['stats']['appearances']}")
              ])),
      Remote('/rewards/me', (r) {
        final comp = r['completion'] as Map? ?? {};
        final pct = (comp['percentage'] as num?)?.toInt() ?? 0;
        final coins = (r['coinBalance'] as num?)?.toInt() ?? 0;
        final xp = (r['xpTotal'] as num?)?.toInt() ?? 0;
        final level = (r['level'] as num?)?.toInt() ?? 1;
        final nextXp = (r['nextLevelXp'] as num?)?.toInt() ?? 100;
        final progress = nextXp <= 0 ? 1.0 : (xp / nextXp).clamp(0.0, 1.0);
        return Panel([
          const TitleText('Rewards & Progress'),
          Wrap(
            spacing: 16,
            children: [
              Text('$coins PlayGrid Coins',
                  style: const TextStyle(fontWeight: FontWeight.w800)),
              Text('Level $level · $xp XP'),
            ],
          ),
          const SizedBox(height: 6),
          LinearProgressIndicator(value: progress),
          const SizedBox(height: 6),
          Text('Profile $pct% complete'),
          TweenAnimationBuilder<double>(
            tween: Tween(end: pct / 100),
            duration: MediaQuery.disableAnimationsOf(context)
                ? Duration.zero
                : const Duration(milliseconds: 180),
            builder: (_, value, child) => LinearProgressIndicator(
                value: value, semanticsLabel: 'Profile completion'),
          ),
          ExpansionTile(
            tilePadding: EdgeInsets.zero,
            title: const Text('Completion checklist'),
            children: [
              for (final step in rows(comp['steps'] ?? []))
                ListTile(
                    contentPadding: EdgeInsets.zero,
                    title: Text(step['label']),
                    subtitle: Text(step['claimed'] == true
                        ? 'Claimed'
                        : '${step['coins']} coins'),
                    leading: Icon(step['completed'] == true
                        ? Icons.check_circle
                        : Icons.radio_button_unchecked))
            ],
          ),
          ExpansionTile(
            tilePadding: EdgeInsets.zero,
            title: const Text('Reward history'),
            children: [
              if (rows(r['history']).isEmpty) const Text('No rewards yet.'),
              for (final tx in rows(r['history']))
                ListTile(
                    contentPadding: EdgeInsets.zero,
                    title: Text(tx['note']),
                    subtitle: Text(
                        "${localTime(tx['createdAt'])} · ${tx['coinsDelta']} coins · ${tx['xpDelta']} XP")),
            ],
          ),
          if (comp['nextActionMessage'] != null)
            Text('${comp['nextActionMessage']}',
                style: Theme.of(context).textTheme.bodySmall),
          Text(
              'Coins are non-monetary rewards and never affect competitive rankings.',
              style: Theme.of(context).textTheme.bodySmall),
        ]);
      }),
      Remote(
          '/players/${u.userId}/overview',
          (data) => Panel([
                const TitleText('Sport history'),
                if (rows(data['sports']).isEmpty)
                  const Text(
                      'Verified games appear after both sides confirm who played.'),
                for (final s in rows(data['sports']))
                  Text("${s['name']} · ${s['appearances']} games"),
                if (rows(data['memberships']).isNotEmpty)
                  ExpansionTile(
                      title: const Text('Membership history'),
                      tilePadding: EdgeInsets.zero,
                      children: [
                        for (final t in rows(data['memberships']))
                          ListTile(
                              contentPadding: EdgeInsets.zero,
                              title: Text(t['teamName']),
                              subtitle: Text(
                                  "${t['clubName'] ?? ''} ${t['role']} · ${t['status']}"))
                      ]),
              ])),
      Remote(
          '/courts/record',
          (data) => Panel([
                const TitleText('Court record'),
                for (final r in rows(data))
                  Text(
                      "${r['name']} · ${r['wins']} wins / ${r['appearances']} · ${r['win_rate']}%")
              ])),
      for (final s in [
        'Teams',
        'Bookings',
        'Matches',
        'Rankings',
        'Feed',
        'Messages'
      ])
        ListTile(
            title: Text(s),
            trailing: const Icon(Icons.chevron_right),
            onTap: () => context.push('/more/$s')),
      OutlinedButton(
          onPressed: () => ref.read(authProvider.notifier).logout(),
          child: const Text('Sign out'))
    ]);
  }
}
