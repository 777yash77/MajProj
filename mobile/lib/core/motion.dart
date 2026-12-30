import 'dart:math' as math;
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

class _RankBadgeState extends State<RankBadge>
    with SingleTickerProviderStateMixin {
  AnimationController? _ctrl;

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

  Duration get _period => switch (_key) {
        'DIAMOND' => const Duration(milliseconds: 2600),
        'PLATINUM' => const Duration(milliseconds: 3200),
        'GOLD' => const Duration(milliseconds: 3800),
        'SILVER' => const Duration(milliseconds: 4600),
        _ => const Duration(milliseconds: 5400),
      };

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    final disabled = MediaQuery.disableAnimationsOf(context);
    if (disabled) {
      _ctrl?.dispose();
      _ctrl = null;
    } else if (_ctrl == null) {
      _ctrl = AnimationController(vsync: this, duration: _period)..repeat();
    } else if (_ctrl!.duration != _period) {
      _ctrl!
        ..duration = _period
        ..repeat();
    }
  }

  @override
  void dispose() {
    _ctrl?.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final dark = widget.onDark || Theme.of(context).brightness == Brightness.dark;
    final palette = _tierPalettes[_key] ?? _tierPalettes['BRONZE']!;
    final emblem = RepaintBoundary(
      child: _ctrl == null
          ? CustomPaint(
              size: Size(widget.size * 1.15, widget.size),
              painter: _EpicTierPainter(key: _key, p: palette, t: 0.25),
            )
          : AnimatedBuilder(
              animation: _ctrl!,
              builder: (_, __) => CustomPaint(
                size: Size(widget.size * 1.15, widget.size),
                painter:
                    _EpicTierPainter(key: _key, p: palette, t: _ctrl!.value),
              ),
            ),
    );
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
    rimB: Color(0xff28613a),
    rimC: Color(0xff133820),
    leftA: Color(0xff4fa86c),
    leftB: Color(0xff28613a),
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
  final double t;
  const _EpicTierPainter({required this.key, required this.p, required this.t});

  @override
  void paint(Canvas canvas, Size size) {
    final sx = size.width / 64.0;
    final sy = size.height / 56.0;
    canvas.save();
    canvas.scale(sx, sy);

    final wave = 0.5 + 0.5 * math.sin(t * math.pi * 2);
    // Subtle micro-levitation for Gold / Platinum / Diamond crests
    final floatOffset = switch (key) {
      'DIAMOND' => -2.4 * wave,
      'PLATINUM' => -1.8 * wave,
      'GOLD' => -1.3 * wave,
      _ => 0.0,
    };
    canvas.translate(0, floatOffset);
    // Breathing ambient halo (harmonic sine easing)
    final auraPaint = Paint()
      ..shader = RadialGradient(
        colors: [
          p.glow.withValues(alpha: 0.26 + 0.5 * wave),
          const Color(0x00000000),
        ],
      ).createShader(
          Rect.fromCircle(center: const Offset(32, 28), radius: 27 + 5 * wave));
    canvas.drawCircle(const Offset(32, 28), 27 + 5 * wave, auraPaint);

    LinearGradient grad(Color a, Color b, [Color? c]) => LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: c == null ? [a, b] : [a, b, c],
        );

    final rimPaint = Paint()
      ..shader = grad(p.rimA, p.rimB, p.rimC)
          .createShader(const Rect.fromLTWH(10, 4, 44, 48));
    final leftPaint = Paint()
      ..shader = grad(p.leftA, p.leftB)
          .createShader(const Rect.fromLTWH(12, 6, 22, 46));
    final rightPaint = Paint()
      ..shader = grad(p.rightA, p.rightB)
          .createShader(const Rect.fromLTWH(32, 6, 22, 46));
    final corePaint = Paint()
      ..shader = RadialGradient(
        center: const Alignment(0, -0.35),
        radius: 0.85,
        colors: [p.coreA, p.coreB],
      ).createShader(const Rect.fromLTWH(18, 12, 28, 34));
    final iconPaint = Paint()
      ..shader = grad(p.iconA, p.iconB)
          .createShader(const Rect.fromLTWH(20, 14, 24, 28));
    final gemPaint = Paint()
      ..shader = RadialGradient(colors: [p.gemA, p.gemB])
          .createShader(const Rect.fromLTWH(26, 20, 12, 16));
    final strokeDark = Paint()
      ..style = PaintingStyle.stroke
      ..strokeWidth = 1.4
      ..color = p.rimC;

    Path poly(List<Offset> pts) {
      final path = Path()..moveTo(pts.first.dx, pts.first.dy);
      for (final pt in pts.skip(1)) {
        path.lineTo(pt.dx, pt.dy);
      }
      return path..close();
    }

    // Outer Wings / Flanges
    if (key == 'SILVER') {
      canvas.drawPath(poly([const Offset(13, 18), const Offset(3, 13), const Offset(8, 27), const Offset(16, 30)]), leftPaint);
      canvas.drawPath(poly([const Offset(51, 18), const Offset(61, 13), const Offset(56, 27), const Offset(48, 30)]), rightPaint);
    } else if (key == 'GOLD' || key == 'PLATINUM' || key == 'DIAMOND') {
      canvas.drawPath(poly([const Offset(14, 13), const Offset(2, 6), const Offset(6, 20), const Offset(15, 22)]), rimPaint);
      canvas.drawPath(poly([const Offset(14, 21), const Offset(4, 22), const Offset(10, 34), const Offset(19, 34)]), leftPaint);
      canvas.drawPath(poly([const Offset(50, 13), const Offset(62, 6), const Offset(58, 20), const Offset(49, 22)]), rimPaint);
      canvas.drawPath(poly([const Offset(50, 21), const Offset(60, 22), const Offset(54, 34), const Offset(45, 34)]), rightPaint);
      if (key == 'DIAMOND') {
        final floatY = -2.6 * wave;
        canvas.save();
        canvas.translate(0, floatY);
        canvas.drawPath(
            poly([const Offset(32, 0), const Offset(36, 5), const Offset(32, 10), const Offset(28, 5)]),
            gemPaint);
        canvas.restore();
      } else {
        canvas.drawPath(poly([const Offset(26, 9), const Offset(32, 1), const Offset(38, 9)]), rimPaint);
      }
    }

    // Sculpted Shield + 3D Split Bevels
    final shield = poly([
      const Offset(32, 6),
      const Offset(51, 12.5),
      const Offset(48, 37.5),
      const Offset(32, 51),
      const Offset(16, 37.5),
      const Offset(13, 12.5),
    ]);
    canvas.drawPath(shield, rimPaint);
    canvas.drawPath(shield, strokeDark);
    canvas.drawPath(poly([const Offset(32, 7.5), const Offset(14.5, 13), const Offset(17.5, 37), const Offset(32, 49.5)]), leftPaint);
    canvas.drawPath(poly([const Offset(32, 7.5), const Offset(49.5, 13), const Offset(46.5, 37), const Offset(32, 49.5)]), rightPaint);

    // Recessed Obsidian Core
    final core = poly([
      const Offset(32, 12),
      const Offset(45, 16.5),
      const Offset(42.5, 35.5),
      const Offset(32, 45.5),
      const Offset(21.5, 35.5),
      const Offset(19, 16.5),
    ]);
    canvas.drawPath(core, corePaint);
    canvas.drawPath(
      core,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = 1.1
        ..color = p.rimA.withValues(alpha: 0.72),
    );

    // Tier Signature Icon
    if (key == 'BRONZE') {
      canvas.drawPath(poly([const Offset(22, 25), const Offset(32, 19), const Offset(42, 25), const Offset(40, 30), const Offset(32, 25), const Offset(24, 30)]), iconPaint);
      canvas.drawPath(poly([const Offset(25, 33), const Offset(32, 29), const Offset(39, 33), const Offset(32, 39)]), iconPaint);
    } else if (key == 'SILVER') {
      canvas.drawPath(poly([const Offset(21, 23), const Offset(32, 16), const Offset(43, 23), const Offset(41, 27.5), const Offset(32, 21.5), const Offset(23, 27.5)]), iconPaint);
      canvas.drawPath(poly([const Offset(23, 30.5), const Offset(32, 24.5), const Offset(41, 30.5), const Offset(32, 40.5)]), iconPaint);
    } else if (key == 'GOLD') {
      canvas.drawPath(poly([const Offset(21, 22), const Offset(26, 26.5), const Offset(32, 16), const Offset(38, 26.5), const Offset(43, 22), const Offset(40.5, 33.5), const Offset(23.5, 33.5)]), iconPaint);
      canvas.drawRRect(RRect.fromRectAndRadius(const Rect.fromLTWH(24.5, 35.2, 15, 2.5), const Radius.circular(1.2)), rimPaint);
      canvas.drawPath(poly([const Offset(32, 25.5), const Offset(35, 29.5), const Offset(32, 33), const Offset(29, 29.5)]), gemPaint);
    } else if (key == 'PLATINUM') {
      canvas.drawPath(
        poly([
          const Offset(32, 14), const Offset(35.2, 24.5), const Offset(44.5, 20.5),
          const Offset(38, 28.5), const Offset(45.5, 32.5), const Offset(36.5, 34),
          const Offset(32, 43), const Offset(27.5, 34), const Offset(18.5, 32.5),
          const Offset(26, 28.5), const Offset(19.5, 20.5), const Offset(28.8, 24.5),
        ]),
        iconPaint,
      );
      canvas.drawPath(poly([const Offset(32, 23), const Offset(36.5, 29), const Offset(32, 35), const Offset(27.5, 29)]), gemPaint);
    } else if (key == 'DIAMOND') {
      canvas.drawPath(poly([const Offset(21, 24), const Offset(27, 16.5), const Offset(37, 16.5), const Offset(43, 24), const Offset(32, 41.5)]), iconPaint);
      canvas.drawPath(poly([const Offset(27, 16.5), const Offset(32, 24), const Offset(37, 16.5)]), Paint()..color = const Color(0xd9ffffff));
      canvas.drawPath(poly([const Offset(26, 24), const Offset(32, 31.5), const Offset(38, 24)]), Paint()..color = p.gemB.withValues(alpha: 0.45));
    } else {
      canvas.drawPath(poly([const Offset(24, 29), const Offset(29.5, 34.5), const Offset(40, 22), const Offset(42, 24.5), const Offset(29.5, 39), const Offset(21.5, 31.5)]), iconPaint);
    }

    // Animated Clipped Sheen Sweep
    if (t < 0.48) {
      final prog = t / 0.48;
      final sxPos = -14 + prog * 90;
      canvas.save();
      canvas.clipPath(shield);
      canvas.drawPath(
        poly([
          Offset(sxPos, 0),
          Offset(sxPos + 14, 0),
          Offset(sxPos - 2, 56),
          Offset(sxPos - 16, 56),
        ]),
        Paint()
          ..shader = const LinearGradient(
            colors: [Color(0x00ffffff), Color(0xb8ffffff), Color(0x00ffffff)],
          ).createShader(Rect.fromLTWH(sxPos - 16, 0, 30, 56)),
      );
      canvas.restore();
    }

    // Twinkling Sparkle Flares (Gold / Platinum / Diamond)
    if (key == 'GOLD' || key == 'PLATINUM' || key == 'DIAMOND') {
      void drawSpark(Offset c, double phase) {
        final s = 0.5 + 0.5 * math.sin(phase * math.pi * 2);
        if (s < 0.35) return;
        final r = 4.2 * s;
        canvas.drawPath(
          poly([
            Offset(c.dx, c.dy - r),
            Offset(c.dx + r * 0.28, c.dy - r * 0.28),
            Offset(c.dx + r, c.dy),
            Offset(c.dx + r * 0.28, c.dy + r * 0.28),
            Offset(c.dx, c.dy + r),
            Offset(c.dx - r * 0.28, c.dy + r * 0.28),
            Offset(c.dx - r, c.dy),
            Offset(c.dx - r * 0.28, c.dy - r * 0.28),
          ]),
          Paint()..color = const Color(0xffffffff).withValues(alpha: s),
        );
      }
      drawSpark(const Offset(47, 17), t);
      if (key == 'PLATINUM' || key == 'DIAMOND') {
        drawSpark(const Offset(17, 34), (t + 0.45) % 1.0);
      }
    }
    canvas.restore();
  }

  @override
  bool shouldRepaint(_EpicTierPainter old) =>
      old.t != t || old.key != key || old.p != p;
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
    const labels = ['Agreed', 'Venue', 'Lineup', 'Check-in', 'Live', 'Verified'];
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
                  duration: PlayGridMotion.resolve(context, PlayGridMotion.base),
                  height: 6,
                  decoration: BoxDecoration(
                    color: i == active && active < 5
                        ? const Color(0xffc5f542)
                        : done
                            ? const Color(0xff28613a)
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
