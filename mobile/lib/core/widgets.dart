import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import '../features/auth/auth_provider.dart';
import 'api/api_client.dart';
import 'config.dart';
import 'motion.dart';
export 'api/api_client.dart' show formatInrPaise;

typedef Data = Map<String, dynamic>;
final resources =
    FutureProvider.autoDispose.family<dynamic, String>((ref, path) {
  ref.watch(authProvider.select((u) => u.valueOrNull?.userId));
  return ref.watch(apiClientProvider).get(path);
});
List<Data> rows(dynamic value) => (value as List).cast<Data>();
String localTime(dynamic iso) {
  final dt = DateTime.tryParse(iso?.toString() ?? '')
      ?.toUtc()
      .add(const Duration(minutes: 330));
  return dt == null
      ? '—'
      : '${dt.day}/${dt.month}/${dt.year} · ${dt.toIso8601String().substring(11, 16)} IST';
}

String tomorrow() => DateTime.now()
    .toUtc()
    .add(const Duration(days: 1, minutes: 330))
    .toIso8601String()
    .substring(0, 10);
String utc(String date, String time) =>
    DateTime.parse('${date}T$time:00+05:30').toUtc().toIso8601String();
int money(String input) {
  if (!RegExp(r'^\d{1,7}(\.\d{1,2})?$').hasMatch(input))
    throw const FormatException(
        'Enter a rupee amount with up to two decimals.');
  final parts = input.split('.');
  return int.parse(parts.first) * 100 +
      (parts.length == 1 ? 0 : int.parse(parts.last.padRight(2, '0')));
}

String errorText(Object e) => e is PlayGridApiException
    ? e.message
    : e is FormatException
        ? e.message
        : 'Could not complete this request. Please retry.';

class Panel extends StatelessWidget {
  final List<Widget> children;
  const Panel(this.children, {super.key});
  @override
  Widget build(BuildContext context) => Card(
      margin: const EdgeInsets.only(bottom: 14),
      elevation: 0,
      clipBehavior: Clip.hardEdge,
      child: Padding(
          padding: const EdgeInsets.all(16),
          child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              mainAxisSize: MainAxisSize.min,
              spacing: 12,
              children: children)));
}

class TitleText extends StatelessWidget {
  final String text;
  const TitleText(this.text, {super.key});
  @override
  Widget build(BuildContext context) => Text(text,
      style: Theme.of(context)
          .textTheme
          .titleLarge
          ?.copyWith(fontWeight: FontWeight.w800, letterSpacing: -.6));
}

class Remote extends ConsumerWidget {
  final String path;
  final Widget Function(dynamic data) builder;
  const Remote(this.path, this.builder, {super.key});
  @override
  Widget build(BuildContext context, WidgetRef ref) =>
      ref.watch(resources(path)).when(
          data: builder,
          loading: () => const Padding(
              padding: EdgeInsets.all(16),
              child: LinearProgressIndicator(semanticsLabel: 'Loading')),
          error: (e, _) => Panel([
                Text(errorText(e)),
                OutlinedButton(
                    onPressed: () => ref.invalidate(resources(path)),
                    child: const Text('Retry'))
              ]));
}

class Feed extends ConsumerWidget {
  final String path;
  final Widget Function(Data item) item;
  final String empty;
  const Feed(this.path, this.item,
      {super.key, this.empty = 'Nothing here yet.'});
  @override
  Widget build(BuildContext context, WidgetRef ref) => Remote(path, (data) {
        final list = rows(data);
        return RefreshIndicator(
            onRefresh: () async {
              ref.invalidate(resources(path));
              await ref.read(resources(path).future);
            },
            child: ListView.builder(
                key: PageStorageKey(path),
                padding: const EdgeInsets.all(16),
                physics: const AlwaysScrollableScrollPhysics(),
                itemCount: list.isEmpty ? 1 : list.length,
                itemBuilder: (_, i) => list.isEmpty
                    ? Panel([
                        const Icon(Icons.calendar_today_outlined),
                        Text(empty)
                      ])
                    : item(list[i])));
      });
}

class ActionButton extends ConsumerStatefulWidget {
  final String title;
  final Future<String> Function(ApiClient api) run;
  final List<String> refresh;
  const ActionButton(this.title, this.run,
      {super.key, this.refresh = const []});
  @override
  ConsumerState<ActionButton> createState() => _ActionState();
}

class _ActionState extends ConsumerState<ActionButton> {
  bool busy = false;
  @override
  Widget build(BuildContext context) => FilledButton(
      onPressed: busy
          ? null
          : () async {
              setState(() => busy = true);
              String message;
              try {
                message = await widget.run(ref.read(apiClientProvider));
                if (!mounted) return;
                for (final path in widget.refresh) {
                  ref.invalidate(resources(path));
                }
              } catch (e) {
                message = errorText(e);
              }
              if (!mounted) return;
              setState(() => busy = false);
              ScaffoldMessenger.of(context)
                ..hideCurrentSnackBar()
                ..showSnackBar(SnackBar(content: Text(message)));
            },
      child: Text(busy ? 'Working…' : widget.title));
}

class Choice extends StatelessWidget {
  final String label;
  final Map<String, String> options;
  final String? value;
  final ValueChanged<String> change;
  const Choice(this.label, this.options, this.value, this.change, {super.key});
  @override
  Widget build(BuildContext context) => DropdownButtonFormField<String>(
      key: ValueKey(value),
      isExpanded: true,
      decoration: InputDecoration(labelText: label),
      initialValue: options.containsKey(value) ? value : null,
      items: options.entries
          .map((e) => DropdownMenuItem(
              value: e.key,
              child: Text(e.value, overflow: TextOverflow.ellipsis)))
          .toList(),
      onChanged: (v) {
        if (v != null) change(v);
      });
}

Map<String, String> names(dynamic list) =>
    {for (final v in rows(list)) v['id'] as String: v['name'] as String};

class Field extends StatelessWidget {
  final String label;
  final String? value;
  final ValueChanged<String> change;
  final bool numeric;
  const Field(this.label, this.value, this.change,
      {super.key, this.numeric = false});
  @override
  Widget build(BuildContext context) => TextFormField(
      initialValue: value,
      keyboardType: numeric
          ? const TextInputType.numberWithOptions(decimal: true)
          : TextInputType.text,
      decoration: InputDecoration(labelText: label),
      onChanged: change);
}

String sportLabel(String? raw) {
  final code = (raw ?? '').toUpperCase();
  if (code.startsWith('TABLE_TENNIS')) return 'Table tennis';
  if (code.startsWith('FOOTBALL')) return 'Football';
  if (code.startsWith('CRICKET')) return 'Cricket';
  if (code.startsWith('VOLLEYBALL')) return 'Volleyball';
  if (code.startsWith('BASKETBALL')) return 'Basketball';
  if (code.startsWith('BADMINTON')) return 'Badminton';
  if (code.startsWith('TENNIS')) return 'Tennis';
  if (code.startsWith('HOCKEY')) return 'Hockey';
  if (code.isEmpty) return 'Sport';
  final words = code
      .split('_')
      .where((w) => w.isNotEmpty)
      .map((w) => '${w[0]}${w.substring(1).toLowerCase()}');
  return words.join(' ');
}

String formatTeamDistance(dynamic value) {
  final km = value is num ? value.toDouble() : double.tryParse('$value');
  if (km == null || km.isNaN) return 'Nearby';
  if (km < 1) return 'Same district';
  return '~${km.round()} km away';
}

String? goalLabel(dynamic goal) => const {
      'HAVE': 'I have a team',
      'NEED': 'I need a team',
      'CREATE': 'Create a new team',
      'CASUAL': 'Play casually',
      'OPPONENT': 'Find an opponent',
      'PARTNER': 'Find a doubles partner',
      'COURT': 'Book a court',
      'FRIENDS': 'Play with friends',
    }[goal?.toString()];

String goalActionLabel(dynamic goal) =>
    const {
      'HAVE': 'Explore teams',
      'NEED': 'Browse all recruiting',
      'CREATE': 'Create a team',
      'CASUAL': 'Join a match',
      'OPPONENT': 'Find opponents',
      'PARTNER': 'Find a partner',
      'COURT': 'Book a court',
      'FRIENDS': 'Invite friends',
    }[goal?.toString()] ??
    'Explore teams';

String? resolveMediaUrl(String? raw) {
  if (raw == null || raw.trim().isEmpty) return null;
  final trimmed = raw.trim();
  if (trimmed.startsWith('http://') || trimmed.startsWith('https://')) {
    return trimmed;
  }
  if (trimmed.startsWith('/')) return '${AppConfig.backendOrigin}$trimmed';
  return trimmed;
}

class PlayGridLogo extends StatelessWidget {
  final double size;
  final bool withWordmark;
  final bool onDark;
  const PlayGridLogo({
    super.key,
    this.size = 30,
    this.withWordmark = true,
    this.onDark = false,
  });

  @override
  Widget build(BuildContext context) {
    final dark = onDark || Theme.of(context).brightness == Brightness.dark;
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        CustomPaint(
          size: Size.square(size),
          painter: const _PlayGridMarkPainter(),
        ),
        if (withWordmark) ...[
          const SizedBox(width: 8),
          Text.rich(
            TextSpan(
              style: TextStyle(
                fontSize: size * 0.68,
                fontWeight: FontWeight.w900,
                fontStyle: FontStyle.italic,
                letterSpacing: -0.6,
                height: 1,
                color: dark ? Colors.white : const Color(0xff191621),
              ),
              children: [
                const TextSpan(text: 'Play'),
                TextSpan(
                  text: 'Grid',
                  style: TextStyle(
                      color: dark
                          ? const Color(0xffffab98)
                          : const Color(0xffa33034)),
                ),
              ],
            ),
          ),
        ],
      ],
    );
  }
}

class _PlayGridMarkPainter extends CustomPainter {
  const _PlayGridMarkPainter();
  @override
  void paint(Canvas canvas, Size size) {
    canvas.save();
    canvas.scale(size.width / 64.0, size.height / 64.0);
    final rr = RRect.fromRectAndRadius(
      const Rect.fromLTWH(2, 2, 60, 60),
      const Radius.circular(16),
    );
    canvas.drawRRect(
      rr,
      Paint()
        ..shader = const LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [Color(0xff503552), Color(0xff30283d), Color(0xff191621)],
        ).createShader(const Rect.fromLTWH(0, 0, 64, 64)),
    );
    canvas.drawRRect(
      rr,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = 2.4
        ..shader = const LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [Color(0xdbe8ff85), Color(0x883c5d72), Color(0x999ce629)],
        ).createShader(const Rect.fromLTWH(0, 0, 64, 64)),
    );
    final gridPaint = Paint()
      ..color = const Color(0x1cffab98)
      ..strokeWidth = 1.4;
    canvas.drawLine(const Offset(12, 22), const Offset(52, 22), gridPaint);
    canvas.drawLine(const Offset(12, 42), const Offset(52, 42), gridPaint);
    canvas.drawLine(const Offset(32, 12), const Offset(32, 52), gridPaint);

    final boltShader = const LinearGradient(
      begin: Alignment.topLeft,
      end: Alignment.bottomRight,
      colors: [Color(0xfffff2d5), Color(0xffffab98), Color(0xffe64d45)],
    ).createShader(const Rect.fromLTWH(10, 14, 44, 38));
    final top = Path()
      ..moveTo(22, 14)
      ..lineTo(40.5, 14)
      ..cubicTo(48.9, 14, 53.5, 19.2, 51.1, 27.4)
      ..cubicTo(49, 34.5, 42.8, 38.8, 34.3, 38.8)
      ..lineTo(26.8, 38.8)
      ..lineTo(29.3, 30.2)
      ..lineTo(35.1, 30.2)
      ..cubicTo(38.7, 30.2, 41, 28.4, 41.9, 25.5)
      ..cubicTo(42.7, 22.7, 40.9, 20.7, 37.3, 20.7)
      ..lineTo(19.6, 20.7)
      ..close();
    final stem = Path()
      ..moveTo(17.5, 31.5)
      ..lineTo(27.7, 31.5)
      ..lineTo(21.4, 51)
      ..lineTo(11.4, 51)
      ..close();
    final bp = Paint()..shader = boltShader;
    canvas.drawPath(top, bp);
    canvas.drawPath(stem, bp);
    canvas.restore();
  }

  @override
  bool shouldRepaint(covariant CustomPainter oldDelegate) => false;
}

class TeamCrest extends StatelessWidget {
  final String name;
  final String? src;
  final double size;
  const TeamCrest(this.name, {super.key, this.src, this.size = 42});

  @override
  Widget build(BuildContext context) {
    const palettes = [
      (Color(0xffd65126), Color(0xff8c260d)),
      (Color(0xff1d8f8a), Color(0xff0d4a49)),
      (Color(0xff7b6ce0), Color(0xff41348f)),
      (Color(0xff2583cc), Color(0xff114675)),
      (Color(0xffc74884), Color(0xff701d47)),
    ];
    final sum = name.codeUnits.fold<int>(0, (a, b) => a + b);
    final (a, b) = palettes[sum % palettes.length];
    final parts = name.trim().split(RegExp(r'\s+')).where((w) => w.isNotEmpty);
    final initials = parts.length >= 2
        ? '${parts.first[0]}${parts.elementAt(1)[0]}'.toUpperCase()
        : name.trim().isEmpty
            ? 'PG'
            : name
                .trim()
                .substring(0, name.trim().length >= 2 ? 2 : 1)
                .toUpperCase();
    final resolved = resolveMediaUrl(src);
    final r = BorderRadius.circular(size * 0.28);
    final fallback = Container(
      width: size,
      height: size,
      decoration: BoxDecoration(
        gradient: LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [a, b],
        ),
        borderRadius: r,
        border: Border.all(
          color: const Color(0x45ffffff),
          width: 1.3,
        ),
        boxShadow: const [
          BoxShadow(
            color: Color(0x2e0a121c),
            blurRadius: 6,
            offset: Offset(0, 2),
          ),
        ],
      ),
      alignment: Alignment.center,
      child: Text(
        initials,
        style: TextStyle(
          color: Colors.white,
          fontWeight: FontWeight.w900,
          fontStyle: FontStyle.italic,
          fontSize: size * 0.37,
          letterSpacing: -0.5,
          shadows: const [
            Shadow(
                color: Color(0x45000000), offset: Offset(0, 1), blurRadius: 2),
          ],
        ),
      ),
    );
    if (resolved == null) return fallback;
    return Container(
      width: size,
      height: size,
      decoration: BoxDecoration(
        borderRadius: r,
        border: Border.all(color: const Color(0x40ffffff), width: 1.2),
      ),
      child: ClipRRect(
        borderRadius: r,
        child: Image.network(
          resolved,
          width: size,
          height: size,
          fit: BoxFit.cover,
          cacheWidth: (size * 2).round(),
          errorBuilder: (_, __, ___) => fallback,
        ),
      ),
    );
  }
}

class StatusPill extends StatelessWidget {
  final String text;
  final Color? background;
  final Color? foreground;
  final bool outlined;
  const StatusPill(
    this.text, {
    super.key,
    this.background,
    this.foreground,
    this.outlined = false,
  });

  @override
  Widget build(BuildContext context) {
    final dark = Theme.of(context).brightness == Brightness.dark;
    final bg = background ??
        (outlined
            ? (dark ? const Color(0xff30283d) : Colors.white)
            : (dark ? const Color(0xff173429) : const Color(0xffe8f3ed)));
    final fg = foreground ??
        (outlined
            ? Theme.of(context).colorScheme.onSurface
            : (dark ? const Color(0xff9ce6be) : const Color(0xff1a5a3a)));
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 9, vertical: 3.5),
      decoration: BoxDecoration(
        color: bg,
        borderRadius: BorderRadius.circular(999),
        border: outlined
            ? Border.all(
                color: dark ? const Color(0xff50455f) : const Color(0xffe3dad5))
            : null,
      ),
      child: Text(
        text,
        style: TextStyle(
          fontSize: 11.5,
          fontWeight: FontWeight.w700,
          color: fg,
          height: 1.15,
        ),
      ),
    );
  }
}

class RoleTag extends StatelessWidget {
  final String role;
  const RoleTag(this.role, {super.key});

  @override
  Widget build(BuildContext context) {
    final dark = Theme.of(context).brightness == Brightness.dark;
    final upper = role.toUpperCase();
    final (label, bg, fg) = switch (upper) {
      'ADMIN' => (
          'ADMIN',
          dark ? const Color(0xffffab98) : const Color(0xff191621),
          dark ? const Color(0xff191621) : const Color(0xffffab98),
        ),
      'CO_ADMIN' => (
          'CO-ADMIN',
          dark ? const Color(0xff173429) : const Color(0xffe8f3ed),
          dark ? const Color(0xff9ce6be) : const Color(0xff1a5a3a),
        ),
      'CAPTAIN' => (
          'CAPTAIN',
          dark ? const Color(0xff3d2e11) : const Color(0xfffef3c7),
          dark ? const Color(0xfffbbf24) : const Color(0xffb45309),
        ),
      _ => (
          upper == 'GUEST' ? 'GUEST' : 'MEMBER',
          dark ? const Color(0xff233446) : const Color(0xffe9eef3),
          dark ? const Color(0xffb5c2d1) : const Color(0xff4a5968),
        ),
    };
    return StatusPill(label, background: bg, foreground: fg);
  }
}

class TeamDiscoveryCard extends StatelessWidget {
  final Data team;
  final VoidCallback onTap;
  final Widget? trailingAction;
  final bool showSportAndId;

  const TeamDiscoveryCard({
    super.key,
    required this.team,
    required this.onTap,
    this.trailingAction,
    this.showSportAndId = false,
  });

  @override
  Widget build(BuildContext context) {
    final dark = Theme.of(context).brightness == Brightness.dark;
    final recruiting = team['recruiting'] is Map
        ? team['recruiting'] as Map
        : const <String, dynamic>{};
    final positions = recruiting['positions']?.toString().trim() ?? '';
    final schedule = recruiting['schedule']?.toString().trim() ?? '';
    final experience = recruiting['experience']?.toString().trim() ?? '';
    final intent = recruiting['intent']?.toString().trim() ?? '';
    final tier = team['tier']?.toString().trim();
    final isOpen = team['recruitmentOpen'] == true;
    final muted = dark ? const Color(0xff9fb0c2) : const Color(0xff526273);
    final green = dark ? const Color(0xff9ce6be) : const Color(0xff1f6542);
    final metaParts = <String>[
      if (showSportAndId && team['publicTeamId'] != null)
        '${team['publicTeamId']}',
      if (showSportAndId) sportLabel(team['sport']?.toString()),
      if (team['location'] != null) '${team['location']}',
      formatTeamDistance(team['distanceKm']),
    ];

    return Card(
      margin: const EdgeInsets.only(bottom: 10),
      elevation: 0,
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.all(14),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Row(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  TeamCrest('${team['name'] ?? 'Team'}',
                      src: team['logoUrl']?.toString(), size: 42),
                  const SizedBox(width: 12),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          '${team['name'] ?? 'Team'}',
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: const TextStyle(
                            fontSize: 15,
                            fontWeight: FontWeight.w800,
                          ),
                        ),
                        const SizedBox(height: 2),
                        if (showSportAndId) ...[
                          Text(
                            [
                              if (team['publicTeamId'] != null)
                                '${team['publicTeamId']}',
                              sportLabel(team['sport']?.toString()),
                            ].join(' · '),
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                            style: TextStyle(fontSize: 12.5, color: muted),
                          ),
                          Text(
                            [
                              if (team['location'] != null)
                                '${team['location']}',
                              formatTeamDistance(team['distanceKm']),
                            ].join(' · '),
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                            style: TextStyle(fontSize: 12.5, color: muted),
                          ),
                        ] else
                          Text(
                            metaParts.join(' · '),
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                            style: TextStyle(fontSize: 12.5, color: muted),
                          ),
                      ],
                    ),
                  ),
                  const SizedBox(width: 8),
                  if (tier != null && tier.isNotEmpty)
                    RankBadge(tier)
                  else
                    StatusPill('${team['eloRating'] ?? 1200} Elo',
                        outlined: true),
                ],
              ),
              if (isOpen ||
                  positions.isNotEmpty ||
                  schedule.isNotEmpty ||
                  experience.isNotEmpty ||
                  intent.isNotEmpty) ...[
                const SizedBox(height: 10),
                Wrap(
                  spacing: 6,
                  runSpacing: 6,
                  children: [
                    if (isOpen) const StatusPill('RECRUITING'),
                    if (positions.isNotEmpty)
                      StatusPill(positions, outlined: true),
                    if (schedule.isNotEmpty)
                      StatusPill(schedule, outlined: true),
                    if (experience.isNotEmpty)
                      StatusPill(sportLabel(experience), outlined: true),
                    if (intent.isNotEmpty && showSportAndId)
                      StatusPill(sportLabel(intent), outlined: true),
                  ],
                ),
              ],
              const SizedBox(height: 10),
              Divider(
                height: 1,
                color: dark ? const Color(0xff304052) : const Color(0xffe1e7ed),
              ),
              const SizedBox(height: 9),
              Row(
                children: [
                  Expanded(
                    child: Text(
                      showSportAndId
                          ? 'Captain ${team['captain'] ?? '—'} · ${team['eloRating'] ?? 1200} Elo'
                          : 'Captain ${team['captain'] ?? '—'}',
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: TextStyle(fontSize: 12.5, color: muted),
                    ),
                  ),
                  const SizedBox(width: 8),
                  trailingAction ??
                      Row(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          Text(
                            'View team',
                            style: TextStyle(
                              fontSize: 12.5,
                              fontWeight: FontWeight.w800,
                              color: green,
                            ),
                          ),
                          const SizedBox(width: 3),
                          Icon(Icons.arrow_forward, size: 14, color: green),
                        ],
                      ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}

String followActionText(bool isFollowing, bool followsYou) {
  if (isFollowing) return 'Following';
  if (followsYou) return 'Follow back';
  return 'Follow';
}

Future<void> showConnectionsSheet(
  BuildContext context, {
  required String userId,
  required String initialTab,
  VoidCallback? onChanged,
}) =>
    showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      useSafeArea: true,
      showDragHandle: true,
      builder: (_) => _ConnectionsSheet(
        userId: userId,
        initialTab: initialTab,
        onChanged: onChanged,
      ),
    );

class _ConnectionsSheet extends ConsumerStatefulWidget {
  final String userId;
  final String initialTab;
  final VoidCallback? onChanged;
  const _ConnectionsSheet({
    required this.userId,
    required this.initialTab,
    this.onChanged,
  });
  @override
  ConsumerState<_ConnectionsSheet> createState() => _ConnectionsSheetState();
}

class _ConnectionsSheetState extends ConsumerState<_ConnectionsSheet> {
  late String tab = widget.initialTab;
  List<Data>? items;
  String? error;
  final busy = <String>{};

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() {
      items = null;
      error = null;
    });
    try {
      final res = await ref
          .read(apiClientProvider)
          .get('/social/players/${widget.userId}/connections?tab=$tab');
      if (mounted) setState(() => items = rows(res));
    } catch (e) {
      if (mounted) setState(() => error = errorText(e));
    }
  }

  Future<void> _toggle(Data row) async {
    final key = "${row['kind']}:${row['targetId']}";
    if (!busy.add(key)) return;
    final prevFollowing = row['isFollowing'] == true;
    final followsYou = row['followsYou'] == true;
    final next = !prevFollowing;
    setState(() {
      row['isFollowing'] = next;
      row['mutual'] = next && followsYou;
    });
    try {
      final res = await ref.read(apiClientProvider).post(
        '/social/follow',
        body: {
          'kind': row['kind'] ?? 'PLAYER',
          'targetId': row['targetId'],
          'active': next,
        },
      ) as Map;
      if (!mounted) return;
      setState(() {
        row['isFollowing'] = res['isFollowing'] == true;
        row['followsYou'] = res['followsYou'] == true;
        row['mutual'] = res['mutual'] == true;
      });
      ref.invalidate(resources('/players/${widget.userId}/overview'));
      widget.onChanged?.call();
    } catch (e) {
      if (!mounted) return;
      setState(() {
        row['isFollowing'] = prevFollowing;
        row['mutual'] = prevFollowing && followsYou;
      });
      ScaffoldMessenger.of(context)
          .showSnackBar(SnackBar(content: Text(errorText(e))));
    } finally {
      if (mounted) setState(() => busy.remove(key));
    }
  }

  @override
  Widget build(BuildContext context) {
    final dark = Theme.of(context).brightness == Brightness.dark;
    final muted = dark ? const Color(0xff9fb0c2) : const Color(0xff526273);
    return SizedBox(
      height: MediaQuery.of(context).size.height * 0.68,
      child: Column(
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 0, 16, 10),
            child: Row(
              children: [
                for (final t in ['followers', 'following'])
                  Padding(
                    padding: const EdgeInsets.only(right: 8),
                    child: ChoiceChip(
                      label: Text(t == 'followers' ? 'Followers' : 'Following'),
                      selected: tab == t,
                      onSelected: (_) {
                        if (tab == t) return;
                        tab = t;
                        _load();
                      },
                    ),
                  ),
              ],
            ),
          ),
          const Divider(height: 1),
          Expanded(
            child: error != null
                ? Center(
                    child: Column(
                      mainAxisSize: MainAxisSize.min,
                      spacing: 8,
                      children: [
                        Text(error!),
                        OutlinedButton(
                            onPressed: _load, child: const Text('Retry')),
                      ],
                    ),
                  )
                : items == null
                    ? const Center(child: CircularProgressIndicator())
                    : items!.isEmpty
                        ? Center(
                            child: Text(
                              tab == 'followers'
                                  ? 'No followers yet.'
                                  : 'Not following anyone yet.',
                              style: TextStyle(color: muted),
                            ),
                          )
                        : ListView.separated(
                            padding: const EdgeInsets.all(14),
                            itemCount: items!.length,
                            separatorBuilder: (_, __) =>
                                const SizedBox(height: 8),
                            itemBuilder: (_, i) {
                              final r = items![i];
                              final isFollowing = r['isFollowing'] == true;
                              final followsYou = r['followsYou'] == true;
                              final isMutual = r['mutual'] == true;
                              final isSelf = r['isSelf'] == true;
                              final key = "${r['kind']}:${r['targetId']}";
                              final sub = isMutual
                                  ? 'Mutual'
                                  : followsYou
                                      ? 'Follows you'
                                      : (r['username'] != null
                                          ? "@${r['username']}"
                                          : (r['publicPlayerId'] ??
                                              sportLabel('${r['kind']}')));
                              return Container(
                                padding: const EdgeInsets.symmetric(
                                    horizontal: 12, vertical: 10),
                                decoration: BoxDecoration(
                                  borderRadius: BorderRadius.circular(12),
                                  border: Border.all(
                                    color: dark
                                        ? const Color(0xff304052)
                                        : const Color(0xffdce3ea),
                                  ),
                                ),
                                child: Row(
                                  children: [
                                    TeamCrest('${r['displayName']}',
                                        src: r['avatarUrl']?.toString(),
                                        size: 38),
                                    const SizedBox(width: 10),
                                    Expanded(
                                      child: Column(
                                        crossAxisAlignment:
                                            CrossAxisAlignment.start,
                                        children: [
                                          Wrap(
                                            spacing: 6,
                                            crossAxisAlignment:
                                                WrapCrossAlignment.center,
                                            children: [
                                              Text(
                                                '${r['displayName']}',
                                                style: const TextStyle(
                                                    fontWeight:
                                                        FontWeight.w700),
                                              ),
                                              if (r['isBetaBot'] == true)
                                                const StatusPill(
                                                    'Beta Bot User',
                                                    outlined: true),
                                            ],
                                          ),
                                          Text('$sub',
                                              style: TextStyle(
                                                  fontSize: 12, color: muted)),
                                        ],
                                      ),
                                    ),
                                    if (!isSelf)
                                      isFollowing
                                          ? OutlinedButton(
                                              onPressed: busy.contains(key)
                                                  ? null
                                                  : () => _toggle(r),
                                              child: const Text('Following'),
                                            )
                                          : FilledButton(
                                              style: followsYou
                                                  ? FilledButton.styleFrom(
                                                      backgroundColor:
                                                          const Color(
                                                              0xffffab98),
                                                      foregroundColor:
                                                          const Color(
                                                              0xff191621),
                                                    )
                                                  : null,
                                              onPressed: busy.contains(key)
                                                  ? null
                                                  : () => _toggle(r),
                                              child: Text(followActionText(
                                                  isFollowing, followsYou)),
                                            ),
                                  ],
                                ),
                              );
                            },
                          ),
          ),
        ],
      ),
    );
  }
}
