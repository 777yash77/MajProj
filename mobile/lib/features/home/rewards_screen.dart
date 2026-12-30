import 'dart:math' as math;
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import '../../core/motion.dart';
import '../../core/widgets.dart';
import '../auth/auth_provider.dart';

class RewardsScreen extends ConsumerStatefulWidget {
  const RewardsScreen({super.key});
  @override
  ConsumerState<RewardsScreen> createState() => _RewardsScreenState();
}

class _RewardsScreenState extends ConsumerState<RewardsScreen> {
  String? _busyCode;

  Future<void> _redeemVoucher(Data vc, int balance) async {
    final code = '${vc['code']}';
    final cost = (vc['coinCost'] as num?)?.toInt() ?? 0;
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: Text("Redeem ${vc['title']}?"),
        content: Text(
          "Spends $cost PlayGrid Coins. Balance after: ${math.max(0, balance - cost)}. Valid ${vc['validDays']} days (direct-venue test voucher).",
        ),
        actions: [
          TextButton(
              onPressed: () => Navigator.pop(ctx, false),
              child: const Text('Cancel')),
          FilledButton(
              style: FilledButton.styleFrom(
                backgroundColor: const Color(0xffc5f542),
                foregroundColor: const Color(0xff101820),
              ),
              onPressed: () => Navigator.pop(ctx, true),
              child: const Text('Confirm redeem')),
        ],
      ),
    );
    if (confirmed != true || !mounted) return;
    setState(() => _busyCode = code);
    try {
      final idem = 'mob-vch:$code:${DateTime.now().microsecondsSinceEpoch}';
      final res = await ref.read(apiClientProvider).post(
        '/rewards/vouchers/$code/redeem',
        body: {'idempotencyKey': idem},
      ) as Map;
      if (!mounted) return;
      ref.invalidate(resources('/rewards/me'));
      final v = (res['voucher'] as Map).cast<String, dynamic>();
      await _showCelebration(v);
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(errorText(e))));
      }
    } finally {
      if (mounted) setState(() => _busyCode = null);
    }
  }

  Future<void> _showCelebration(Data voucher) => showDialog<void>(
        context: context,
        builder: (_) => _VoucherCelebrationDialog(voucher: voucher),
      );

  Future<void> _markUsed(Data voucher) async {
    final id = '${voucher['id']}';
    setState(() => _busyCode = id);
    try {
      await ref
          .read(apiClientProvider)
          .post('/rewards/vouchers/$id/mark-used', body: {});
      if (!mounted) return;
      ref.invalidate(resources('/rewards/me'));
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(
          content: Text("Voucher ${voucher['voucherCode']} marked as used.")));
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(errorText(e))));
      }
    } finally {
      if (mounted) setState(() => _busyCode = null);
    }
  }

  IconData _categoryIcon(String cat) => switch (cat) {
        'TURF' => Icons.stadium_outlined,
        'COURT' => Icons.sports_tennis,
        'GEAR' => Icons.emoji_events_outlined,
        _ => Icons.bolt,
      };

  @override
  Widget build(BuildContext context) {
    final dark = Theme.of(context).brightness == Brightness.dark;
    final muted = dark ? const Color(0xff9fb0c2) : const Color(0xff526273);
    final green = dark ? const Color(0xff9ce6be) : const Color(0xff1f6542);
    final border = dark ? const Color(0xff304052) : const Color(0xffdce3ea);

    return Scaffold(
      appBar: AppBar(title: const Text('Rewards & Redeem')),
      body: SafeArea(
        child: Remote('/rewards/me', (raw) {
          final r = raw as Data;
          final bal = (r['coinBalance'] as num?)?.toInt() ?? 0;
          final xp = (r['xpTotal'] as num?)?.toInt() ?? 0;
          final lvl = (r['level'] as num?)?.toInt() ?? 1;
          final nextXp = (r['nextLevelXp'] as num?)?.toInt() ?? 100;
          final rupeeWorth = (bal ~/ 100) * 10;
          final voucherCatalog = rows(r['voucherCatalog'] ?? []);
          final vouchers = rows(r['vouchers'] ?? []);
          final activeCount =
              vouchers.where((v) => v['status'] == 'ACTIVE').length;
          final comp = (r['completion'] as Map?) ?? {};
          final pct = (comp['percentage'] as num?)?.toInt() ?? 0;
          final history = rows(r['history'] ?? []);

          return RefreshIndicator(
            onRefresh: () async => ref.invalidate(resources('/rewards/me')),
            child: ListView(
              padding: const EdgeInsets.all(16),
              children: [
                // Wallet Card
                Panel([
                  Row(
                    mainAxisAlignment: MainAxisAlignment.spaceBetween,
                    children: [
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text('PLAYGRID WALLET',
                                style: TextStyle(
                                    fontSize: 10.5,
                                    fontWeight: FontWeight.w800,
                                    letterSpacing: 0.7,
                                    color: muted)),
                            const SizedBox(height: 3),
                            Row(
                              children: [
                                Icon(Icons.workspace_premium,
                                    size: 24, color: green),
                                const SizedBox(width: 6),
                                Flexible(child: TitleText('$bal Coins')),
                              ],
                            ),
                          ],
                        ),
                      ),
                      const SizedBox(width: 8),
                      StatusPill('Level $lvl'),
                    ],
                  ),
                  Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Row(
                        mainAxisAlignment: MainAxisAlignment.spaceBetween,
                        children: [
                          Text('XP Progress',
                              style: TextStyle(fontSize: 12, color: muted)),
                          Text('$xp / $nextXp XP',
                              style: const TextStyle(
                                  fontSize: 12, fontWeight: FontWeight.w800)),
                        ],
                      ),
                      const SizedBox(height: 5),
                      LinearProgressIndicator(
                        value:
                            nextXp <= 0 ? 1.0 : (xp / nextXp).clamp(0.0, 1.0),
                        minHeight: 7,
                        borderRadius: BorderRadius.circular(999),
                      ),
                    ],
                  ),
                  Text(
                    '100 coins = ₹10 off pilot turf booking (test-mode direct-venue vouchers). Up to ₹$rupeeWorth available · $activeCount active.',
                    style: TextStyle(fontSize: 12, color: muted),
                  ),
                ]),

                // Redeem Section
                Panel([
                  const TitleText('Redeem for Turf Discounts & Perks'),
                  for (final vc in voucherCatalog) ...[
                    Builder(builder: (_) {
                      final cost = (vc['coinCost'] as num?)?.toInt() ?? 0;
                      final val = (vc['valuePaise'] as num?)?.toInt() ?? 0;
                      final affordable = bal >= cost;
                      final prog = cost <= 0 ? 1.0 : (bal / cost).clamp(0.0, 1.0);
                      final busy = _busyCode == '${vc['code']}';
                      return Container(
                        padding: const EdgeInsets.all(13),
                        decoration: BoxDecoration(
                          borderRadius: BorderRadius.circular(12),
                          border: Border.all(
                            color: affordable ? green : border,
                            width: affordable ? 1.3 : 1,
                          ),
                        ),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.stretch,
                          spacing: 8,
                          children: [
                            Row(
                              children: [
                                Container(
                                  width: 36,
                                  height: 36,
                                  decoration: BoxDecoration(
                                    color: dark
                                        ? const Color(0xff173429)
                                        : const Color(0xffe8f3ed),
                                    borderRadius: BorderRadius.circular(10),
                                  ),
                                  child: Icon(
                                    _categoryIcon('${vc['category']}'),
                                    color: green,
                                    size: 19,
                                  ),
                                ),
                                const SizedBox(width: 10),
                                Expanded(
                                  child: Column(
                                    crossAxisAlignment:
                                        CrossAxisAlignment.start,
                                    children: [
                                      Text('${vc['title']}',
                                          style: const TextStyle(
                                              fontWeight: FontWeight.w800,
                                              fontSize: 14.5)),
                                      Text(
                                        val > 0
                                            ? "${formatInrPaise(val)} value · ${vc['validDays']}d valid"
                                            : "Boost perk · ${vc['validDays']}d valid",
                                        style: TextStyle(
                                            fontSize: 12, color: muted),
                                      ),
                                    ],
                                  ),
                                ),
                                StatusPill('$cost c'),
                              ],
                            ),
                            Text('${vc['description']}',
                                style: TextStyle(fontSize: 12.5, color: muted)),
                            LinearProgressIndicator(
                              value: prog,
                              minHeight: 4.5,
                              borderRadius: BorderRadius.circular(999),
                            ),
                            Align(
                              alignment: Alignment.centerRight,
                              child: FilledButton(
                                style: affordable
                                    ? FilledButton.styleFrom(
                                        backgroundColor:
                                            const Color(0xffc5f542),
                                        foregroundColor:
                                            const Color(0xff101820),
                                      )
                                    : null,
                                onPressed: (affordable && !busy)
                                    ? () => _redeemVoucher(vc, bal)
                                    : null,
                                child: Text(busy
                                    ? 'Redeeming…'
                                    : affordable
                                        ? 'Redeem'
                                        : 'Need ${cost - bal}'),
                              ),
                            ),
                          ],
                        ),
                      );
                    }),
                  ],
                ]),

                // My Vouchers
                if (vouchers.isNotEmpty)
                  Panel([
                    TitleText('My Vouchers (${vouchers.length})'),
                    for (final v in vouchers)
                      Container(
                        padding: const EdgeInsets.all(13),
                        decoration: BoxDecoration(
                          borderRadius: BorderRadius.circular(12),
                          border: Border.all(
                            color: v['status'] == 'ACTIVE' ? green : border,
                          ),
                          color: v['status'] == 'ACTIVE'
                              ? (dark
                                  ? const Color(0xff142821)
                                  : const Color(0xfff1f8f4))
                              : null,
                        ),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.stretch,
                          spacing: 6,
                          children: [
                            Row(
                              mainAxisAlignment: MainAxisAlignment.spaceBetween,
                              children: [
                                Expanded(
                                  child: Text('${v['title']}',
                                      style: const TextStyle(
                                          fontWeight: FontWeight.w800)),
                                ),
                                StatusPill('${v['status']}',
                                    outlined: v['status'] != 'ACTIVE'),
                              ],
                            ),
                            Wrap(
                              spacing: 8,
                              crossAxisAlignment: WrapCrossAlignment.center,
                              children: [
                                Container(
                                  padding: const EdgeInsets.symmetric(
                                      horizontal: 10, vertical: 4),
                                  decoration: BoxDecoration(
                                    color:
                                        Theme.of(context).colorScheme.surface,
                                    border: Border.all(color: border),
                                    borderRadius: BorderRadius.circular(6),
                                  ),
                                  child: Text(
                                    '${v['voucherCode']}',
                                    style: const TextStyle(
                                      fontFamily: 'monospace',
                                      fontWeight: FontWeight.w900,
                                      letterSpacing: 0.8,
                                    ),
                                  ),
                                ),
                                TextButton.icon(
                                  onPressed: () {
                                    Clipboard.setData(ClipboardData(
                                        text: '${v['voucherCode']}'));
                                    ScaffoldMessenger.of(context).showSnackBar(
                                        const SnackBar(
                                            content:
                                                Text('Voucher code copied.')));
                                  },
                                  icon: const Icon(Icons.copy, size: 15),
                                  label: const Text('Copy'),
                                ),
                              ],
                            ),
                            Row(
                              mainAxisAlignment: MainAxisAlignment.spaceBetween,
                              children: [
                                Expanded(
                                  child: Text(
                                    "Expires ${localTime(v['expiresAt'])} · Test mode",
                                    style:
                                        TextStyle(fontSize: 11.5, color: muted),
                                  ),
                                ),
                                if (v['status'] == 'ACTIVE')
                                  OutlinedButton(
                                    onPressed: _busyCode == '${v['id']}'
                                        ? null
                                        : () => _markUsed(v),
                                    child: const Text('Mark used'),
                                  ),
                              ],
                            ),
                          ],
                        ),
                      ),
                  ]),

                // Completion Summary
                Panel([
                  TitleText('Profile $pct% Complete'),
                  LinearProgressIndicator(
                    value: (pct / 100).clamp(0.0, 1.0),
                    minHeight: 7,
                    borderRadius: BorderRadius.circular(999),
                  ),
                  if (comp['nextActionMessage'] != null)
                    Text('${comp['nextActionMessage']}',
                        style: TextStyle(fontSize: 12.5, color: muted)),
                ]),

                // History
                Panel([
                  const TitleText('Ledger History'),
                  if (history.isEmpty)
                    Text('No transactions yet.',
                        style: TextStyle(color: muted)),
                  for (final tx in history.take(15))
                    Row(
                      mainAxisAlignment: MainAxisAlignment.spaceBetween,
                      children: [
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text('${tx['note']}',
                                  maxLines: 1,
                                  overflow: TextOverflow.ellipsis,
                                  style: const TextStyle(
                                      fontWeight: FontWeight.w700,
                                      fontSize: 13)),
                              Text(
                                  "${localTime(tx['createdAt'])} · Bal ${tx['balanceAfter']}",
                                  style:
                                      TextStyle(fontSize: 11.5, color: muted)),
                            ],
                          ),
                        ),
                        Text(
                          ((tx['coinsDelta'] as num?) ?? 0) >= 0
                              ? "+${tx['coinsDelta']}c"
                              : "${tx['coinsDelta']}c",
                          style: TextStyle(
                            fontWeight: FontWeight.w900,
                            color: ((tx['coinsDelta'] as num?) ?? 0) >= 0
                                ? green
                                : muted,
                          ),
                        ),
                      ],
                    ),
                ]),
              ],
            ),
          );
        }),
      ),
    );
  }
}

class _VoucherCelebrationDialog extends StatefulWidget {
  final Data voucher;
  const _VoucherCelebrationDialog({required this.voucher});
  @override
  State<_VoucherCelebrationDialog> createState() =>
      _VoucherCelebrationDialogState();
}

class _VoucherCelebrationDialogState extends State<_VoucherCelebrationDialog>
    with SingleTickerProviderStateMixin {
  AnimationController? _ctrl;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    if (MediaQuery.disableAnimationsOf(context)) {
      _ctrl?.dispose();
      _ctrl = null;
    } else if (_ctrl == null) {
      _ctrl = AnimationController(
        vsync: this,
        duration: const Duration(milliseconds: 780),
      )..forward();
    }
  }

  @override
  void dispose() {
    _ctrl?.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final code = '${widget.voucher['voucherCode']}';
    return Dialog(
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(20)),
      child: Padding(
        padding: const EdgeInsets.all(24),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          spacing: 10,
          children: [
            RepaintBoundary(
              child: SizedBox(
                width: 110,
                height: 110,
                child: _ctrl == null
                    ? const _BurstBadge(t: 1.0)
                    : AnimatedBuilder(
                        animation: _ctrl!,
                        builder: (_, __) => _BurstBadge(t: _ctrl!.value),
                      ),
              ),
            ),
            const Text(
              'VOUCHER UNLOCKED',
              style: TextStyle(
                fontSize: 11,
                fontWeight: FontWeight.w800,
                letterSpacing: 1.2,
              ),
            ),
            TitleText('${widget.voucher['title']}'),
            Text(
              'Present this code during direct-venue coordination (test mode).',
              textAlign: TextAlign.center,
              style: Theme.of(context).textTheme.bodySmall,
            ),
            Container(
              padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 10),
              decoration: BoxDecoration(
                borderRadius: BorderRadius.circular(10),
                border: Border.all(
                  color: const Color(0xff28613a),
                  width: 1.4,
                ),
              ),
              child: Text(
                code,
                style: const TextStyle(
                  fontFamily: 'monospace',
                  fontSize: 17,
                  fontWeight: FontWeight.w900,
                  letterSpacing: 1.2,
                ),
              ),
            ),
            Wrap(
              spacing: 8,
              alignment: WrapAlignment.center,
              children: [
                OutlinedButton.icon(
                  onPressed: () {
                    Clipboard.setData(ClipboardData(text: code));
                    ScaffoldMessenger.of(context).showSnackBar(
                        const SnackBar(content: Text('Code copied!')));
                  },
                  icon: const Icon(Icons.copy, size: 16),
                  label: const Text('Copy code'),
                ),
                FilledButton(
                  style: FilledButton.styleFrom(
                    backgroundColor: const Color(0xffc5f542),
                    foregroundColor: const Color(0xff101820),
                  ),
                  onPressed: () => Navigator.pop(context),
                  child: const Text('Done'),
                ),
              ],
            ),
          ],
        ),
      ),
    );
  }
}

class _BurstBadge extends StatelessWidget {
  final double t;
  const _BurstBadge({required this.t});
  @override
  Widget build(BuildContext context) {
    final scale = PlayGridMotion.curveSpring.transform(t.clamp(0.0, 1.0));
    return Stack(
      alignment: Alignment.center,
      children: [
        CustomPaint(
          size: const Size(110, 110),
          painter: _BurstPainter(t: t),
        ),
        Transform.scale(
          scale: 0.4 + 0.6 * scale,
          child: Container(
            width: 58,
            height: 58,
            decoration: const BoxDecoration(
              shape: BoxShape.circle,
              color: Color(0xffc5f542),
            ),
            child: const Icon(Icons.check, size: 30, color: Color(0xff101820)),
          ),
        ),
      ],
    );
  }
}

class _BurstPainter extends CustomPainter {
  final double t;
  const _BurstPainter({required this.t});
  @override
  void paint(Canvas canvas, Size size) {
    final c = Offset(size.width / 2, size.height / 2);
    final opacity = t < 0.35 ? t / 0.35 : (1 - (t - 0.35) / 0.65).clamp(0.0, 1.0);
    final paint = Paint()
      ..color = const Color(0xffc5f542).withValues(alpha: opacity)
      ..strokeWidth = 3.2
      ..strokeCap = StrokeCap.round;
    final r1 = 22 + 16 * t;
    final r2 = 30 + 24 * t;
    for (int i = 0; i < 10; i++) {
      final a = i * math.pi * 2 / 10;
      canvas.drawLine(
        Offset(c.dx + math.cos(a) * r1, c.dy + math.sin(a) * r1),
        Offset(c.dx + math.cos(a) * r2, c.dy + math.sin(a) * r2),
        paint,
      );
    }
  }

  @override
  bool shouldRepaint(_BurstPainter old) => old.t != t;
}
