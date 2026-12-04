import 'dart:async';

import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:kkulevel/core/router/app_route.dart';
import 'package:kkulevel/shared/appointment/appointment.dart';
import 'package:kkulevel/shared/appointment/appointment_repository.dart';
import 'package:kkulevel/shared/widgets/widgets.dart';
import 'package:material_ui/material_ui.dart';

import 'appointment_test_app.dart';

/// 공통 스케일 안내창 본문 (`showScaleRequiredDialog`).
const _scaleDialogBody = '내 꾸밈 기준이 필요해요. 기준 착장 몇 개에 점수를 매기면 돼요.';

void main() {
  group('04 약속 생성', () {
    testWidgets('이름과 일시를 채워야 버튼이 켜지고, 만들면 초대 코드가 있는 10으로 간다', (tester) async {
      final app = await pumpAppointmentApp(tester, '/home/appointments/new');
      final submit = find.widgetWithText(FilledButton, '약속 만들기');
      bool enabled() => tester.widget<FilledButton>(submit).onPressed != null;

      await tester.enterText(find.byType(TextField).first, '금요일 저녁');
      await tester.pump();
      expect(enabled(), isFalse);

      await tester.tap(find.text('날짜 선택'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('확인'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('시간 선택'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('확인'));
      await tester.pumpAndSettle();
      expect(find.text('오후 12:00'), findsOneWidget);
      expect(enabled(), isTrue);

      await tester.tap(submit);
      await tester.pumpAndSettle();

      expect(app.router.state.name, AppRoute.appointmentDetail.name);
      expect(find.text('금요일 저녁'), findsOneWidget);
      expect(find.text('초대 코드'), findsOneWidget);
      expect(find.text('나 (만든 사람)'), findsOneWidget);
      expect(find.text('레벨 입력하기'), findsOneWidget);
      final mine = await app.repo.fetchMine();
      expect(mine.map((a) => a.title), contains('금요일 저녁'));
    });

    testWidgets('기준 착장 평가를 하지 않았으면 안내창을 띄우고 02-0 온보딩으로 보낸다', (tester) async {
      final app = await pumpAppointmentApp(
        tester,
        '/home/appointments/new',
        repo: FakeAppointmentRepository.sample(hasScale: false),
      );
      await tester.enterText(find.byType(TextField).first, '금요일 저녁');
      await tester.tap(find.text('날짜 선택'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('확인'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('시간 선택'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('확인'));
      await tester.pumpAndSettle();

      await tester.tap(find.widgetWithText(FilledButton, '약속 만들기'));
      await tester.pumpAndSettle();
      // 07-B와 같은 공통 안내창이에요 (shared/widgets/scale_required_dialog.dart)
      expect(find.text('기준 착장 평가가 필요해요'), findsOneWidget);
      expect(find.text(_scaleDialogBody), findsOneWidget);
      await tester.tap(find.text('평가하러 가기'));
      await tester.pumpAndSettle();

      expect(app.router.state.name, AppRoute.onboardingIntro.name);
      final mine = await app.repo.fetchMine();
      expect(mine.map((a) => a.title), isNot(contains('금요일 저녁')));
    });

    testWidgets('첫 약속이면 04-C 알림 권한을 먼저 거친다', (tester) async {
      final app = await pumpAppointmentApp(
        tester,
        '/home/appointments/new',
        askNotification: true,
      );
      await tester.enterText(find.byType(TextField).first, '금요일 저녁');
      await tester.tap(find.text('날짜 선택'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('확인'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('시간 선택'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('확인'));
      await tester.pumpAndSettle();

      await tester.tap(find.widgetWithText(FilledButton, '약속 만들기'));
      await tester.pumpAndSettle();

      expect(app.router.state.name, AppRoute.notificationPermission.name);
    });
  });

  group('04-B 초대 수락', () {
    testWidgets('코드를 넣으면 미리보기를 보여 주고, 참여하면 05 레벨 입력으로 간다', (tester) async {
      final app = await pumpAppointmentApp(tester, '/home/appointments/join');

      await tester.enterText(find.byType(TextField), 'mv4kz8');
      await tester.pump();
      expect(find.text('MV4KZ8'), findsOneWidget);
      await tester.tap(find.widgetWithText(FilledButton, '확인'));
      await tester.pumpAndSettle();

      expect(find.text('약속에 초대받았어요'), findsOneWidget);
      expect(find.text('지훈이랑 영화'), findsOneWidget);
      expect(find.text('용산 CGV'), findsOneWidget);
      expect(find.text('1명'), findsOneWidget);

      await tester.tap(find.text('참여하고 레벨 입력'));
      await tester.pumpAndSettle();

      expect(app.router.state.name, AppRoute.levelInput.name);
      expect(app.router.state.uri.path, '/home/appointments/4/level');
      expect(find.text('참여자 입력 현황'), findsOneWidget);
    });

    testWidgets('기준 착장 평가를 하지 않았으면 참여하지 못하고, [나중에]면 그대로 머문다', (tester) async {
      final app = await pumpAppointmentApp(
        tester,
        '/home/appointments/join?code=MV4KZ8',
        repo: FakeAppointmentRepository.sample(hasScale: false),
      );
      expect(find.text('지훈이랑 영화'), findsOneWidget);

      await tester.tap(find.text('참여하고 레벨 입력'));
      await tester.pumpAndSettle();
      expect(find.text('기준 착장 평가가 필요해요'), findsOneWidget);
      expect(find.text(_scaleDialogBody), findsOneWidget);
      await tester.tap(find.text('나중에'));
      await tester.pumpAndSettle();

      expect(app.router.state.name, AppRoute.appointmentJoin.name);
      expect((await app.repo.fetchInvite('MV4KZ8')).myStatus, isNull);
    });

    testWidgets('없는 코드는 입력칸 아래에 알려 준다', (tester) async {
      await pumpAppointmentApp(tester, '/home/appointments/join');

      await tester.enterText(find.byType(TextField), 'ZZZZZZ');
      await tester.pump();
      await tester.tap(find.widgetWithText(FilledButton, '확인'));
      await tester.pumpAndSettle();

      expect(find.text('없는 초대 코드예요'), findsOneWidget);
      expect(find.text('약속에 초대받았어요'), findsNothing);
    });

    testWidgets('링크로 받은 코드는 바로 미리보고, 거절하면 홈으로 간다', (tester) async {
      final app = await pumpAppointmentApp(
        tester,
        '/home/appointments/join?code=MV4KZ8',
      );
      expect(find.text('지훈이랑 영화'), findsOneWidget);

      await tester.tap(find.text('거절'));
      await tester.pumpAndSettle();

      expect(app.router.state.name, AppRoute.home.name);
      final preview = await app.repo.fetchInvite('MV4KZ8');
      expect(preview.myStatus, ParticipantStatus.declined);
    });

    testWidgets('이미 참여 중인 약속 코드면 [약속 보기]만 보여 준다', (tester) async {
      await pumpAppointmentApp(tester, '/home/appointments/join?code=K7Q2MX');

      expect(find.text('이미 참여 중인 약속이에요'), findsOneWidget);
      expect(find.text('약속 보기'), findsOneWidget);
      expect(find.text('거절'), findsNothing);
    });
  });

  group('05 레벨 입력 · 05-B 대기', () {
    testWidgets('레벨을 골라야 제출할 수 있고, 내면 05-B에 내 레벨과 입력 현황이 보인다', (tester) async {
      final app = await pumpAppointmentApp(
        tester,
        '/home/appointments/1/level',
      );
      final submit = find.widgetWithText(FilledButton, '이 레벨로 제출');
      expect(tester.widget<FilledButton>(submit).onPressed, isNull);
      expect(find.text('나 입력 중'), findsOneWidget);
      expect(find.text('참여자 1 완료'), findsOneWidget);

      // 슬라이더 오른쪽 끝을 누르면 5
      final slider = tester.getRect(find.byType(LevelSlider));
      await tester.tapAt(Offset(slider.right - 4, slider.top + 20));
      await tester.pump();
      expect(find.text('· 꾸꾸꾸꾸꾸'), findsOneWidget);
      expect(find.text('Lv 5'), findsOneWidget);

      await tester.tap(submit);
      await tester.pumpAndSettle();

      expect(app.router.state.name, AppRoute.levelWaiting.name);
      expect(find.text('제출했어요'), findsOneWidget);
      expect(find.text('내가 고른 레벨 5'), findsOneWidget);
      expect(find.text('2/3 완료'), findsOneWidget);
      expect(find.text('나 완료'), findsOneWidget);
      expect((await app.repo.fetch(1)).myLevel, 5);
    });

    testWidgets('05-B [레벨 수정하기]는 내 레벨이 골라진 05로 간다', (tester) async {
      final app = await pumpAppointmentApp(
        tester,
        '/home/appointments/2/waiting',
      );
      expect(find.text('내가 고른 레벨 3'), findsOneWidget);

      await tester.tap(find.text('레벨 수정하기'));
      await tester.pumpAndSettle();

      expect(app.router.state.name, AppRoute.levelInput.name);
      expect(find.text('· 친구랑 저녁 약속'), findsOneWidget);
      expect(find.widgetWithText(FilledButton, '이 레벨로 수정'), findsOneWidget);
    });

    testWidgets('결과가 나온 약속은 레벨을 고칠 수 없고 [결과 보기]만 있다', (tester) async {
      await pumpAppointmentApp(tester, '/home/appointments/3/level');

      expect(find.text('결과가 나온 약속이에요'), findsOneWidget);
      expect(find.text('결과 보기'), findsOneWidget);
      expect(find.textContaining('이 레벨로'), findsNothing);
      expect(
        tester.widget<LevelSlider>(find.byType(LevelSlider)).onChanged,
        isNull,
      );
    });

    testWidgets('다른 참여자 이름 옆에는 레벨 없이 완료·대기만 보인다', (tester) async {
      await pumpAppointmentApp(tester, '/home/appointments/2/waiting');

      // 동아리 회식: 만든 사람 3, 나 3, 참여자 1 대기, 참여자 2 2를 냈어요
      expect(find.text('만든 사람 완료'), findsOneWidget);
      expect(find.text('참여자 1 대기'), findsOneWidget);
      expect(find.text('참여자 2 완료'), findsOneWidget);
      expect(find.textContaining('Lv 2'), findsNothing);
    });
  });

  group('10 약속 상세', () {
    testWidgets('만든 사람은 [수정]·[약속 취소]가 보이고, 취소하면 홈 목록에서 빠진다', (tester) async {
      final app = await pumpAppointmentApp(tester, '/home/appointments/1');

      expect(find.text('수정'), findsOneWidget);
      expect(find.text('K7Q2MX'), findsOneWidget);
      expect(find.text('참여자 3'), findsOneWidget);
      expect(find.text('1/3 입력 완료'), findsOneWidget);
      // 1명만 내서 결과를 낼 수 없어요
      expect(find.text('지금 결과 보기'), findsNothing);

      await tester.tap(find.text('약속 취소'));
      await tester.pumpAndSettle();
      expect(find.text('약속을 취소할까요?'), findsOneWidget);
      await tester.tap(find.widgetWithText(TextButton, '약속 취소').last);
      await tester.pumpAndSettle();

      expect(app.router.state.name, AppRoute.home.name);
      expect(find.text('토요일 성수 브런치'), findsNothing);
    });

    testWidgets('만든 사람이 아니면 [수정]·[약속 취소]가 없고, 내 줄에만 내 레벨이 붙는다', (tester) async {
      await pumpAppointmentApp(tester, '/home/appointments/2');

      expect(find.text('수정'), findsNothing);
      expect(find.text('약속 취소'), findsNothing);
      expect(find.text('완료 · Lv 3'), findsOneWidget);
      expect(find.text('완료'), findsNWidgets(2));
      expect(find.text('대기'), findsOneWidget);
      expect(find.text('내 레벨 다시 입력'), findsOneWidget);
      expect(find.text('지금 결과 보기'), findsNothing);
    });

    testWidgets('만든 사람은 2명 이상 냈으면 [지금 결과 보기]로 결과를 내고 06으로 간다', (tester) async {
      // 토요일 성수 브런치: 나 3, 참여자 4를 냈고 1명은 아직이에요
      final repo = FakeAppointmentRepository.sample();
      await repo.submitLevel(1, 3);
      final app = await pumpAppointmentApp(
        tester,
        '/home/appointments/1',
        repo: repo,
      );
      expect(find.text('2/3 입력 완료'), findsOneWidget);

      // [그만두기]면 그대로예요
      await tester.tap(find.text('지금 결과 보기'));
      await tester.pumpAndSettle();
      expect(
        find.text('아직 입력하지 않은 1명은 결과 레벨 없이 끝나요. 이후에는 레벨을 고칠 수 없어요.'),
        findsOneWidget,
      );
      await tester.tap(find.text('그만두기'));
      await tester.pumpAndSettle();
      expect(app.router.state.name, AppRoute.appointmentDetail.name);

      await tester.tap(find.text('지금 결과 보기'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('결과 내기'));
      await tester.pumpAndSettle();

      expect(app.router.state.name, AppRoute.result.name);
      expect(find.text('오늘은 너 기준'), findsOneWidget);
      expect((await repo.fetch(1)).status, AppointmentStatus.resulted);
    });

    testWidgets('10을 연 뒤 자동으로 결과가 나왔으면 결과 내기는 실패를 알리고 10을 다시 불러온다', (
      tester,
    ) async {
      final repo = FakeAppointmentRepository.sample();
      await repo.submitLevel(1, 3);
      final app = await pumpAppointmentApp(
        tester,
        '/home/appointments/1',
        repo: repo,
      );
      // 10을 보는 사이 마지막 참여자가 내서 서버가 결과를 냈어요 (#80)
      repo.setStatus(1, AppointmentStatus.resulted);

      await tester.tap(find.text('지금 결과 보기'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('결과 내기'));
      await tester.pumpAndSettle();

      expect(find.text('레벨을 받는 중인 약속이 아니에요'), findsOneWidget);
      expect(app.router.state.name, AppRoute.appointmentDetail.name);
      expect(find.text('지금 결과 보기'), findsNothing);
      expect(find.text('결과 보기'), findsOneWidget);
    });

    testWidgets('[수정]으로 이름을 바꾸면 상세에 바로 보인다', (tester) async {
      await pumpAppointmentApp(tester, '/home/appointments/1');

      await tester.tap(find.text('수정'));
      await tester.pumpAndSettle();
      await tester.enterText(find.byType(TextField).first, '일요일 브런치');
      await tester.tap(find.widgetWithText(FilledButton, '저장'));
      await tester.pumpAndSettle();

      expect(find.text('일요일 브런치'), findsOneWidget);
      expect(find.text('토요일 성수 브런치'), findsNothing);
    });

    testWidgets('[공유]를 누르면 약속 이름·일시·장소·초대 코드와 입장 방법을 보낸다', (tester) async {
      final sharer = FakeInviteSharer();
      final app = await pumpAppointmentApp(
        tester,
        '/home/appointments/1',
        inviteSharer: sharer,
      );
      final startsAt = (await app.repo.fetch(1)).startsAt;
      final share = find.widgetWithText(OutlinedButton, '공유');

      await tester.tap(share);
      await tester.pumpAndSettle();

      expect(sharer.texts, [
        "[꾸레벨] '토요일 성수 브런치' 약속에 초대해요\n"
            '일시: ${formatAppointmentDateTime(startsAt)}\n'
            '장소: 성수역 3번 출구\n'
            '초대 코드: K7Q2MX\n'
            '꾸레벨 앱 홈 > + > 초대 코드로 입장에서 코드를 넣어 주세요',
      ]);
      // iPad에서 공유 창을 띄울 위치로 누른 버튼 영역을 넘겨요
      expect(sharer.origins.single, tester.getRect(share));
    });

    testWidgets('장소가 없는 약속은 장소 줄 없이 보낸다', (tester) async {
      final repo = FakeAppointmentRepository.sample();
      final created = await repo.create(
        title: '번개',
        startsAt: DateTime(2026, 12, 1, 19),
      );
      final sharer = FakeInviteSharer();
      await pumpAppointmentApp(
        tester,
        '/home/appointments/${created.id}',
        repo: repo,
        inviteSharer: sharer,
      );

      await tester.tap(find.widgetWithText(OutlinedButton, '공유'));
      await tester.pumpAndSettle();

      expect(sharer.texts.single, isNot(contains('장소')));
      expect(sharer.texts.single, contains('초대 코드: ${created.inviteCode}'));
    });

    testWidgets('공유 시트가 떠 있는 동안에는 [공유]를 다시 누를 수 없다', (tester) async {
      final pending = Completer<void>();
      final sharer = FakeInviteSharer(pending: pending);
      await pumpAppointmentApp(
        tester,
        '/home/appointments/1',
        inviteSharer: sharer,
      );
      final share = find.widgetWithText(OutlinedButton, '공유');

      await tester.tap(share);
      await tester.pump();
      expect(tester.widget<OutlinedButton>(share).onPressed, isNull);
      await tester.tap(share, warnIfMissed: false);
      await tester.pump();
      expect(sharer.texts, hasLength(1));

      pending.complete();
      await tester.pumpAndSettle();
      expect(tester.widget<OutlinedButton>(share).onPressed, isNotNull);
    });

    testWidgets('공유 시트를 열지 못하면 코드를 복사해서 보내라고 알린다', (tester) async {
      final sharer = FakeInviteSharer(
        error: PlatformException(code: 'share_failed'),
      );
      await pumpAppointmentApp(
        tester,
        '/home/appointments/1',
        inviteSharer: sharer,
      );
      final share = find.widgetWithText(OutlinedButton, '공유');

      await tester.tap(share);
      await tester.pumpAndSettle();

      expect(find.text('공유하지 못했어요. 코드를 복사해서 보내 주세요'), findsOneWidget);
      expect(tester.widget<OutlinedButton>(share).onPressed, isNotNull);
    });

    testWidgets('입력받는 중이 아닌 약속에는 초대 코드와 [공유]가 없다', (tester) async {
      await pumpAppointmentApp(tester, '/home/appointments/3');

      expect(find.text('초대 코드'), findsNothing);
      expect(find.widgetWithText(OutlinedButton, '공유'), findsNothing);
    });
  });
}
