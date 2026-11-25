import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:kkulevel/app.dart';
import 'package:kkulevel/core/api/api_exception.dart';
import 'package:kkulevel/core/router/app_router.dart';
import 'package:kkulevel/features/feedback/data/feedback_answer.dart';
import 'package:kkulevel/features/feedback/data/feedback_repository.dart';
import 'package:kkulevel/features/feedback/data/pending_feedback.dart';
import 'package:kkulevel/shared/appointment/appointment_repository.dart';
import 'package:material_ui/material_ui.dart';

PendingFeedback _item({
  int id = 7,
  int? myLevel = 4,
  List<String> others = const ['민지', '서연'],
}) => PendingFeedback(
  appointmentId: id,
  title: '토요일 성수 브런치',
  startsAt: DateTime.now().subtract(const Duration(days: 1)),
  myLevel: myLevel,
  otherNicknames: others,
);

/// 첫 호출에 네트워크 에러를 내는 저장소.
class _FlakyRepository extends FakeFeedbackRepository {
  _FlakyRepository(super.pending);

  bool failNext = true;

  @override
  Future<List<PendingFeedback>> fetchPending() {
    if (failNext) {
      failNext = false;
      throw const ApiException(
        statusCode: null,
        code: ApiErrorCode.network,
        message: 'offline',
      );
    }
    return super.fetchPending();
  }
}

void main() {
  late GoRouter router;

  Future<void> pumpFeedback(
    WidgetTester tester,
    FeedbackRepository repo, {
    int id = 7,
  }) async {
    // 07-A 푸시를 탭했을 때처럼 07-B로 바로 들어와요
    router = createRouter(initialLocation: '/home/appointments/$id/feedback');
    await tester.pumpWidget(
      ProviderScope(
        // 실패한 provider를 Riverpod이 자동으로 다시 시도하지 않게 해서 에러 화면을 확인해요
        retry: (_, _) => null,
        overrides: [
          routerProvider.overrideWithValue(router),
          feedbackRepositoryProvider.overrideWithValue(repo),
          // 끝나면 03 홈으로 가요. 홈이 약속을 불러오지 않고 바로 끝나게 해요
          appointmentRepositoryProvider.overrideWithValue(
            FakeAppointmentRepository(),
          ),
        ],
        child: const KkuLevelApp(),
      ),
    );
    await tester.pumpAndSettle();
  }

  Finder submitButton() => find.widgetWithText(FilledButton, '제출');

  testWidgets('약속 요약, 질문, 참여자, 선택지 세 개를 보여 준다', (tester) async {
    await pumpFeedback(tester, FakeFeedbackRepository([_item()]));

    expect(find.text('피드백'), findsOneWidget);
    expect(find.text('어제 · 토요일 성수 브런치'), findsOneWidget);
    expect(find.text('나는 Lv 4로 감'), findsOneWidget);
    expect(find.text('만나 보니, 상대는 나보다…'), findsOneWidget);
    expect(find.text('민지, 서연을 떠올리며 골라 주세요'), findsOneWidget);
    for (final a in FeedbackAnswer.values) {
      expect(find.text(a.label), findsOneWidget);
    }
    expect(find.text('건너뛰기'), findsOneWidget);
  });

  testWidgets('고르기 전에는 제출이 꺼져 있고, 고르면 켜진다', (tester) async {
    await pumpFeedback(tester, FakeFeedbackRepository([_item()]));

    expect(tester.widget<FilledButton>(submitButton()).onPressed, isNull);
    await tester.tap(find.text('비슷했어'));
    await tester.pump();
    expect(tester.widget<FilledButton>(submitButton()).onPressed, isNotNull);
  });

  testWidgets('제출하면 답을 보내고 홈으로 간다', (tester) async {
    final repo = FakeFeedbackRepository([_item()]);
    await pumpFeedback(tester, repo);

    await tester.tap(find.text('더 꾸몄어'));
    await tester.pump();
    await tester.tap(find.text('덜 꾸몄어'));
    await tester.pump();
    await tester.tap(submitButton());
    await tester.pumpAndSettle();

    expect(repo.submitted, {7: FeedbackAnswer.less});
    expect(router.state.name, AppRoute.home.name);
    expect(find.text('피드백을 남겼어요. 다음 결과에 반영할게요'), findsOneWidget);
  });

  testWidgets('건너뛰면 보내지 않고 홈으로 간다', (tester) async {
    final repo = FakeFeedbackRepository([_item()]);
    await pumpFeedback(tester, repo);

    await tester.tap(find.text('건너뛰기'));
    await tester.pumpAndSettle();

    expect(repo.submitted, isEmpty);
    expect(router.state.name, AppRoute.home.name);
  });

  testWidgets('이미 남긴 약속이면 안내를 보여 준다', (tester) async {
    await pumpFeedback(tester, FakeFeedbackRepository([_item(id: 8)]));

    expect(find.text('이미 피드백을 남겼거나\n피드백을 남길 수 없는 약속이에요'), findsOneWidget);
    expect(submitButton(), findsNothing);
  });

  testWidgets('불러오기에 실패하면 다시 불러올 수 있다', (tester) async {
    await pumpFeedback(tester, _FlakyRepository([_item()]));

    expect(find.text('인터넷 연결을 확인해 주세요'), findsOneWidget);
    await tester.tap(find.text('다시 불러오기'));
    await tester.pumpAndSettle();
    expect(find.text('만나 보니, 상대는 나보다…'), findsOneWidget);
  });

  testWidgets('제출하지 않은 약속이면 내 레벨을 숨긴다', (tester) async {
    await pumpFeedback(tester, FakeFeedbackRepository([_item(myLevel: null)]));

    expect(find.textContaining('나는 Lv'), findsNothing);
  });
}
