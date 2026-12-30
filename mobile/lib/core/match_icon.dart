import 'package:material_ui/material_ui.dart';

enum MatchSymbol {
  home,
  explore,
  bolt,
  message,
  bookmark,
  heart,
  venuebooking,
  contract,
  cup,
  football,
  cricket,
  profileedit,
  profile
}

class MatchIcon extends StatelessWidget {
  final MatchSymbol symbol;
  final double? size;
  const MatchIcon(this.symbol, {super.key, this.size});
  @override
  Widget build(BuildContext context) {
    final theme = IconTheme.of(context);
    return CustomPaint(
        size: Size.square(size ?? theme.size ?? 22),
        painter: _Mark(
            symbol, theme.color ?? Theme.of(context).colorScheme.onSurface));
  }
}

class _Mark extends CustomPainter {
  final MatchSymbol symbol;
  final Color color;
  const _Mark(this.symbol, this.color);
  @override
  void paint(Canvas canvas, Size size) {
    final path = Path();
    switch (symbol) {
      case MatchSymbol.home:
        path
          ..moveTo(3, 10)
          ..lineTo(12, 3)
          ..lineTo(21, 10)
          ..lineTo(21, 21)
          ..lineTo(15, 21)
          ..lineTo(15, 14)
          ..lineTo(9, 14)
          ..lineTo(9, 21)
          ..lineTo(3, 21)
          ..close();
      case MatchSymbol.explore:
        path
          ..moveTo(12, 2)
          ..lineTo(19, 5)
          ..lineTo(22, 12)
          ..lineTo(19, 19)
          ..lineTo(12, 22)
          ..lineTo(5, 19)
          ..lineTo(2, 12)
          ..lineTo(5, 5)
          ..close()
          ..moveTo(16.5, 7.5)
          ..lineTo(13.5, 13.5)
          ..lineTo(7.5, 16.5)
          ..lineTo(10.5, 10.5)
          ..close();
      case MatchSymbol.bolt:
        path
          ..moveTo(14, 2)
          ..lineTo(4, 14)
          ..lineTo(11, 14)
          ..lineTo(9, 22)
          ..lineTo(21, 9)
          ..lineTo(13, 9)
          ..close();
      case MatchSymbol.message:
        path
          ..moveTo(3, 4)
          ..lineTo(18, 4)
          ..lineTo(21, 7)
          ..lineTo(21, 17)
          ..lineTo(11, 17)
          ..lineTo(5, 21)
          ..lineTo(5, 17)
          ..lineTo(3, 17)
          ..close()
          ..moveTo(7, 9)
          ..lineTo(17, 9)
          ..moveTo(7, 13)
          ..lineTo(13, 13);
      case MatchSymbol.bookmark:
        path
          ..moveTo(5, 3)
          ..lineTo(16, 3)
          ..lineTo(19, 6)
          ..lineTo(19, 22)
          ..lineTo(12, 17)
          ..lineTo(5, 22)
          ..close()
          ..moveTo(9, 8)
          ..lineTo(15, 8);
      case MatchSymbol.heart:
        path
          ..moveTo(12, 21)
          ..lineTo(3.8, 13)
          ..quadraticBezierTo(0.2, 9, 3.7, 5)
          ..quadraticBezierTo(8, 1, 12, 6)
          ..quadraticBezierTo(16, 1, 20.3, 5)
          ..quadraticBezierTo(23.8, 9, 20.2, 13)
          ..close();
      case MatchSymbol.venuebooking:
        path
          ..moveTo(3, 6)
          ..lineTo(21, 6)
          ..lineTo(21, 21)
          ..lineTo(3, 21)
          ..close()
          ..moveTo(7, 3)
          ..lineTo(7, 8)
          ..moveTo(17, 3)
          ..lineTo(17, 8)
          ..moveTo(3, 11)
          ..lineTo(21, 11)
          ..moveTo(9, 16)
          ..lineTo(11, 18)
          ..lineTo(15, 14);
      case MatchSymbol.contract:
        path
          ..moveTo(5, 2)
          ..lineTo(15, 2)
          ..lineTo(20, 7)
          ..lineTo(20, 22)
          ..lineTo(5, 22)
          ..close()
          ..moveTo(15, 2)
          ..lineTo(15, 7)
          ..lineTo(20, 7)
          ..moveTo(9, 10)
          ..lineTo(14, 10)
          ..moveTo(9, 14)
          ..lineTo(15, 14)
          ..moveTo(9, 18)
          ..lineTo(11, 19)
          ..lineTo(15, 16);
      case MatchSymbol.cup:
        path
          ..moveTo(6, 3)
          ..lineTo(18, 3)
          ..lineTo(18, 9)
          ..quadraticBezierTo(18, 15, 12, 16)
          ..quadraticBezierTo(6, 15, 6, 9)
          ..close()
          ..moveTo(6, 5)
          ..lineTo(2, 5)
          ..quadraticBezierTo(2, 12, 7, 12)
          ..moveTo(18, 5)
          ..lineTo(22, 5)
          ..quadraticBezierTo(22, 12, 17, 12)
          ..moveTo(12, 16)
          ..lineTo(12, 20)
          ..moveTo(7, 21)
          ..lineTo(17, 21);
      case MatchSymbol.football:
        path
          ..moveTo(22, 12)
          ..arcToPoint(const Offset(2, 12), radius: const Radius.circular(10))
          ..arcToPoint(const Offset(22, 12), radius: const Radius.circular(10))
          ..close()
          ..moveTo(12, 7)
          ..lineTo(17, 11)
          ..lineTo(15, 16)
          ..lineTo(9, 16)
          ..lineTo(7, 11)
          ..close()
          ..moveTo(12, 7)
          ..lineTo(12, 2)
          ..moveTo(17, 11)
          ..lineTo(21, 9)
          ..moveTo(15, 16)
          ..lineTo(18, 20)
          ..moveTo(9, 16)
          ..lineTo(6, 20)
          ..moveTo(7, 11)
          ..lineTo(3, 9);
      case MatchSymbol.cricket:
        path
          ..moveTo(4, 13)
          ..lineTo(14, 3)
          ..lineTo(20, 9)
          ..lineTo(10, 19)
          ..lineTo(6, 17)
          ..close()
          ..moveTo(6, 17)
          ..lineTo(2, 21)
          ..moveTo(11, 6)
          ..lineTo(17, 12)
          ..moveTo(21, 18)
          ..arcToPoint(const Offset(16, 18), radius: const Radius.circular(2.5))
          ..arcToPoint(const Offset(21, 18), radius: const Radius.circular(2.5))
          ..close();
      case MatchSymbol.profileedit:
        path
          ..moveTo(13, 7)
          ..arcToPoint(const Offset(5, 7), radius: const Radius.circular(4))
          ..arcToPoint(const Offset(13, 7), radius: const Radius.circular(4))
          ..close()
          ..moveTo(2, 20)
          ..quadraticBezierTo(2, 14, 10, 14)
          ..moveTo(12, 21)
          ..lineTo(12, 18)
          ..lineTo(20, 10)
          ..lineTo(23, 13)
          ..lineTo(15, 21)
          ..close();
      case MatchSymbol.profile:
        path
          ..moveTo(16, 7)
          ..arcToPoint(const Offset(8, 7), radius: const Radius.circular(4))
          ..arcToPoint(const Offset(16, 7), radius: const Radius.circular(4))
          ..close()
          ..moveTo(4, 21)
          ..lineTo(4, 19)
          ..quadraticBezierTo(4, 14, 12, 14)
          ..quadraticBezierTo(20, 14, 20, 19)
          ..lineTo(20, 21)
          ..close();
    }
    canvas.save();
    canvas.scale(size.width / 24, size.height / 24);
    canvas.drawPath(
        path,
        Paint()
          ..color = color
          ..style = PaintingStyle.stroke
          ..strokeCap = StrokeCap.round
          ..strokeJoin = StrokeJoin.round
          ..strokeWidth = 1.85);
    canvas.restore();
  }

  @override
  bool shouldRepaint(_Mark old) => symbol != old.symbol || color != old.color;
}

class QuickReveal extends StatelessWidget {
  final Widget child;
  final bool pop;
  const QuickReveal({super.key, required this.child, this.pop = false});
  @override
  Widget build(BuildContext context) {
    if (MediaQuery.disableAnimationsOf(context)) return child;
    return TweenAnimationBuilder<double>(
        tween: Tween(begin: 0, end: 1),
        duration: const Duration(milliseconds: 180),
        curve: Curves.easeOutCubic,
        child: child,
        builder: (_, t, w) => pop
            ? Transform.scale(
                scale: 1 - 0.22 * (1 - t) + 0.55 * t * (1 - t), child: w)
            : Opacity(
                opacity: t,
                child: Transform.translate(
                    offset: Offset(0, 5 * (1 - t)), child: w)));
  }
}
