import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../features/appointment/screens/appointment_create_screen.dart';
import '../../features/appointment/screens/appointment_detail_screen.dart';
import '../../features/appointment/screens/appointment_join_screen.dart';
import '../../features/appointment/screens/level_input_screen.dart';
import '../../features/appointment/screens/level_waiting_screen.dart';
import '../../features/appointment/screens/result_screen.dart';
import '../../features/auth/screens/login_screen.dart';
import '../../features/auth/screens/nickname_screen.dart';
import '../../features/auth/screens/signup_screen.dart';
import '../../features/dev/screens/dev_menu_screen.dart';
import '../../features/dev/screens/widget_demo_screen.dart';
import '../../features/feedback/screens/feedback_screen.dart';
import '../../features/feedback/screens/notification_permission_screen.dart';
import '../../features/home/screens/home_screen.dart';
import '../../features/mypage/screens/mypage_screen.dart';
import '../../features/mypage/screens/photo_manage_screen.dart';
import '../../features/mypage/screens/photo_register_screen.dart';
import '../../features/mypage/screens/photo_source_screen.dart';
import '../../features/onboarding/screens/onboarding_done_screen.dart';
import '../../features/onboarding/screens/onboarding_intro_screen.dart';
import '../../features/onboarding/screens/onboarding_rate_screen.dart';
import 'app_route.dart';
import 'main_shell.dart';

export 'app_route.dart';

final routerProvider = Provider<GoRouter>((ref) {
  final router = createRouter();
  ref.onDispose(router.dispose);
  return router;
});

/// 라우트 트리. 새 화면은 [AppRoute]에 추가한 뒤 여기 알맞은 부모 아래에 [_route]로 등록해요.
///
/// ```
/// /login                                     01-A
///   signup                                   01-B
///   nickname                                 01-C
/// /onboarding                                02-0
///   rate                                     02
///   done                                     02-9
/// [탭 셸]
///   /home                                    03
///     appointments/new                       04
///     appointments/join                      04-B
///     notification-permission                04-C
///     appointments/:appointmentId            10
///       level                                05
///       waiting                              05-B
///       result                               06
///       feedback                             07-B
///   /mypage                                  08-A
///     photos                                 08-B
///       add                                  08-C
///       register                             08-D
/// /dev                                       개발 메뉴
///   widgets                                  위젯 데모
/// ```
GoRouter createRouter({String initialLocation = '/login'}) {
  final rootKey = GlobalKey<NavigatorState>(debugLabel: 'root');

  // 탭 안의 화면이라도 상세 화면은 탭바를 덮도록 루트 navigator에 띄워요.
  GoRoute route(
    AppRoute r,
    Widget Function(GoRouterState s) build, {
    List<RouteBase> routes = const [],
  }) => _route(r, build, routes: routes, parentKey: rootKey);

  return GoRouter(
    navigatorKey: rootKey,
    initialLocation: initialLocation,
    routes: [
      _route(
        AppRoute.login,
        (_) => const LoginScreen(),
        routes: [
          _route(AppRoute.signup, (_) => const SignupScreen()),
          _route(AppRoute.nickname, (_) => const NicknameScreen()),
        ],
      ),
      _route(
        AppRoute.onboardingIntro,
        (_) => const OnboardingIntroScreen(),
        routes: [
          _route(
            AppRoute.onboardingRate,
            (s) => OnboardingRateScreen(
              // 08-A [기준 레벨 다시 매기기]는 ?from=mypage로 들어와요
              fromMypage:
                  s.uri.queryParameters['from'] ==
                  OnboardingRateScreen.fromMypageQuery,
            ),
          ),
          _route(AppRoute.onboardingDone, (_) => const OnboardingDoneScreen()),
        ],
      ),
      StatefulShellRoute.indexedStack(
        builder: (context, state, shell) => MainShell(navigationShell: shell),
        branches: [
          StatefulShellBranch(
            routes: [
              _route(
                AppRoute.home,
                (_) => const HomeScreen(),
                routes: [
                  // `new`, `join`이 `:appointmentId`보다 먼저 와야 해요.
                  route(
                    AppRoute.appointmentCreate,
                    (_) => const AppointmentCreateScreen(),
                  ),
                  // ?code=K7Q2MX 가 있으면 바로 미리보기 (링크, 02-9 가입 흐름)
                  route(
                    AppRoute.appointmentJoin,
                    (s) => AppointmentJoinScreen(
                      initialCode: s.uri.queryParameters['code'],
                    ),
                  ),
                  // ?appointment_id=7 이 있으면 끝난 뒤 10 약속 상세로 가요
                  route(
                    AppRoute.notificationPermission,
                    (s) => NotificationPermissionScreen(
                      appointmentId: int.tryParse(
                        s.uri.queryParameters['appointment_id'] ?? '',
                      ),
                    ),
                  ),
                  route(
                    AppRoute.appointmentDetail,
                    (s) => AppointmentDetailScreen(appointmentId: _id(s)),
                    routes: [
                      route(
                        AppRoute.levelInput,
                        (s) => LevelInputScreen(appointmentId: _id(s)),
                      ),
                      route(
                        AppRoute.levelWaiting,
                        (s) => LevelWaitingScreen(appointmentId: _id(s)),
                      ),
                      route(
                        AppRoute.result,
                        (s) => ResultScreen(appointmentId: _id(s)),
                      ),
                      route(
                        AppRoute.feedback,
                        (s) => FeedbackScreen(appointmentId: _id(s)),
                      ),
                    ],
                  ),
                ],
              ),
            ],
          ),
          StatefulShellBranch(
            routes: [
              _route(
                AppRoute.mypage,
                (_) => const MypageScreen(),
                routes: [
                  // ?id=7 (누른 사진)
                  route(
                    AppRoute.photoManage,
                    (s) => PhotoManageScreen(photoId: _query(s, 'id')),
                    routes: [
                      // ?level=3 (빈 칸의 레벨), ?replace=7 (바꿀 사진),
                      // ?pop_on_save=1 (06처럼 push로 열어 저장 뒤 그 화면으로 돌아감)
                      route(
                        AppRoute.photoSource,
                        (s) => PhotoSourceScreen(
                          level: _query(s, 'level'),
                          replaceId: _query(s, 'replace'),
                          popOnSave: _flag(s, 'pop_on_save'),
                        ),
                      ),
                      // ?path=...&level=3 (08-C에서 고른 파일), ?pop_on_save=1 (08-C와 같아요)
                      route(
                        AppRoute.photoRegister,
                        (s) => PhotoRegisterScreen(
                          filePath: s.uri.queryParameters['path'],
                          initialLevel: _query(s, 'level') ?? 3,
                          popOnSave: _flag(s, 'pop_on_save'),
                        ),
                      ),
                    ],
                  ),
                ],
              ),
            ],
          ),
        ],
      ),
      _route(
        AppRoute.devMenu,
        (_) => const DevMenuScreen(),
        routes: [_route(AppRoute.widgetDemo, (_) => const WidgetDemoScreen())],
      ),
    ],
  );
}

GoRoute _route(
  AppRoute r,
  Widget Function(GoRouterState state) build, {
  List<RouteBase> routes = const [],
  GlobalKey<NavigatorState>? parentKey,
}) => GoRoute(
  path: r.path,
  name: r.name,
  parentNavigatorKey: parentKey,
  builder: (context, state) => build(state),
  routes: routes,
);

int? _query(GoRouterState state, String key) =>
    int.tryParse(state.uri.queryParameters[key] ?? '');

bool _flag(GoRouterState state, String key) =>
    state.uri.queryParameters[key] == '1';

int _id(GoRouterState state) =>
    int.tryParse(state.pathParameters['appointmentId'] ?? '') ?? 0;
