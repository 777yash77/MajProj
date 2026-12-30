import 'package:material_ui/material_ui.dart';

/// Centralized PlayGrid Motion Design System tokens for Flutter.
/// Mirrors web CSS tokens (--dur-*, --ease-*) and strictly respects reduced-motion accessibility.
class PlayGridMotion {
  static const instant = Duration(milliseconds: 60);
  static const press = Duration(milliseconds: 100);
  static const fast = Duration(milliseconds: 130);
  static const toggle = Duration(milliseconds: 160);
  static const base = Duration(milliseconds: 200);
  static const page = Duration(milliseconds: 240);
  static const celebrate = Duration(milliseconds: 340);

  static const curveOut = Cubic(0.22, 1.0, 0.36, 1.0);
  static const curveSpring = Cubic(0.34, 1.4, 0.64, 1.0);

  static Duration resolve(BuildContext context, Duration target) =>
      MediaQuery.disableAnimationsOf(context) ? Duration.zero : target;
}

/// Tactile press-scale wrapper for interactive cards and buttons (GPU Transform only).
class PressScale extends StatefulWidget {
  final Widget child;
  final VoidCallback? onTap;
  const PressScale({super.key, required this.child, this.onTap});
  @override
  State<PressScale> createState() => _PressScaleState();
}

class _PressScaleState extends State<PressScale> {
  bool _down = false;
  @override
  Widget build(BuildContext context) => GestureDetector(
        onTapDown: (_) => setState(() => _down = true),
        onTapCancel: () => setState(() => _down = false),
        onTapUp: (_) {
          setState(() => _down = false);
          widget.onTap?.call();
        },
        child: AnimatedScale(
          scale: _down ? 0.96 : 1.0,
          duration: PlayGridMotion.resolve(context, PlayGridMotion.press),
          curve: PlayGridMotion.curveOut,
          child: widget.child,
        ),
      );
}

/// Epic metallic animated rank emblems (Bronze -> Silver -> Gold -> Platinum -> Diamond)
/// mirroring the web TierEmblem library with GPU CustomPainter shaders and reduced-motion support.
class RankBadge extends StatefulWidget {
  final String tier;
  final double size;
  final bool showLabel;
  final bool onDark;
  const RankBadge(
    this.tier, {
    super.key,
    this.size = 24,
    this.showLabel = true,
    this.onDark = false,
  });

  @override
  State<RankBadge> createState() => _RankBadgeState();
}

class _RankBadgeState extends State<RankBadge> {
  String get _key {
    final up = widget.tier.toUpperCase();
    if (up == 'SILVER' ||
        up == 'GOLD' ||
        up == 'PLATINUM' ||
        up == 'DIAMOND' ||
        up == 'RELIABLE') {
      return up;
    }
    return 'BRONZE';
  }

  @override
  Widget build(BuildContext context) {
    final dark =
        widget.onDark || Theme.of(context).brightness == Brightness.dark;
    final palette = _tierPalettes[_key] ?? _tierPalettes['BRONZE']!;
    final emblem = Semantics(
        label: palette.label,
        child: RepaintBoundary(
            child: CustomPaint(
                size: Size(widget.size * 8 / 7, widget.size),
                painter: _EpicTierPainter(_key, palette))));
    if (!widget.showLabel) return emblem;
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        emblem,
        const SizedBox(width: 6),
        Text(
          palette.label,
          style: TextStyle(
            color: dark ? palette.rimA : palette.textLight,
            fontSize: 13,
            fontWeight: FontWeight.w900,
            letterSpacing: 0.2,
          ),
        ),
      ],
    );
  }
}

class _TierPalette {
  final String label;
  final Color rimA, rimB, rimC, leftA, leftB, rightA, rightB, coreA, coreB;
  final Color iconA, iconB, gemA, gemB, glow, textLight;
  const _TierPalette({
    required this.label,
    required this.rimA,
    required this.rimB,
    required this.rimC,
    required this.leftA,
    required this.leftB,
    required this.rightA,
    required this.rightB,
    required this.coreA,
    required this.coreB,
    required this.iconA,
    required this.iconB,
    required this.gemA,
    required this.gemB,
    required this.glow,
    required this.textLight,
  });
}

const _tierPalettes = <String, _TierPalette>{
  'BRONZE': _TierPalette(
    label: 'Bronze',
    rimA: Color(0xfff2ba88),
    rimB: Color(0xffa85c2d),
    rimC: Color(0xff5c2b12),
    leftA: Color(0xffd88d55),
    leftB: Color(0xff8f4a22),
    rightA: Color(0xff7b3d1a),
    rightB: Color(0xff421e0c),
    coreA: Color(0xff3b1b0c),
    coreB: Color(0xff1c0b04),
    iconA: Color(0xffffcf9f),
    iconB: Color(0xffb86431),
    gemA: Color(0xffffd6a8),
    gemB: Color(0xffc96f32),
    glow: Color(0x66e28944),
    textLight: Color(0xff6b3113),
  ),
  'SILVER': _TierPalette(
    label: 'Silver',
    rimA: Color(0xfff4f9ff),
    rimB: Color(0xff9bb0c4),
    rimC: Color(0xff455666),
    leftA: Color(0xffe3edf7),
    leftB: Color(0xff8ca2b8),
    rightA: Color(0xff6e8398),
    rightB: Color(0xff344454),
    coreA: Color(0xff22303e),
    coreB: Color(0xff101822),
    iconA: Color(0xffffffff),
    iconB: Color(0xffa9bfd4),
    gemA: Color(0xffffffff),
    gemB: Color(0xff88c2ff),
    glow: Color(0x77b6d0e8),
    textLight: Color(0xff2b3c4d),
  ),
  'GOLD': _TierPalette(
    label: 'Gold',
    rimA: Color(0xfffff5b8),
    rimB: Color(0xffe8a81e),
    rimC: Color(0xff7c4704),
    leftA: Color(0xffffdf6b),
    leftB: Color(0xffc9850d),
    rightA: Color(0xffa36306),
    rightB: Color(0xff5a3102),
    coreA: Color(0xff321f06),
    coreB: Color(0xff160d02),
    iconA: Color(0xfffff7c4),
    iconB: Color(0xffe59d14),
    gemA: Color(0xfffff3b0),
    gemB: Color(0xffff6b00),
    glow: Color(0x88ffc630),
    textLight: Color(0xff6c3c03),
  ),
  'PLATINUM': _TierPalette(
    label: 'Platinum',
    rimA: Color(0xffe6ffff),
    rimB: Color(0xff4ccad4),
    rimC: Color(0xff0f4e5c),
    leftA: Color(0xffc3fbff),
    leftB: Color(0xff2fa1b0),
    rightA: Color(0xff1b6f7e),
    rightB: Color(0xff0b3642),
    coreA: Color(0xff0c2b35),
    coreB: Color(0xff05141a),
    iconA: Color(0xffefffff),
    iconB: Color(0xff45d9e0),
    gemA: Color(0xffeaffff),
    gemB: Color(0xff00e5ff),
    glow: Color(0x884ae8eb),
    textLight: Color(0xff0c4350),
  ),
  'DIAMOND': _TierPalette(
    label: 'Diamond',
    rimA: Color(0xfff0f8ff),
    rimB: Color(0xff5d9bff),
    rimC: Color(0xff4e2ac2),
    leftA: Color(0xffcfeaff),
    leftB: Color(0xff3b7ef7),
    rightA: Color(0xff5842e8),
    rightB: Color(0xff1b1d63),
    coreA: Color(0xff101a47),
    coreB: Color(0xff080b26),
    iconA: Color(0xfff2fbff),
    iconB: Color(0xff76d7ff),
    gemA: Color(0xffffffff),
    gemB: Color(0xff9b5cff),
    glow: Color(0xaa6ea8ff),
    textLight: Color(0xff1e3584),
  ),
  'RELIABLE': _TierPalette(
    label: 'Reliable',
    rimA: Color(0xffa7f3c2),
    rimB: Color(0xffa33034),
    rimC: Color(0xff133820),
    leftA: Color(0xff4fa86c),
    leftB: Color(0xffa33034),
    rightA: Color(0xff1e4d2d),
    rightB: Color(0xff0f2a18),
    coreA: Color(0xff0f2d1a),
    coreB: Color(0xff07180d),
    iconA: Color(0xffd7ffe5),
    iconB: Color(0xff67d18c),
    gemA: Color(0xffffffff),
    gemB: Color(0xff4ade80),
    glow: Color(0x664ade80),
    textLight: Color(0xff19492a),
  ),
};

class _EpicTierPainter extends CustomPainter {
  final String key;
  final _TierPalette p;
  const _EpicTierPainter(this.key, this.p);
  static const cuts = <String, List<List<Offset>>>{
    'BRONZE': [
      [
        Offset(32, 4),
        Offset(54, 12),
        Offset(52, 35),
        Offset(32, 53),
        Offset(12, 35),
        Offset(10, 12)
      ],
      [
        Offset(15, 16),
        Offset(32, 10),
        Offset(49, 16),
        Offset(47, 32),
        Offset(32, 46),
        Offset(17, 32)
      ],
      [
        Offset(20, 20),
        Offset(32, 26),
        Offset(44, 20),
        Offset(44, 28),
        Offset(32, 37),
        Offset(20, 28)
      ]
    ],
    'SILVER': [
      [
        Offset(2, 12),
        Offset(21, 14),
        Offset(32, 2),
        Offset(43, 14),
        Offset(62, 12),
        Offset(53, 30),
        Offset(45, 32),
        Offset(45, 40),
        Offset(32, 53),
        Offset(19, 40),
        Offset(19, 32),
        Offset(11, 30)
      ],
      [
        Offset(11, 19),
        Offset(24, 21),
        Offset(32, 10),
        Offset(40, 21),
        Offset(53, 19),
        Offset(42, 29),
        Offset(39, 39),
        Offset(32, 46),
        Offset(25, 39),
        Offset(22, 29)
      ],
      [Offset(32, 17), Offset(41, 27), Offset(32, 39), Offset(23, 27)]
    ],
    'GOLD': [
      [
        Offset(32, 1),
        Offset(41, 6),
        Offset(52, 8),
        Offset(54, 18),
        Offset(60, 28),
        Offset(54, 38),
        Offset(52, 48),
        Offset(42, 50),
        Offset(32, 55),
        Offset(22, 50),
        Offset(12, 48),
        Offset(10, 38),
        Offset(4, 28),
        Offset(10, 18),
        Offset(12, 8),
        Offset(23, 6)
      ],
      [
        Offset(32, 7),
        Offset(48, 13),
        Offset(54, 28),
        Offset(48, 43),
        Offset(32, 49),
        Offset(16, 43),
        Offset(10, 28),
        Offset(16, 13)
      ],
      [
        Offset(17, 20),
        Offset(26, 26),
        Offset(32, 15),
        Offset(38, 26),
        Offset(47, 20),
        Offset(42, 37),
        Offset(22, 37)
      ]
    ],
    'PLATINUM': [
      [
        Offset(32, 1),
        Offset(43, 14),
        Offset(59, 6),
        Offset(54, 23),
        Offset(62, 30),
        Offset(48, 37),
        Offset(49, 50),
        Offset(38, 46),
        Offset(32, 55),
        Offset(26, 46),
        Offset(15, 50),
        Offset(16, 37),
        Offset(2, 30),
        Offset(10, 23),
        Offset(5, 6),
        Offset(21, 14)
      ],
      [
        Offset(32, 9),
        Offset(41, 21),
        Offset(51, 16),
        Offset(46, 28),
        Offset(53, 30),
        Offset(42, 34),
        Offset(40, 42),
        Offset(32, 47),
        Offset(24, 42),
        Offset(22, 34),
        Offset(11, 30),
        Offset(18, 28),
        Offset(13, 16),
        Offset(23, 21)
      ],
      [
        Offset(32, 15),
        Offset(35, 25),
        Offset(44, 28),
        Offset(35, 31),
        Offset(32, 41),
        Offset(29, 31),
        Offset(20, 28),
        Offset(29, 25)
      ]
    ],
    'DIAMOND': [
      [
        Offset(1, 19),
        Offset(13, 4),
        Offset(26, 7),
        Offset(32, 1),
        Offset(38, 7),
        Offset(51, 4),
        Offset(63, 19),
        Offset(55, 35),
        Offset(47, 35),
        Offset(32, 55),
        Offset(17, 35),
        Offset(9, 35)
      ],
      [
        Offset(7, 20),
        Offset(16, 11),
        Offset(25, 14),
        Offset(32, 8),
        Offset(39, 14),
        Offset(48, 11),
        Offset(57, 20),
        Offset(50, 29),
        Offset(45, 28),
        Offset(32, 48),
        Offset(19, 28),
        Offset(14, 29)
      ],
      [
        Offset(15, 21),
        Offset(23, 15),
        Offset(32, 19),
        Offset(41, 15),
        Offset(49, 21),
        Offset(32, 42)
      ]
    ],
  };
  @override
  void paint(Canvas canvas, Size size) {
    final parts = cuts[key] ?? cuts['SILVER']!;
    canvas.save();
    canvas.scale(size.width / 64, size.height / 56);
    final metal = Paint()
      ..shader = LinearGradient(
              begin: Alignment.topLeft,
              end: Alignment.bottomRight,
              colors: [p.rimA, p.rimB, Colors.white, p.rimB, p.rimC],
              stops: const [0, .33, .47, .55, 1])
          .createShader(const Rect.fromLTWH(0, 0, 64, 56));
    final edge = Paint()
      ..color = const Color(0xff292238)
      ..style = PaintingStyle.stroke
      ..strokeWidth = 1.5
      ..strokeJoin = StrokeJoin.round;
    for (var i = 0; i < 3; i++) {
      final path = Path()..addPolygon(parts[i], true);
      canvas.drawPath(path, i == 1 ? (Paint()..color = p.coreB) : metal);
      if (i == 0) canvas.drawPath(path, edge);
    }
    if (key == 'DIAMOND')
      canvas.drawPath(
          Path()
            ..moveTo(15, 21)
            ..lineTo(49, 21)
            ..moveTo(23, 15)
            ..lineTo(32, 42)
            ..lineTo(41, 15),
          edge);
    canvas.restore();
  }

  @override
  bool shouldRepaint(_EpicTierPainter old) => old.key != key || old.p != p;
}

/// Lightweight layout-matched skeleton placeholder (zero heavy shimmer loops on low-RAM Android).
class SkeletonBox extends StatelessWidget {
  final double height;
  final double? width;
  const SkeletonBox({super.key, this.height = 14, this.width});
  @override
  Widget build(BuildContext context) {
    final dark = Theme.of(context).brightness == Brightness.dark;
    return Container(
      height: height,
      width: width,
      decoration: BoxDecoration(
        color: dark ? const Color(0xff233446) : const Color(0xffe1e7ee),
        borderRadius: BorderRadius.circular(8),
      ),
    );
  }
}

/// Match progress timeline strip mirroring the web MatchProgressTimeline.
class MatchProgressBar extends StatelessWidget {
  final String status;
  const MatchProgressBar(this.status, {super.key});
  static int _stage(String s) {
    switch (s.toUpperCase()) {
      case 'DRAFT':
        return 0;
      case 'OPPONENT_CONFIRMED':
        return 1;
      case 'LINEUPS_CONFIRMED':
      case 'SCHEDULED':
        return 2;
      case 'AWAITING_CHECK_IN':
      case 'CHECK_IN_OPEN':
      case 'READY_TO_START':
        return 3;
      case 'IN_PROGRESS':
      case 'RESULT_PENDING':
        return 4;
      case 'COMPLETED':
      case 'VERIFIED':
        return 5;
      default:
        return -1;
    }
  }

  @override
  Widget build(BuildContext context) {
    final active = _stage(status);
    if (active < 0) return const SizedBox.shrink();
    const labels = [
      'Agreed',
      'Venue',
      'Lineup',
      'Check-in',
      'Live',
      'Verified'
    ];
    final cs = Theme.of(context).colorScheme;
    return Row(
      children: List.generate(labels.length, (i) {
        final done = i <= active;
        return Expanded(
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: 2),
            child: Column(
              children: [
                AnimatedContainer(
                  duration:
                      PlayGridMotion.resolve(context, PlayGridMotion.base),
                  height: 6,
                  decoration: BoxDecoration(
                    color: i == active && active < 5
                        ? const Color(0xffffab98)
                        : done
                            ? const Color(0xffa33034)
                            : cs.outlineVariant,
                    borderRadius: BorderRadius.circular(999),
                  ),
                ),
                const SizedBox(height: 4),
                Text(labels[i],
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: TextStyle(
                        fontSize: 10,
                        fontWeight: done ? FontWeight.w800 : FontWeight.w500)),
              ],
            ),
          ),
        );
      }),
    );
  }
}
