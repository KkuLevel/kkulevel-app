import 'package:flutter_test/flutter_test.dart';
import 'package:kkulevel/core/router/app_route.dart';
import 'package:kkulevel/shared/photo/photo_repository.dart';
import 'package:kkulevel/shared/photo/level_photo.dart';
import 'package:kkulevel/shared/appointment/appointment.dart';
import 'package:kkulevel/shared/appointment/appointment_repository.dart';
import 'package:material_ui/material_ui.dart';

import 'appointment_test_app.dart';

/// 사진은 없고, 몇 번 불렀는지만 세요.
class _CountingPhotoRepository extends FakePhotoRepository {
  final calls = <int>[];

  @override
  Future<List<LevelPhoto>> fetchAll({int? level}) async {
    calls.add(level!);
    return [];
  }
}

void main() {
  group('06 결과', () {
    testWidgets('05-B에서 불러 둔 약속이 결과 전 상태여도, 06에 들어오면 다시 불러 결과를 보여 준다', (
      tester,
    ) async {
      // 토요일 성수 브런치를 05-B에서 보는 중 (아직 입력받는 중)
      final app = await pumpAppointmentApp(
        tester,
        '/home/appointments/1/waiting',
      );
      // 그사이 내가 내고 결과가 나와요 (나 3, 참여자 4 → 가짜 스케일로 4)
      await app.repo.submitLevel(1, 3);
      app.repo.setStatus(1, AppointmentStatus.resulted);

      // 결과 푸시를 탭한 것처럼 06으로 가요
      app.router.go('/home/appointments/1/result');
      await tester.pumpAndSettle();

      expect(find.text('아직 결과가 나오지 않았어요'), findsNothing);
      expect(find.text('오늘은 너 기준'), findsOneWidget);
      expect(find.text('참여자 2명 기준으로 계산했어요'), findsOneWidget);
    });

    testWidgets('[내 사진 등록하기]에서 돌아오면 그 레벨 사진을 다시 불러온다', (tester) async {
      final lookup = _CountingPhotoRepository();
      final app = await pumpAppointmentApp(
        tester,
        '/home/appointments/3/result',
        photos: lookup,
      );
      expect(lookup.calls, [4]);

      await tester.tap(find.text('내 사진 등록하기'));
      await tester.pumpAndSettle();
      app.router.pop();
      await tester.pumpAndSettle();

      expect(app.router.state.name, AppRoute.result.name);
      expect(lookup.calls, [4, 4]);
    });

    testWidgets('내 결과 레벨, 그 레벨 구간 문구, 계산 인원만 보여 준다', (tester) async {
      await pumpAppointmentApp(tester, '/home/appointments/3/result');

      // 을지로 저녁: 나 4, 만든 사람 4 → 가짜 스케일로 결과 4
      expect(find.textContaining('을지로 저녁 ·'), findsOneWidget);
      expect(find.text('오늘은 너 기준'), findsOneWidget);
      expect(find.text('4'), findsOneWidget);
      expect(find.text('꾸밈 레벨 (1~5) · 기념일 데이트'), findsOneWidget);
      expect(find.text('Lv 4'), findsOneWidget);
      expect(find.text('참여자 2명 기준으로 계산했어요'), findsOneWidget);
      // 참여자 목록이나 다른 사람 상태는 보여 주지 않아요 (A-9)
      expect(find.textContaining('만든 사람'), findsNothing);
      expect(find.textContaining('완료'), findsNothing);
    });

    testWidgets('그 레벨의 내 사진이 없으면 [내 사진 등록하기]로 그 레벨의 08-C에 간다', (tester) async {
      final app = await pumpAppointmentApp(
        tester,
        '/home/appointments/3/result',
      );

      expect(find.text('내 Lv 4 사진이 아직 없어요'), findsOneWidget);
      await tester.tap(find.text('내 사진 등록하기'));
      await tester.pumpAndSettle();

      expect(app.router.state.name, AppRoute.photoSource.name);
      expect(app.router.state.uri.queryParameters['level'], '4');
    });

    testWidgets('홈 카드로 들어오면 [확인]으로 홈에 돌아간다', (tester) async {
      final app = await pumpAppointmentApp(tester, '/home');

      await tester.tap(find.text('을지로 저녁'));
      await tester.pumpAndSettle();
      expect(app.router.state.name, AppRoute.result.name);

      await tester.tap(find.widgetWithText(FilledButton, '확인'));
      await tester.pumpAndSettle();
      expect(app.router.state.name, AppRoute.home.name);
    });

    testWidgets('레벨을 내지 않았는데 결과가 나왔으면 내 결과 대신 안내를 보여 준다', (tester) async {
      final repo = FakeAppointmentRepository.sample()
        ..addSample(
          id: 9,
          title: '동네 산책',
          startsAt: DateTime.now(),
          inviteCode: 'NOSUB9',
          creator: 2,
          levels: {2: 2, 3: 5, 1: null},
          status: AppointmentStatus.resulted,
        );
      await pumpAppointmentApp(
        tester,
        '/home/appointments/9/result',
        repo: repo,
      );

      expect(find.text('레벨을 입력하지 않아서\n내 결과가 없어요'), findsOneWidget);
      expect(find.text('오늘은 너 기준'), findsNothing);
      expect(find.text('내 사진 등록하기'), findsNothing);
      expect(find.text('참여자 2명 기준으로 계산했어요'), findsOneWidget);
    });

    testWidgets('결과가 아직 없는 약속이면 안내와 [레벨 입력하기]를 보여 준다', (tester) async {
      final app = await pumpAppointmentApp(
        tester,
        '/home/appointments/1/result',
      );

      expect(find.text('아직 결과가 나오지 않았어요'), findsOneWidget);
      await tester.tap(find.widgetWithText(FilledButton, '레벨 입력하기'));
      await tester.pumpAndSettle();

      expect(app.router.state.name, AppRoute.levelInput.name);
    });
  });
}
