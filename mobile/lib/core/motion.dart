import 'package:material_ui/material_ui.dart';
import 'match_icon.dart';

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
    final emblem = QuickReveal(
        key: ValueKey(_key),
        pop: true,
        child: Semantics(
            label: palette.label,
            child: RepaintBoundary(
                child: CustomPaint(
                    size: Size(widget.size * 8 / 7, widget.size),
                    painter: _EpicTierPainter(_key, palette)))));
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
        Offset(7, 9),
        Offset(23, 4),
        Offset(41, 4),
        Offset(57, 9),
        Offset(57, 20),
        Offset(51, 24),
        Offset(51, 38),
        Offset(32, 53),
        Offset(13, 38),
        Offset(13, 24),
        Offset(7, 20)
      ],
      [
        Offset(12, 13),
        Offset(24, 9),
        Offset(40, 9),
        Offset(52, 13),
        Offset(52, 18),
        Offset(46, 22),
        Offset(46, 35),
        Offset(32, 46),
        Offset(18, 35),
        Offset(18, 22),
        Offset(12, 18)
      ],
      [
        Offset(16, 14),
        Offset(48, 14),
        Offset(42, 21),
        Offset(36, 21),
        Offset(36, 32),
        Offset(32, 39),
        Offset(28, 32),
        Offset(28, 21),
        Offset(22, 21)
      ],
      [
        Offset(16, 14),
        Offset(32, 14),
        Offset(32, 39),
        Offset(28, 32),
        Offset(28, 21),
        Offset(22, 21)
      ],
      [Offset(21, 26), Offset(25, 29), Offset(25, 36), Offset(21, 33)],
      [Offset(43, 26), Offset(39, 29), Offset(39, 36), Offset(43, 33)]
    ],
    'SILVER': [
      [
        Offset(1, 8),
        Offset(23, 14),
        Offset(32, 3),
        Offset(41, 14),
        Offset(63, 8),
        Offset(56, 23),
        Offset(47, 26),
        Offset(53, 27),
        Offset(46, 36),
        Offset(40, 37),
        Offset(32, 53),
        Offset(24, 37),
        Offset(18, 36),
        Offset(11, 27),
        Offset(17, 26),
        Offset(8, 23)
      ],
      [
        Offset(9, 15),
        Offset(25, 20),
        Offset(32, 10),
        Offset(39, 20),
        Offset(55, 15),
        Offset(52, 20),
        Offset(40, 25),
        Offset(45, 29),
        Offset(36, 34),
        Offset(32, 44),
        Offset(28, 34),
        Offset(19, 29),
        Offset(24, 25),
        Offset(12, 20)
      ],
      [Offset(32, 15), Offset(39, 26), Offset(32, 39), Offset(25, 26)],
      [Offset(32, 15), Offset(32, 39), Offset(25, 26)],
      [Offset(4, 12), Offset(22, 19), Offset(9, 19)],
      [Offset(60, 12), Offset(42, 19), Offset(55, 19)]
    ],
    'GOLD': [
      [
        Offset(3, 10),
        Offset(17, 18),
        Offset(20, 6),
        Offset(27, 14),
        Offset(32, 1),
        Offset(37, 14),
        Offset(44, 6),
        Offset(47, 18),
        Offset(61, 10),
        Offset(52, 38),
        Offset(47, 46),
        Offset(32, 53),
        Offset(17, 46),
        Offset(12, 38)
      ],
      [
        Offset(9, 18),
        Offset(20, 25),
        Offset(22, 16),
        Offset(29, 23),
        Offset(32, 12),
        Offset(35, 23),
        Offset(42, 16),
        Offset(44, 25),
        Offset(55, 18),
        Offset(48, 36),
        Offset(16, 36)
      ],
      [
        Offset(16, 25),
        Offset(25, 30),
        Offset(32, 21),
        Offset(39, 30),
        Offset(48, 25),
        Offset(45, 34),
        Offset(19, 34)
      ],
      [
        Offset(32, 21),
        Offset(32, 34),
        Offset(19, 34),
        Offset(16, 25),
        Offset(25, 30)
      ],
      [
        Offset(16, 39),
        Offset(48, 39),
        Offset(43, 44),
        Offset(32, 49),
        Offset(21, 44)
      ],
      [Offset(32, 39), Offset(45, 39), Offset(32, 47)]
    ],
    'PLATINUM': [
      [
        Offset(32, 1),
        Offset(40, 11),
        Offset(51, 10),
        Offset(50, 21),
        Offset(63, 28),
        Offset(50, 35),
        Offset(51, 46),
        Offset(40, 45),
        Offset(32, 55),
        Offset(24, 45),
        Offset(13, 46),
        Offset(14, 35),
        Offset(1, 28),
        Offset(14, 21),
        Offset(13, 10),
        Offset(24, 11)
      ],
      [
        Offset(32, 7),
        Offset(39, 16),
        Offset(46, 15),
        Offset(45, 23),
        Offset(55, 28),
        Offset(45, 33),
        Offset(46, 41),
        Offset(39, 40),
        Offset(32, 49),
        Offset(25, 40),
        Offset(18, 41),
        Offset(19, 33),
        Offset(9, 28),
        Offset(19, 23),
        Offset(18, 15),
        Offset(25, 16)
      ],
      [
        Offset(32, 10),
        Offset(36, 24),
        Offset(50, 28),
        Offset(36, 32),
        Offset(32, 46),
        Offset(28, 32),
        Offset(14, 28),
        Offset(28, 24)
      ],
      [Offset(32, 10), Offset(32, 28), Offset(14, 28), Offset(28, 24)],
      [Offset(32, 28), Offset(50, 28), Offset(36, 32), Offset(32, 46)],
      [Offset(32, 23), Offset(37, 28), Offset(32, 33), Offset(27, 28)]
    ],
    'DIAMOND': [
      [
        Offset(1, 12),
        Offset(16, 17),
        Offset(12, 4),
        Offset(25, 10),
        Offset(32, 1),
        Offset(39, 10),
        Offset(52, 4),
        Offset(48, 17),
        Offset(63, 12),
        Offset(57, 31),
        Offset(48, 34),
        Offset(52, 37),
        Offset(43, 44),
        Offset(38, 44),
        Offset(32, 55),
        Offset(26, 44),
        Offset(21, 44),
        Offset(12, 37),
        Offset(16, 34),
        Offset(7, 31)
      ],
      [
        Offset(6, 18),
        Offset(21, 24),
        Offset(18, 12),
        Offset(27, 16),
        Offset(32, 8),
        Offset(37, 16),
        Offset(46, 12),
        Offset(43, 24),
        Offset(58, 18),
        Offset(54, 28),
        Offset(44, 32),
        Offset(32, 48),
        Offset(20, 32),
        Offset(10, 28)
      ],
      [
        Offset(13, 25),
        Offset(23, 16),
        Offset(41, 16),
        Offset(51, 25),
        Offset(32, 45)
      ],
      [Offset(13, 25), Offset(51, 25), Offset(32, 45)],
      [Offset(14, 25), Offset(24, 25), Offset(32, 44)],
      [Offset(50, 25), Offset(40, 25), Offset(32, 44)],
      [Offset(24, 25), Offset(32, 17), Offset(40, 25), Offset(32, 43)],
      [Offset(23, 16), Offset(31, 17), Offset(24, 24)],
      [Offset(41, 16), Offset(33, 17), Offset(40, 24)]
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
      ..color = const Color(0xff161616)
      ..style = PaintingStyle.stroke
      ..strokeWidth = 1.5
      ..strokeJoin = StrokeJoin.round;
    for (var i = 0; i < 3; i++) {
      final path = Path()..addPolygon(parts[i], true);
      canvas.drawPath(path, i == 1 ? (Paint()..color = p.coreB) : metal);
      if (i == 0) canvas.drawPath(path, edge);
    }
    edge
      ..strokeWidth = 0.55
      ..color = p.coreB;
    for (var i = 3; i < parts.length; i++) {
      final facet = Path()..addPolygon(parts[i], true);
      canvas.drawPath(
          facet,
          Paint()
            ..color = (i == 3
                    ? p.coreB
                    : i.isEven
                        ? Colors.white
                        : p.rimA)
                .withValues(alpha: i == 3 ? 0.4 : 0.72));
      canvas.drawPath(facet, edge);
    }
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
        color: dark ? const Color(0xff323232) : const Color(0xffe6e6e6),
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
                        ? const Color(0xffff856c)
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
