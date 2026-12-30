import '../../core/match_icon.dart';
import 'dart:async';
import 'package:material_ui/material_ui.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import '../../core/widgets.dart';
import '../../core/config.dart';
import '../auth/auth_provider.dart';
import '../onboarding/setup.dart' show sports;
import 'messages.dart' show Compose;

String _sportAsset(String? raw) {
  switch ((raw ?? '').toUpperCase()) {
    case 'FOOTBALL':
      return 'assets/FOOTBALL.webp';
    case 'CRICKET':
      return 'assets/CRICKET.webp';
    case 'VOLLEYBALL':
      return 'assets/VOLLEYBALL.webp';
    case 'BASKETBALL':
      return 'assets/BASKETBALL.webp';
    case 'BADMINTON':
      return 'assets/BADMINTON.webp';
    case 'TENNIS':
      return 'assets/TENNIS.webp';
    case 'TABLE_TENNIS':
      return 'assets/pitch1.webp';
    default:
      return 'assets/pitch0.webp';
  }
}

IconData _sportIcon(String? raw) {
  switch ((raw ?? '').toUpperCase()) {
    case 'FOOTBALL':
      return Icons.sports_soccer;
    case 'CRICKET':
      return Icons.sports_cricket;
    case 'VOLLEYBALL':
      return Icons.sports_volleyball;
    case 'BASKETBALL':
      return Icons.sports_basketball;
    case 'BADMINTON':
    case 'TENNIS':
      return Icons.sports_tennis;
    case 'TABLE_TENNIS':
      return Icons.sports_tennis_outlined;
    case 'HOCKEY':
      return Icons.sports_hockey;
    default:
      return Icons.bolt;
  }
}

({String label, IconData icon, Color color}) _postTypeMeta(String? raw) {
  switch ((raw ?? '').toUpperCase()) {
    case 'RECRUITMENT':
      return (
        label: 'Recruitment',
        icon: Icons.campaign_outlined,
        color: const Color(0xff146e44),
      );
    case 'INVITATION':
      return (
        label: 'Match Invite',
        icon: Icons.sports_kabaddi_outlined,
        color: const Color(0xff606060),
      );
    case 'HIGHLIGHT':
      return (
        label: 'Highlight',
        icon: Icons.movie_filter_outlined,
        color: const Color(0xff4b4b4b),
      );
    case 'RESULT':
      return (
        label: 'Match Result',
        icon: Icons.emoji_events_outlined,
        color: const Color(0xffb45309),
      );
    case 'TRAINING':
      return (
        label: 'Training',
        icon: Icons.bolt,
        color: const Color(0xff525252),
      );
    case 'VENUE':
      return (
        label: 'Venue Tip',
        icon: Icons.place_outlined,
        color: const Color(0xff0f766e),
      );
    case 'ANNOUNCEMENT':
      return (
        label: 'Announcement',
        icon: Icons.notifications_outlined,
        color: const Color(0xffbe123c),
      );
    case 'ACHIEVEMENT':
      return (
        label: 'Achievement',
        icon: Icons.military_tech_outlined,
        color: const Color(0xffb45309),
      );
    case 'OPINION':
      return (
        label: 'Discussion',
        icon: Icons.forum_outlined,
        color: const Color(0xff545454),
      );
    default:
      return (
        label: 'Update',
        icon: Icons.article_outlined,
        color: const Color(0xff545454),
      );
  }
}

({String text, List<String> tags}) _parsePostCopy(String? raw) {
  final safe = (raw ?? '')
      .replaceAll(RegExp(r'\s*\[[0-9a-zA-Z_-]{1,8}\]\s*$'), '')
      .replaceAll(
          RegExp(r'\s*\(synthetic demo post\)\.?', caseSensitive: false), '')
      .trim();
  final tags = <String>[];
  final seen = <String>{};
  final cleaned = safe
      .replaceAllMapped(RegExp(r'#([A-Za-z0-9_]+)'), (m) {
        final t = m.group(1) ?? '';
        if (t.isNotEmpty && seen.add(t.toLowerCase()) && tags.length < 5) {
          tags.add(t);
        }
        return '';
      })
      .replaceAll(RegExp(r'\s{2,}'), ' ')
      .trim();
  return (text: cleaned.isEmpty ? safe : cleaned, tags: tags);
}

String _relativeTime(dynamic iso) {
  final dt = DateTime.tryParse(iso?.toString() ?? '')?.toUtc();
  if (dt == null) return localTime(iso);
  final diff = DateTime.now().toUtc().difference(dt);
  if (diff.isNegative) return localTime(iso);
  if (diff.inMinutes < 1) return 'Just now';
  if (diff.inMinutes < 60) return '${diff.inMinutes}m ago';
  if (diff.inHours < 24) return '${diff.inHours}h ago';
  if (diff.inDays < 14) return '${diff.inDays}d ago';
  return localTime(iso);
}

class Community extends ConsumerStatefulWidget {
  final String initialSection;
  const Community({super.key, this.initialSection = 'FEED'});
  @override
  ConsumerState<Community> createState() => _Community();
}

class _Community extends ConsumerState<Community> {
  late String section = widget.initialSection;
  String category = 'FOR_YOU', sport = '', query = '';
  final posts = <Data>[];
  int generation = 0;
  bool busy = false, more = true;
  String? error;
  Timer? timer;
  final scroll = ScrollController();
  final pending = <String>{};

  @override
  void initState() {
    super.initState();
    fetch();
  }

  @override
  void dispose() {
    timer?.cancel();
    scroll.dispose();
    super.dispose();
  }

  String get _effectiveAudience =>
      (section == 'RECRUITMENT' || section == 'MATCHDAY' || section == 'CLIPS')
          ? 'LATEST'
          : category;

  List<Data> get _visiblePosts {
    if (section == 'RECRUITMENT') {
      return posts
          .where((p) =>
              p['postType'] == 'RECRUITMENT' || p['postType'] == 'INVITATION')
          .toList();
    }
    if (section == 'MATCHDAY') {
      return posts
          .where((p) =>
              p['postType'] == 'RESULT' ||
              p['postType'] == 'HIGHLIGHT' ||
              p['postType'] == 'TRAINING' ||
              p['postType'] == 'ACHIEVEMENT')
          .toList();
    }
    if (section == 'CLIPS') {
      int rank(Data p) {
        if ((p['photoDescription'] ?? '').toString().isNotEmpty) return 0;
        if (p['postType'] == 'HIGHLIGHT') return 1;
        if (p['postType'] == 'RESULT') return 2;
        if (p['postType'] == 'TRAINING') return 3;
        return 4;
      }

      return [...posts]..sort((a, b) => rank(a).compareTo(rank(b)));
    }
    return posts;
  }

  Future<void> fetch({bool reset = false}) async {
    if (reset) {
      generation++;
      more = true;
      if (scroll.hasClients) scroll.jumpTo(0);
    } else if (busy || !more) {
      return;
    }
    final gen = generation;
    setState(() {
      busy = true;
      error = null;
      if (reset) posts.clear();
    });
    try {
      final result =
          rows(await ref.read(apiClientProvider).get('/posts', query: {
        'audience': _effectiveAudience,
        'sport': sport,
        'q': query,
        if (posts.isNotEmpty) 'before': posts.last['cursor'],
      }));
      if (!mounted || generation != gen) return;
      final known = posts.map((p) => p['id']).toSet();
      setState(() {
        posts.addAll(result.where((p) => known.add(p['id'])));
        more = result.length == 20;
      });
    } catch (e) {
      if (mounted && generation == gen) setState(() => error = errorText(e));
    } finally {
      if (mounted && generation == gen) setState(() => busy = false);
    }
  }

  Future<void> react(Data p, String action, String key, {bool? forceOn}) async {
    final id = p['id'] as String;
    final opKey = '$id:$action';
    if (!pending.add(opKey)) return;
    final enabled = forceOn ?? (p[key] != true);
    if (forceOn == true && p[key] == true) {
      pending.remove(opKey);
      return;
    }
    void apply(bool value, {bool? followsYou, bool? mutual}) {
      p[key] = value;
      if (action == 'like') p['likes'] = (p['likes'] as int) + (value ? 1 : -1);
      if (action == 'follow') {
        for (final other in posts.where((o) =>
            o['authorUserId'] == p['authorUserId'] &&
            o['authorKind'] == p['authorKind'])) {
          other['following'] = value;
          if (followsYou != null) other['followsYou'] = followsYou;
          other['mutual'] = mutual ?? (value && other['followsYou'] == true);
        }
      }
    }

    setState(() => apply(enabled));
    try {
      final r = await ref
          .read(apiClientProvider)
          .put('/posts/$id/$action?enabled=$enabled', {});
      if (mounted) {
        setState(() {
          if (action == 'follow') {
            apply(
              (r['isFollowing'] ?? r['enabled']) == true,
              followsYou: r['followsYou'] as bool?,
              mutual: r['mutual'] as bool?,
            );
          } else {
            p[key] = r['enabled'];
          }
          p['likes'] = r['likes'];
        });
      }
    } catch (e) {
      if (mounted) {
        setState(() => apply(!enabled));
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(errorText(e))));
      }
    } finally {
      pending.remove(opKey);
    }
  }

  void _openCommentsSheet(Data post) {
    showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      showDragHandle: true,
      builder: (_) => Padding(
        padding: EdgeInsets.only(
          bottom: MediaQuery.viewInsetsOf(context).bottom,
        ),
        child: SizedBox(
          height: MediaQuery.sizeOf(context).height * 0.62,
          child: _CommentsSheet(
            post: post,
            onUpdate: () {
              if (mounted) setState(() {});
            },
          ),
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final visible = _visiblePosts;
    final cs = Theme.of(context).colorScheme;
    return Column(
      children: [
        // Dedicated Community section switcher
        Padding(
          padding: const EdgeInsets.fromLTRB(12, 8, 12, 4),
          child: SingleChildScrollView(
            scrollDirection: Axis.horizontal,
            child: Row(
              children: [
                for (final sec in const [
                  ('FEED', 'Feed', Icons.home_outlined),
                  ('CLIPS', 'Clips', Icons.video_collection_outlined),
                  ('RECRUITMENT', 'Recruit', Icons.campaign_outlined),
                  ('MATCHDAY', 'Matchday', Icons.emoji_events_outlined),
                ])
                  Padding(
                    padding: const EdgeInsets.only(right: 5),
                    child: ChoiceChip(
                      visualDensity: VisualDensity.compact,
                      labelPadding: const EdgeInsets.symmetric(horizontal: 4),
                      avatar: Icon(
                        sec.$3,
                        size: 14,
                        color: section == sec.$1 ? cs.onPrimary : cs.onSurface,
                      ),
                      label: Text(
                        sec.$2,
                        style: const TextStyle(fontSize: 12.5),
                      ),
                      selected: section == sec.$1,
                      showCheckmark: false,
                      selectedColor: cs.primary,
                      labelStyle: TextStyle(
                        fontWeight: FontWeight.w700,
                        color: section == sec.$1 ? cs.onPrimary : cs.onSurface,
                      ),
                      onSelected: (_) {
                        setState(() => section = sec.$1);
                        fetch(reset: true);
                      },
                    ),
                  ),
              ],
            ),
          ),
        ),

        if (section == 'FEED')
          SizedBox(
            height: 44,
            child: ListView(
              scrollDirection: Axis.horizontal,
              padding: const EdgeInsets.symmetric(horizontal: 12),
              children: [
                for (final key in [
                  'FOR_YOU',
                  'LATEST',
                  'FOLLOWING',
                  'DISTRICT',
                  'STATE',
                  'NATIONAL',
                  'SAVED',
                ])
                  Padding(
                    padding: const EdgeInsets.only(right: 6),
                    child: ChoiceChip(
                      visualDensity: VisualDensity.compact,
                      label: Text(key.replaceAll('_', ' ')),
                      selected: key == category,
                      onSelected: (_) {
                        category = key;
                        fetch(reset: true);
                      },
                    ),
                  ),
              ],
            ),
          ),

        // Compact search / sport / compose bar
        Padding(
          padding: const EdgeInsets.fromLTRB(12, 4, 12, 6),
          child: Row(
            children: [
              Expanded(
                flex: 3,
                child: Field('Search #tags', query, (v) {
                  timer?.cancel();
                  timer = Timer(const Duration(milliseconds: 280), () {
                    query = v;
                    fetch(reset: true);
                  });
                }),
              ),
              const SizedBox(width: 8),
              Expanded(
                flex: 2,
                child: Choice(
                  'Sport',
                  {
                    '': 'All',
                    for (final key in sports.keys) key: sportLabel(key)
                  },
                  sport,
                  (v) {
                    sport = v;
                    fetch(reset: true);
                  },
                ),
              ),
              IconButton(
                tooltip: 'Publish',
                icon: const Icon(Icons.edit_outlined),
                onPressed: () async {
                  final audience = ['NATIONAL', 'STATE'].contains(category)
                      ? category
                      : 'DISTRICT';
                  final saved = await Navigator.push(
                    context,
                    MaterialPageRoute(builder: (_) => Compose(audience)),
                  );
                  if (mounted && saved == true) {
                    category = audience;
                    fetch(reset: true);
                  }
                },
              ),
            ],
          ),
        ),

        // Main body: vertical Reels-style Clips or structured Feed list
        Expanded(
          child: section == 'CLIPS'
              ? _ClipsFeed(
                  clips: visible,
                  loading: busy,
                  error: error,
                  pending: pending,
                  onRetry: () => fetch(reset: true),
                  onReact: react,
                  onComment: _openCommentsSheet,
                  onTagTap: (tag) {
                    setState(() {
                      section = 'FEED';
                      query = tag;
                    });
                    fetch(reset: true);
                  },
                )
              : RefreshIndicator(
                  onRefresh: () => fetch(reset: true),
                  child: NotificationListener<ScrollNotification>(
                    onNotification: (n) {
                      if (n.metrics.extentAfter < 420 &&
                          error == null &&
                          !busy &&
                          more) {
                        scheduleMicrotask(() {
                          if (mounted) fetch();
                        });
                      }
                      return false;
                    },
                    child: ListView.builder(
                      controller: scroll,
                      physics: const AlwaysScrollableScrollPhysics(),
                      padding: const EdgeInsets.fromLTRB(12, 4, 12, 20),
                      itemCount: visible.length + 1,
                      itemBuilder: (_, i) {
                        if (i == visible.length) {
                          if (busy) return const LinearProgressIndicator();
                          if (error != null) {
                            return Center(
                              child: TextButton(
                                onPressed: fetch,
                                child: Text('$error · Retry'),
                              ),
                            );
                          }
                          if (visible.isEmpty) {
                            return const Padding(
                              padding: EdgeInsets.all(24),
                              child: Center(
                                child: Text('No posts in this section yet.'),
                              ),
                            );
                          }
                          return more
                              ? TextButton(
                                  onPressed: fetch,
                                  child: const Text('Load more'),
                                )
                              : const SizedBox.shrink();
                        }
                        final p = visible[i];
                        return _PostCard(
                          key: ValueKey(p['id']),
                          post: p,
                          followBusy: pending.contains("${p['id']}:follow"),
                          onReact: (action, key) => react(p, action, key),
                          onOpenClips: () => setState(() => section = 'CLIPS'),
                          onTagTap: (tag) {
                            query = tag;
                            fetch(reset: true);
                          },
                          onReport: () async {
                            try {
                              await ref.read(apiClientProvider).post(
                                '/reports',
                                body: {
                                  'targetType': 'POST',
                                  'targetId': p['id'],
                                  'reasonCode': 'COMMUNITY',
                                },
                              );
                              if (mounted) setState(() => posts.remove(p));
                            } catch (e) {
                              if (context.mounted) {
                                ScaffoldMessenger.of(context).showSnackBar(
                                  SnackBar(content: Text(errorText(e))),
                                );
                              }
                            }
                          },
                          onUpdate: () => setState(() {}),
                        );
                      },
                    ),
                  ),
                ),
        ),
      ],
    );
  }
}

class _PostCard extends StatelessWidget {
  final Data post;
  final bool followBusy;
  final void Function(String action, String key) onReact;
  final VoidCallback onOpenClips;
  final void Function(String tag) onTagTap;
  final VoidCallback onReport;
  final VoidCallback onUpdate;
  const _PostCard({
    super.key,
    required this.post,
    required this.followBusy,
    required this.onReact,
    required this.onOpenClips,
    required this.onTagTap,
    required this.onReport,
    required this.onUpdate,
  });

  @override
  Widget build(BuildContext context) {
    final p = post;
    final meta = _postTypeMeta(p['postType'] as String?);
    final copy = _parsePostCopy(p['body'] as String?);
    final hasPhoto = (p['photoDescription'] ?? '').toString().isNotEmpty;
    final showBackdrop = !hasPhoto &&
        (p['postType'] == 'HIGHLIGHT' || p['postType'] == 'RESULT');
    final cs = Theme.of(context).colorScheme;
    final dark = Theme.of(context).brightness == Brightness.dark;

    return Card(
      margin: const EdgeInsets.only(bottom: 12),
      elevation: 0,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(16),
        side: BorderSide(color: cs.outlineVariant.withValues(alpha: 0.7)),
      ),
      child: Padding(
        padding: const EdgeInsets.all(14),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Row(
              children: [
                TeamCrest('${p['authorName'] ?? 'P'}', size: 38),
                const SizedBox(width: 10),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Wrap(
                        spacing: 6,
                        crossAxisAlignment: WrapCrossAlignment.center,
                        children: [
                          Text(
                            '${p['authorName'] ?? ''}',
                            style: const TextStyle(
                              fontWeight: FontWeight.w800,
                              fontSize: 15,
                            ),
                          ),
                          if (p['isBetaBot'] == true)
                            Container(
                              padding: const EdgeInsets.symmetric(
                                  horizontal: 6, vertical: 2),
                              decoration: BoxDecoration(
                                color: cs.surfaceContainerHighest,
                                borderRadius: BorderRadius.circular(999),
                              ),
                              child: const Text(
                                'Beta Bot User',
                                style: TextStyle(
                                  fontSize: 10,
                                  fontWeight: FontWeight.w700,
                                ),
                              ),
                            ),
                        ],
                      ),
                      Text(
                        "${_relativeTime(p['createdAt'])} · ${p['audience'] ?? 'DISTRICT'}",
                        style: Theme.of(context).textTheme.bodySmall,
                      ),
                    ],
                  ),
                ),
                if (p['mine'] != true)
                  TextButton(
                    onPressed: followBusy
                        ? null
                        : () => onReact('follow', 'following'),
                    style: (p['followsYou'] == true && p['following'] != true)
                        ? TextButton.styleFrom(
                            backgroundColor: const Color(0xffff856c),
                            foregroundColor: const Color(0xff0d0d0d),
                            padding: const EdgeInsets.symmetric(horizontal: 12),
                            minimumSize: const Size(0, 34),
                          )
                        : TextButton.styleFrom(
                            padding: const EdgeInsets.symmetric(horizontal: 10),
                            minimumSize: const Size(0, 34),
                          ),
                    child: Text(
                      followActionText(
                        p['following'] == true,
                        p['followsYou'] == true,
                      ),
                      style: const TextStyle(fontWeight: FontWeight.w700),
                    ),
                  ),
              ],
            ),
            const SizedBox(height: 10),

            // Category + sport pill row
            Wrap(
              spacing: 6,
              runSpacing: 6,
              children: [
                Container(
                  padding:
                      const EdgeInsets.symmetric(horizontal: 9, vertical: 4),
                  decoration: BoxDecoration(
                    color: meta.color.withValues(alpha: dark ? 0.24 : 0.12),
                    borderRadius: BorderRadius.circular(999),
                  ),
                  child: Row(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      Icon(meta.icon,
                          size: 13, color: dark ? Colors.white : meta.color),
                      const SizedBox(width: 4),
                      Text(
                        meta.label,
                        style: TextStyle(
                          fontSize: 11,
                          fontWeight: FontWeight.w800,
                          color: dark ? Colors.white : meta.color,
                        ),
                      ),
                    ],
                  ),
                ),
                Container(
                  padding:
                      const EdgeInsets.symmetric(horizontal: 9, vertical: 4),
                  decoration: BoxDecoration(
                    border: Border.all(
                        color: cs.outlineVariant.withValues(alpha: 0.9)),
                    borderRadius: BorderRadius.circular(999),
                  ),
                  child: Row(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      Icon(_sportIcon(p['sportCode'] as String?), size: 13),
                      const SizedBox(width: 4),
                      Text(
                        sportLabel(p['sportCode'] as String?),
                        style: const TextStyle(
                          fontSize: 11,
                          fontWeight: FontWeight.w700,
                        ),
                      ),
                    ],
                  ),
                ),
              ],
            ),
            const SizedBox(height: 10),

            Text(
              copy.text,
              style: const TextStyle(fontSize: 14.5, height: 1.48),
            ),

            if (copy.tags.isNotEmpty) ...[
              const SizedBox(height: 8),
              Wrap(
                spacing: 6,
                runSpacing: 4,
                children: [
                  for (final tag in copy.tags)
                    InkWell(
                      onTap: () => onTagTap(tag),
                      borderRadius: BorderRadius.circular(999),
                      child: Container(
                        padding: const EdgeInsets.symmetric(
                            horizontal: 8, vertical: 3),
                        decoration: BoxDecoration(
                          border: Border.all(
                              color: cs.outlineVariant.withValues(alpha: 0.8)),
                          borderRadius: BorderRadius.circular(999),
                        ),
                        child: Text(
                          '#$tag',
                          style: TextStyle(
                            fontSize: 11.5,
                            fontWeight: FontWeight.w700,
                            color: cs.primary,
                          ),
                        ),
                      ),
                    ),
                ],
              ),
            ],

            if (hasPhoto) ...[
              const SizedBox(height: 10),
              ClipRRect(
                borderRadius: BorderRadius.circular(12),
                child: Image.network(
                  "${AppConfig.apiBaseUrl}/posts/${p['id']}/photo",
                  cacheWidth: 640,
                  height: 190,
                  fit: BoxFit.cover,
                  semanticLabel: p['photoDescription'],
                  errorBuilder: (_, __, ___) =>
                      Text('${p['photoDescription']}'),
                ),
              ),
            ] else if (showBackdrop) ...[
              const SizedBox(height: 10),
              InkWell(
                onTap: onOpenClips,
                borderRadius: BorderRadius.circular(12),
                child: ClipRRect(
                  borderRadius: BorderRadius.circular(12),
                  child: SizedBox(
                    height: 132,
                    child: Stack(
                      fit: StackFit.expand,
                      children: [
                        Image(
                          image: ResizeImage(
                            AssetImage(_sportAsset(p['sportCode'] as String?)),
                            width: 480,
                          ),
                          fit: BoxFit.cover,
                        ),
                        const DecoratedBox(
                          decoration: BoxDecoration(
                            gradient: LinearGradient(
                              begin: Alignment.topCenter,
                              end: Alignment.bottomCenter,
                              colors: [Color(0x220f0f0f), Color(0xBD0f0f0f)],
                            ),
                          ),
                        ),
                        Positioned(
                          left: 12,
                          right: 12,
                          bottom: 10,
                          child: Row(
                            children: [
                              Container(
                                padding: const EdgeInsets.symmetric(
                                    horizontal: 9, vertical: 4),
                                decoration: BoxDecoration(
                                  color: const Color(0x990f0f0f),
                                  borderRadius: BorderRadius.circular(999),
                                ),
                                child: const Text(
                                  'Watch in Clips · Demo visual',
                                  style: TextStyle(
                                    color: Colors.white,
                                    fontSize: 11,
                                    fontWeight: FontWeight.w700,
                                  ),
                                ),
                              ),
                              const Spacer(),
                              Container(
                                width: 34,
                                height: 34,
                                decoration: const BoxDecoration(
                                  color: Color(0xffff856c),
                                  shape: BoxShape.circle,
                                ),
                                child: const Icon(
                                  Icons.play_arrow,
                                  size: 20,
                                  color: Color(0xff0d0d0d),
                                ),
                              ),
                            ],
                          ),
                        ),
                      ],
                    ),
                  ),
                ),
              ),
            ],

            const SizedBox(height: 8),
            const Divider(height: 1),
            const SizedBox(height: 4),

            // Compact action strip
            Row(
              children: [
                TextButton.icon(
                  onPressed: () => onReact('like', 'liked'),
                  style: TextButton.styleFrom(
                    visualDensity: VisualDensity.compact,
                    foregroundColor: p['liked'] == true
                        ? const Color(0xffc33624)
                        : cs.onSurfaceVariant,
                  ),
                  icon: QuickReveal(
                      key: ValueKey(p['liked']),
                      pop: true,
                      child: p['liked'] == true
                          ? const Icon(Icons.favorite, size: 19)
                          : const MatchIcon(MatchSymbol.heart, size: 19)),
                  label: Text("${p['likes']}"),
                ),
                IconButton(
                  tooltip: 'Bookmark',
                  visualDensity: VisualDensity.compact,
                  onPressed: () => onReact('bookmark', 'saved'),
                  icon: QuickReveal(
                      key: ValueKey(p['saved']),
                      pop: true,
                      child: p['saved'] == true
                          ? Icon(Icons.bookmark, size: 20, color: cs.primary)
                          : const MatchIcon(MatchSymbol.bookmark, size: 20)),
                ),
                IconButton(
                  tooltip: 'Open in Clips',
                  visualDensity: VisualDensity.compact,
                  onPressed: onOpenClips,
                  icon: const Icon(Icons.video_collection_outlined, size: 19),
                ),
                IconButton(
                  tooltip: 'Copy post',
                  visualDensity: VisualDensity.compact,
                  onPressed: () => Clipboard.setData(
                    ClipboardData(text: "${p['authorName']} · ${p['body']}"),
                  ),
                  icon: const Icon(Icons.share_outlined, size: 18),
                ),
                const Spacer(),
                if (p['mine'] != true)
                  TextButton(
                    onPressed: onReport,
                    style: TextButton.styleFrom(
                      visualDensity: VisualDensity.compact,
                    ),
                    child: const Text('Report', style: TextStyle(fontSize: 12)),
                  ),
              ],
            ),

            Discussion(p, onUpdate, key: ValueKey('disc-${p['id']}')),
          ],
        ),
      ),
    );
  }
}

class _ClipsFeed extends StatefulWidget {
  final List<Data> clips;
  final bool loading;
  final String? error;
  final Set<String> pending;
  final VoidCallback onRetry;
  final Future<void> Function(Data p, String action, String key,
      {bool? forceOn}) onReact;
  final void Function(Data p) onComment;
  final void Function(String tag) onTagTap;
  const _ClipsFeed({
    required this.clips,
    required this.loading,
    required this.error,
    required this.pending,
    required this.onRetry,
    required this.onReact,
    required this.onComment,
    required this.onTagTap,
  });

  @override
  State<_ClipsFeed> createState() => _ClipsFeedState();
}

class _ClipsFeedState extends State<_ClipsFeed>
    with SingleTickerProviderStateMixin {
  final _page = PageController();
  late final AnimationController _ken = AnimationController(
    vsync: this,
    duration: const Duration(seconds: 8),
  );
  int _active = 0;
  bool _paused = false;
  bool _burst = false;

  @override
  void initState() {
    super.initState();
    _ken.repeat(reverse: true);
  }

  @override
  void dispose() {
    _ken.dispose();
    _page.dispose();
    super.dispose();
  }

  void _togglePause() {
    setState(() {
      _paused = !_paused;
      if (_paused) {
        _ken.stop();
      } else {
        _ken.repeat(reverse: true);
      }
    });
  }

  @override
  Widget build(BuildContext context) {
    if (widget.loading && widget.clips.isEmpty) {
      return const Center(child: CircularProgressIndicator());
    }
    if (widget.error != null && widget.clips.isEmpty) {
      return Center(
        child: TextButton(
          onPressed: widget.onRetry,
          child: Text('${widget.error} · Retry'),
        ),
      );
    }
    if (widget.clips.isEmpty) {
      return const Center(child: Text('No clips match these filters yet.'));
    }
    final reduceMotion = MediaQuery.disableAnimationsOf(context);
    if (reduceMotion && _ken.isAnimating) {
      _ken.stop();
    }

    return Padding(
      padding: const EdgeInsets.fromLTRB(12, 2, 12, 12),
      child: ClipRRect(
        borderRadius: BorderRadius.circular(20),
        child: PageView.builder(
          controller: _page,
          scrollDirection: Axis.vertical,
          itemCount: widget.clips.length,
          onPageChanged: (idx) => setState(() => _active = idx),
          itemBuilder: (_, idx) {
            final clip = widget.clips[idx];
            final copy = _parsePostCopy(clip['body'] as String?);
            final meta = _postTypeMeta(clip['postType'] as String?);
            final hasPhoto =
                (clip['photoDescription'] ?? '').toString().isNotEmpty;
            final isActive = idx == _active;

            return GestureDetector(
              onTap: _togglePause,
              onDoubleTap: () {
                setState(() => _burst = true);
                Future.delayed(const Duration(milliseconds: 680), () {
                  if (mounted) setState(() => _burst = false);
                });
                widget.onReact(clip, 'like', 'liked', forceOn: true);
              },
              child: Stack(
                fit: StackFit.expand,
                children: [
                  const DecoratedBox(
                    decoration: BoxDecoration(
                      gradient: LinearGradient(
                        begin: Alignment.topLeft,
                        end: Alignment.bottomRight,
                        colors: [
                          Color(0xff141414),
                          Color(0xff262626),
                          Color(0xff121212),
                        ],
                      ),
                    ),
                  ),
                  RepaintBoundary(
                    child: AnimatedBuilder(
                      animation: _ken,
                      builder: (_, child) {
                        final scale = (isActive && !_paused && !reduceMotion)
                            ? 1.0 + (_ken.value * 0.08)
                            : 1.0;
                        return Transform.scale(scale: scale, child: child);
                      },
                      child: hasPhoto
                          ? Image.network(
                              "${AppConfig.apiBaseUrl}/posts/${clip['id']}/photo",
                              fit: BoxFit.cover,
                              cacheWidth: 720,
                              errorBuilder: (_, __, ___) => Image(
                                image: ResizeImage(
                                  AssetImage(
                                    _sportAsset(clip['sportCode'] as String?),
                                  ),
                                  width: 600,
                                ),
                                fit: BoxFit.cover,
                              ),
                            )
                          : Image(
                              image: ResizeImage(
                                AssetImage(
                                  _sportAsset(clip['sportCode'] as String?),
                                ),
                                width: 600,
                              ),
                              fit: BoxFit.cover,
                            ),
                    ),
                  ),
                  const DecoratedBox(
                    decoration: BoxDecoration(
                      gradient: LinearGradient(
                        begin: Alignment.topCenter,
                        end: Alignment.bottomCenter,
                        stops: [0, 0.25, 0.55, 1],
                        colors: [
                          Color(0x990b0b0b),
                          Colors.transparent,
                          Color(0x550b0b0b),
                          Color(0xEB0b0b0b),
                        ],
                      ),
                    ),
                  ),
                  if (_burst && isActive)
                    const Center(
                      child: Icon(
                        Icons.favorite,
                        size: 86,
                        color: Color(0xffff4f79),
                      ),
                    ),

                  // Top bar
                  Positioned(
                    top: 12,
                    left: 12,
                    right: 12,
                    child: Row(
                      children: [
                        Flexible(
                          child: Container(
                            padding: const EdgeInsets.symmetric(
                                horizontal: 9, vertical: 5),
                            decoration: BoxDecoration(
                              color: const Color(0x990d0d0d),
                              borderRadius: BorderRadius.circular(999),
                              border: Border.all(
                                color: Colors.white.withValues(alpha: 0.2),
                              ),
                            ),
                            child: Row(
                              mainAxisSize: MainAxisSize.min,
                              children: [
                                Icon(
                                  hasPhoto
                                      ? Icons.image_outlined
                                      : Icons.video_collection_outlined,
                                  size: 13,
                                  color: Colors.white,
                                ),
                                const SizedBox(width: 5),
                                Flexible(
                                  child: Text(
                                    hasPhoto
                                        ? 'Community photo'
                                        : 'Highlight clip · Demo visual',
                                    maxLines: 1,
                                    overflow: TextOverflow.ellipsis,
                                    style: const TextStyle(
                                      color: Colors.white,
                                      fontSize: 11,
                                      fontWeight: FontWeight.w800,
                                    ),
                                  ),
                                ),
                              ],
                            ),
                          ),
                        ),
                        const SizedBox(width: 6),
                        Container(
                          padding: const EdgeInsets.symmetric(
                              horizontal: 8, vertical: 4),
                          decoration: BoxDecoration(
                            color: const Color(0x880d0d0d),
                            borderRadius: BorderRadius.circular(999),
                          ),
                          child: Text(
                            '${idx + 1} / ${widget.clips.length}',
                            style: const TextStyle(
                              color: Colors.white,
                              fontSize: 11,
                              fontWeight: FontWeight.w700,
                            ),
                          ),
                        ),
                        const SizedBox(width: 6),
                        Material(
                          color: const Color(0x990d0d0d),
                          shape: const CircleBorder(),
                          child: InkWell(
                            customBorder: const CircleBorder(),
                            onTap: _togglePause,
                            child: Padding(
                              padding: const EdgeInsets.all(6),
                              child: Icon(
                                _paused ? Icons.play_arrow : Icons.pause,
                                size: 16,
                                color: Colors.white,
                              ),
                            ),
                          ),
                        ),
                      ],
                    ),
                  ),

                  // Right glassmorphic action rail
                  Positioned(
                    right: 10,
                    bottom: 24,
                    child: Column(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        _RailAction(
                          icon: clip['liked'] == true
                              ? Icons.favorite
                              : Icons.favorite_outline,
                          label: "${clip['likes']}",
                          color: clip['liked'] == true
                              ? const Color(0xffff4f79)
                              : Colors.white,
                          onTap: () => widget.onReact(clip, 'like', 'liked'),
                        ),
                        const SizedBox(height: 12),
                        _RailAction(
                          icon: Icons.chat_bubble_outline,
                          label: "${clip['comments']}",
                          onTap: () => widget.onComment(clip),
                        ),
                        const SizedBox(height: 12),
                        _RailAction(
                          icon: clip['saved'] == true
                              ? Icons.bookmark
                              : Icons.bookmark_outline,
                          label: clip['saved'] == true ? 'Saved' : 'Save',
                          color: clip['saved'] == true
                              ? const Color(0xffff856c)
                              : Colors.white,
                          onTap: () =>
                              widget.onReact(clip, 'bookmark', 'saved'),
                        ),
                        const SizedBox(height: 12),
                        _RailAction(
                          icon: Icons.share_outlined,
                          label: 'Share',
                          onTap: () => Clipboard.setData(
                            ClipboardData(
                              text: "${clip['authorName']} · ${clip['body']}",
                            ),
                          ),
                        ),
                      ],
                    ),
                  ),

                  // Bottom author & caption scrim
                  Positioned(
                    left: 14,
                    right: 72,
                    bottom: 20,
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        Row(
                          children: [
                            TeamCrest('${clip['authorName'] ?? 'P'}', size: 34),
                            const SizedBox(width: 9),
                            Expanded(
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Wrap(
                                    spacing: 6,
                                    crossAxisAlignment:
                                        WrapCrossAlignment.center,
                                    children: [
                                      Text(
                                        '${clip['authorName'] ?? ''}',
                                        style: const TextStyle(
                                          color: Colors.white,
                                          fontWeight: FontWeight.w800,
                                          fontSize: 14,
                                        ),
                                      ),
                                      if (clip['isBetaBot'] == true)
                                        Container(
                                          padding: const EdgeInsets.symmetric(
                                              horizontal: 6, vertical: 2),
                                          decoration: BoxDecoration(
                                            color: Colors.white
                                                .withValues(alpha: 0.2),
                                            borderRadius:
                                                BorderRadius.circular(999),
                                          ),
                                          child: const Text(
                                            'Beta Bot User',
                                            style: TextStyle(
                                              color: Colors.white,
                                              fontSize: 9.5,
                                              fontWeight: FontWeight.w700,
                                            ),
                                          ),
                                        ),
                                    ],
                                  ),
                                  Text(
                                    "${_relativeTime(clip['createdAt'])} · ${clip['audience'] ?? 'DISTRICT'}",
                                    style: TextStyle(
                                      color:
                                          Colors.white.withValues(alpha: 0.78),
                                      fontSize: 11,
                                    ),
                                  ),
                                ],
                              ),
                            ),
                            if (clip['mine'] != true)
                              OutlinedButton(
                                onPressed: widget.pending
                                        .contains("${clip['id']}:follow")
                                    ? null
                                    : () => widget.onReact(
                                        clip, 'follow', 'following'),
                                style: OutlinedButton.styleFrom(
                                  foregroundColor: clip['following'] == true
                                      ? const Color(0xffff856c)
                                      : Colors.white,
                                  side: BorderSide(
                                    color: clip['following'] == true
                                        ? const Color(0xffff856c)
                                        : Colors.white.withValues(alpha: 0.6),
                                  ),
                                  minimumSize: const Size(0, 30),
                                  padding: const EdgeInsets.symmetric(
                                      horizontal: 10),
                                ),
                                child: Text(
                                  followActionText(
                                    clip['following'] == true,
                                    clip['followsYou'] == true,
                                  ),
                                  style: const TextStyle(fontSize: 11.5),
                                ),
                              ),
                          ],
                        ),
                        const SizedBox(height: 8),
                        Wrap(
                          spacing: 6,
                          runSpacing: 4,
                          children: [
                            Container(
                              padding: const EdgeInsets.symmetric(
                                  horizontal: 8, vertical: 3),
                              decoration: BoxDecoration(
                                color: meta.color.withValues(alpha: 0.85),
                                borderRadius: BorderRadius.circular(999),
                              ),
                              child: Text(
                                meta.label,
                                style: const TextStyle(
                                  color: Colors.white,
                                  fontSize: 10.5,
                                  fontWeight: FontWeight.w800,
                                ),
                              ),
                            ),
                            Container(
                              padding: const EdgeInsets.symmetric(
                                  horizontal: 8, vertical: 3),
                              decoration: BoxDecoration(
                                color: Colors.white.withValues(alpha: 0.2),
                                borderRadius: BorderRadius.circular(999),
                              ),
                              child: Text(
                                sportLabel(clip['sportCode'] as String?),
                                style: const TextStyle(
                                  color: Colors.white,
                                  fontSize: 10.5,
                                  fontWeight: FontWeight.w700,
                                ),
                              ),
                            ),
                          ],
                        ),
                        const SizedBox(height: 8),
                        Text(
                          copy.text,
                          maxLines: 3,
                          overflow: TextOverflow.ellipsis,
                          style: const TextStyle(
                            color: Colors.white,
                            fontSize: 13.5,
                            height: 1.4,
                          ),
                        ),
                        if (copy.tags.isNotEmpty) ...[
                          const SizedBox(height: 6),
                          Wrap(
                            spacing: 6,
                            children: [
                              for (final tag in copy.tags)
                                GestureDetector(
                                  onTap: () => widget.onTagTap(tag),
                                  child: Text(
                                    '#$tag',
                                    style: const TextStyle(
                                      color: Color(0xffff856c),
                                      fontWeight: FontWeight.w700,
                                      fontSize: 12,
                                    ),
                                  ),
                                ),
                            ],
                          ),
                        ],
                      ],
                    ),
                  ),
                ],
              ),
            );
          },
        ),
      ),
    );
  }
}

class _RailAction extends StatelessWidget {
  final IconData icon;
  final String label;
  final Color color;
  final VoidCallback onTap;
  const _RailAction({
    required this.icon,
    required this.label,
    required this.onTap,
    this.color = Colors.white,
  });

  @override
  Widget build(BuildContext context) => Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Material(
            color: const Color(0x880d0d0d),
            shape: CircleBorder(
              side: BorderSide(color: Colors.white.withValues(alpha: 0.2)),
            ),
            child: InkWell(
              customBorder: const CircleBorder(),
              onTap: onTap,
              child: Padding(
                padding: const EdgeInsets.all(10),
                child: Icon(icon, size: 22, color: color),
              ),
            ),
          ),
          const SizedBox(height: 3),
          Text(
            label,
            style: const TextStyle(
              color: Colors.white,
              fontSize: 11,
              fontWeight: FontWeight.w800,
            ),
          ),
        ],
      );
}

class _CommentsSheet extends ConsumerWidget {
  final Data post;
  final VoidCallback onUpdate;
  const _CommentsSheet({required this.post, required this.onUpdate});

  @override
  Widget build(BuildContext context, WidgetRef ref) => Column(
        children: [
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 16),
            child: Row(
              children: [
                Text(
                  "Comments (${post['comments']})",
                  style: Theme.of(context)
                      .textTheme
                      .titleMedium
                      ?.copyWith(fontWeight: FontWeight.w800),
                ),
                const Spacer(),
                IconButton(
                  onPressed: () => Navigator.pop(context),
                  icon: const Icon(Icons.close),
                ),
              ],
            ),
          ),
          const Divider(height: 1),
          Expanded(
            child: SingleChildScrollView(
              padding: const EdgeInsets.all(12),
              child: _InlineDiscussionBody(post: post, onUpdate: onUpdate),
            ),
          ),
        ],
      );
}

class Discussion extends ConsumerWidget {
  final Data post;
  final VoidCallback update;
  const Discussion(this.post, this.update, {super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) => ExpansionTile(
        tilePadding: EdgeInsets.zero,
        title: Text(
          "${post['comments']} ${post['comments'] == 1 ? 'reply' : 'replies'}",
          style: const TextStyle(fontSize: 13.5, fontWeight: FontWeight.w700),
        ),
        children: [
          _InlineDiscussionBody(post: post, onUpdate: update),
        ],
      );
}

class _InlineDiscussionBody extends ConsumerStatefulWidget {
  final Data post;
  final VoidCallback onUpdate;
  const _InlineDiscussionBody({required this.post, required this.onUpdate});

  @override
  ConsumerState<_InlineDiscussionBody> createState() =>
      _InlineDiscussionBodyState();
}

class _InlineDiscussionBodyState extends ConsumerState<_InlineDiscussionBody> {
  final input = TextEditingController();
  Data? parent;
  String? sending;
  bool posting = false;

  @override
  void dispose() {
    input.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final p = widget.post;
    final path = "/posts/${p['id']}/comments";
    final cs = Theme.of(context).colorScheme;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        if (parent != null)
          Align(
            alignment: Alignment.centerLeft,
            child: TextButton(
              onPressed: () => setState(() => parent = null),
              child: Text("Replying to ${parent!['authorName']} ×"),
            ),
          ),
        if (sending != null)
          Padding(
            padding: const EdgeInsets.only(bottom: 6),
            child: Text('$sending · Sending…'),
          ),
        // Compact side-by-side reply input + compact Reply button
        Row(
          children: [
            Expanded(
              child: TextField(
                controller: input,
                decoration: InputDecoration(
                  hintText: 'Write a reply…',
                  isDense: true,
                  contentPadding:
                      const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
                  border: OutlineInputBorder(
                    borderRadius: BorderRadius.circular(999),
                  ),
                ),
              ),
            ),
            const SizedBox(width: 8),
            FilledButton(
              style: FilledButton.styleFrom(
                shape: const StadiumBorder(),
                padding:
                    const EdgeInsets.symmetric(horizontal: 18, vertical: 10),
                minimumSize: const Size(0, 40),
              ),
              onPressed: posting
                  ? null
                  : () async {
                      final body = input.text.trim();
                      if (body.isEmpty) return;
                      setState(() {
                        posting = true;
                        sending = body;
                      });
                      p['comments'] = (p['comments'] as int) + 1;
                      widget.onUpdate();
                      try {
                        await ref.read(apiClientProvider).post(
                          path,
                          body: {'body': body, 'parentId': parent?['id']},
                        );
                        ref.invalidate(resources(path));
                        if (mounted) {
                          FocusScope.of(context).unfocus();
                          setState(() {
                            input.clear();
                            parent = null;
                          });
                        }
                      } catch (e) {
                        p['comments'] = (p['comments'] as int) - 1;
                        widget.onUpdate();
                        if (context.mounted) {
                          ScaffoldMessenger.of(context).showSnackBar(
                            SnackBar(content: Text(errorText(e))),
                          );
                        }
                      } finally {
                        if (mounted) {
                          setState(() {
                            posting = false;
                            sending = null;
                          });
                        }
                      }
                    },
              child: Text(posting ? '…' : 'Reply'),
            ),
          ],
        ),
        const SizedBox(height: 8),
        Remote(
          path,
          (data) {
            final list = rows(data);
            if (list.isEmpty) {
              return Padding(
                padding: const EdgeInsets.symmetric(vertical: 8),
                child: Text(
                  'Start this conversation.',
                  style: Theme.of(context).textTheme.bodySmall,
                ),
              );
            }
            return Column(
              children: [
                for (final c in list)
                  Container(
                    margin: const EdgeInsets.only(bottom: 8),
                    padding: const EdgeInsets.all(10),
                    decoration: BoxDecoration(
                      color: cs.surfaceContainerHighest.withValues(alpha: 0.45),
                      borderRadius: BorderRadius.circular(12),
                    ),
                    child: Row(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        TeamCrest('${c['authorName'] ?? 'P'}', size: 28),
                        const SizedBox(width: 8),
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text(
                                c['isBetaBot'] == true
                                    ? "${c['authorName']} · Beta Bot User"
                                    : '${c['authorName'] ?? ''}',
                                style: const TextStyle(
                                  fontWeight: FontWeight.w800,
                                  fontSize: 12.5,
                                ),
                              ),
                              const SizedBox(height: 2),
                              Text('${c['body'] ?? ''}'),
                              InkWell(
                                onTap: () => setState(() => parent = c),
                                child: Padding(
                                  padding: const EdgeInsets.only(top: 4),
                                  child: Text(
                                    'Reply',
                                    style: TextStyle(
                                      color: cs.primary,
                                      fontSize: 11.5,
                                      fontWeight: FontWeight.w800,
                                    ),
                                  ),
                                ),
                              ),
                            ],
                          ),
                        ),
                      ],
                    ),
                  ),
              ],
            );
          },
        ),
      ],
    );
  }
}
