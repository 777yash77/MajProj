import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import '../../core/widgets.dart';
import '../auth/auth_provider.dart';

const sports = {
  'FOOTBALL': Icons.sports_soccer,
  'CRICKET': Icons.sports_cricket,
  'VOLLEYBALL': Icons.sports_volleyball,
  'BASKETBALL': Icons.sports_basketball,
  'TENNIS': Icons.sports_tennis,
  'BADMINTON': Icons.sports
};
const individual = {'TENNIS', 'BADMINTON'};
const settingsPath = '/me/preferences';

class SetupScreen extends StatelessWidget {
  const SetupScreen({super.key});
  @override
  Widget build(BuildContext context) => Scaffold(
      appBar: AppBar(title: const Text('Sport preferences')),
      body: SafeArea(
          child: Remote(settingsPath,
              (p) => Remote('/districts', (d) => Wizard(p, rows(d))))));
}

class Wizard extends ConsumerStatefulWidget {
  final Data initial;
  final List<Data> districts;
  const Wizard(this.initial, this.districts, {super.key});
  @override
  ConsumerState<Wizard> createState() => _Wizard();
}

class _Wizard extends ConsumerState<Wizard> {
  late Data p = Map.of(widget.initial);
  late int step = p['completed'] == true ? 1 : p['step'];
  late List<Data> choices = rows(p['sports']).map((s) => Data.of(s)).toList();
  bool busy = false;
  String? error;
  Future<void> save() async {
    setState(() {
      busy = true;
      error = null;
    });
    try {
      final next = await ref.read(apiClientProvider).put(settingsPath, {
        ...p,
        'sports': choices,
        'step': step == 3 ? 3 : step + 1,
        'completed': step == 3 || p['completed'] == true
      }) as Data;
      if (!mounted) return;
      if (step == 3) {
        ref.invalidate(resources(settingsPath));
        context.go('/home');
        return;
      }
      setState(() {
        p = next;
        step++;
      });
    } catch (e) {
      if (mounted) setState(() => error = errorText(e));
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final welcome = p['revision'] == 0 && step == 1;
    final reduced = MediaQuery.disableAnimationsOf(context);
    return ListView(
        key: ValueKey(step),
        padding: const EdgeInsets.all(16),
        children: [
          if (welcome)
            TweenAnimationBuilder<double>(
                tween: Tween(begin: 0, end: 1),
                duration: Duration(milliseconds: reduced ? 0 : 360),
                builder: (_, v, child) => Transform.translate(
                    offset: Offset((v - 1) * 24, 0),
                    child: Opacity(opacity: v, child: child)),
                child: Container(
                    margin: const EdgeInsets.only(bottom: 14),
                    padding: const EdgeInsets.all(22),
                    decoration: BoxDecoration(
                        color: const Color(0xff0d0d0d),
                        borderRadius: BorderRadius.circular(14)),
                    child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        spacing: 12,
                        children: [
                          const Icon(Icons.sports_soccer,
                              size: 38, color: Color(0xffff856c)),
                          Text("Welcome to PlayGrid, ${p['firstName']}!",
                              style: const TextStyle(
                                  color: Colors.white,
                                  fontSize: 27,
                                  fontWeight: FontWeight.w900,
                                  letterSpacing: -.7))
                        ]))),
          Panel([
            TitleText([
              '',
              'Player details',
              'Choose your sports',
              'How do you play?'
            ][step]),
            LinearProgressIndicator(
                value: step / 3, semanticsLabel: 'Step $step of 3'),
            if (step == 1) ...[
              Field('First name', p['firstName'], (v) => p['firstName'] = v),
              Field('Display name', p['displayName'],
                  (v) => p['displayName'] = v),
              Choice(
                  'Gender',
                  const {
                    'PRIVATE': 'Prefer not to say',
                    'MALE': 'Male',
                    'FEMALE': 'Female',
                    'OTHER': 'Other'
                  },
                  p['gender'],
                  (s) => p['gender'] = s),
              OutlinedButton.icon(
                  icon: const Icon(Icons.cake_outlined),
                  onPressed: () async {
                    final d = await showDatePicker(
                        context: context,
                        firstDate: DateTime(1900),
                        lastDate: DateTime.now(),
                        initialDate: DateTime.tryParse(p['birthDate'] ?? '') ??
                            DateTime(2000));
                    if (d != null && mounted)
                      setState(() => p['birthDate'] =
                          d.toIso8601String().substring(0, 10));
                  },
                  label: Text(p['birthDate'] ?? 'Date of birth · 18+')),
              Choice(
                  'District and state',
                  {
                    for (final d in widget.districts)
                      d['id'] as String: "${d['name']}, ${d['stateName']}"
                  },
                  p['districtId'],
                  (s) => p['districtId'] = s),
              Field('Preferred playing area', p['playArea'],
                  (s) => p['playArea'] = s),
              const Text(
                  'Birth date and area are private. Distance uses district centres.'),
              Text("Travel up to ${p['radiusKm']} km"),
              Slider(
                  min: 1,
                  max: 200,
                  divisions: 199,
                  value: (p['radiusKm'] as int).toDouble(),
                  onChanged: (v) => setState(() => p['radiusKm'] = v.round())),
              Wrap(spacing: 6, children: [
                for (final n in [5, 10, 15, 25, 50])
                  ChoiceChip(
                      selected: p['radiusKm'] == n,
                      onSelected: (_) => setState(() => p['radiusKm'] = n),
                      label: Text('$n km'))
              ])
            ],
            if (step == 2) ...[
              Text('Choose one or more · ${choices.length} selected'),
              LayoutBuilder(builder: (context, box) {
                final scale = MediaQuery.textScalerOf(context).scale(14) / 14;
                final columns =
                    (box.maxWidth / (139 * scale)).floor().clamp(1, 3);
                return Wrap(spacing: 10, runSpacing: 10, children: [
                  for (final e in sports.entries)
                    SizedBox(
                        width: (box.maxWidth - 10 * (columns - 1)) / columns,
                        child: SportTile(
                            e.key, choices.any((s) => s['code'] == e.key), () {
                          setState(() {
                            if (choices.any((s) => s['code'] == e.key)) {
                              choices.removeWhere((s) => s['code'] == e.key);
                            } else {
                              choices.add({'code': e.key});
                            }
                          });
                        }))
                ]);
              }),
            ],
            if (step == 3)
              for (final s in choices) preferences(s),
            if (error != null)
              Text(error!,
                  style: TextStyle(color: Theme.of(context).colorScheme.error)),
            FilledButton(
                onPressed: busy || step == 2 && choices.isEmpty ? null : save,
                child: Text(busy
                    ? 'Saving…'
                    : step == 3
                        ? 'Save preferences'
                        : 'Continue')),
            if (step > 1)
              TextButton(
                  onPressed: busy ? null : () => setState(() => step--),
                  child: const Text('Back'))
          ])
        ]);
  }

  Widget preferences(Data s) {
    final court = individual.contains(s['code']);
    Widget select(String title, String key, Map<String, String> values) =>
        Choice(title, {'': 'No preference', ...values}, s[key] ?? '',
            (v) => setState(() => s[key] = v.isEmpty ? null : v));
    final days = List<int>.from(s['days'] ?? []);
    return Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        spacing: 12,
        children: [
          TitleText(s['code']),
          Text(court
              ? 'How would you like to play?'
              : 'Do you already have a team?'),
          select(
              'Goal',
              'goal',
              court
                  ? const {
                      'OPPONENT': 'Find an opponent',
                      'PARTNER': 'Find a doubles partner',
                      'COURT': 'Book a court',
                      'FRIENDS': 'Play with friends'
                    }
                  : const {
                      'HAVE': 'I have a team',
                      'NEED': 'I need a team',
                      'CREATE': 'Create a new team',
                      'CASUAL': 'Play casually'
                    }),
          if (court)
            SwitchListTile(
                contentPadding: EdgeInsets.zero,
                title: const Text('Allow compatible players to find me'),
                subtitle: const Text(
                    'Voluntary gender information is only used for matching.'),
                value: s['discoverable'] == true,
                onChanged: (v) => setState(() => s['discoverable'] = v)),
          ExpansionTile(
              tilePadding: EdgeInsets.zero,
              title: const Text('Optional preferences'),
              children: [
                Column(spacing: 12, children: [
                  select('Experience', 'experience', const {
                    'BEGINNER': 'Beginner',
                    'INTERMEDIATE': 'Intermediate',
                    'ADVANCED': 'Advanced',
                    'COMPETITIVE': 'Competitive'
                  }),
                  select('Style', 'intent', const {
                    'COMPETITIVE': 'Competitive',
                    'FRIENDLY': 'Recreational'
                  }),
                  if (court) ...[
                    select('Format', 'mode',
                        const {'SINGLES': 'Singles', 'DOUBLES': 'Doubles'}),
                    select('Opponent gender', 'opponentGender',
                        const {'MALE': 'Male', 'FEMALE': 'Female'}),
                    Field('Radius (km)', s['radiusKm']?.toString(),
                        (v) => s['radiusKm'] = int.tryParse(v),
                        numeric: true),
                    Field(
                        'Budget per player (₹)',
                        s['budgetPaise'] == null
                            ? ''
                            : formatInrPaise(s['budgetPaise']).substring(1),
                        (v) {
                      try {
                        s['budgetPaise'] = v.isEmpty ? null : money(v);
                      } catch (_) {
                        s['budgetPaise'] = -1;
                      }
                    }, numeric: true)
                  ] else
                    Field('Position', s['position'], (v) => s['position'] = v),
                  Wrap(spacing: 6, children: [
                    for (int i = 1; i <= 7; i++)
                      FilterChip(
                          label: Text(const [
                            'Mon',
                            'Tue',
                            'Wed',
                            'Thu',
                            'Fri',
                            'Sat',
                            'Sun'
                          ][i - 1]),
                          selected: days.contains(i),
                          onSelected: (on) => setState(() {
                                if (on) {
                                  days.add(i);
                                } else {
                                  days.remove(i);
                                }
                                s['days'] = days;
                              }))
                  ]),
                  if (s['start'] != null || s['end'] != null)
                    TextButton(
                        onPressed: () => setState(() {
                              s['start'] = null;
                              s['end'] = null;
                            }),
                        child: const Text('Clear time range')),
                  for (final k in ['start', 'end'])
                    OutlinedButton(
                        onPressed: () async {
                          final t = await showTimePicker(
                              context: context, initialTime: TimeOfDay.now());
                          if (t != null && mounted)
                            setState(() => s[k] =
                                '${t.hour.toString().padLeft(2, '0')}:${t.minute.toString().padLeft(2, '0')}');
                        },
                        child: Text("$k (IST) · ${s[k] ?? 'Any'}"))
                ])
              ])
        ]);
  }
}

class SportTile extends StatelessWidget {
  final String sport;
  final bool selected;
  final VoidCallback onTap;
  const SportTile(this.sport, this.selected, this.onTap, {super.key});
  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final ink = selected ? const Color(0xff0d0d0d) : scheme.onSurface;
    return Semantics(
        button: true,
        selected: selected,
        child: Material(
            color: selected ? const Color(0xffff856c) : scheme.surface,
            shape: RoundedRectangleBorder(
                borderRadius: BorderRadius.circular(12),
                side: BorderSide(
                    color:
                        selected ? const Color(0xff75982f) : scheme.outline)),
            clipBehavior: Clip.antiAlias,
            child: InkWell(
                onTap: onTap,
                child: Padding(
                    padding: const EdgeInsets.all(14),
                    child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        spacing: 12,
                        children: [
                          Row(
                              mainAxisAlignment: MainAxisAlignment.spaceBetween,
                              children: [
                                ClipRRect(
                                    borderRadius: BorderRadius.circular(8),
                                    child: Image.asset('assets/$sport.webp',
                                        width: 62,
                                        height: 48,
                                        fit: BoxFit.cover,
                                        cacheWidth: 156,
                                        excludeFromSemantics: true)),
                                Icon(selected ? Icons.check_circle : Icons.add,
                                    color: ink, size: 18)
                              ]),
                          Text(sport,
                              style: TextStyle(
                                  color: ink,
                                  fontSize: 13,
                                  fontWeight: FontWeight.w800))
                        ])))));
  }
}

class SportIcon extends StatelessWidget {
  final String sport;
  final double size;
  final Color? color;
  const SportIcon(this.sport, {super.key, this.size = 24, this.color});
  @override
  Widget build(BuildContext context) {
    if (sport != 'BADMINTON')
      return Icon(sports[sport], size: size, color: color);
    return CustomPaint(
        size: Size.square(size),
        painter: _Shuttle(color ??
            IconTheme.of(context).color ??
            Theme.of(context).colorScheme.onSurface));
  }
}

class _Shuttle extends CustomPainter {
  final Color ink;
  const _Shuttle(this.ink);
  @override
  void paint(Canvas canvas, Size size) {
    canvas.scale(size.width / 30);
    canvas.translate(15, 15);
    canvas.rotate(.65);
    final pen = Paint()
      ..color = ink
      ..style = PaintingStyle.stroke
      ..strokeCap = StrokeCap.round
      ..strokeJoin = StrokeJoin.round
      ..strokeWidth = 2;
    final body = Path()
      ..moveTo(-4, 5)
      ..lineTo(-11, -11)
      ..lineTo(-6, -9)
      ..lineTo(-3, -12)
      ..lineTo(0, -9)
      ..lineTo(3, -12)
      ..lineTo(6, -9)
      ..lineTo(11, -11)
      ..lineTo(4, 5)
      ..close();
    canvas.drawPath(body, pen);
    canvas.drawLine(const Offset(-4, -9), const Offset(-1, 4), pen);
    canvas.drawLine(const Offset(4, -9), const Offset(1, 4), pen);
    final tip = Path()
      ..moveTo(-5, 8)
      ..lineTo(5, 8)
      ..cubicTo(5, 15, -5, 15, -5, 8);
    canvas.drawPath(tip, pen..style = PaintingStyle.fill);
  }

  @override
  bool shouldRepaint(_Shuttle oldDelegate) => ink != oldDelegate.ink;
}
