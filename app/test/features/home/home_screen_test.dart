import 'package:flutter_test/flutter_test.dart';
import 'package:kkulevel/core/router/app_route.dart';
import 'package:kkulevel/shared/appointment/appointment_repository.dart';

import '../appointment/appointment_test_app.dart';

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
}
