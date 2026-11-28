import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:kkulevel/app.dart';
import 'package:kkulevel/core/router/app_route.dart';
import 'package:kkulevel/features/home/widgets/appointment_card.dart';
import 'package:kkulevel/shared/appointment/appointment.dart';
import 'package:kkulevel/shared/appointment/appointment_providers.dart';
import 'package:kkulevel/shared/appointment/appointment_repository.dart';

import 'appointment_test_app.dart';

class _DelayedCloseRepository extends FakeAppointmentRepository {
  final response = Completer<void>();

  @override
  Future<AppointmentDetail> close(int id) async {
    await response.future;
    return super.close(id);
  }
}

void main() {
  for (final alreadyResulted in [false, true]) {
    final outcome = alreadyResulted ? '409로 실패해도' : '성공하면';
    testWidgets('결과 내기 중 홈으로 이동한 뒤 $outcome 목록과 상세를 갱신한다', (tester) async {
      final repo = _DelayedCloseRepository()
        ..addSample(
          id: 1,
          title: '결과 내기 약속',
          startsAt: DateTime.now().add(const Duration(days: 1)),
          inviteCode: 'ABC123',
          creator: 1,
          levels: {1: 3, 2: 4, 3: null},
        );
      final app = await pumpAppointmentApp(
        tester,
        '/home/appointments/1',
        repo: repo,
      );
      final container = ProviderScope.containerOf(
        tester.element(find.byType(KkuLevelApp)),
      );

      await tester.tap(find.text('지금 결과 보기'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('결과 내기'));
      await tester.pumpAndSettle();
      app.router.go('/home');
      await tester.pumpAndSettle();
      expect(
        tester
            .widget<AppointmentCard>(find.byType(AppointmentCard))
            .appointment
            .status,
        AppointmentStatus.collecting,
      );

      // 다른 참여자가 먼저 결과를 내면 close는 409를 돌려줘요.
      if (alreadyResulted) repo.setStatus(1, AppointmentStatus.resulted);
      repo.response.complete();
      await tester.pumpAndSettle();

      expect(tester.takeException(), isNull);
      expect(app.router.state.name, AppRoute.home.name);
      expect(
        tester
            .widget<AppointmentCard>(find.byType(AppointmentCard))
            .appointment
            .status,
        AppointmentStatus.resulted,
      );
      expect(
        (await container.read(appointmentProvider(1).future)).status,
        AppointmentStatus.resulted,
      );
      expect(find.text('레벨을 받는 중인 약속이 아니에요'), findsNothing);
    });
  }
}
