import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:go_router/go_router.dart';
import 'features/auth/auth_provider.dart';
import 'features/auth/login_screen.dart';
import 'features/home/shell_screen.dart';
import 'features/owner/owner_monitoring_screen.dart';
import 'features/notifications/notifications_screen.dart';
import 'features/onboarding/setup.dart';
import 'features/play/games.dart';
import 'features/home/explore.dart';

void main() {
  WidgetsFlutterBinding.ensureInitialized();
  PaintingBinding.instance.imageCache.maximumSizeBytes = 32 * 1024 * 1024;
  runApp(const ProviderScope(child: PlayGridApp()));
}

final themeMode = StateProvider<bool>((ref) => false);

class PlayGridApp extends ConsumerStatefulWidget {
  const PlayGridApp({super.key});
  @override
  ConsumerState<PlayGridApp> createState() => _App();
}

class _App extends ConsumerState<PlayGridApp> {
  final refresh = ValueNotifier<int>(0);
  late final GoRouter router = GoRouter(
      initialLocation: '/home',
      refreshListenable: refresh,
      redirect: (_, state) {
        final auth = ref.read(authProvider);
        if (auth.isLoading) return null;
        if (auth.valueOrNull == null)
          return state.matchedLocation == '/login' ? null : '/login';
        if (state.matchedLocation == '/login') return '/home';
        if (state.matchedLocation == '/owner/monitoring' &&
            !auth.requireValue!.canAccessVenueGuard) return '/home';
        return null;
      },
      routes: [
        GoRoute(path: '/login', builder: (_, __) => const LoginScreen()),
        GoRoute(path: '/home', builder: (_, __) => const ShellScreen()),
        GoRoute(path: '/setup', builder: (_, __) => const SetupScreen()),
        GoRoute(
            path: '/notifications',
            builder: (_, __) => const NotificationsScreen()),
        GoRoute(
            path: '/owner/monitoring',
            builder: (_, __) => const OwnerMonitoringScreen()),
        GoRoute(
            path: '/more/:section',
            builder: (_, s) => Explore(s.pathParameters['section']!)),
        GoRoute(
            path: '/games/:sport',
            builder: (_, s) => Games(s.pathParameters['sport']!)),
      ]);
  @override
  void initState() {
    super.initState();
    const FlutterSecureStorage().read(key: 'theme').then((v) {
      if (mounted) ref.read(themeMode.notifier).state = v == 'dark';
    });
  }

  @override
  void dispose() {
    router.dispose();
    refresh.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    ref.listen(authProvider, (_, __) => refresh.value++);
    return MaterialApp.router(
        routerConfig: router,
        title: 'PlayGrid',
        debugShowCheckedModeBanner: false,
        theme: playGridTheme(false),
        darkTheme: playGridTheme(true),
        themeMode: ref.watch(themeMode) ? ThemeMode.dark : ThemeMode.light);
  }
}

ThemeData playGridTheme(bool dark) {
  final scheme = ColorScheme.fromSeed(
          seedColor: const Color(0xff28613a),
          brightness: dark ? Brightness.dark : Brightness.light)
      .copyWith(
          surface: dark ? const Color(0xff192531) : Colors.white,
          surfaceContainerLow: dark ? const Color(0xff192531) : Colors.white,
          onSurface: dark ? const Color(0xfff4f7fb) : const Color(0xff101b27),
          primary: dark ? const Color(0xffc5f542) : const Color(0xff101820),
          onPrimary: dark ? const Color(0xff101820) : Colors.white,
          secondary: const Color(0xff28613a));
  return ThemeData(
      useMaterial3: true,
      colorScheme: scheme,
      scaffoldBackgroundColor:
          dark ? const Color(0xff0d141b) : const Color(0xfff4f6f8),
      pageTransitionsTheme: const PageTransitionsTheme(builders: {
        TargetPlatform.android: FadeForwardsPageTransitionsBuilder(),
      }),
      filledButtonTheme: FilledButtonThemeData(
          style: FilledButton.styleFrom(
              minimumSize: const Size(64, 48),
              shape: RoundedRectangleBorder(
                  borderRadius: BorderRadius.circular(12)))),
      cardTheme: CardThemeData(
          shape: RoundedRectangleBorder(
              borderRadius: BorderRadius.circular(13),
              side: BorderSide(
                  color: dark
                      ? const Color(0xff374658)
                      : const Color(0xffd9e0e6)))),
      inputDecorationTheme: InputDecorationTheme(
          border: OutlineInputBorder(borderRadius: BorderRadius.circular(10))));
}
