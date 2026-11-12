import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:kkulevel/app.dart';
import 'package:kkulevel/core/router/app_router.dart';
import 'package:kkulevel/shared/widgets/widgets.dart';

void main() {
  late GoRouter router;

  Future<void> pumpApp(WidgetTester tester) async {
    router = createRouter();
    await tester.pumpWidget(
      ProviderScope(
        overrides: [routerProvider.overrideWithValue(router)],
        child: const KkuLevelApp(),
      ),
    );
    await tester.pumpAndSettle();
  }

  testWidgets('앱을 켜면 01-A 로그인', (tester) async {
    await pumpApp(tester);
    expect(find.text('01-A'), findsOneWidget);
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
      // placeholder 화면은 큰 글씨로 화면 번호를 보여 줘요. 개발 화면은 제목만 확인.
      if (r.id.startsWith('DEV')) {
        expect(find.text(r.title), findsWidgets, reason: r.id);
      } else {
        expect(find.text(r.id), findsOneWidget, reason: r.id);
      }
    }
  });

  testWidgets('placeholder 버튼으로 흐름 이동: 01-A → 03 → 04 → 04-C → 10', (
    tester,
  ) async {
    await pumpApp(tester);

    Future<void> tapLink(String target) async {
      final button = find.textContaining(RegExp('→  $target\$')).first;
      await tester.ensureVisible(button);
      await tester.tap(button);
      await tester.pumpAndSettle();
      expect(find.text(target), findsOneWidget);
    }

    await tapLink('03');
    await tapLink('04');
    await tapLink('04-C');
    await tapLink('10');
    expect(router.state.uri.path, '/home/appointments/1');
  });
}
