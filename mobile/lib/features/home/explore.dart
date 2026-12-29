import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/widgets.dart';
import '../play/preparation.dart';
import 'community.dart';
import 'club.dart';
import '../owner/review.dart';
import 'messages.dart';

class Explore extends StatelessWidget {
  final String section;
  const Explore(this.section, {super.key});
  @override
  Widget build(BuildContext context) => Scaffold(
      appBar: AppBar(title: Text(section)),
      body: SafeArea(
          child: switch (section) {
        'Matches' => const MatchCentre(),
        'Teams' => const Teams(),
        'Messages' => const Messages(),
        'Feed' => const Community(),
        'Bookings' => Feed('/bookings/mine', (b) => Reservation(b)),
        'Rankings' => Feed(
            '/standings',
            (r) => Panel([
                  TitleText("#${r['rank']} · ${r['teamName']}"),
                  Text(
                      "${r['tier']} · ${r['eloRating']} Elo · ${r['provisional'] ? 'Provisional' : 'Ranked'}"),
                  Text("${r['wins']} W · ${r['draws']} D · ${r['losses']} L")
                ])),
        _ => Feed(
            '/fixtures',
            (f) => Panel([
                  Text("${f['matchMode']} · ${f['status']}"),
                  TitleText("${f['homeTeamName']} vs ${f['awayTeamName']}"),
                  if (f['homeScore'] != null && f['homeScore'] >= 0)
                    TitleText("${f['homeScore']} – ${f['awayScore']}"),
                  Text("${localTime(f['startAt'])} · ${f['venueName']}")
                ]),
            empty: 'No matches scheduled.')
      }));
}

class Venues extends StatefulWidget {
  const Venues({super.key});
  @override
  State<Venues> createState() => _Venues();
}

class _Venues extends State<Venues> {
  String format = '';
  @override
  Widget build(BuildContext context) => Column(children: [
        Padding(
            padding: const EdgeInsets.all(14),
            child: Remote(
                '/sports/formats',
                (data) => Choice('Sport', {'': 'All sports', ...names(data)},
                    format, (s) => setState(() => format = s)))),
        Expanded(
            child: Feed(
                '/venues?sportFormatId=$format',
                (v) => Panel([
                      if (v['syntheticData'] == true)
                        Image.asset(
                            v['name'].startsWith('Kovai')
                                ? 'assets/pitch0.webp'
                                : 'assets/pitch1.webp',
                            height: 115,
                            fit: BoxFit.cover,
                            cacheWidth: 600,
                            semanticLabel: 'Illustrated demo venue'),
                      TitleText(v['name']),
                      Text(v['areaLabel']),
                      Text(v['addressPublic']),
                      for (final r in rows(v['resources']).where((r) =>
                          format == '' || r['sportFormatIds'].contains(format)))
                        ListTile(
                            contentPadding: EdgeInsets.zero,
                            title: Text(r['name']),
                            subtitle: Text(
                                "${formatInrPaise(r['basePricePerHourPaise'])}/hr · ${r['surfaceType']}"),
                            trailing: const Icon(Icons.calendar_today_outlined),
                            onTap: () => Navigator.push(
                                context,
                                MaterialPageRoute(
                                    builder: (_) => Reserve(v, r, format))))
                    ]),
                empty: 'No venues for this sport.'))
      ]);
}

class Reserve extends ConsumerStatefulWidget {
  final Data venue, resource;
  final String format;
  const Reserve(this.venue, this.resource, this.format, {super.key});
  @override
  ConsumerState<Reserve> createState() => _Reserve();
}

class _Reserve extends ConsumerState<Reserve> {
  String day = tomorrow(), time = '19:00';
  late String minutes = widget.resource['slotDurationMin'].toString();
  Data? quote, hold;
  @override
  Widget build(BuildContext context) {
    final r = widget.resource;
    final path = "/venues/${widget.venue['id']}/availability?date=$day";
    return Scaffold(
        appBar: AppBar(title: Text(r['name'])),
        body: SafeArea(
            child: ListView(padding: const EdgeInsets.all(16), children: [
          Panel([
            Text(r['cancellationPolicyText'] ?? ''),
            if (hold == null) ...[
              OutlinedButton(
                  onPressed: () async {
                    final d = await showDatePicker(
                        context: context,
                        firstDate: DateTime.now(),
                        lastDate: DateTime.now().add(const Duration(days: 365)),
                        initialDate: DateTime.parse(day));
                    if (d != null && mounted)
                      setState(() {
                        day = d.toIso8601String().substring(0, 10);
                        quote = null;
                      });
                  },
                  child: Text(day)),
              Remote(path, (data) {
                final slots = rows(rows(data).firstWhere(
                    (v) => v['resourceId'] == r['id'])['busyIntervals']);
                return Text(slots.isEmpty
                    ? 'No recorded allocations'
                    : slots
                        .map((b) =>
                            "${b['status']} · ${localTime(b['startAt'])} – ${localTime(b['endAt'])}")
                        .join('\n'));
              }),
              OutlinedButton(
                  onPressed: () async {
                    final t = await showTimePicker(
                        context: context,
                        initialTime: const TimeOfDay(hour: 19, minute: 0));
                    if (t != null && mounted)
                      setState(() {
                        time =
                            "${t.hour.toString().padLeft(2, '0')}:${t.minute.toString().padLeft(2, '0')}";
                        quote = null;
                      });
                  },
                  child: Text('$time IST')),
              Field(
                  'Duration (minutes)',
                  minutes,
                  (v) => setState(() {
                        minutes = v;
                        quote = null;
                      }),
                  numeric: true),
              if (quote == null)
                ActionButton('Get quote', (api) async {
                  final start = utc(day, time);
                  final response = await api.post('/bookings/quotes', body: {
                    'resourceId': r['id'],
                    if (widget.format != '') 'sportFormatId': widget.format,
                    'startAt': start,
                    'endAt': DateTime.parse(start)
                        .add(Duration(minutes: int.parse(minutes)))
                        .toIso8601String()
                  });
                  if (mounted && start == utc(day, time))
                    setState(() => quote = response);
                  return 'Review the quote.';
                })
              else ...[
                TitleText(formatInrPaise(quote!['totalPaise'])),
                Text(
                    "${localTime(quote!['startAt'])} – ${localTime(quote!['endAt'])}"),
                ActionButton('Hold slot', (api) async {
                  final result = await api.post('/bookings/holds', body: {
                    'quoteId': quote!['id'],
                    'bookingFlow': 'DIRECT_PAYER',
                    'idempotencyKey': "mobile-${quote!['id']}"
                  });
                  if (mounted) setState(() => hold = result);
                  return 'Hold requested.';
                }, refresh: [path, '/bookings/mine'])
              ]
            ] else
              Text(
                  "${hold!['bookingRef']} · ${hold!['bookingStatus']} · expires ${localTime(hold!['holdExpiresAt'])}. Payment pending. See Bookings.")
          ])
        ])));
  }
}

class Reservation extends StatefulWidget {
  final Data booking;
  const Reservation(this.booking, {super.key});
  @override
  State<Reservation> createState() => _Reservation();
}

class _Reservation extends State<Reservation> {
  String reference = '';
  bool show = false;
  @override
  Widget build(BuildContext context) {
    final b = widget.booking, path = "/payments/bookings/${b['id']}";
    return Panel([
      TitleText(
          "${b['bookingRef']} · ${formatInrPaise(b['quotedTotalPaise'])}"),
      Text(localTime(b['startAt'])),
      Text(
          "Reservation · ${b['bookingStatus']}\nPayment · ${b['paymentSummaryStatus']}"),
      TextButton(
          onPressed: () => setState(() => show = !show),
          child: const Text('Direct payment · test mode')),
      if (b['cancellationReason'] != null) Text(b['cancellationReason']),
      if (['HOLD', 'AWAITING_CONFIRMATION', 'CONFIRMED']
          .contains(b['bookingStatus']))
        ActionButton('Cancel reservation', (api) async {
          if (!await confirmAction(context, 'Cancel booking',
              'This releases the slot. Coordinate any refund directly with the venue.'))
            return 'No change.';
          final result = await api.post("/bookings/${b['id']}/cancel",
              body: {'reason': 'Player requested cancellation'});
          return "Booking · ${result['bookingStatus']}";
        }, refresh: const ['/bookings/mine', '/courts']),
      if (show)
        Remote(
            path,
            (s) => Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    spacing: 10,
                    children: [
                      Text(
                          "Venue received ${formatInrPaise(s['venueAcknowledgedReceiptPaise'])} · Team settled ${formatInrPaise(s['teamShareSettledPaise'])}"),
                      for (final o in rows(s['obligations'])) ...[
                        Text("${o['purpose']} · ${o['status']}"),
                        if (o['status'] == 'OPEN') ...[
                          Field('Unverified UPI reference', null,
                              (v) => reference = v),
                          ActionButton('Submit claim', (api) async {
                            if (reference.trim().isEmpty)
                              return 'Enter a direct reference.';
                            await api.post(
                                "/payments/obligations/${o['id']}/evidence",
                                body: {
                                  'externalReference': reference,
                                  'method': 'UPI_EXTERNAL',
                                  'claimedAmountPaise': o['amountPaise'],
                                  'idempotencyKey':
                                      "android-${o['id']}-$reference"
                                });
                            return 'Claim sent for recipient review.';
                          }, refresh: [path, '/bookings/mine'])
                        ]
                      ]
                    ]))
    ]);
  }
}

class Teams extends StatefulWidget {
  const Teams({super.key});
  @override
  State<Teams> createState() => _Teams();
}

class _Teams extends State<Teams> {
  String query = '', draft = '', sport = '';
  final introductions = <String, String>{};
  @override
  Widget build(BuildContext context) => Column(children: [
        Padding(
            padding: const EdgeInsets.all(14),
            child: Column(spacing: 10, children: [
              Field('Team name, ID or district', draft, (v) => draft = v),
              Choice(
                  'Sport',
                  const {
                    '': 'All sports',
                    'FOOTBALL': 'Football',
                    'CRICKET': 'Cricket',
                    'BASKETBALL': 'Basketball',
                    'VOLLEYBALL': 'Volleyball'
                  },
                  sport,
                  (v) => setState(() => sport = v)),
              Wrap(spacing: 8, children: [
                OutlinedButton(
                    onPressed: () {
                      FocusScope.of(context).unfocus();
                      setState(() => query = draft);
                    },
                    child: const Text('Search')),
                TextButton(
                    onPressed: () => Navigator.push(context,
                        MaterialPageRoute(builder: (_) => const ClubRoom())),
                    child: const Text('Manage / create'))
              ])
            ])),
        Expanded(
            child: Feed(
                '/discovery/teams?sport=$sport&q=${Uri.encodeQueryComponent(query)}',
                (t) => Panel([
                      TitleText(t['name']),
                      Text(
                          "${t['location']} · ${t['publicTeamId']} · Elo ${t['eloRating']}"),
                      Text(
                          "Captain ${t['captain']} · Capacity ${t['capacity']}"),
                      Text(t['reason']),
                      if (t['recruitmentOpen'] == true)
                        ExpansionTile(
                            title: const Text('Request membership'),
                            children: [
                              Field('Introduction', introductions[t['id']],
                                  (v) => introductions[t['id']] = v,
                                  key: ValueKey(t['id'])),
                              ActionButton('Apply', (api) async {
                                await api.post("/teams/${t['id']}/applications",
                                    body: {'message': introductions[t['id']]});
                                return 'Sent for captain approval.';
                              })
                            ])
                    ])))
      ]);
}

class Desk extends StatelessWidget {
  const Desk({super.key});
  @override
  Widget build(BuildContext context) => Feed('/owner/venues', (v) {
        final base = "/owner/venues/${v['id']}";
        return Panel([
          TitleText(v['name']),
          Remote(
              '$base/dashboard',
              (d) => Text(
                  "Upcoming · ${d['upcomingBookings']}\nVenue receipts · ${formatInrPaise(d['confirmedVenueIncomePaise'])}\nOutstanding · ${formatInrPaise(d['outstandingVenuePaise'])}")),
          FilledButton(
              onPressed: () => Navigator.push(context,
                  MaterialPageRoute(builder: (_) => OwnerReservations(base))),
              child: const Text('All reservations and claims')),
          Remote(
              '$base/bookings',
              (data) => Column(
                  children: rows(data)
                      .take(12)
                      .map((b) => ListTile(
                          title: Text(b['bookingRef']),
                          subtitle: Text(
                              "${localTime(b['startAt'])} · ${b['bookingStatus']} · Payment ${b['paymentSummaryStatus']}")))
                      .toList()))
        ]);
      });
}
