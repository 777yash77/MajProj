import 'dart:io';
import 'dart:ui' as ui;
import 'package:flutter/rendering.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:playgrid_mobile/core/api/api_client.dart';
import 'package:playgrid_mobile/core/motion.dart';
import 'package:playgrid_mobile/core/widgets.dart';
import 'package:playgrid_mobile/features/auth/auth_provider.dart';
import 'package:playgrid_mobile/features/home/club.dart';
import 'package:playgrid_mobile/features/home/team_albums.dart';
import 'package:playgrid_mobile/features/home/community.dart';
import 'package:playgrid_mobile/features/home/rewards_screen.dart';
import 'package:playgrid_mobile/main.dart';

class _StubApi extends ApiClient {
  @override
  Future<String?> readAccessToken() async => 'test-token';

  @override
  Future<dynamic> get(String path, {Map<String, dynamic>? query}) async {
    if (path == '/me') {
      return {
        'userId': 'u-admin',
        'publicPlayerId': 'PG-P-100',
        'email': 'captain@example.com',
        'displayName': 'Aravind',
        'roles': ['PLAYER'],
      };
    }
    if (path == '/posts') {
      return [
        {
          'id': 'p-1',
          'authorUserId': 'u-bot-1',
          'authorName': 'Surya Kannan',
          'authorKind': 'PLAYER',
          'isBetaBot': true,
          'audience': 'DISTRICT',
          'postType': 'HIGHLIGHT',
          'sportCode': 'CRICKET',
          'body':
              'Electric final over finish under floodlights at RS Puram! #MatchDay #Coimbatore [2w]',
          'createdAt': '2026-12-29T13:45:00Z',
          'likes': 14,
          'comments': 2,
          'liked': true,
          'saved': false,
          'following': false,
          'followsYou': true,
          'mine': false,
          'cursor': 'p-1',
        },
        {
          'id': 'p-2',
          'authorUserId': 'u-bot-2',
          'authorName': 'Karthik',
          'authorKind': 'PLAYER',
          'isBetaBot': false,
          'audience': 'DISTRICT',
          'postType': 'RECRUITMENT',
          'sportCode': 'FOOTBALL',
          'body':
              'Need a goalkeeper and defender for Saturday 5v5 at Kovai Turf Arena. #5v5',
          'createdAt': '2026-12-29T12:15:00Z',
          'likes': 5,
          'comments': 1,
          'liked': false,
          'saved': true,
          'following': true,
          'followsYou': false,
          'mine': false,
          'cursor': 'p-2',
        },
      ];
    }
    return null;
  }
}

class _FakeAuth extends AuthNotifier {
  _FakeAuth() : super(_StubApi());
}

void main() {
  final output = Platform.environment['PG_OUTPUT'];

  Future<void> loadFonts(WidgetTester tester) async {
    if (output == null) return;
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

  test('formatTeamDistance, sportLabel and goalActionLabel produce human copy',
      () {
    expect(formatTeamDistance(0.0), 'Same district');
    expect(formatTeamDistance(0.4), 'Same district');
    expect(formatTeamDistance(39.93), '~40 km away');
    expect(formatTeamDistance(null), 'Nearby');
    expect(sportLabel('FOOTBALL'), 'Football');
    expect(sportLabel('TABLE_TENNIS'), 'Table tennis');
    expect(goalActionLabel('HAVE'), 'Explore teams');
    expect(goalActionLabel('NEED'), 'Browse all recruiting');
    expect(goalLabel('HAVE'), 'I have a team');
  });

  testWidgets('TeamDiscoveryCard renders cleanly at 360px in light & dark mode',
      (tester) async {
    tester.view.physicalSize = const Size(360, 800);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    await loadFonts(tester);

    for (final dark in [false, true]) {
      final key = GlobalKey();
      await tester.pumpWidget(
        MaterialApp(
          debugShowCheckedModeBanner: false,
          theme: playGridTheme(dark),
          home: Scaffold(
            body: SafeArea(
              child: RepaintBoundary(
                key: key,
                child: Padding(
                  padding: const EdgeInsets.all(16),
                  child: Column(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      TeamDiscoveryCard(
                        team: const {
                          'id': 't1',
                          'name': 'Kovai Thunder',
                          'publicTeamId': 'PG-BT-F02',
                          'sport': 'FOOTBALL',
                          'location': 'Coimbatore',
                          'captain': 'Tharun Gopalakrishnan',
                          'eloRating': 1208,
                          'recruitmentOpen': true,
                          'distanceKm': 0.0,
                          'recruiting': {
                            'positions': 'All-rounder / utility player',
                            'schedule': 'Weekday evenings & weekends',
                            'experience': 'INTERMEDIATE',
                          },
                        },
                        onTap: () {},
                      ),
                      TeamDiscoveryCard(
                        team: const {
                          'id': 't2',
                          'name': 'Pollachi Warriors',
                          'publicTeamId': 'PG-BT-C02',
                          'sport': 'CRICKET',
                          'location': 'Pollachi',
                          'captain': 'Balaji Nair',
                          'eloRating': 1246,
                          'tier': 'GOLD',
                          'recruitmentOpen': true,
                          'distanceKm': 39.93,
                          'recruiting': {
                            'positions': 'Opening batter',
                            'schedule': 'Weekend mornings',
                          },
                        },
                        showSportAndId: true,
                        onTap: () {},
                      ),
                    ],
                  ),
                ),
              ),
            ),
          ),
        ),
      );
      await tester.pump(const Duration(milliseconds: 220));
      expect(tester.takeException(), isNull);
      expect(find.textContaining('district centres'), findsNothing);
      expect(find.textContaining('Same district'), findsOneWidget);
      expect(find.textContaining('~40 km away'), findsOneWidget);
      expect(find.text('RECRUITING'), findsNWidgets(2));
      if (output != null) {
        final boundary =
            key.currentContext!.findRenderObject() as RenderRepaintBoundary;
        await tester.runAsync(() async {
          final image = await boundary.toImage(pixelRatio: 1);
          final bytes = await image.toByteData(format: ui.ImageByteFormat.png);
          await File('$output/mobile-discovery-${dark ? 'dark' : 'light'}.png')
              .writeAsBytes(bytes!.buffer.asUint8List());
          image.dispose();
        });
      }
    }
  });

  testWidgets(
      'Album visibility labels, featured filtering and read-only controls',
      (tester) async {
    const path = '/teams/t/albums';
    await tester.pumpWidget(ProviderScope(overrides: [
      authProvider.overrideWith((_) => _FakeAuth()),
      resources('$path?offset=0').overrideWith((_) async => [
            {
              'id': 'photo',
              'album': 'Training',
              'caption': 'Evening drills',
              'membersOnly': true,
              'featured': false,
              'createdAt': '2026-12-29T13:45:00Z'
            }
          ]),
      photoBytes('$path/photo?thumb=true')
          .overrideWith((_) async => throw StateError('offline')),
    ], child: const MaterialApp(home: TeamAlbums('t', manage: false))));
    await tester.pumpAndSettle();
    expect(find.text('Training · Members only'), findsOneWidget);
    expect(find.text('Retry photo'), findsOneWidget);
    expect(find.text('Set cover'), findsNothing);
    await tester.tap(find.text('Featured'));
    await tester.pumpAndSettle();
    expect(find.text('No matching photos on this page.'), findsOneWidget);
  });

  testWidgets('TeamDetailScreen tabs and Manage plan sort work at 360px',
      (tester) async {
    tester.view.physicalSize = const Size(360, 800);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    await loadFonts(tester);

    final mockTeamDetail = {
      'planCode': 'FREE',
      'rosterCapacity': 11,
      'rosterUsed': 2,
      'team': {
        'id': 'team-1',
        'name': 'Kovai Strikers 5s',
        'publicTeamId': 'PG-T-2001',
        'sportFormatId': 'sf-1',
        'adminUserId': 'u-admin',
        'captainUserId': 'u-admin',
        'tagline': 'Fast passing, clean play',
        'bio': 'Regular adult 5v5 squad near Gandhipuram.',
        'homeGround': 'Kovai Turf Arena',
        'jerseyColor': '#1B4332',
        'eloRating': 1241,
        'recruitmentOpen': true,
        'canManage': true,
        'stats': {
          'playedGames': 4,
          'wins': 2,
          'draws': 0,
          'losses': 2,
          'adminLosses': 0,
        },
      },
      'activeMembers': [
        {
          'userId': 'u-admin',
          'displayName': 'Aravind',
          'role': 'ADMIN',
          'permanent': true,
          'isBetaBot': false,
        },
        {
          'userId': 'u-bot',
          'displayName': 'Surya Kannan',
          'role': 'CO_ADMIN',
          'permanent': true,
          'isBetaBot': true,
        },
      ],
    };

    final overrides = [
      authProvider.overrideWith((_) => _FakeAuth()),
      resources('/teams/team-1').overrideWith((_) async => mockTeamDetail),
      resources('/sports/formats').overrideWith((_) async => [
            {'id': 'sf-1', 'code': 'FOOTBALL_5V5', 'name': 'Football 5v5'}
          ]),
      resources('/standings?teamId=team-1').overrideWith((_) async => [
            {'teamId': 'team-1', 'rank': 2, 'tier': 'GOLD'}
          ]),
      resources('/fixtures').overrideWith((_) async => []),
      resources('/subscriptions/plans').overrideWith((_) async => [
            {
              'code': 'PRO',
              'name': 'Pro Team',
              'monthlyPricePaise': 49900,
              'rosterCapacity': 16,
              'clubPlan': false,
            },
            {
              'code': 'FREE',
              'name': 'Free Team',
              'monthlyPricePaise': 0,
              'rosterCapacity': 11,
              'clubPlan': false,
            },
            {
              'code': 'ELITE',
              'name': 'Elite Team',
              'monthlyPricePaise': 149900,
              'rosterCapacity': 25,
              'clubPlan': false,
            },
          ]),
    ];

    final key = GlobalKey();
    await tester.pumpWidget(
      ProviderScope(
        overrides: overrides,
        child: MaterialApp(
          debugShowCheckedModeBanner: false,
          theme: playGridTheme(false),
          home: RepaintBoundary(
            key: key,
            child: const TeamDetailScreen('team-1'),
          ),
        ),
      ),
    );
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 260));
    expect(tester.takeException(), isNull);
    expect(find.text('Kovai Strikers 5s'), findsOneWidget);
    expect(find.text('1241'), findsOneWidget);
    expect(find.text('50%'), findsOneWidget);
    expect(find.text('Overview'), findsOneWidget);
    expect(find.text('Roster (2)'), findsOneWidget);
    expect(find.text('Manage'), findsOneWidget);

    if (output != null) {
      final boundary =
          key.currentContext!.findRenderObject() as RenderRepaintBoundary;
      await tester.runAsync(() async {
        final image = await boundary.toImage(pixelRatio: 1);
        final bytes = await image.toByteData(format: ui.ImageByteFormat.png);
        await File('$output/mobile-team-overview.png')
            .writeAsBytes(bytes!.buffer.asUint8List());
        image.dispose();
      });
    }

    await tester.ensureVisible(find.text('Roster (2)'));
    await tester.tap(find.text('Roster (2)'));
    await tester.pump(const Duration(milliseconds: 400));
    expect(tester.takeException(), isNull);
    expect(find.text('Beta Bot User', skipOffstage: false), findsWidgets);
    expect(find.text('CO-ADMIN', skipOffstage: false), findsWidgets);

    await tester.ensureVisible(find.text('Manage'));
    await tester.tap(find.text('Manage'));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 650));
    expect(tester.takeException(), isNull);
    expect(
        find.text('Profile & branding', skipOffstage: false), findsOneWidget);
  });

  testWidgets('Epic Bronze-to-Diamond RankBadge showcase renders cleanly',
      (tester) async {
    tester.view.physicalSize = const Size(380, 620);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    await loadFonts(tester);
    for (final dark in [false, true]) {
      final key = GlobalKey();
      await tester.pumpWidget(
        MaterialApp(
          debugShowCheckedModeBanner: false,
          theme: playGridTheme(dark),
          home: Scaffold(
            body: RepaintBoundary(
              key: key,
              child: Padding(
                padding: const EdgeInsets.all(20),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  mainAxisSize: MainAxisSize.min,
                  spacing: 14,
                  children: [
                    PlayGridLogo(size: 38, onDark: dark),
                    for (final t in [
                      'BRONZE',
                      'SILVER',
                      'GOLD',
                      'PLATINUM',
                      'DIAMOND',
                    ])
                      Row(
                        children: [
                          RankBadge(t, size: 54, showLabel: false),
                          const SizedBox(width: 14),
                          RankBadge(t, size: 28),
                        ],
                      ),
                  ],
                ),
              ),
            ),
          ),
        ),
      );
      await tester.pump(const Duration(milliseconds: 350));
      expect(tester.takeException(), isNull);
      if (output != null) {
        final boundary =
            key.currentContext!.findRenderObject() as RenderRepaintBoundary;
        await tester.runAsync(() async {
          final image = await boundary.toImage(pixelRatio: 1);
          final bytes = await image.toByteData(format: ui.ImageByteFormat.png);
          await File('$output/mobile-tiers-${dark ? 'dark' : 'light'}.png')
              .writeAsBytes(bytes!.buffer.asUint8List());
          image.dispose();
        });
      }
    }
  });

  testWidgets('RewardsScreen Redeem catalog renders cleanly at 360px',
      (tester) async {
    tester.view.physicalSize = const Size(360, 800);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    await loadFonts(tester);
    final mockRewards = {
      'coinBalance': 140,
      'xpTotal': 80,
      'level': 1,
      'nextLevelXp': 100,
      'completion': {
        'percentage': 65,
        'nextActionMessage': 'Add availability.'
      },
      'voucherCatalog': [
        {
          'code': 'TURF_10',
          'category': 'TURF',
          'title': '₹10 Off Turf Booking',
          'description': '100 coins = ₹10 off at pilot turfs (test mode).',
          'coinCost': 100,
          'valuePaise': 1000,
          'validDays': 30,
        },
        {
          'code': 'TURF_25',
          'category': 'TURF',
          'title': '₹25 Off Turf Booking',
          'description': '250 coins = ₹25 off at pilot turfs (test mode).',
          'coinCost': 250,
          'valuePaise': 2500,
          'validDays': 30,
        },
      ],
      'vouchers': [
        {
          'id': 'v1',
          'voucherCode': 'PG-VCH-TEST1234',
          'title': '₹10 Off Turf Booking',
          'status': 'ACTIVE',
          'expiresAt': '2027-01-30T00:00:00Z',
        },
      ],
      'history': [],
    };
    final key = GlobalKey();
    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          authProvider.overrideWith((_) => _FakeAuth()),
          resources('/rewards/me').overrideWith((_) async => mockRewards),
        ],
        child: MaterialApp(
          debugShowCheckedModeBanner: false,
          theme: playGridTheme(false),
          home: RepaintBoundary(key: key, child: const RewardsScreen()),
        ),
      ),
    );
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 250));
    expect(tester.takeException(), isNull);
    expect(find.text('140 Coins'), findsOneWidget);
    expect(find.text('₹10 Off Turf Booking'), findsWidgets);
    expect(find.text('Redeem'), findsOneWidget);
    expect(find.text('Need 110'), findsOneWidget);
    if (output != null) {
      final boundary =
          key.currentContext!.findRenderObject() as RenderRepaintBoundary;
      await tester.runAsync(() async {
        final image = await boundary.toImage(pixelRatio: 1);
        final bytes = await image.toByteData(format: ui.ImageByteFormat.png);
        await File('$output/mobile-rewards-light.png')
            .writeAsBytes(bytes!.buffer.asUint8List());
        image.dispose();
      });
    }
  });

  testWidgets('Community Clips renders Reels stage cleanly at 360px',
      (tester) async {
    tester.view.physicalSize = const Size(360, 800);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    await loadFonts(tester);

    final key = GlobalKey();
    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          authProvider.overrideWith((_) => _FakeAuth()),
          apiClientProvider.overrideWithValue(_StubApi()),
        ],
        child: MaterialApp(
          debugShowCheckedModeBanner: false,
          theme: playGridTheme(false),
          home: Scaffold(
            body: SafeArea(
              child: RepaintBoundary(
                key: key,
                child: const Community(initialSection: 'CLIPS'),
              ),
            ),
          ),
        ),
      ),
    );
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 300));
    expect(tester.takeException(), isNull);
    expect(find.text('Clips'), findsOneWidget);
    expect(find.text('Highlight clip · Demo visual'), findsOneWidget);
    expect(find.text('Follow back'), findsOneWidget);
    if (output != null) {
      final boundary =
          key.currentContext!.findRenderObject() as RenderRepaintBoundary;
      await tester.runAsync(() async {
        final image = await boundary.toImage(pixelRatio: 1);
        final bytes = await image.toByteData(format: ui.ImageByteFormat.png);
        await File('$output/mobile-clips-light.png')
            .writeAsBytes(bytes!.buffer.asUint8List());
        image.dispose();
      });
    }
  });
}
