import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:playgrid_mobile/features/play/contracts.dart';

void main() {
  testWidgets(
      'Long terms, exact paise, local deadline and direct payment disclosure on a small screen',
      (tester) async {
    tester.view.physicalSize = const Size(360, 720);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    final c = <String, dynamic>{
      'title': 'District weekend training scrimmage with a very long name',
      'organizerTeamName': 'South Coimbatore District Sport Club',
      'opponentTeamName': '',
      'opponentName': '',
      'actionLabel': 'Apply',
      'currentVersion': 2,
      'sportCode': 'CRICKET',
      'playersPerSide': 9,
      'matchCount': 3,
      'substitutesPerSide': 2,
      'durationMin': 90,
      'opponentSharePaise': 40001,
      'organizerSharePaise': 40000,
      'status': 'OPEN',
      'expiresAt': '2027-01-01T21:00:00Z',
      'cancellationPolicy': 'Contact both teams to reschedule.'
    };
    await tester.pumpWidget(MaterialApp(
        home: MediaQuery(
            data: const MediaQueryData(
                disableAnimations: true, textScaler: TextScaler.linear(1.4)),
            child: Scaffold(
                body: SingleChildScrollView(
                    child: ContractTerms(c, expanded: true))))));
    expect(find.textContaining('9 per side'), findsOneWidget);
    expect(find.textContaining('₹400.01'), findsOneWidget);
    expect(find.textContaining('2/1/2027 · 02:30 IST'), findsOneWidget);
    expect(find.textContaining('cannot verify bank transfers'), findsOneWidget);
    expect(tester.takeException(), isNull);
  });
}
