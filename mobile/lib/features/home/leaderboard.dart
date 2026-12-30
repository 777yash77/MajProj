import 'dart:async';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import '../../core/widgets.dart';
import '../../core/motion.dart';
import 'club.dart';

class ArenaBoard extends StatefulWidget {
  const ArenaBoard({super.key});
  @override
  State<ArenaBoard> createState() => _ArenaBoardState();
}

class _ArenaBoardState extends State<ArenaBoard> {
  String? season;
  String scope = 'DISTRICT', tier = '', q = '';
  int offset = 0;
  Timer? debounce;
  final search = TextEditingController();
  final scroll = ScrollController();
  @override
  void dispose() {
    debounce?.cancel();
    search.dispose();
    scroll.dispose();
    super.dispose();
  }

  void reset(VoidCallback change) {
    setState(() {
      change();
      offset = 0;
    });
    if (scroll.hasClients) scroll.jumpTo(0);
  }

  @override
  Widget build(BuildContext context) => Remote('/standings/seasons', (seasons) {
        final available = rows(seasons);
        if (available.isEmpty)
          return const Panel([Text('No team seasons available yet.')]);
        final active = available.where((s) => s['id'] == season).firstOrNull ??
            available.first;
        final path = Uri(path: '/standings/board', queryParameters: {
          'seasonId': active['id'],
          'scope': scope,
          'tier': tier,
          'q': q,
          'offset': '$offset'
        }).toString();
        return CustomScrollView(
            controller: scroll,
            keyboardDismissBehavior: ScrollViewKeyboardDismissBehavior.onDrag,
            slivers: [
              SliverToBoxAdapter(
                  child: Padding(
                      padding: const EdgeInsets.all(16),
                      child: Column(
                          crossAxisAlignment: CrossAxisAlignment.stretch,
                          children: [
                            Choice(
                                'Season · team sport',
                                {
                                  for (final s in available)
                                    s['id'] as String:
                                        "${s['name']} · ${s['formatName']} · ${s['districtName']}"
                                },
                                active['id'],
                                (value) => reset(() => season = value)),
                            const SizedBox(height: 12),
                            Wrap(spacing: 6, children: [
                              for (final v in const [
                                'District',
                                'State',
                                'National'
                              ])
                                ChoiceChip(
                                    label: Text(v),
                                    selected: scope == v.toUpperCase(),
                                    onSelected: (_) =>
                                        reset(() => scope = v.toUpperCase()))
                            ]),
                            const SizedBox(height: 12),
                            TextField(
                                controller: search,
                                maxLength: 140,
                                decoration: const InputDecoration(
                                    counterText: '',
                                    prefixIcon: Icon(Icons.search),
                                    hintText: 'Find a team or ID'),
                                onChanged: (v) {
                                  debounce?.cancel();
                                  debounce = Timer(
                                      const Duration(milliseconds: 260),
                                      () => reset(() => q = v.trim()));
                                }),
                            const SizedBox(height: 12),
                            Choice(
                                'Tier',
                                const {
                                  '': 'All tiers',
                                  'BRONZE': 'Bronze',
                                  'SILVER': 'Silver',
                                  'GOLD': 'Gold',
                                  'PLATINUM': 'Platinum',
                                  'DIAMOND': 'Diamond'
                                },
                                tier,
                                (v) => reset(() => tier = v)),
                            ExpansionTile(
                                tilePadding: EdgeInsets.zero,
                                title: const Text('How rankings work'),
                                children: [
                                  Text(
                                      "Play ${active['provisionalMinFixtures']} verified assigned matches to rank. Scores reflect results, opponents, recent form and activity. National and state views compare seasons with the same dates and sport format."),
                                  Padding(
                                      padding: const EdgeInsets.symmetric(
                                          vertical: 12),
                                      child: Wrap(spacing: 12, children: [
                                        for (final t in [
                                          'BRONZE',
                                          'SILVER',
                                          'GOLD',
                                          'PLATINUM',
                                          'DIAMOND'
                                        ])
                                          RankBadge(t,
                                              size: 32, showLabel: false)
                                      ]))
                                ])
                          ]))),
              SliverToBoxAdapter(
                  child: Remote(path, (data) {
                final page = rows(data['rows']), extra = rows(data['outside']);
                final own = [...page.where((r) => r['mine'] == true), ...extra];
                return Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 16),
                    child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(page.isEmpty
                              ? 'No eligible teams in this view'
                              : "${offset + 1}–${offset + page.length} of ${data['total']} teams"),
                          for (final r in own)
                            TextButton(
                                onPressed: r['position'] == null
                                    ? null
                                    : () {
                                        search.clear();
                                        debounce?.cancel();
                                        reset(() {
                                          q = '';
                                          tier = '';
                                        });
                                        setState(() => offset =
                                            (r['position'] as int) - 1);
                                      },
                                child: Text(
                                    "${r['teamName']} · ${r['position'] == null ? 'Provisional' : "Jump to #${r['position']}"}")),
                          if (extra.isNotEmpty)
                            const Text('Your teams outside this page'),
                          for (final r in extra) ArenaTeam(row: r),
                        ]));
              })),
              BoardResults(
                  path: path,
                  offset: offset,
                  move: (n) {
                    setState(() => offset = n);
                    if (scroll.hasClients) scroll.jumpTo(0);
                  })
            ]);
      });
}

class BoardResults extends ConsumerWidget {
  final String path;
  final int offset;
  final ValueChanged<int> move;
  const BoardResults(
      {super.key,
      required this.path,
      required this.offset,
      required this.move});
  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final state = ref.watch(resources(path));
    final data = state.valueOrNull;
    if (data == null) return const SliverToBoxAdapter(child: SizedBox.shrink());
    final page = rows(data['rows']);
    return SliverPadding(
        padding: const EdgeInsets.all(16),
        sliver: SliverList.builder(
            itemCount: page.length + 1,
            itemBuilder: (context, i) {
              if (i < page.length)
                return ArenaTeam(
                    key: ValueKey(page[i]['teamId']), row: page[i]);
              return Wrap(spacing: 8, children: [
                if (offset > 0)
                  OutlinedButton(
                      onPressed: () => move(offset > 100 ? offset - 100 : 0),
                      child: const Text('Previous ranks')),
                if (offset + page.length < data['total'])
                  FilledButton(
                      onPressed: () => move(offset + page.length),
                      child: const Text('… Next 100 teams'))
              ]);
            }));
  }
}

class ArenaTeam extends StatelessWidget {
  final Data row;
  const ArenaTeam({super.key, required this.row});
  @override
  Widget build(BuildContext context) {
    final r = row;
    final medal = (r['position'] ?? 1000) <= 3;
    return Panel([
      Wrap(
          spacing: 12,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            if (r['tier'] != null) RankBadge(r['tier'], size: medal ? 46 : 27),
            Text(r['position'] == null ? 'Provisional' : "#${r['position']}",
                style: Theme.of(context).textTheme.titleLarge),
            if (r['mine'] == true) const Chip(label: Text('Your team')),
          ]),
      InkWell(
          onTap: () => Navigator.push(context,
              MaterialPageRoute(builder: (_) => TeamDetailScreen(r['teamId']))),
          child: TitleText(r['teamName'])),
      Text(
          "${r['district']} · ${(r['score'] as num).toStringAsFixed(2)} points"),
      Text(
          "${r['games']} games · ${r['wins']}W ${r['draws']}D ${r['losses']}L · ${(r['winRate'] as num).toStringAsFixed(1)}% wins"),
      if (r['form'] != null) Text("Recent · ${r['form']}"),
      if (r['previousPosition'] != null)
        Text("Previously #${r['previousPosition']}")
    ]);
  }
}
