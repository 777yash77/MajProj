import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:playgrid_mobile/features/onboarding/setup.dart';
import 'package:playgrid_mobile/core/widgets.dart';
import 'package:playgrid_mobile/features/play/games.dart';

void main() {
  test('Indian time and integer-paise form conversion', () {
    expect(money('1499.05'), 149905);
    expect(money('25.5'), 2550);
    expect(() => money('3.456'), throwsFormatException);
    expect(utc('2027-01-01', '00:30'), '2026-12-31T19:00:00.000Z');
  });
  testWidgets(
      'Resumed onboarding offers multiple sports without replaying welcome',
      (tester) async {
    tester.view.physicalSize = const Size(360, 800);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    await tester.pumpWidget(const ProviderScope(
        child: MaterialApp(
            home: Scaffold(
                body: Wizard({
      'step': 2,
      'revision': 1,
      'sports': [],
      'completed': false
    }, [])))));
    expect(find.text('Choose your sports'), findsOneWidget);
    expect(find.textContaining('Welcome to'), findsNothing);
    await tester.tap(find.text('TENNIS'));
    await tester.pump();
    await tester.tap(find.text('FOOTBALL'));
    await tester.pumpAndSettle();
    expect(
        tester
            .widgetList<SportTile>(find.byType(SportTile))
            .where((e) => e.selected)
            .length,
        2);
    expect(tester.takeException(), isNull);
  });
  testWidgets('First welcome respects reduced motion at narrow width',
      (tester) async {
    tester.view.physicalSize = const Size(360, 800);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    await tester.pumpWidget(const ProviderScope(
        child: MaterialApp(
            home: MediaQuery(
                data: MediaQueryData(disableAnimations: true),
                child: Scaffold(
                    body: Wizard({
                  'firstName': 'Anu',
                  'displayName': 'Anu Test',
                  'gender': 'PRIVATE',
                  'radiusKm': 10,
                  'revision': 0,
                  'step': 1,
                  'completed': false,
                  'sports': []
                }, []))))));
    await tester.pumpAndSettle();
    expect(find.text('Welcome to PlayGrid, Anu!'), findsOneWidget);
    expect(tester.takeException(), isNull);
  });
  testWidgets('Court and squad choices are independent', (tester) async {
    await tester.pumpWidget(const ProviderScope(
        child: MaterialApp(
            home: Scaffold(
                body: Wizard({
      'revision': 2,
      'step': 3,
      'completed': false,
      'sports': [
        {'code': 'TENNIS'},
        {'code': 'CRICKET'}
      ]
    }, [])))));
    expect(find.text('How would you like to play?'), findsOneWidget);
    expect(find.text('Do you already have a team?'), findsOneWidget);
    expect(tester.takeException(), isNull);
  });
  testWidgets('Decline is only offered on direct court invitations',
      (tester) async {
    for (final direct in [false, true]) {
      await tester.pumpWidget(ProviderScope(
          child: MaterialApp(
              home: Scaffold(
                  body: CourtCard({
        'format': 'Tennis doubles',
        'host': 'Test',
        'status': 'OPEN',
        'mine': false,
        'direct': direct,
        'sharePaise': 12345,
        'totalPaise': 49380,
        'seats': 4,
        'joined': 1,
        'side': 'Home'
      })))));
      expect(find.text('Decline invitation'),
          direct ? findsOneWidget : findsNothing);
      expect(find.text('Agree and join'), findsOneWidget);
    }
  });
}
