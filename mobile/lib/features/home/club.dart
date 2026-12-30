import '../../core/match_icon.dart';
import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import '../../core/widgets.dart';
import '../../core/motion.dart';
import '../auth/auth_provider.dart';
import '../play/contracts.dart';
import 'team_albums.dart';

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
    final dark = Theme.of(context).brightness == Brightness.dark;
    final muted = dark ? const Color(0xffaeaeae) : const Color(0xff606060);
    return Scaffold(
      appBar: AppBar(title: const Text('My teams')),
      body: SafeArea(
        child: ListView(
          padding: const EdgeInsets.all(16),
          children: [
            Remote('/teams/mine', (data) {
              final list = rows(data);
              if (list.isEmpty) {
                return const Panel([
                  Icon(Icons.groups_outlined, size: 30),
                  TitleText('No teams yet'),
                  Text(
                      'Join a recruiting squad from Explore or create a team below as Admin.'),
                ]);
              }
              return Column(
                children: [
                  for (final team in list)
                    Card(
                      margin: const EdgeInsets.only(bottom: 12),
                      elevation: 0,
                      clipBehavior: Clip.antiAlias,
                      child: InkWell(
                        onTap: () => Navigator.push(
                          context,
                          MaterialPageRoute(
                            builder: (_) =>
                                TeamDetailScreen(team['id'].toString()),
                          ),
                        ),
                        child: Padding(
                          padding: const EdgeInsets.all(15),
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.stretch,
                            children: [
                              Row(
                                children: [
                                  TeamCrest(
                                    '${team['name']}',
                                    src: team['logoUrl']?.toString(),
                                    size: 46,
                                  ),
                                  const SizedBox(width: 12),
                                  Expanded(
                                    child: Column(
                                      crossAxisAlignment:
                                          CrossAxisAlignment.start,
                                      children: [
                                        Text(
                                          '${team['name']}',
                                          maxLines: 1,
                                          overflow: TextOverflow.ellipsis,
                                          style: const TextStyle(
                                            fontSize: 16,
                                            fontWeight: FontWeight.w800,
                                          ),
                                        ),
                                        const SizedBox(height: 2),
                                        Text(
                                          "${team['publicTeamId']} · ${team['permanentMemberCount']} members · ${team['eloRating']} Elo",
                                          style: TextStyle(
                                              fontSize: 12.5, color: muted),
                                        ),
                                      ],
                                    ),
                                  ),
                                  const Icon(Icons.chevron_right),
                                ],
                              ),
                              const SizedBox(height: 10),
                              Wrap(
                                spacing: 6,
                                runSpacing: 6,
                                children: [
                                  StatusPill(
                                    team['recruitmentOpen'] == true
                                        ? 'RECRUITING'
                                        : 'ROSTER CLOSED',
                                    outlined: team['recruitmentOpen'] != true,
                                  ),
                                  StatusPill(
                                    "${team['stats']['wins']}W · ${team['stats']['draws']}D · ${team['stats']['losses']}L",
                                    outlined: true,
                                  ),
                                ],
                              ),
                            ],
                          ),
                        ),
                      ),
                    ),
                ],
              );
            }),
            Panel([
              const TitleText('Create a team'),
              Text(
                'You become team Admin (up to 2 Co-admins and 2 Captains). A squad chat is created automatically.',
                style: TextStyle(color: muted, fontSize: 13),
              ),
              Field('Team name', name, (v) => name = v),
              Remote(
                '/sports/formats',
                (list) => Choice(
                  'Sport',
                  names(
                      rows(list).where((f) => f['teamBased'] == true).toList()),
                  format,
                  (v) => setState(() => format = v),
                ),
              ),
              Remote(
                '/districts',
                (list) => Choice(
                  'District',
                  names(list),
                  district,
                  (v) => setState(() => district = v),
                ),
              ),
              ActionButton('Create team', (api) async {
                if (name.trim().isEmpty || format == null || district == null) {
                  return 'Complete all three fields.';
                }
                final team = await api.post('/teams', body: {
                  'name': name.trim(),
                  'sportFormatId': format,
                  'districtId': district,
                });
                return "${team['name']} created with a squad chat.";
              }, refresh: const ['/teams/mine']),
            ]),
          ],
        ),
      ),
    );
  }
}

class TeamDetailScreen extends ConsumerStatefulWidget {
  final String teamId;
  const TeamDetailScreen(this.teamId, {super.key});
  @override
  ConsumerState<TeamDetailScreen> createState() => _TeamDetailState();
}

class _TeamDetailState extends ConsumerState<TeamDetailScreen> {
  String _manageSection = 'BRANDING';
  final _nameCtrl = TextEditingController();
  final _taglineCtrl = TextEditingController();
  final _bioCtrl = TextEditingController();
  final _groundCtrl = TextEditingController();
  final _kitCtrl = TextEditingController();
  String? _seededTeamKey;

  @override
  void dispose() {
    _nameCtrl.dispose();
    _taglineCtrl.dispose();
    _bioCtrl.dispose();
    _groundCtrl.dispose();
    _kitCtrl.dispose();
    super.dispose();
  }

  void _syncForm(Data team) {
    final key =
        "${team['id']}|${team['name']}|${team['tagline']}|${team['bio']}|${team['homeGround']}|${team['jerseyColor']}";
    if (_seededTeamKey == key) return;
    _seededTeamKey = key;
    _nameCtrl.text = team['name']?.toString() ?? '';
    _taglineCtrl.text = team['tagline']?.toString() ?? '';
    _bioCtrl.text = team['bio']?.toString() ?? '';
    _groundCtrl.text = team['homeGround']?.toString() ?? '';
    _kitCtrl.text = team['jerseyColor']?.toString() ?? '';
  }

  String _sportAsset(String code) {
    if (code.startsWith('CRICKET')) return 'CRICKET';
    if (code.startsWith('VOLLEYBALL')) return 'VOLLEYBALL';
    if (code.startsWith('BASKETBALL')) return 'BASKETBALL';
    if (code.startsWith('BADMINTON')) return 'BADMINTON';
    if (code.startsWith('TENNIS')) return 'TENNIS';
    return 'FOOTBALL';
  }

  @override
  Widget build(BuildContext context) {
    final path = '/teams/${widget.teamId}';
    final user = ref.watch(authProvider).valueOrNull;
    final dark = Theme.of(context).brightness == Brightness.dark;
    final muted = dark ? const Color(0xffaeaeae) : const Color(0xff606060);
    final green = dark ? const Color(0xff9ce6be) : const Color(0xff1f6542);
    final border = dark ? const Color(0xff3e3e3e) : const Color(0xffe2e2e2);

    return Scaffold(
      appBar: AppBar(title: const Text('Team profile')),
      body: SafeArea(
        child: Remote(path, (raw) {
          final detail = raw as Data;
          final t = detail['team'] as Data;
          final members = rows(detail['activeMembers']);
          final planCode = detail['planCode']?.toString() ?? 'FREE';
          final rosterUsed = (detail['rosterUsed'] as num?)?.toInt() ?? 0;
          final rosterCap = (detail['rosterCapacity'] as num?)?.toInt() ?? 11;
          final canManage = t['canManage'] == true;
          final isAdmin = user != null &&
              (user.userId == t['adminUserId'] ||
                  user.userId == t['captainUserId']);
          final isMember =
              user != null && members.any((m) => m['userId'] == user.userId);
          final stats = (t['stats'] as Map?) ?? {};
          final played = (stats['playedGames'] as num?)?.toInt() ?? 0;
          final wins = (stats['wins'] as num?)?.toInt() ?? 0;
          final draws = (stats['draws'] as num?)?.toInt() ?? 0;
          final losses = (stats['losses'] as num?)?.toInt() ?? 0;
          final adminLosses = (stats['adminLosses'] as num?)?.toInt() ?? 0;
          final decided = wins + draws + losses;
          final winRate = decided > 0 ? ((wins * 100) / decided).round() : 0;
          final coAdmins = members.where((m) => m['role'] == 'CO_ADMIN').length;
          final captains = members.where((m) => m['role'] == 'CAPTAIN').length;
          final leaders = members
              .where(
                  (m) => ['ADMIN', 'CO_ADMIN', 'CAPTAIN'].contains(m['role']))
              .toList();
          final formatsData =
              ref.watch(resources('/sports/formats')).valueOrNull;
          final sportCode = formatsData == null
              ? 'FOOTBALL'
              : (rows(formatsData)
                      .where((s) => s['id'] == t['sportFormatId'])
                      .firstOrNull?['code']
                      ?.toString() ??
                  'FOOTBALL');
          final standingsData = ref
              .watch(resources('/standings?teamId=${widget.teamId}'))
              .valueOrNull;
          final standing = standingsData == null
              ? null
              : rows(standingsData)
                  .where((r) => r['teamId'] == widget.teamId)
                  .firstOrNull;
          final asset = _sportAsset(sportCode);
          final kitHex = t['jerseyColor']?.toString() ?? '';
          Color? swatch;
          if (RegExp(r'^#[0-9a-fA-F]{6}$').hasMatch(kitHex)) {
            swatch = Color(int.parse('ff${kitHex.substring(1)}', radix: 16));
          }
          _syncForm(t);
          final tabCount = canManage ? 4 : 3;

          return DefaultTabController(
            length: tabCount,
            child: NestedScrollView(
              headerSliverBuilder: (_, __) => [
                SliverToBoxAdapter(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      // Full-bleed FotMob / Strava Clubs inspired Hero Masthead
                      Container(
                        decoration: BoxDecoration(
                          color: const Color(0xff0d0d0d),
                          image: DecorationImage(
                            image: ResizeImage(
                              AssetImage('assets/$asset.webp'),
                              width: 720,
                            ),
                            fit: BoxFit.cover,
                            alignment: const Alignment(0, -0.25),
                          ),
                        ),
                        child: Container(
                          padding: const EdgeInsets.fromLTRB(16, 20, 16, 18),
                          decoration: const BoxDecoration(
                            gradient: LinearGradient(
                              begin: Alignment.topLeft,
                              end: Alignment.bottomRight,
                              colors: [
                                Color(0xf00d0d0d),
                                Color(0xcc222222),
                                Color(0x880e0e0e),
                              ],
                            ),
                          ),
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Row(
                                crossAxisAlignment: CrossAxisAlignment.center,
                                children: [
                                  Container(
                                    padding: const EdgeInsets.all(3),
                                    decoration: BoxDecoration(
                                      color: const Color(0x22ffffff),
                                      borderRadius: BorderRadius.circular(18),
                                      border: Border.all(
                                          color: const Color(0x38ffffff)),
                                    ),
                                    child: TeamCrest(
                                      '${t['name']}',
                                      src: t['logoUrl']?.toString(),
                                      size: 62,
                                    ),
                                  ),
                                  const SizedBox(width: 14),
                                  Expanded(
                                    child: Column(
                                      crossAxisAlignment:
                                          CrossAxisAlignment.start,
                                      children: [
                                        Wrap(
                                          spacing: 6,
                                          runSpacing: 4,
                                          children: [
                                            StatusPill(
                                              t['recruitmentOpen'] == true
                                                  ? 'RECRUITING'
                                                  : 'ROSTER CLOSED',
                                              background:
                                                  t['recruitmentOpen'] == true
                                                      ? const Color(0x33c5f542)
                                                      : const Color(0x24ffffff),
                                              foreground:
                                                  t['recruitmentOpen'] == true
                                                      ? const Color(0xffd9f99d)
                                                      : Colors.white,
                                            ),
                                            StatusPill(
                                              sportLabel(sportCode),
                                              background:
                                                  const Color(0x24ffffff),
                                              foreground: Colors.white,
                                            ),
                                            if (standing != null)
                                              RankBadge(
                                                '${standing['tier']}',
                                                onDark: true,
                                              ),
                                          ],
                                        ),
                                        const SizedBox(height: 6),
                                        Text(
                                          '${t['name']}',
                                          style: const TextStyle(
                                            color: Colors.white,
                                            fontSize: 24,
                                            fontWeight: FontWeight.w900,
                                            fontStyle: FontStyle.italic,
                                            height: 1.05,
                                          ),
                                        ),
                                        if ((t['tagline'] ?? '')
                                            .toString()
                                            .trim()
                                            .isNotEmpty) ...[
                                          const SizedBox(height: 4),
                                          Text(
                                            '${t['tagline']}',
                                            style: const TextStyle(
                                              color: Color(0xffe3e3e3),
                                              fontSize: 13,
                                              fontWeight: FontWeight.w600,
                                            ),
                                          ),
                                        ],
                                      ],
                                    ),
                                  ),
                                ],
                              ),
                              const SizedBox(height: 12),
                              Wrap(
                                spacing: 12,
                                runSpacing: 6,
                                crossAxisAlignment: WrapCrossAlignment.center,
                                children: [
                                  Text(
                                    '${t['publicTeamId']}',
                                    style: const TextStyle(
                                      color: Color(0xffd4d4d4),
                                      fontSize: 12,
                                      fontWeight: FontWeight.w600,
                                    ),
                                  ),
                                  if ((t['homeGround'] ?? '')
                                      .toString()
                                      .trim()
                                      .isNotEmpty)
                                    Row(
                                      mainAxisSize: MainAxisSize.min,
                                      children: [
                                        const Icon(Icons.place_outlined,
                                            size: 14, color: Color(0xffd4d4d4)),
                                        const SizedBox(width: 3),
                                        Text(
                                          '${t['homeGround']}',
                                          style: const TextStyle(
                                            color: Color(0xffd4d4d4),
                                            fontSize: 12,
                                          ),
                                        ),
                                      ],
                                    ),
                                  if (kitHex.trim().isNotEmpty)
                                    Row(
                                      mainAxisSize: MainAxisSize.min,
                                      children: [
                                        if (swatch != null) ...[
                                          Container(
                                            width: 11,
                                            height: 11,
                                            decoration: BoxDecoration(
                                              color: swatch,
                                              shape: BoxShape.circle,
                                              border: Border.all(
                                                  color: Colors.white70,
                                                  width: 1.2),
                                            ),
                                          ),
                                          const SizedBox(width: 5),
                                        ],
                                        Text(
                                          'Kit $kitHex',
                                          style: const TextStyle(
                                            color: Color(0xffd4d4d4),
                                            fontSize: 12,
                                          ),
                                        ),
                                      ],
                                    ),
                                ],
                              ),
                              const SizedBox(height: 14),
                              Wrap(
                                spacing: 8,
                                runSpacing: 8,
                                children: [
                                  if (user != null && isMember)
                                    OutlinedButton.icon(
                                      style: OutlinedButton.styleFrom(
                                        foregroundColor: Colors.white,
                                        side: const BorderSide(
                                            color: Color(0x55ffffff)),
                                        backgroundColor:
                                            const Color(0x22ffffff),
                                      ),
                                      onPressed: () =>
                                          context.push('/more/Messages'),
                                      icon: const Icon(
                                          Icons.chat_bubble_outline,
                                          size: 16),
                                      label: const Text('Squad chat'),
                                    ),
                                  OutlinedButton.icon(
                                    style: OutlinedButton.styleFrom(
                                      foregroundColor: Colors.white,
                                      side: const BorderSide(
                                          color: Color(0x55ffffff)),
                                      backgroundColor: const Color(0x22ffffff),
                                    ),
                                    onPressed: () => Navigator.push(
                                      context,
                                      MaterialPageRoute(
                                          builder: (_) =>
                                              const ContractsScreen()),
                                    ),
                                    icon: const MatchIcon(MatchSymbol.contract,
                                        size: 16),
                                    label: const Text('Open contract'),
                                  ),
                                  if (user != null &&
                                      t['recruitmentOpen'] == true &&
                                      !isMember)
                                    ActionButton(
                                      'Apply to join',
                                      (api) async {
                                        await api.post(
                                            '/teams/${widget.teamId}/applications',
                                            body: {});
                                        return 'Application sent to team leadership.';
                                      },
                                    ),
                                ],
                              ),
                            ],
                          ),
                        ),
                      ),

                      // Hairline-divided Stat Strip (FACEIT / Sofascore inspired)
                      Container(
                        decoration: BoxDecoration(
                          color: Theme.of(context).colorScheme.surface,
                          border: Border(bottom: BorderSide(color: border)),
                        ),
                        child: Column(
                          children: [
                            Row(
                              children: [
                                _statCell(
                                    'ELO', '${t['eloRating']}', border, muted),
                                _statCell('GAMES', '$played', border, muted),
                                _statCell(
                                  'W – D – L',
                                  '$wins – $draws – $losses',
                                  border,
                                  muted,
                                  isLast: true,
                                  customChild: Text.rich(
                                    TextSpan(
                                      style: const TextStyle(
                                          fontSize: 16,
                                          fontWeight: FontWeight.w800),
                                      children: [
                                        TextSpan(
                                            text: '$wins',
                                            style: TextStyle(color: green)),
                                        TextSpan(
                                            text: ' – $draws – ',
                                            style: TextStyle(color: muted)),
                                        TextSpan(
                                          text: '$losses',
                                          style: TextStyle(
                                            color: dark
                                                ? const Color(0xfff87171)
                                                : const Color(0xffb91c1c),
                                          ),
                                        ),
                                      ],
                                    ),
                                    maxLines: 1,
                                    overflow: TextOverflow.ellipsis,
                                  ),
                                ),
                              ],
                            ),
                            Divider(height: 1, color: border),
                            Row(
                              children: [
                                _statCell(
                                    'WIN RATE',
                                    decided > 0 ? '$winRate%' : '—',
                                    border,
                                    muted),
                                _statCell(
                                  'ROSTER',
                                  '$rosterUsed/$rosterCap',
                                  border,
                                  muted,
                                  customChild: Column(
                                    crossAxisAlignment:
                                        CrossAxisAlignment.start,
                                    children: [
                                      Text('$rosterUsed/$rosterCap',
                                          style: const TextStyle(
                                              fontSize: 16,
                                              fontWeight: FontWeight.w800)),
                                      const SizedBox(height: 4),
                                      LinearProgressIndicator(
                                        value: rosterCap <= 0
                                            ? 0
                                            : (rosterUsed / rosterCap)
                                                .clamp(0.0, 1.0),
                                        minHeight: 4,
                                        borderRadius:
                                            BorderRadius.circular(999),
                                      ),
                                    ],
                                  ),
                                ),
                                _statCell('ADMIN LOSSES', '$adminLosses',
                                    border, muted,
                                    isLast: true),
                              ],
                            ),
                          ],
                        ),
                      ),

                      // Material 3 TabBar (real tabs, zero overlapping)
                      Material(
                        color: Theme.of(context).colorScheme.surface,
                        child: TabBar(
                          isScrollable: true,
                          tabAlignment: TabAlignment.start,
                          indicatorColor: Theme.of(context).colorScheme.primary,
                          labelColor: Theme.of(context).colorScheme.primary,
                          unselectedLabelColor: muted,
                          tabs: [
                            const Tab(text: 'Overview'),
                            Tab(text: 'Roster ($rosterUsed)'),
                            const Tab(text: 'Matches'),
                            if (canManage) const Tab(text: 'Manage'),
                          ],
                        ),
                      ),
                    ],
                  ),
                ),
              ],
              body: TabBarView(
                children: [
                  // 1. OVERVIEW TAB
                  ListView(
                    padding: const EdgeInsets.all(16),
                    children: [
                      Panel([
                        Row(
                          mainAxisAlignment: MainAxisAlignment.spaceBetween,
                          children: [
                            Expanded(child: TitleText('About ${t['name']}')),
                            StatusPill(planCode),
                          ],
                        ),
                        OutlinedButton.icon(
                          onPressed: () => Navigator.of(context).push(
                              MaterialPageRoute<void>(
                                  builder: (_) => TeamAlbums(widget.teamId,
                                      manage: canManage))),
                          icon: const Icon(Icons.photo_library_outlined),
                          label: const Text('Team albums'),
                        ),
                        Text(
                          (t['bio'] ?? '').toString().trim().isNotEmpty
                              ? '${t['bio']}'
                              : 'No team bio yet. Team leadership can add squad details from Manage.',
                          style: TextStyle(color: muted),
                        ),
                      ]),
                      Panel([
                        TitleText('Leadership (${leaders.length})'),
                        for (final m in leaders) _memberTile(m, muted),
                      ]),
                      Panel([
                        const TitleText('Matchday hub'),
                        Wrap(
                          spacing: 8,
                          runSpacing: 8,
                          children: [
                            OutlinedButton.icon(
                              onPressed: () => context.push('/more/Matches'),
                              icon: const Icon(Icons.scoreboard_outlined,
                                  size: 16),
                              label: const Text('Match centre'),
                            ),
                            OutlinedButton.icon(
                              onPressed: () => context.push('/more/Messages'),
                              icon: const Icon(Icons.chat_bubble_outline,
                                  size: 16),
                              label: const Text('Squad chat'),
                            ),
                            OutlinedButton.icon(
                              onPressed: () => Navigator.push(
                                context,
                                MaterialPageRoute(
                                    builder: (_) => const ContractsScreen()),
                              ),
                              icon: const MatchIcon(MatchSymbol.contract,
                                  size: 16),
                              label: const Text('Contracts'),
                            ),
                          ],
                        ),
                      ]),
                    ],
                  ),

                  // 2. ROSTER TAB
                  ListView(
                    padding: const EdgeInsets.all(16),
                    children: [
                      Padding(
                        padding: const EdgeInsets.only(bottom: 10),
                        child: Text(
                          'Active squad $rosterUsed/$rosterCap · Co-admins $coAdmins/2 · Captains $captains/2 · Plan $planCode',
                          style: TextStyle(fontSize: 12.5, color: muted),
                        ),
                      ),
                      for (final m in members) _memberTile(m, muted),
                    ],
                  ),

                  // 3. MATCHES TAB
                  Remote('/fixtures', (rawGames) {
                    final list = rows(rawGames)
                        .where((f) =>
                            f['homeTeamId'] == widget.teamId ||
                            f['awayTeamId'] == widget.teamId)
                        .toList();
                    if (list.isEmpty) {
                      return ListView(
                        padding: const EdgeInsets.all(16),
                        children: [
                          Panel([
                            const MatchIcon(MatchSymbol.venuebooking, size: 28),
                            const TitleText('No fixtures yet'),
                            Text(
                              'Publish an open contract or challenge a nearby squad to schedule a match.',
                              style: TextStyle(color: muted),
                            ),
                            FilledButton(
                              onPressed: () => Navigator.push(
                                context,
                                MaterialPageRoute(
                                    builder: (_) => const ContractsScreen()),
                              ),
                              child: const Text('Open contracts'),
                            ),
                          ]),
                        ],
                      );
                    }
                    return ListView(
                      padding: const EdgeInsets.all(16),
                      children: [
                        for (final f in list)
                          Panel([
                            Row(
                              mainAxisAlignment: MainAxisAlignment.spaceBetween,
                              children: [
                                Expanded(
                                  child: Text(
                                    f['status'] == 'VERIFIED'
                                        ? "${f['homeTeamName']} ${f['homeScore']}–${f['awayScore']} ${f['awayTeamName']}"
                                        : "${f['homeTeamName']} vs ${f['awayTeamName']}",
                                    style: const TextStyle(
                                        fontWeight: FontWeight.w800),
                                  ),
                                ),
                                StatusPill('${f['status']}', outlined: true),
                              ],
                            ),
                            Text(
                              '${localTime(f['startAt'])} · ${f['venueName'] ?? 'Venue TBD'}',
                              style: TextStyle(fontSize: 12.5, color: muted),
                            ),
                          ]),
                      ],
                    );
                  }),

                  // 4. MANAGE TAB (authorized managers only)
                  if (canManage)
                    ListView(
                      padding: const EdgeInsets.all(16),
                      children: [
                        SingleChildScrollView(
                          scrollDirection: Axis.horizontal,
                          child: Row(
                            children: [
                              for (final entry in [
                                ('BRANDING', 'Branding', Icons.edit_outlined),
                                (
                                  'RECRUITMENT',
                                  'Recruiting',
                                  Icons.group_add_outlined
                                ),
                                if (isAdmin)
                                  (
                                    'LEADERSHIP',
                                    'Leadership',
                                    Icons.verified_user_outlined
                                  ),
                                if (isAdmin && t['clubId'] == null)
                                  (
                                    'PLAN',
                                    'Plan ($planCode)',
                                    Icons.stars_outlined
                                  ),
                              ])
                                Padding(
                                  padding: const EdgeInsets.only(right: 8),
                                  child: ChoiceChip(
                                    avatar: Icon(entry.$3, size: 16),
                                    label: Text(entry.$2),
                                    selected: _manageSection == entry.$1,
                                    onSelected: (_) => setState(
                                        () => _manageSection = entry.$1),
                                  ),
                                ),
                            ],
                          ),
                        ),
                        const SizedBox(height: 14),
                        if (_manageSection == 'BRANDING')
                          Panel([
                            const TitleText('Profile & branding'),
                            Text(
                              'Editable by Admin, Co-admins and Captains.',
                              style: TextStyle(fontSize: 12.5, color: muted),
                            ),
                            TextField(
                              controller: _nameCtrl,
                              maxLength: 140,
                              decoration:
                                  const InputDecoration(labelText: 'Team name'),
                            ),
                            TextField(
                              controller: _taglineCtrl,
                              maxLength: 140,
                              decoration:
                                  const InputDecoration(labelText: 'Tagline'),
                            ),
                            TextField(
                              controller: _bioCtrl,
                              maxLines: 3,
                              maxLength: 1000,
                              decoration:
                                  const InputDecoration(labelText: 'Bio'),
                            ),
                            TextField(
                              controller: _groundCtrl,
                              maxLength: 140,
                              decoration: const InputDecoration(
                                  labelText: 'Home ground'),
                            ),
                            TextField(
                              controller: _kitCtrl,
                              maxLength: 40,
                              decoration: const InputDecoration(
                                  labelText: 'Jersey / kit color'),
                            ),
                            ActionButton('Save changes', (api) async {
                              if (_nameCtrl.text.trim().isEmpty) {
                                return 'Team name cannot be empty.';
                              }
                              await api.put(path, {
                                'name': _nameCtrl.text.trim(),
                                'tagline': _taglineCtrl.text.trim(),
                                'bio': _bioCtrl.text.trim(),
                                'homeGround': _groundCtrl.text.trim(),
                                'jerseyColor': _kitCtrl.text.trim(),
                              });
                              return 'Team profile updated.';
                            }, refresh: [path, '/teams/mine']),
                          ]),
                        if (_manageSection == 'RECRUITMENT') ...[
                          Panel([
                            TitleText(t['recruitmentOpen'] == true
                                ? 'Recruitment is OPEN'
                                : 'Recruitment is CLOSED'),
                            Text(
                              t['recruitmentOpen'] == true
                                  ? 'Local players can discover and apply to join.'
                                  : 'New membership applications are paused.',
                              style: TextStyle(color: muted, fontSize: 13),
                            ),
                            ActionButton(
                              t['recruitmentOpen'] == true
                                  ? 'Close recruitment'
                                  : 'Open recruitment',
                              (api) async {
                                await api.put(path, {
                                  'recruitmentOpen':
                                      !(t['recruitmentOpen'] == true),
                                });
                                return t['recruitmentOpen'] == true
                                    ? 'Recruitment closed.'
                                    : 'Recruitment opened.';
                              },
                              refresh: [path, '/teams/mine'],
                            ),
                          ]),
                          RequestsList(widget.teamId),
                        ],
                        if (_manageSection == 'LEADERSHIP' && isAdmin)
                          Panel([
                            const TitleText('Team leadership'),
                            Row(
                              children: [
                                Expanded(
                                  child: _meterBox(
                                      'Co-admins', '$coAdmins/2', border),
                                ),
                                const SizedBox(width: 10),
                                Expanded(
                                  child: _meterBox(
                                      'Captains', '$captains/2', border),
                                ),
                              ],
                            ),
                            if (members
                                .where((m) =>
                                    m['permanent'] == true &&
                                    m['role'] != 'ADMIN')
                                .isEmpty)
                              Text(
                                'Once permanent teammates join, appoint up to 2 Co-admins and 2 Captains here.',
                                style: TextStyle(color: muted),
                              ),
                            for (final m in members.where((m) =>
                                m['permanent'] == true && m['role'] != 'ADMIN'))
                              Container(
                                padding: const EdgeInsets.all(12),
                                decoration: BoxDecoration(
                                  border: Border.all(color: border),
                                  borderRadius: BorderRadius.circular(12),
                                ),
                                child: Column(
                                  crossAxisAlignment: CrossAxisAlignment.start,
                                  children: [
                                    Row(
                                      children: [
                                        TeamCrest('${m['displayName']}',
                                            src: m['avatarUrl']?.toString(),
                                            size: 36),
                                        const SizedBox(width: 10),
                                        Expanded(
                                            child: Text('${m['displayName']}',
                                                style: const TextStyle(
                                                    fontWeight:
                                                        FontWeight.w700))),
                                        RoleTag('${m['role']}'),
                                      ],
                                    ),
                                    const SizedBox(height: 8),
                                    Wrap(
                                      spacing: 8,
                                      runSpacing: 6,
                                      children: [
                                        ActionButton(
                                          m['role'] == 'CO_ADMIN'
                                              ? 'Remove Co-admin'
                                              : 'Set Co-admin',
                                          (api) async {
                                            await api.post(
                                              '$path/roles',
                                              body: {
                                                'userId': m['userId'],
                                                'role': m['role'] == 'CO_ADMIN'
                                                    ? 'MEMBER'
                                                    : 'CO_ADMIN',
                                              },
                                            );
                                            return 'Role updated.';
                                          },
                                          refresh: [path],
                                        ),
                                        ActionButton(
                                          m['role'] == 'CAPTAIN'
                                              ? 'Remove Captain'
                                              : 'Set Captain',
                                          (api) async {
                                            await api.post(
                                              '$path/roles',
                                              body: {
                                                'userId': m['userId'],
                                                'role': m['role'] == 'CAPTAIN'
                                                    ? 'MEMBER'
                                                    : 'CAPTAIN',
                                              },
                                            );
                                            return 'Role updated.';
                                          },
                                          refresh: [path],
                                        ),
                                      ],
                                    ),
                                  ],
                                ),
                              ),
                          ]),
                        if (_manageSection == 'PLAN' &&
                            isAdmin &&
                            t['clubId'] == null)
                          Remote('/subscriptions/plans', (rawPlans) {
                            final plans = rows(rawPlans)
                                .where((p) => p['clubPlan'] != true)
                                .toList()
                              ..sort((a, b) => ((a['monthlyPricePaise']
                                          as num?) ??
                                      0)
                                  .compareTo(
                                      (b['monthlyPricePaise'] as num?) ?? 0));
                            return Column(
                              children: [
                                for (final p in plans)
                                  Card(
                                    margin: const EdgeInsets.only(bottom: 10),
                                    elevation: 0,
                                    shape: RoundedRectangleBorder(
                                      borderRadius: BorderRadius.circular(13),
                                      side: BorderSide(
                                        width: p['code'] == planCode ? 1.8 : 1,
                                        color: p['code'] == planCode
                                            ? green
                                            : border,
                                      ),
                                    ),
                                    child: Padding(
                                      padding: const EdgeInsets.all(15),
                                      child: Column(
                                        crossAxisAlignment:
                                            CrossAxisAlignment.stretch,
                                        children: [
                                          Row(
                                            mainAxisAlignment:
                                                MainAxisAlignment.spaceBetween,
                                            children: [
                                              Text('${p['name']}',
                                                  style: const TextStyle(
                                                      fontWeight:
                                                          FontWeight.w800,
                                                      fontSize: 16)),
                                              if (p['code'] == planCode)
                                                const StatusPill('ACTIVE'),
                                            ],
                                          ),
                                          const SizedBox(height: 6),
                                          Row(
                                            crossAxisAlignment:
                                                CrossAxisAlignment.baseline,
                                            textBaseline:
                                                TextBaseline.alphabetic,
                                            children: [
                                              Text(
                                                formatInrPaise(
                                                    p['monthlyPricePaise']
                                                        as num),
                                                style: const TextStyle(
                                                    fontSize: 22,
                                                    fontWeight:
                                                        FontWeight.w900),
                                              ),
                                              Text(' /mo',
                                                  style:
                                                      TextStyle(color: muted)),
                                            ],
                                          ),
                                          Text(
                                            "Up to ${p['rosterCapacity']} permanent players · Test mode",
                                            style: TextStyle(
                                                fontSize: 12.5, color: muted),
                                          ),
                                          const SizedBox(height: 10),
                                          if (p['code'] == planCode)
                                            OutlinedButton(
                                              onPressed: null,
                                              child: const Text('Current plan'),
                                            )
                                          else
                                            ActionButton(
                                              "Select ${p['name']}",
                                              (api) async {
                                                await api.post(
                                                  '/subscriptions/teams/${widget.teamId}/change',
                                                  body: {
                                                    'planCode': p['code'],
                                                    'note': 'Test mode',
                                                  },
                                                );
                                                return 'Plan updated without charge.';
                                              },
                                              refresh: [path],
                                            ),
                                        ],
                                      ),
                                    ),
                                  ),
                              ],
                            );
                          }),
                      ],
                    ),
                ],
              ),
            ),
          );
        }),
      ),
    );
  }

  Widget _statCell(
    String label,
    String value,
    Color border,
    Color muted, {
    bool isLast = false,
    Widget? customChild,
  }) =>
      Expanded(
        child: Container(
          padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 11),
          decoration: BoxDecoration(
            border: isLast ? null : Border(right: BorderSide(color: border)),
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                label,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: TextStyle(
                  fontSize: 10,
                  fontWeight: FontWeight.w800,
                  letterSpacing: 0.4,
                  color: muted,
                ),
              ),
              const SizedBox(height: 3),
              customChild ??
                  Text(
                    value,
                    style: const TextStyle(
                        fontSize: 16, fontWeight: FontWeight.w800),
                  ),
            ],
          ),
        ),
      );

  Widget _meterBox(String label, String value, Color border) => Container(
        padding: const EdgeInsets.all(12),
        decoration: BoxDecoration(
          border: Border.all(color: border),
          borderRadius: BorderRadius.circular(12),
        ),
        child: Row(
          mainAxisAlignment: MainAxisAlignment.spaceBetween,
          children: [
            Text(label, style: const TextStyle(fontWeight: FontWeight.w700)),
            Text(value,
                style:
                    const TextStyle(fontSize: 15, fontWeight: FontWeight.w900)),
          ],
        ),
      );

  Widget _memberTile(Data m, Color muted) => Card(
        margin: const EdgeInsets.only(bottom: 8),
        elevation: 0,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
          child: Row(
            children: [
              TeamCrest('${m['displayName']}',
                  src: m['avatarUrl']?.toString(), size: 38),
              const SizedBox(width: 11),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      '${m['displayName']}',
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: const TextStyle(
                          fontWeight: FontWeight.w700, fontSize: 14),
                    ),
                    const SizedBox(height: 2),
                    Wrap(
                      spacing: 6,
                      runSpacing: 4,
                      crossAxisAlignment: WrapCrossAlignment.center,
                      children: [
                        Text(
                          m['permanent'] == true ? 'Permanent' : 'Guest',
                          style: TextStyle(fontSize: 12, color: muted),
                        ),
                        if (m['isBetaBot'] == true)
                          const StatusPill('Beta Bot User', outlined: true),
                      ],
                    ),
                  ],
                ),
              ),
              const SizedBox(width: 8),
              RoleTag('${m['role']}'),
            ],
          ),
        ),
      );
}

class RequestsList extends StatelessWidget {
  final String id;
  const RequestsList(this.id, {super.key});

  @override
  Widget build(BuildContext context) {
    final path = '/teams/$id/invitations';
    return Remote(path, (data) {
      final requests = rows(data)
          .where((r) => r['kind'] == 'APPLICATION' && r['status'] == 'PENDING')
          .toList();
      if (requests.isEmpty) {
        return const Panel([
          Icon(Icons.inbox_outlined, size: 24),
          TitleText('Pending membership requests'),
          Text('All requests reviewed.'),
        ]);
      }
      return Column(
        children: [
          for (final r in requests)
            Panel([
              Remote("/players/${r['userId']}",
                  (p) => Text("${p['displayName']} · ${p['publicPlayerId']}")),
              if ((r['message'] ?? '').toString().trim().isNotEmpty)
                Text('${r['message']}'),
              Wrap(spacing: 8, children: [
                for (final accept in [true, false])
                  ActionButton(accept ? 'Approve' : 'Decline', (api) async {
                    await api.post("/teams/invitations/${r['id']}/respond",
                        body: {'accept': accept});
                    return 'Decision saved.';
                  }, refresh: [path, '/teams/$id', '/teams/mine']),
              ]),
            ]),
        ],
      );
    });
  }
}

class Requests extends StatelessWidget {
  final String id;
  const Requests(this.id, {super.key});
  @override
  Widget build(BuildContext context) => RequestsList(id);
}
