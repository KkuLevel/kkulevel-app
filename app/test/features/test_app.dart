import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_riverpod/misc.dart' show Override;
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:kkulevel/app.dart';
import 'package:kkulevel/core/api/api_providers.dart';
import 'package:kkulevel/core/router/app_router.dart';
import 'package:kkulevel/features/auth/data/auth_repository.dart';
import 'package:kkulevel/features/auth/data/social_sign_in.dart';
import 'package:kkulevel/features/onboarding/data/onboarding_repository.dart';
import 'package:material_ui/material_ui.dart';

/// 기능 화면 테스트용으로 앱 전체를 띄워요.
///
/// - 화면 크기는 Figma 프레임과 같은 393×852예요.
/// - 토큰은 메모리에만 저장해요 ([InMemoryTokenStorage]).
Future<({GoRouter router, ProviderContainer container})> pumpTestApp(
  WidgetTester tester, {
  required AppRoute start,
  List<Override> overrides = const [],
  TokenStorage? tokenStorage,
}) async {
  tester.view
    ..physicalSize = const Size(393 * 3, 852 * 3)
    ..devicePixelRatio = 3;
  addTearDown(tester.view.reset);

  final router = createRouter(initialLocation: '/login');
  addTearDown(router.dispose);

  // 실제 서버·SDK를 부르지 않게 auth·소셜 로그인·onboarding은 기본으로 가짜를 써요. 테스트가 넘긴 것이 있으면 그걸 써요.
  final overridden = {for (final o in overrides) o.origin};
  final defaults = <Override>[
    authRepositoryProvider.overrideWithValue(FakeAuthRepository()),
    socialSignInProvider.overrideWithValue(const FakeSocialSignIn()),
    onboardingRepositoryProvider.overrideWithValue(FakeOnboardingRepository()),
  ].where((d) => !overridden.contains(d.origin));

  await tester.pumpWidget(
    ProviderScope(
      overrides: [
        routerProvider.overrideWithValue(router),
        tokenStorageProvider.overrideWithValue(
          tokenStorage ?? InMemoryTokenStorage(),
        ),
        ...defaults,
        ...overrides,
      ],
      child: const KkuLevelApp(),
    ),
  );
  if (start != AppRoute.login) router.goNamed(start.name);
  await tester.pumpAndSettle();

  final container = ProviderScope.containerOf(
    tester.element(find.byType(KkuLevelApp)),
  );
  return (router: router, container: container);
}

/// 버튼 글자로 찾은 위젯을 화면에 보이게 한 뒤 눌러요.
Future<void> tapText(WidgetTester tester, String text) async {
  final target = find.text(text);
  await tester.ensureVisible(target);
  await tester.tap(target);
  await tester.pumpAndSettle();
}

/// 글자로 찾은 버튼이 눌리는 상태인지.
bool isEnabled(WidgetTester tester, String label) {
  final button = find.ancestor(
    of: find.text(label),
    matching: find.byWidgetPredicate((w) => w is ButtonStyleButton),
  );
  return tester.widget<ButtonStyleButton>(button.first).onPressed != null;
}
