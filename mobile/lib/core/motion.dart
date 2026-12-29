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

/// Restrained geometric rank/milestone badge matching the web RankEmblem library.
class RankBadge extends StatelessWidget {
  final String tier;
  const RankBadge(this.tier, {super.key});
  @override
  Widget build(BuildContext context) {
    final map = <String, (String, Color, String)>{
      'BRONZE': ('Bronze', const Color(0xff8c5a3c), 'I'),
      'SILVER': ('Silver', const Color(0xff5d6b7a), 'II'),
      'GOLD': ('Gold', const Color(0xff9d7417), 'III'),
      'PLATINUM': ('Platinum', const Color(0xff26646e), 'IV'),
      'DIAMOND': ('Diamond', const Color(0xff284c8f), 'V'),
      'RELIABLE': ('Reliable', const Color(0xff28613a), '✓'),
    };
    final entry = map[tier.toUpperCase()] ?? map['BRONZE']!;
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
      decoration: BoxDecoration(
        color: entry.$2,
        borderRadius: BorderRadius.circular(999),
      ),
      child: Text(
        '${entry.$3}  ${entry.$1}',
        style: const TextStyle(
          color: Colors.white,
          fontSize: 12,
          fontWeight: FontWeight.w800,
        ),
      ),
    );
  }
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
