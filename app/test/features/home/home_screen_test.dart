import 'package:flutter_test/flutter_test.dart';
import 'package:kkulevel/core/api/api_exception.dart';
import 'package:kkulevel/core/router/app_route.dart';
import 'package:kkulevel/features/home/widgets/feedback_banner.dart';
import 'package:kkulevel/shared/appointment/appointment.dart';
import 'package:kkulevel/shared/appointment/appointment_repository.dart';
import 'package:kkulevel/shared/feedback/feedback_repository.dart';
import 'package:kkulevel/shared/feedback/pending_feedback.dart';
import 'package:material_ui/material_ui.dart';

import '../appointment/appointment_test_app.dart';

PendingFeedback _pending(int id, String title, DateTime startsAt) =>
    PendingFeedback(
      appointmentId: id,
      title: title,
      startsAt: startsAt,
      myLevel: 4,
      otherNicknames: const [],
    );

/// 대기 목록을 늘 못 불러와요.
class _BrokenFeedbackRepository extends FakeFeedbackRepository {
  @override
  Future<List<PendingFeedback>> fetchPending() async =>
      throw const ApiException(
        statusCode: 500,
        code: 'INTERNAL_ERROR',
        message: 'boom',
      );
}

/// [items]를 바꿔 가며 돌려줘요. 몇 번 불렀는지 세요.
class _ChangingFeedbackRepository extends FakeFeedbackRepository {
  List<PendingFeedback> items = const [];
  int fetchCalls = 0;

  @override
  Future<List<PendingFeedback>> fetchPending() async {
    fetchCalls++;
    return items;
  }
}

void main() {
  testWidgets('다가오는 약속과 지난 약속을 나눠서 카드 상태 3가지로 보여 준다', (tester) async {
    await pumpAppointmentApp(tester, '/home');

    expect(find.text('꾸레벨'), findsOneWidget);
    expect(find.text('다가오는 약속'), findsOneWidget);
    expect(find.text('지난 약속'), findsOneWidget);
    // 샘플 약속 4개 중 내가 참여하지 않은 "지훈이랑 영화"는 빠져요
    expect(find.text('토요일 성수 브런치'), findsOneWidget);
    expect(find.text('동아리 회식'), findsOneWidget);
    expect(find.text('을지로 저녁'), findsOneWidget);
    expect(find.text('지훈이랑 영화'), findsNothing);

    expect(find.text('내 입력이 필요해요 · 1/3 완료'), findsOneWidget);
    expect(find.text('다른 사람 입력 기다리는 중 · 3/4 완료'), findsOneWidget);
    expect(find.text('결과가 나왔어요'), findsOneWidget);
    expect(find.text('결과 나옴'), findsOneWidget);
    expect(find.text('입력 대기'), findsNWidgets(2));
    // 남길 피드백이 없으면 배너도 없어요
    // 그릴 게 없으면 높이 0이라 skipOffstage를 꺼야 찾혀요
    expect(find.byType(FeedbackBanner, skipOffstage: false), findsOneWidget);
    expect(find.textContaining('어땠어요?'), findsNothing);
  });

  testWidgets('카드를 누르면 상태에 맞는 화면으로 간다 (05 / 05-B / 06)', (tester) async {
    final app = await pumpAppointmentApp(tester, '/home');

    Future<void> expectTapGoes(String title, AppRoute route) async {
      await tester.tap(find.text(title));
      await tester.pumpAndSettle();
      expect(app.router.state.name, route.name, reason: title);
      app.router.go('/home');
      await tester.pumpAndSettle();
    }

    await expectTapGoes('토요일 성수 브런치', AppRoute.levelInput);
    await expectTapGoes('동아리 회식', AppRoute.levelWaiting);
    await expectTapGoes('을지로 저녁', AppRoute.result);
  });

  testWidgets('약속이 없으면 빈 상태와 [첫 약속 만들기]·[초대 코드로 입장]을 보여 준다', (tester) async {
    final app = await pumpAppointmentApp(
      tester,
      '/home',
      repo: FakeAppointmentRepository(),
    );

    expect(find.text('아직 약속이 없어요'), findsOneWidget);
    expect(find.byTooltip('약속 추가'), findsNothing);

    await tester.tap(find.text('첫 약속 만들기'));
    await tester.pumpAndSettle();
    expect(app.router.state.name, AppRoute.appointmentCreate.name);

    app.router.pop();
    await tester.pumpAndSettle();
    await tester.tap(find.text('초대 코드로 입장'));
    await tester.pumpAndSettle();
    expect(app.router.state.name, AppRoute.appointmentJoin.name);
  });

  group('피드백 배너', () {
    testWidgets('가장 최근 약속을 배너로 보여 주고, 07-B에서 남기면 다음 약속으로 바뀐다', (tester) async {
      final now = DateTime.now();
      final yesterday = DateTime(now.year, now.month, now.day - 1, 19);
      final lastWeek = DateTime(now.year, now.month, now.day - 7, 12);
      // 서버처럼 최근 약속부터 줘요
      final feedback = FakeFeedbackRepository([
        _pending(3, '을지로 저녁', yesterday),
        _pending(9, '지난주 모임', lastWeek),
      ]);
      final app = await pumpAppointmentApp(tester, '/home', feedback: feedback);

      final banner = find.text("어제 '을지로 저녁' 어땠어요? 피드백 남기기");
      expect(banner, findsOneWidget);
      expect(find.textContaining('지난주 모임'), findsNothing);

      await tester.tap(banner);
      await tester.pumpAndSettle();
      expect(app.router.state.name, AppRoute.feedback.name);
      expect(app.router.state.uri.path, '/home/appointments/3/feedback');

      await tester.tap(find.text('비슷했어'));
      await tester.pump();
      await tester.tap(find.widgetWithText(FilledButton, '제출'));
      await tester.pumpAndSettle();

      expect(app.router.state.name, AppRoute.home.name);
      expect(feedback.submitted.keys, [3]);
      expect(find.textContaining('을지로 저녁\' 어땠어요?'), findsNothing);
      expect(
        find.text("${formatAppointmentDate(lastWeek)} '지난주 모임' 어땠어요? 피드백 남기기"),
        findsOneWidget,
      );
    });

    testWidgets('대기 목록을 못 불러와도 홈 목록은 그대로 보이고 배너만 숨긴다', (tester) async {
      await pumpAppointmentApp(
        tester,
        '/home',
        feedback: _BrokenFeedbackRepository(),
      );

      expect(find.text('토요일 성수 브런치'), findsOneWidget);
      expect(find.text('을지로 저녁'), findsOneWidget);
      expect(find.textContaining('어땠어요?'), findsNothing);
    });

    testWidgets('당겨서 새로고침하면 배너도 다시 불러온다', (tester) async {
      final now = DateTime.now();
      final feedback = _ChangingFeedbackRepository();
      await pumpAppointmentApp(tester, '/home', feedback: feedback);
      expect(find.textContaining('어땠어요?'), findsNothing);
      expect(feedback.fetchCalls, 1);

      // 그사이 피드백 요청 시각이 지나 대기 목록에 약속이 생겼어요
      feedback.items = [
        _pending(3, '을지로 저녁', DateTime(now.year, now.month, now.day, 9)),
      ];
      await tester.fling(find.byType(ListView), const Offset(0, 400), 1000);
      await tester.pumpAndSettle();

      expect(feedback.fetchCalls, 2);
      expect(find.text("오늘 '을지로 저녁' 어땠어요? 피드백 남기기"), findsOneWidget);
    });

    test('날짜는 오늘·어제면 그 말로, 그 전이면 월.일 (요일)로 쓴다', () {
      final now = DateTime(2026, 11, 29, 0, 30);
      String text(DateTime startsAt) =>
          feedbackBannerText(_pending(1, '번개', startsAt), now);

      expect(text(DateTime(2026, 11, 29, 0, 10)), "오늘 '번개' 어땠어요? 피드백 남기기");
      expect(text(DateTime(2026, 11, 28, 23, 50)), "어제 '번개' 어땠어요? 피드백 남기기");
      expect(text(DateTime(2026, 11, 28)), "어제 '번개' 어땠어요? 피드백 남기기");
      expect(
        text(DateTime(2026, 11, 27, 23, 59)),
        "11.27 (금) '번개' 어땠어요? 피드백 남기기",
      );
    });
  });
}
