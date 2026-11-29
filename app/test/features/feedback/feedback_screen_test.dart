import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:kkulevel/app.dart';
import 'package:kkulevel/core/api/api_exception.dart';
import 'package:kkulevel/core/router/app_router.dart';
import 'package:kkulevel/features/feedback/data/feedback_answer.dart';
import 'package:kkulevel/features/feedback/data/feedback_repository.dart';
import 'package:kkulevel/features/feedback/data/pending_feedback.dart';
import 'package:kkulevel/features/feedback/providers/pending_feedback_provider.dart';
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

/// 목록을 연 뒤 제출할 때 서버에서 오는 에러를 재현해요.
class _SubmitErrorRepository extends FakeFeedbackRepository {
  _SubmitErrorRepository(super.pending, this.error);

  final ApiException error;

  @override
  Future<void> submit({
    required int appointmentId,
    required FeedbackAnswer answer,
  }) async => throw error;
}

class _NotAllowedRepository extends FakeFeedbackRepository {
  _NotAllowedRepository(super.pending);
  bool allowed = true;
  int fetchCalls = 0;

  @override
  Future<List<PendingFeedback>> fetchPending() async {
    fetchCalls++;
    return allowed ? super.fetchPending() : [];
  }

  @override
  Future<void> submit({
    required int appointmentId,
    required FeedbackAnswer answer,
  }) async {
    allowed = false;
    throw const ApiException(
      statusCode: 403,
      code: feedbackNotAllowed,
      message: 'no longer allowed',
    );
  }
}

class _DelayedRepository extends FakeFeedbackRepository {
  _DelayedRepository(super.pending);
  final submittedAfterClose = Completer<void>();

  @override
  Future<void> submit({
    required int appointmentId,
    required FeedbackAnswer answer,
  }) async {
    await submittedAfterClose.future;
    await super.submit(appointmentId: appointmentId, answer: answer);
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

  Future<void> submitWithError(
    WidgetTester tester,
    int status,
    String code,
  ) async {
    await pumpFeedback(
      tester,
      _SubmitErrorRepository([
        _item(),
      ], ApiException(statusCode: status, code: code, message: 'server error')),
    );
    await tester.tap(find.text('비슷했어'));
    await tester.pump();
    await tester.tap(submitButton());
    await tester.pumpAndSettle();
  }

  testWidgets('403이면 대기 목록을 다시 읽고 제출 불가 안내로 바꾼다', (tester) async {
    final repo = _NotAllowedRepository([_item()]);
    await pumpFeedback(tester, repo);
    await tester.tap(find.text('비슷했어'));
    await tester.pump();
    await tester.tap(submitButton());
    await tester.pumpAndSettle();

    expect(repo.fetchCalls, 2);
    expect(find.text('이미 피드백을 남겼거나\n피드백을 남길 수 없는 약속이에요'), findsOneWidget);
    expect(router.state.name, AppRoute.feedback.name);
    expect(submitButton(), findsNothing);
  });

  testWidgets('제출 중 닫아도 성공하면 대기 목록을 갱신한다', (tester) async {
    final repo = _DelayedRepository([_item()]);
    await pumpFeedback(tester, repo);
    final container = ProviderScope.containerOf(
      tester.element(find.byType(KkuLevelApp)),
    );
    expect(await container.read(pendingFeedbacksProvider.future), hasLength(1));
    await tester.tap(find.text('비슷했어'));
    await tester.pump();
    await tester.tap(submitButton());
    await tester.pump();
    await tester.tap(find.byTooltip('닫기'));
    await tester.pumpAndSettle();
    expect(router.state.name, isNot(AppRoute.feedback.name));

    repo.submittedAfterClose.complete();
    await tester.pumpAndSettle();
    expect(repo.submitted, {7: FeedbackAnswer.similar});
    expect(await container.read(pendingFeedbacksProvider.future), isEmpty);
    expect(tester.takeException(), isNull);
  });

  testWidgets('제출 시 이미 남긴 409면 홈으로 돌아가고 대기 목록을 갱신한다', (tester) async {
    final repo = FakeFeedbackRepository([_item()]);
    await pumpFeedback(tester, repo);
    // 다른 기기에서 먼저 제출한 상황이에요. 화면에는 아직 이전 목록이 보여요.
    await repo.submit(appointmentId: 7, answer: FeedbackAnswer.more);
    await tester.tap(find.text('비슷했어'));
    await tester.pump();
    await tester.tap(submitButton());
    await tester.pumpAndSettle();

    expect(find.text('이미 피드백을 남긴 약속이에요'), findsOneWidget);
    expect(router.state.name, AppRoute.home.name);
    router.go('/home/appointments/7/feedback');
    await tester.pumpAndSettle();
    expect(find.text('이미 피드백을 남겼거나\n피드백을 남길 수 없는 약속이에요'), findsOneWidget);
    expect(submitButton(), findsNothing);
  });

  testWidgets('내 스케일이 없으면 안내창에서 온보딩으로 이동한다', (tester) async {
    await submitWithError(tester, 404, 'SCALE_NOT_FOUND');

    expect(find.text('기준 착장 평가가 필요해요'), findsOneWidget);
    await tester.tap(find.text('평가하러 가기'));
    await tester.pumpAndSettle();
    expect(router.state.name, AppRoute.onboardingIntro.name);
  });

  testWidgets('스케일 안내창을 닫으면 피드백을 유지하고 다시 제출할 수 있다', (tester) async {
    await submitWithError(tester, 404, 'SCALE_NOT_FOUND');

    await tester.tap(find.text('나중에'));
    await tester.pumpAndSettle();
    expect(router.state.name, AppRoute.feedback.name);
    expect(tester.widget<FilledButton>(submitButton()).onPressed, isNotNull);
    await tester.tap(submitButton());
    await tester.pumpAndSettle();
    expect(find.text('기준 착장 평가가 필요해요'), findsOneWidget);
  });

  testWidgets('다른 404는 온보딩 안내 없이 재시도할 수 있다', (tester) async {
    await submitWithError(tester, 404, 'OTHER_NOT_FOUND');

    expect(find.text('기준 착장 평가가 필요해요'), findsNothing);
    expect(find.text('잠시 후 다시 시도해 주세요'), findsOneWidget);
    expect(tester.widget<FilledButton>(submitButton()).onPressed, isNotNull);
  });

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
