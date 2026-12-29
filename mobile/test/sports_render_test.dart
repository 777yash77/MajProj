import 'dart:io';
import 'dart:ui' as ui;
import 'package:flutter/rendering.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:playgrid_mobile/main.dart';
import 'package:playgrid_mobile/features/onboarding/setup.dart';

void main() {
  final output = Platform.environment['PG_OUTPUT'];
  testWidgets('Sport picker at 360 px in both themes and with larger text',
      (tester) async {
    tester.view.physicalSize = const Size(360, 800);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    if (output != null) {
      await tester.runAsync(() async {
        final dir = Platform.environment['FLUTTER_ROOT'];
        for (final face in {
          'Roboto': [
            'roboto-regular.ttf',
            'roboto-medium.ttf',
            'roboto-bold.ttf',
            'roboto-black.ttf'
          ],
          'MaterialIcons': ['materialicons-regular.otf']
        }.entries) {
          final loader = FontLoader(face.key);
          for (final file in face.value) {
            final bytes =
                await File('$dir/bin/cache/artifacts/material_fonts/$file')
                    .readAsBytes();
            loader.addFont(Future.value(ByteData.sublistView(bytes)));
          }
          await loader.load();
        }
      });
    }
    for (final dark in [false, true]) {
      for (final scale in [1.0, 1.5]) {
        final key = GlobalKey();
        await tester.pumpWidget(ProviderScope(
            child: MaterialApp(
                debugShowCheckedModeBanner: false,
                theme: playGridTheme(dark),
                home: MediaQuery(
                    data: MediaQueryData(
                        size: const Size(360, 800),
                        textScaler: TextScaler.linear(scale)),
                    child: RepaintBoundary(
                        key: key,
                        child: const Scaffold(
                            body: SafeArea(
                                child: Wizard({
                          'step': 2,
                          'completed': false,
                          'revision': 1,
                          'sports': [
                            {'code': 'BADMINTON'},
                            {'code': 'FOOTBALL'}
                          ]
                        }, []))))))));
        await tester.pumpAndSettle();
        expect(tester.takeException(), isNull);
        expect(find.byType(SportTile), findsNWidgets(6));
        if (output != null && scale == 1) {
          final boundary =
              key.currentContext!.findRenderObject() as RenderRepaintBoundary;
          await tester.runAsync(() async {
            final image = await boundary.toImage(pixelRatio: 1);
            final bytes =
                await image.toByteData(format: ui.ImageByteFormat.png);
            await File('$output/sports-${dark ? 'dark' : 'light'}.png')
                .writeAsBytes(bytes!.buffer.asUint8List());
            image.dispose();
          });
        }
      }
    }
  });
}
