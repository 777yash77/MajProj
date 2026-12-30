import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:playgrid_mobile/features/home/leaderboard.dart';
import 'package:playgrid_mobile/main.dart';

import 'package:playgrid_mobile/features/home/shell_screen.dart'
    show PlayingStyles;

void main() {
  testWidgets(
      'Playing styles preserve order, limit selections and allow removal',
      (tester) async {
    List<String>? sent;
    await tester.pumpWidget(MaterialApp(
        home: Scaffold(
            body: PlayingStyles(
                saved: const ['One'],
                options: const ['One', 'Two', 'Three', 'Four'],
                onSave: (styles) async {
                  sent = styles;
                }))));
    Future<void> tap(String label) async {
      await tester.tap(find.text(label));
      await tester.pumpAndSettle();
    }

    await tap('Edit playing style');
    await tap('Three');
    await tap('Two');
    await tap('Four');
    await tap('One');
    expect(find.text('Primary · Three'), findsOneWidget);
    await tap('Save style');
    expect(sent, ['Three', 'Two']);
    await tap('Edit playing style');
    await tap('One');
    await tap('Save style');
    expect(sent, isEmpty);
  });

  testWidgets('Rank 105 and provisional cards wrap at 360 logical pixels',
      (tester) async {
    tester.view.physicalSize = const Size(360, 800);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    for (final dark in [false, true]) {
      await tester.pumpWidget(MaterialApp(
          theme: playGridTheme(dark),
          home: MediaQuery(
              data: const MediaQueryData(
                  disableAnimations: true, textScaler: TextScaler.linear(1.35)),
              child: Scaffold(
                  body: SingleChildScrollView(
                      child: Column(children: [
                for (final pos in [105, null])
                  ArenaTeam(row: {
                    'teamName': 'Synthetic Coimbatore District Training Club',
                    'district': 'Coimbatore',
                    'score': 60.25,
                    'wins': 6,
                    'draws': 2,
                    'losses': 2,
                    'games': 10,
                    'winRate': 60.0,
                    'mine': true,
                    'position': pos,
                    'tier': pos == null ? null : 'PLATINUM',
                    'form': 'WWDLW'
                  })
              ]))))));
      await tester.pumpAndSettle();
      expect(find.text('#105'), findsOneWidget);
      expect(find.text('Provisional'), findsOneWidget);
      expect(find.text('Your team'), findsNWidgets(2));
      expect(tester.takeException(), isNull);
    }
  });
}
