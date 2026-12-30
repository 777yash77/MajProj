import 'package:material_ui/material_ui.dart';
import '../../core/widgets.dart';
import 'preparation.dart';

class ContractsScreen extends StatefulWidget {
  const ContractsScreen({super.key});
  @override
  State<ContractsScreen> createState() => _ContractsState();
}

class _ContractsState extends State<ContractsScreen> {
  bool mine = false;
  String sport = '';
  @override
  Widget build(BuildContext context) {
    final path =
        '/contracts?mineOnly=$mine${sport.isEmpty ? "" : "&sportCode=$sport"}';
    return Scaffold(
        appBar: AppBar(title: const Text('Match contracts'), actions: [
          PopupMenuButton<String>(
              tooltip: 'Filter sport',
              onSelected: (v) => setState(() => sport = v),
              itemBuilder: (_) => [
                    for (final code in [
                      '',
                      'CRICKET',
                      'FOOTBALL',
                      'VOLLEYBALL',
                      'BASKETBALL',
                      'HOCKEY',
                      'TENNIS',
                      'BADMINTON',
                      'TABLE_TENNIS'
                    ])
                      CheckedPopupMenuItem(
                          value: code,
                          checked: sport == code,
                          child: Text(code.isEmpty
                              ? 'All sports'
                              : code.replaceAll('_', ' ')))
                  ])
        ]),
        body: SafeArea(
            child: Column(children: [
          Wrap(spacing: 8, children: [
            ChoiceChip(
                label: const Text('Marketplace'),
                selected: !mine,
                onSelected: (_) => setState(() => mine = false)),
            ChoiceChip(
                label: const Text('My contracts'),
                selected: mine,
                onSelected: (_) => setState(() => mine = true)),
            if (sport.isNotEmpty)
              InputChip(
                  label: Text(sport.replaceAll('_', ' ')),
                  onDeleted: () => setState(() => sport = ''))
          ]),
          Expanded(
              child: Feed(
                  path,
                  (c) => Panel([
                        ContractTerms(c),
                        OutlinedButton(
                            onPressed: () => Navigator.push(
                                context,
                                MaterialPageRoute(
                                    builder: (_) =>
                                        ContractDetail(c['id'], path))),
                            child: const Text('Review terms'))
                      ]),
                  empty:
                      'No matching contracts. Try another sport or visit the marketplace.'))
        ])));
  }
}

class ContractTerms extends StatelessWidget {
  final Data c;
  final bool expanded;
  const ContractTerms(this.c, {super.key, this.expanded = false});
  @override
  Widget build(BuildContext context) {
    final host = c['organizerTeamName'] == ''
        ? c['organizerName']
        : c['organizerTeamName'];
    final guest =
        c['opponentTeamName'] == '' ? c['opponentName'] : c['opponentTeamName'];
    final place = [c['venueName'], c['areaLabel'], c['districtName']]
        .whereType<String>()
        .where((s) => s.isNotEmpty)
        .join(' · ');
    return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
      Text(
          "${c['sportCode']}  /  ${c['actionLabel']}  ·  v${c['currentVersion']}",
          style: Theme.of(context).textTheme.labelLarge),
      const SizedBox(height: 6),
      TitleText(c['title']),
      Text(guest == null || guest == ''
          ? '$host · Seeking opponent'
          : '$host vs $guest'),
      const Divider(),
      Text(
          "${c['matchCount']} game(s) · ${c['playersPerSide']} per side · ${c['durationMin']} min"),
      Text(
          "${c['venueConfirmed'] == true ? 'Booked' : 'Proposed'} · ${place.isEmpty ? 'Venue pending' : place}"),
      Text("Opponent share · ${formatInrPaise(c['opponentSharePaise'])}"),
      if ((c['expiresAt'] ?? '') != '' &&
          [
            'OPEN',
            'NEGOTIATING',
            'AWAITING_ACCEPTANCE',
            'AWAITING_VENUE_CONFIRMATION'
          ].contains(c['status']))
        Text("Closes ${localTime(c['expiresAt'])}"),
      if (expanded) ...[
        Text("Host share · ${formatInrPaise(c['organizerSharePaise'])}"),
        const Text(
            'Arrange payment directly. PlayGrid cannot verify bank transfers.'),
        const Divider(),
        Text("${c['substitutesPerSide']} substitutes per side"),
        for (final field in const {
          'summary': 'Summary',
          'startDate': 'From',
          'endDate': 'Through',
          'preferredTimeLabel': 'Time',
          'recurrenceRule': 'Repeat',
          'scoringFormat': 'Scoring',
          'rulesText': 'Rules',
          'equipmentNotes': 'Equipment',
          'paymentDeadlineNote': 'Pay by',
          'cancellationPolicy': 'Cancellation',
          'reschedulingPolicy': 'Rescheduling',
          'replacementPolicy': 'Replacement',
          'noShowPenaltyNote': 'No-show policy'
        }.entries)
          if ((c[field.key] ?? '') != '')
            Padding(
                padding: const EdgeInsets.only(bottom: 6),
                child: Text("${field.value} · ${c[field.key]}")),
        if (c['noShowPolicyEnabled'] == true)
          Text(
              "No-show policy applies after ${c['noShowStrikeThreshold']} verified strikes."),
      ]
    ]);
  }
}

class ContractDetail extends StatefulWidget {
  final String id, list;
  const ContractDetail(this.id, this.list, {super.key});
  @override
  State<ContractDetail> createState() => _ContractDetailState();
}

class _ContractDetailState extends State<ContractDetail> {
  String? team, slot;
  @override
  Widget build(BuildContext context) {
    final path = '/contracts/${widget.id}';
    Widget post(String name, String action, Data body, String success) =>
        ActionButton(name, (api) async {
          await api.post('$path/$action', body: body);
          return success;
        }, refresh: [path, widget.list, '/fixtures']);
    return Scaffold(
        appBar: AppBar(title: const Text('Review terms')),
        body: SafeArea(
            child: ListView(padding: const EdgeInsets.all(16), children: [
          Remote(path, (d) {
            final c = d['contract'] as Data;
            final org = d['mySide'] == 'ORGANIZER';
            final party = d['canEdit'] == true;
            final open = ['OPEN', 'NEGOTIATING'].contains(c['status']);
            final accepted =
                d[org ? 'organizerAccepted' : 'opponentAccepted'] == true;
            final apps = rows(d['applications']);
            final pending = apps
                .where((a) => ['PENDING', 'NEGOTIATING'].contains(a['status']));
            final individual = c['contractType'] == 'INDIVIDUAL_SPORT';
            return Column(children: [
              Panel([
                ContractTerms(c, expanded: true),
                for (final f in rows(d['fixtures']))
                  if ((f['scheduledStartAt'] ?? '') != '')
                    Text(
                        "Match ${f['sequenceNo']} · ${localTime(f['scheduledStartAt'])} – ${localTime(f['scheduledEndAt'])} · ${f['venueName']}"),
              ]),
              if (party && c['status'] == 'AWAITING_ACCEPTANCE')
                Panel([
                  if (accepted)
                    const Text(
                        'Your side accepted. Waiting for the other side.')
                  else
                    post(
                        "Accept version ${c['currentVersion']}",
                        'accept',
                        {'expectedVersion': c['currentVersion']},
                        'Terms accepted.')
                ]),
              if (!party && open && pending.isEmpty)
                Panel([
                  if (!individual)
                    Remote(
                        '/teams/mine',
                        (data) => Choice(
                            'Represent a team',
                            names(rows(data)
                                .where((t) =>
                                    t['canManage'] == true &&
                                    (t['sportFormatId'] == c['sportFormatId'] ||
                                        (c['sportCode'] != null &&
                                            t['sportCode'] == c['sportCode'])))
                                .toList()),
                            team,
                            (v) => setState(() => team = v))),
                  if (individual || team != null)
                    post(
                        'Apply to play',
                        'applications',
                        {if (!individual) 'applicantTeamId': team},
                        'Application sent.')
                ]),
              for (final a in apps)
                Panel([
                  TitleText(
                      a['teamName'] == '' ? a['applicantName'] : a['teamName']),
                  Text(a['status']),
                  if (a['message'] != '') Text(a['message']),
                  if (a['counterSharePaise'] >= 0)
                    Text(
                        "Counteroffer · ${formatInrPaise(a['counterSharePaise'])}"),
                  if (a['counterScheduleNote'] != '')
                    Text(a['counterScheduleNote']),
                  if (org && open && pending.contains(a)) ...[
                    post('Select opponent', "applications/${a['id']}/select",
                        {}, 'Selected. Review the latest version.'),
                    post(
                        'Decline application',
                        "applications/${a['id']}/reject",
                        {},
                        'Application declined.')
                  ]
                ]),
              if (party &&
                  (open ||
                      ['AWAITING_ACCEPTANCE', 'AWAITING_VENUE_CONFIRMATION']
                          .contains(c['status'])))
                Panel([
                  const TitleText('Link a venue booking'),
                  const Text('Both sides must approve the new version.'),
                  Remote(
                      '/bookings/mine',
                      (data) => Choice(
                          'Confirmed slot',
                          {
                            for (final b in rows(data).where(
                                (b) => b['bookingStatus'] == 'CONFIRMED'))
                              b['id'] as String:
                                  "${b['bookingRef']} · ${localTime(b['startAt'])}"
                          },
                          slot,
                          (v) => setState(() => slot = v))),
                  if (slot != null)
                    post('Link booking', 'confirm-venue', {'bookingId': slot},
                        'Booking linked. Review new terms.')
                ]),
              if (party)
                for (final f in rows(d['fixtures']))
                  if ((f['fixtureId'] ?? '') != '')
                    Panel([
                      Text(f['status']),
                      OutlinedButton(
                          onPressed: () => Navigator.push(
                              context,
                              MaterialPageRoute(
                                  builder: (_) => Scaffold(
                                      body: SafeArea(
                                          child: Remote(
                                              "/fixtures?id=${f['fixtureId']}",
                                              (games) => rows(games).isEmpty
                                                  ? const Panel([
                                                      Text('Match unavailable'),
                                                      BackButton()
                                                    ])
                                                  : Preparation(
                                                      rows(games).first)))))),
                          child: const Text('Open Match Centre'))
                    ])
            ]);
          })
        ])));
  }
}
