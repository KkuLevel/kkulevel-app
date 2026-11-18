import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

/// 앱의 모든 화면 목록이에요. **go_router 이름 = Figma 화면 번호**예요.
///
/// - [id]: Figma 화면 번호 (`01-A`). go_router의 route name으로 등록돼요.
/// - [title]: 화면 이름 (Figma 프레임 이름).
/// - [path]: go_router path. `/`로 시작하면 최상위, 아니면 부모 경로 뒤에 붙어요.
///
/// 이동할 때는 문자열 경로 대신 이 enum을 써요:
/// ```dart
/// context.goRoute(AppRoute.home);
/// context.pushRoute(AppRoute.levelInput, params: {'appointmentId': '7'});
/// ```
/// 전체 경로는 `app_router.dart`의 트리를 보세요.
enum AppRoute {
  // ── 01 인증 (김준엽) ──────────────────────────────
  login('01-A', '로그인', '/login'), // /login
  signup('01-B', '회원가입', 'signup'), // /login/signup
  nickname('01-C', '닉네임 설정', 'nickname'), // /login/nickname (소셜 첫 가입)

  // ── 02 온보딩 (김준엽) ────────────────────────────
  onboardingIntro('02-0', '온보딩 안내', '/onboarding'), // /onboarding
  onboardingRate('02', '기준 착장 평가', 'rate'), // /onboarding/rate
  onboardingDone('02-9', '온보딩 완료 요약', 'done'), // /onboarding/done

  // ── 03 홈 · 04~06, 10 약속 (최서준) ───────────────
  home('03', '홈', '/home'), // /home (탭)
  appointmentCreate('04', '약속 생성', 'appointments/new'),
  appointmentJoin('04-B', '초대 수락 (코드 입장)', 'appointments/join'),
  appointmentDetail('10', '약속 상세', 'appointments/:appointmentId'),
  levelInput('05', '레벨 입력', 'level'), // /home/appointments/:id/level
  levelWaiting('05-B', '제출 후 대기', 'waiting'),
  result('06', '결과', 'result'),

  // ── 04-C, 07 알림·피드백 (손의권) ─────────────────
  notificationPermission('04-C', '알림 권한 요청', 'notification-permission'),
  feedback('07-B', '약속 후 피드백', 'feedback'), // /home/appointments/:id/feedback

  // ── 08 마이페이지 (손의권) ────────────────────────
  mypage('08-A', '마이페이지', '/mypage'), // /mypage (탭)
  photoManage('08-B', '레벨 사진 관리', 'photos'), // /mypage/photos
  photoSource('08-C', '사진 추가 (출처 선택)', 'add'), // /mypage/photos/add
  photoRegister('08-D', '사진 등록 (레벨 확인)', 'register'), // /mypage/photos/register

  // ── 개발용 ────────────────────────────────────────
  devMenu('DEV', '개발 메뉴', '/dev'), // /dev
  widgetDemo('DEV-W', '위젯 데모', 'widgets'); // /dev/widgets

  const AppRoute(this.id, this.title, this.path);

  final String id;
  final String title;
  final String path;

  /// go_router에 등록되는 이름. Figma 화면 번호와 같아요.
  String get name => id;

  /// 경로에 `:appointmentId`가 들어가는 화면들.
  bool get needsAppointmentId => const {
    appointmentDetail,
    levelInput,
    levelWaiting,
    result,
    feedback,
  }.contains(this);
}

/// 화면 이동 헬퍼. `go`는 스택을 경로대로 다시 만들고, `push`는 위에 쌓아요.
extension AppRouteNavigation on BuildContext {
  void goRoute(AppRoute route, {Map<String, String> params = const {}}) =>
      goNamed(route.name, pathParameters: params);

  Future<T?> pushRoute<T extends Object?>(
    AppRoute route, {
    Map<String, String> params = const {},
  }) => pushNamed<T>(route.name, pathParameters: params);
}
