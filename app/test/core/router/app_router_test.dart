import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:kkulevel/app.dart';
import 'package:kkulevel/core/router/app_router.dart';
import 'package:kkulevel/features/feedback/data/feedback_repository.dart';
import 'package:kkulevel/features/mypage/data/photo_repository.dart';
import 'package:kkulevel/features/onboarding/data/onboarding_repository.dart';
import 'package:kkulevel/shared/appointment/appointment_repository.dart';
import 'package:kkulevel/shared/widgets/widgets.dart';
import 'package:shared_preferences/shared_preferences.dart';

void main() {
  late GoRouter router;

  setUp(() => SharedPreferences.setMockInitialValues({}));

  Future<void> pumpApp(WidgetTester tester) async {
    router = createRouter();
    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          routerProvider.overrideWithValue(router),
          // 07-B가 피드백 대상을 불러와요. 실제 서버 대신 가짜로 바로 끝나게 해요
          feedbackRepositoryProvider.overrideWithValue(
            FakeFeedbackRepository(),
          ),
          // 08-A가 사진을 불러와요. 실제 서버 대신 빈 목록으로 바로 끝나게 해요
          photoRepositoryProvider.overrideWithValue(FakePhotoRepository()),
          // 03 홈과 05·05-B·10이 약속을 불러와요. 샘플 약속(id 1)이 있는 가짜로 바꿔요
          appointmentRepositoryProvider.overrideWithValue(
            FakeAppointmentRepository.sample(),
          ),
          // 02-0·02가 기준 착장을 불러와요. 실제 서버 대신 가짜 착장으로 바로 끝나게 해요
          onboardingRepositoryProvider.overrideWithValue(
            FakeOnboardingRepository(),
          ),
        ],
        child: const KkuLevelApp(),
      ),
    );
    await tester.pumpAndSettle();
  }

  testWidgets('앱을 켜면 01-A 로그인', (tester) async {
    await pumpApp(tester);
    expect(router.state.name, AppRoute.login.name);
    expect(find.text('꾸레벨'), findsOneWidget);
  });

  testWidgets('MVP 화면이 전부 화면 번호 이름으로 등록돼 있음', (tester) async {
    await pumpApp(tester);
    const mvp = [
      '01-A',
      '01-B',
      '02-0',
      '02',
      '02-9',
      '03',
      '04',
      '04-B',
      '05',
      '05-B',
      '06',
      '10',
      '04-C',
      '07-B',
      '08-A',
      '08-B',
      '08-C',
      '08-D',
    ];
    expect(AppRoute.values.map((r) => r.id), containsAll(mvp));

    for (final r in AppRoute.values) {
      router.goNamed(
        r.name,
        pathParameters: r.needsAppointmentId
            ? const {'appointmentId': kSampleAppointmentId}
            : const {},
      );
      await tester.pumpAndSettle();
      expect(router.state.name, r.name, reason: r.id);
      // placeholder 화면은 큰 글씨로 화면 번호를 보여 줘요. 개발 화면은 제목만 확인.
      // 구현이 끝난 화면은 라우트 이름만 확인해요 (내용은 각 기능의 테스트에서).
      if (r.id.startsWith('DEV')) {
        expect(find.text(r.title), findsWidgets, reason: r.id);
      } else if (find.byType(PlaceholderScreen).evaluate().isNotEmpty) {
        expect(find.text(r.id), findsOneWidget, reason: r.id);
      }
    }
  });

  testWidgets('홈의 [+]로 04와 04-B', (tester) async {
    await pumpApp(tester);
    // 01-A가 실제 화면이 돼서 placeholder 링크 대신 03 홈에서 바로 시작해요.
    router.goNamed(AppRoute.home.name);
    await tester.pumpAndSettle();
    expect(router.state.name, AppRoute.home.name);

    // 03은 실제 화면이라 placeholder 링크 대신 [+] 시트로 가요
    await tester.tap(find.byTooltip('약속 추가'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('약속 만들기'));
    await tester.pumpAndSettle();
    expect(router.state.name, AppRoute.appointmentCreate.name);

    router.pop();
    await tester.pumpAndSettle();
    await tester.tap(find.byTooltip('약속 추가'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('초대 코드로 입장'));
    await tester.pumpAndSettle();
    expect(router.state.name, AppRoute.appointmentJoin.name);
  });
}
