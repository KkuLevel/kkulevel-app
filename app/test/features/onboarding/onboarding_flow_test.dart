import 'dart:async';

import 'package:flutter_test/flutter_test.dart';
import 'package:kkulevel/core/api/api_providers.dart';
import 'package:kkulevel/core/router/app_router.dart';
import 'package:kkulevel/shared/photo/photo_repository.dart';
import 'package:kkulevel/shared/appointment/appointment_repository.dart';
import 'package:kkulevel/features/onboarding/data/onboarding_models.dart';
import 'package:kkulevel/features/onboarding/data/onboarding_repository.dart';
import 'package:kkulevel/features/onboarding/providers/onboarding_providers.dart';
import 'package:kkulevel/features/onboarding/widgets/scale_summary_card.dart';
import 'package:kkulevel/shared/widgets/widgets.dart';
import 'package:material_ui/material_ui.dart';

import '../test_app.dart';

/// 착장 3개를 주고, 제출 내용을 기록하는 repository.
class _ScriptedOnboardingRepository implements OnboardingRepository {
  _ScriptedOnboardingRepository({this.summary, this.error});

  final OnboardingSummary? summary;

  /// 제출할 때 던질 에러 ([ApiException] 또는 예상하지 못한 오류).
  final Object? error;
  final submitted = <Map<int, int>>[];

  @override
  Future<OnboardingSet> fetchSet() async => const OnboardingSet(
    outfits: [
      ReferenceOutfit(id: 11, imageUrl: '', displayOrder: 1, tags: ['셔츠']),
      ReferenceOutfit(id: 12, imageUrl: '', displayOrder: 2),
      ReferenceOutfit(id: 13, imageUrl: '', displayOrder: 3),
    ],
    levelLabels: kDefaultLevelLabels,
  );

  @override
  Future<OnboardingSummary?> submitRatings(
    Map<int, int> scoreByOutfitId,
  ) async {
    submitted.add(Map.of(scoreByOutfitId));
    if (error != null) throw error!;
    return summary;
  }
}

void main() {
  /// 슬라이더에서 [level](1~5) 위치를 눌러요.
  Future<void> pickLevel(WidgetTester tester, int level) async {
    final slider = find.byType(LevelSlider);
    await tester.ensureVisible(slider);
    final track = tester.getRect(
      find.descendant(of: slider, matching: find.byType(GestureDetector)).first,
    );
    const thumb = 13.0;
    final usable = track.width - thumb * 2;
    final dx = track.left + thumb + usable * (level - 1) / 4;
    await tester.tapAt(Offset(dx, track.center.dy));
    await tester.pump();
  }

  group('02-0 온보딩 안내', () {
    testWidgets('착장 개수를 보여 주고 [시작하기] → 02', (tester) async {
      final app = await pumpTestApp(
        tester,
        start: AppRoute.onboardingIntro,
        overrides: [
          onboardingRepositoryProvider.overrideWithValue(
            _ScriptedOnboardingRepository(),
          ),
        ],
      );

      expect(find.textContaining('착장 3개를 보고'), findsOneWidget);
      await tapText(tester, '시작하기');
      expect(app.router.state.name, AppRoute.onboardingRate.name);
    });
  });

  group('02 기준 착장 평가', () {
    testWidgets('처음엔 점수 "-"이고 [다음]이 꺼져 있음. 고르면 켜짐', (tester) async {
      await pumpTestApp(
        tester,
        start: AppRoute.onboardingRate,
        overrides: [
          onboardingRepositoryProvider.overrideWithValue(
            _ScriptedOnboardingRepository(),
          ),
        ],
      );

      expect(find.text('1 / 3'), findsOneWidget);
      expect(find.text('-'), findsOneWidget);
      expect(find.text('#셔츠'), findsOneWidget);
      expect(isEnabled(tester, '다음'), isFalse);

      await pickLevel(tester, 3);
      expect(find.text('꽤 신경 쓴 외출'), findsOneWidget);
      expect(isEnabled(tester, '다음'), isTrue);
    });

    testWidgets('←로 돌아가도 고른 점수가 남아 있음', (tester) async {
      await pumpTestApp(
        tester,
        start: AppRoute.onboardingRate,
        overrides: [
          onboardingRepositoryProvider.overrideWithValue(
            _ScriptedOnboardingRepository(),
          ),
        ],
      );

      await pickLevel(tester, 4);
      await tapText(tester, '다음');
      expect(find.text('2 / 3'), findsOneWidget);
      expect(isEnabled(tester, '다음'), isFalse);

      await tester.tap(find.byTooltip('이전 착장'));
      await tester.pumpAndSettle();
      expect(find.text('1 / 3'), findsOneWidget);
      expect(find.text('힘 준 외출'), findsOneWidget);
      expect(isEnabled(tester, '다음'), isTrue);
    });

    testWidgets('마지막에 [완료] → 전체 점수 제출 → 02-9 요약', (tester) async {
      final repo = _ScriptedOnboardingRepository(
        summary: const OnboardingSummary(meanOffset: -1.5),
      );
      final app = await pumpTestApp(
        tester,
        start: AppRoute.onboardingRate,
        overrides: [onboardingRepositoryProvider.overrideWithValue(repo)],
      );

      await pickLevel(tester, 2);
      await tapText(tester, '다음');
      await pickLevel(tester, 5);
      await tapText(tester, '다음');
      await pickLevel(tester, 1);
      expect(find.text('완료'), findsOneWidget);
      await tapText(tester, '완료');

      expect(repo.submitted, [
        {11: 2, 12: 5, 13: 1},
      ]);
      expect(app.router.state.name, AppRoute.onboardingDone.name);
      expect(find.textContaining('평균 1.5점 낮게'), findsOneWidget);
    });

    testWidgets('422 SCALE_NOT_FITTABLE → 안내 문구, 02에 머묾', (tester) async {
      final repo = _ScriptedOnboardingRepository(
        error: const ApiException(
          statusCode: 422,
          code: 'SCALE_NOT_FITTABLE',
          message: 'all scores are equal',
        ),
      );
      final app = await pumpTestApp(
        tester,
        start: AppRoute.onboardingRate,
        overrides: [onboardingRepositoryProvider.overrideWithValue(repo)],
      );

      for (var i = 0; i < 3; i++) {
        await pickLevel(tester, 3);
        await tapText(tester, i < 2 ? '다음' : '완료');
      }

      expect(find.textContaining('조금 더 다양하게'), findsOneWidget);
      expect(app.router.state.name, AppRoute.onboardingRate.name);
      expect(find.text('3 / 3'), findsOneWidget);
    });

    testWidgets('예상하지 못한 오류가 나도 안내를 보여 주고 02에 머묾', (tester) async {
      final repo = _ScriptedOnboardingRepository(error: TypeError());
      final app = await pumpTestApp(
        tester,
        start: AppRoute.onboardingRate,
        overrides: [onboardingRepositoryProvider.overrideWithValue(repo)],
      );

      for (var i = 0; i < 3; i++) {
        await pickLevel(tester, i + 1);
        await tapText(tester, i < 2 ? '다음' : '완료');
      }

      expect(find.text('저장하지 못했어요. 잠시 후 다시 시도해 주세요'), findsOneWidget);
      expect(app.router.state.name, AppRoute.onboardingRate.name);
      expect(isEnabled(tester, '완료'), isTrue);
    });

    testWidgets('08-A에서 다시 매기러 오면(?from=mypage) 제출 후 08-A로 돌아감', (
      tester,
    ) async {
      final repo = _ScriptedOnboardingRepository(
        summary: const OnboardingSummary(meanOffset: 0),
      );
      final app = await pumpTestApp(
        tester,
        start: AppRoute.mypage,
        overrides: [
          onboardingRepositoryProvider.overrideWithValue(repo),
          photoRepositoryProvider.overrideWithValue(FakePhotoRepository()),
        ],
      );

      unawaited(app.router.push('/onboarding/rate?from=mypage'));
      await tester.pumpAndSettle();
      for (var i = 0; i < 3; i++) {
        await pickLevel(tester, i + 1);
        await tapText(tester, i < 2 ? '다음' : '완료');
      }

      expect(repo.submitted, hasLength(1));
      expect(app.router.state.name, AppRoute.mypage.name);
      expect(find.text('내 꾸밈 기준을 다시 매겼어요'), findsOneWidget);
      expect(find.text('내 꾸밈 기준이 완성됐어요'), findsNothing);
    });
  });

  group('02-9 온보딩 완료', () {
    testWidgets('요약이 없으면 카드 없이 완료 문구만', (tester) async {
      await pumpTestApp(tester, start: AppRoute.onboardingDone);

      expect(find.text('내 꾸밈 기준이 완성됐어요'), findsOneWidget);
      expect(find.text('같은 착장을 다른 사람보다'), findsNothing);
    });

    testWidgets('높게 주는 사람은 "높게" 문구', (tester) async {
      final app = await pumpTestApp(tester, start: AppRoute.login);
      app.container
          .read(onboardingSummaryProvider.notifier)
          .set(const OnboardingSummary(meanOffset: 2));
      app.router.goNamed(AppRoute.onboardingDone.name);
      await tester.pumpAndSettle();

      expect(find.textContaining('평균 2점 높게'), findsOneWidget);
    });

    testWidgets('차이가 커도 "나" 표시가 끝 문구와 겹치지 않고 카드 안에 있음', (tester) async {
      final app = await pumpTestApp(tester, start: AppRoute.login);
      app.container
          .read(onboardingSummaryProvider.notifier)
          .set(const OnboardingSummary(meanOffset: 4));
      app.router.goNamed(AppRoute.onboardingDone.name);
      await tester.pumpAndSettle();

      final card = tester.getRect(find.byType(ScaleSummaryCard));
      final me = tester.getRect(find.text('나'));
      final end = tester.getRect(find.text('더 꾸민 걸로 봄'));

      expect(me.right, lessThanOrEqualTo(card.right));
      expect(me.overlaps(end), isFalse);
    });

    testWidgets('04-B에서 평가가 필요하면 초대 코드를 보관하고 온보딩 뒤 같은 약속으로 돌아온다', (
      tester,
    ) async {
      final app = await pumpTestApp(
        tester,
        start: AppRoute.appointmentJoin,
        overrides: [
          appointmentRepositoryProvider.overrideWithValue(
            FakeAppointmentRepository.sample(hasScale: false),
          ),
        ],
      );
      await tester.enterText(find.byType(TextField), 'MV4KZ8');
      await tester.pump();
      await tapText(tester, '확인');
      await tapText(tester, '참여하고 레벨 입력');
      await tapText(tester, '평가하러 가기');
      expect(app.router.state.name, AppRoute.onboardingIntro.name);
      expect(app.container.read(pendingInviteCodeProvider), 'MV4KZ8');

      app.router.goNamed(AppRoute.onboardingDone.name);
      await tester.pumpAndSettle();
      await tapText(tester, '초대받은 약속 보기');
      expect(app.router.state.uri.queryParameters['code'], 'MV4KZ8');
      expect(find.text('지훈이랑 영화'), findsOneWidget);
      expect(app.container.read(pendingInviteCodeProvider), isNull);
    });

    testWidgets('초대 코드로 들어온 사람은 [초대받은 약속 보기] → 04-B에 코드가 채워짐', (tester) async {
      final app = await pumpTestApp(tester, start: AppRoute.onboardingDone);
      app.container.read(pendingInviteCodeProvider.notifier).remember('MV4KZ8');
      await tester.pumpAndSettle();

      expect(find.text('첫 약속 만들기'), findsNothing);
      await tapText(tester, '초대받은 약속 보기');

      expect(app.router.state.name, AppRoute.appointmentJoin.name);
      expect(app.router.state.uri.queryParameters['code'], 'MV4KZ8');
      // 한 번 쓰면 지워서 다음 02-9는 원래 버튼이에요
      expect(app.container.read(pendingInviteCodeProvider), isNull);
    });

    testWidgets('[첫 약속 만들기] → 04, [홈으로] → 03', (tester) async {
      final app = await pumpTestApp(tester, start: AppRoute.onboardingDone);

      await tapText(tester, '첫 약속 만들기');
      expect(app.router.state.name, AppRoute.appointmentCreate.name);

      app.router.goNamed(AppRoute.onboardingDone.name);
      await tester.pumpAndSettle();
      await tapText(tester, '홈으로');
      expect(app.router.state.name, AppRoute.home.name);
    });
  });
}
