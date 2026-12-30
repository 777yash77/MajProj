import '../../core/match_icon.dart';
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
import 'rewards_screen.dart';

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
        appBar: AppBar(title: const PlayGridLogo(size: 30), actions: [
          if (owner)
            IconButton(
                tooltip: 'Venue operations',
                icon: const Icon(Icons.business_outlined),
                onPressed: () => Navigator.push(
                    context, MaterialPageRoute(builder: (_) => const Desk()))),
          IconButton(
              tooltip: 'Contracts',
              icon: const MatchIcon(MatchSymbol.contract),
              onPressed: () => Navigator.push(context,
                  MaterialPageRoute(builder: (_) => const ContractsScreen()))),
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
            child: QuickReveal(
                key: ValueKey(index),
                child: switch (index) {
                  0 => const Home(),
                  1 => const Venues(),
                  2 => const Play(),
                  3 => const Messages(),
                  _ => const Profile()
                })),
        bottomNavigationBar: NavigationBar(
            animationDuration: MediaQuery.disableAnimationsOf(context)
                ? Duration.zero
                : const Duration(milliseconds: 180),
            selectedIndex: index,
            onDestinationSelected: (i) => setState(() => index = i),
            destinations: const [
              NavigationDestination(
                  icon: MatchIcon(MatchSymbol.home), label: 'Home'),
              NavigationDestination(
                  icon: MatchIcon(MatchSymbol.explore), label: 'Explore'),
              NavigationDestination(
                  icon: MatchIcon(MatchSymbol.bolt), label: 'Play'),
              NavigationDestination(
                  icon: MatchIcon(MatchSymbol.message), label: 'Messages'),
              NavigationDestination(
                  icon: MatchIcon(MatchSymbol.profile), label: 'Profile')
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
                          color: Color(0xff0d0d0d),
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
                                    color: Color(0xffff856c),
                                    fontStyle: FontStyle.italic,
                                    fontSize: 30,
                                    fontWeight: FontWeight.w900)),
                            FilledButton.icon(
                                style: FilledButton.styleFrom(
                                    backgroundColor: const Color(0xffff856c),
                                    foregroundColor: const Color(0xff0d0d0d)),
                                onPressed: () => context.push('/games/$sport'),
                                icon: const Icon(Icons.bolt),
                                label: const Text('Play Now'))
                          ]))),
              const SizedBox(height: 12),
              SingleChildScrollView(
                scrollDirection: Axis.horizontal,
                child: Row(
                  children: [
                    for (final s in choices)
                      Padding(
                        padding: const EdgeInsets.only(right: 8),
                        child: _SportTabPill(
                          code: '${s['code']}',
                          selected: sport == s['code'],
                          onTap: () =>
                              setState(() => selected = '${s['code']}'),
                        ),
                      ),
                  ],
                ),
              ),
              const SizedBox(height: 8),
              Wrap(spacing: 8, runSpacing: 4, children: [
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
                      : '/discovery/teams?sport=$sport&open=true', (data) {
                final items = rows(data);
                final radius = active['radiusKm'] ?? p['radiusKm'];
                final goalText = goalLabel(active['goal']);
                return Panel([
                  Row(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            TitleText(court
                                ? '${sportLabel(sport)} players nearby'
                                : 'Recruiting ${sportLabel(sport)} teams'),
                            const SizedBox(height: 3),
                            Wrap(
                              spacing: 6,
                              runSpacing: 4,
                              crossAxisAlignment: WrapCrossAlignment.center,
                              children: [
                                Text(
                                  'Within $radius km',
                                  style: Theme.of(context).textTheme.bodySmall,
                                ),
                                if (goalText != null) StatusPill(goalText),
                              ],
                            ),
                          ],
                        ),
                      ),
                      TextButton.icon(
                        onPressed: () => context.push('/setup'),
                        icon: const Icon(Icons.tune, size: 15),
                        label: const Text('Edit'),
                      ),
                    ],
                  ),
                  if (items.isEmpty)
                    Container(
                      padding: const EdgeInsets.all(16),
                      decoration: BoxDecoration(
                        borderRadius: BorderRadius.circular(12),
                        border: Border.all(
                            color:
                                Theme.of(context).brightness == Brightness.dark
                                    ? const Color(0xff484848)
                                    : const Color(0xffdedbd4)),
                      ),
                      child: Column(
                        spacing: 8,
                        children: [
                          const Icon(Icons.groups_outlined, size: 26),
                          Text(
                            court
                                ? 'No compatible ${sportLabel(sport)} players yet.'
                                : 'No recruiting ${sportLabel(sport)} teams in this radius.',
                            textAlign: TextAlign.center,
                          ),
                        ],
                      ),
                    )
                  else if (court)
                    for (final o in items.take(4))
                      Card(
                        margin: const EdgeInsets.only(bottom: 8),
                        elevation: 0,
                        child: ListTile(
                          leading: TeamCrest('${o['name']}', size: 38),
                          title: Text(
                            '${o['name']}',
                            style: const TextStyle(fontWeight: FontWeight.w700),
                          ),
                          subtitle: Text(formatTeamDistance(o['distanceKm'])),
                          trailing: const StatusPill('OPEN'),
                          onTap: () => context.push('/games/$sport'),
                        ),
                      )
                  else
                    for (final item in items.take(4))
                      TeamDiscoveryCard(
                        team: item,
                        onTap: () => Navigator.push(
                          context,
                          MaterialPageRoute(
                            builder: (_) =>
                                TeamDetailScreen(item['id'].toString()),
                          ),
                        ),
                      ),
                  OutlinedButton.icon(
                    onPressed: () =>
                        context.push(court ? '/games/$sport' : '/more/Teams'),
                    icon: const Icon(Icons.arrow_forward, size: 16),
                    label: Text(court
                        ? 'Post court invite'
                        : goalActionLabel(active['goal'])),
                  ),
                ]);
              }),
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
                if (p['styleOptions'] is List)
                  PlayingStyles(
                    options: List<String>.from(p['styleOptions']),
                    saved: List<String>.from(p['styles'] ?? []),
                    onSave: (styles) async {
                      await ref
                          .read(apiClientProvider)
                          .put('/me/profile/styles', styles);
                      if (context.mounted)
                        ref.invalidate(resources('/players/${u.userId}'));
                    },
                  ),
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
          FilledButton.icon(
            style: FilledButton.styleFrom(
              backgroundColor: const Color(0xffff856c),
              foregroundColor: const Color(0xff0d0d0d),
            ),
            onPressed: () => Navigator.push(
              context,
              MaterialPageRoute(builder: (_) => const RewardsScreen()),
            ),
            icon: const Icon(Icons.local_offer_outlined, size: 17),
            label: Text('Rewards and coin history'),
          ),
          Text(
              'PlayGrid Coins have no cash value and never affect competitive rankings.',
              style: Theme.of(context).textTheme.bodySmall),
        ]);
      }),
      Remote(
          '/players/${u.userId}/overview',
          (data) => Panel([
                const TitleText('Sport history'),
                Wrap(
                  spacing: 8,
                  runSpacing: 6,
                  children: [
                    ActionChip(
                      avatar: const Icon(Icons.group_outlined, size: 16),
                      label: Text(
                        (data['followers'] ?? 0) == 1
                            ? '1 follower'
                            : "${data['followers'] ?? 0} followers",
                      ),
                      onPressed: () => showConnectionsSheet(
                        context,
                        userId: u.userId,
                        initialTab: 'followers',
                      ),
                    ),
                    ActionChip(
                      avatar:
                          const Icon(Icons.person_add_alt_1_outlined, size: 16),
                      label: Text('${data['followingCount'] ?? 0} following'),
                      onPressed: () => showConnectionsSheet(
                        context,
                        userId: u.userId,
                        initialTab: 'following',
                      ),
                    ),
                  ],
                ),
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

class _SportTabPill extends StatelessWidget {
  final String code;
  final bool selected;
  final VoidCallback onTap;
  const _SportTabPill({
    required this.code,
    required this.selected,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    final dark = Theme.of(context).brightness == Brightness.dark;
    final bg = selected
        ? (dark ? const Color(0xffff856c) : const Color(0xff0d0d0d))
        : (dark ? const Color(0xff222222) : Colors.white);
    final fg = selected
        ? (dark ? const Color(0xff0d0d0d) : Colors.white)
        : Theme.of(context).colorScheme.onSurface;
    final border = selected
        ? bg
        : (dark ? const Color(0xff484848) : const Color(0xffdedbd4));
    return Material(
      color: bg,
      shape: StadiumBorder(side: BorderSide(color: border)),
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 8),
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              SportIcon(code, size: 17, color: fg),
              const SizedBox(width: 7),
              Text(
                sportLabel(code),
                style: TextStyle(
                  color: fg,
                  fontSize: 13.5,
                  fontWeight: FontWeight.w700,
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class PlayingStyles extends StatefulWidget {
  final List<String> options;
  final List<String> saved;
  final Future<void> Function(List<String>) onSave;
  const PlayingStyles(
      {super.key,
      required this.options,
      required this.saved,
      required this.onSave});
  @override
  State<PlayingStyles> createState() => _PlayingStylesState();
}

class _PlayingStylesState extends State<PlayingStyles> {
  List<String>? draft;
  bool busy = false;
  String? error;
  Future<void> save() async {
    setState(() {
      busy = true;
      error = null;
    });
    try {
      await widget.onSave(List.unmodifiable(draft!));
      if (mounted) setState(() => draft = null);
    } catch (e) {
      if (mounted) setState(() => error = errorText(e));
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final values = draft ?? widget.saved;
    return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
      const TitleText('Playing style'),
      if (values.isNotEmpty)
        Text('Primary · ${values.first}',
            style: Theme.of(context).textTheme.titleMedium),
      if (values.length > 1) Text(values.skip(1).join(' · ')),
      if (draft == null)
        TextButton(
            onPressed: () => setState(() => draft = [...widget.saved]),
            child: const Text('Edit playing style'))
      else ...[
        const Text(
            'Choose your main style first, then up to two more. These labels have no effect on ranking.'),
        Wrap(spacing: 6, children: [
          for (final name in widget.options)
            FilterChip(
                label: Text(name),
                selected: values.contains(name),
                onSelected:
                    busy || (!values.contains(name) && values.length >= 3)
                        ? null
                        : (selected) => setState(() {
                              if (selected) {
                                values.add(name);
                              } else {
                                values.remove(name);
                              }
                            })),
        ]),
        if (error != null) Semantics(liveRegion: true, child: Text(error!)),
        Wrap(children: [
          FilledButton(
              onPressed: busy ? null : save,
              child: Text(busy ? 'Saving…' : 'Save style')),
          TextButton(
              onPressed: busy
                  ? null
                  : () => setState(() {
                        draft = null;
                        error = null;
                      }),
              child: const Text('Cancel'))
        ]),
      ]
    ]);
  }
}
