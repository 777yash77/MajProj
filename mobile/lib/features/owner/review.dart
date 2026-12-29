import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import '../../core/widgets.dart';

Future<bool> confirmAction(
    BuildContext context, String title, String note) async {
  return await showDialog<bool>(
          context: context,
          builder: (dialog) =>
              AlertDialog(title: Text(title), content: Text(note), actions: [
                TextButton(
                    onPressed: () => Navigator.pop(dialog, false),
                    child: const Text('Go back')),
                FilledButton(
                    onPressed: () => Navigator.pop(dialog, true),
                    child: Text(title))
              ])) ??
      false;
}

class OwnerReservations extends ConsumerWidget {
  final String base;
  const OwnerReservations(this.base, {super.key});
  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final path = '$base/bookings';
    return Scaffold(
        appBar: AppBar(title: const Text('Reservations')),
        body: SafeArea(
            child: Feed(path, (b) {
          final payments = "/payments/bookings/${b['id']}";
          final refresh = [payments, path, '$base/dashboard'];
          return Panel([
            TitleText(
                "${b['bookingRef']} · ${formatInrPaise(b['quotedTotalPaise'])}"),
            Text("${localTime(b['startAt'])} · ${b['bookingStatus']}"),
            Text("Payment · ${b['paymentSummaryStatus']}"),
            if (b['cancellationReason'] != null) Text(b['cancellationReason']),
            ExpansionTile(
                title: const Text('Review direct payments'),
                children: [
                  Remote(
                      payments,
                      (s) => Column(
                              crossAxisAlignment: CrossAxisAlignment.stretch,
                              spacing: 8,
                              children: [
                                Text(
                                    "Acknowledged venue receipts · ${formatInrPaise(s['venueAcknowledgedReceiptPaise'])}"),
                                for (final c in rows(s['pendingReview'])) ...[
                                  Text(
                                      "Unverified · ${c['reference']} · ${formatInrPaise(c['amountPaise'])}"),
                                  for (final accept in [true, false])
                                    ActionButton(
                                        accept
                                            ? 'Acknowledge receipt'
                                            : 'Reject claim', (api) async {
                                      final yes = await confirmAction(
                                          context,
                                          accept ? 'Acknowledge' : 'Reject',
                                          accept
                                              ? 'Only acknowledge after independently checking the receipt. No funds move through PlayGrid.'
                                              : 'Reject this unverified reference?');
                                      if (!yes) return 'No change.';
                                      await api.post(
                                          "/payments/evidence/${c['id']}/acknowledge",
                                          body: {'accept': accept});
                                      return 'Payment review saved.';
                                    }, refresh: refresh)
                                ]
                              ]))
                ]),
            if (['HOLD', 'AWAITING_CONFIRMATION'].contains(b['bookingStatus']))
              ActionButton('Confirm reservation', (api) async {
                if (!await confirmAction(context, 'Confirm booking',
                    'This reserves the slot. Payment status is separate.'))
                  return 'No change.';
                final result = await api.post("/bookings/${b['id']}/confirm");
                return "Booking · ${result['bookingStatus']}";
              }, refresh: refresh)
          ]);
        })));
  }
}
