import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:kkulevel/app.dart';
import 'package:kkulevel/core/api/api_providers.dart';
import 'package:kkulevel/core/push/push_service.dart';
import 'package:kkulevel/core/router/app_router.dart';
import 'package:kkulevel/shared/appointment/appointment_repository.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../../core/push/fake_push_messaging.dart';

void main() {
  late FakePushMessaging messaging;
  late GoRouter router;
  late ProviderContainer container;

  setUp(() => SharedPreferences.setMockInitialValues({}));

  Future<void> pumpAt(WidgetTester tester, String location) async {
    messaging = FakePushMessaging();
    router = createRouter(initialLocation: location);
    container = ProviderContainer(
      overrides: [
        routerProvider.overrideWithValue(router),
        pushMessagingProvider.overrideWithValue(messaging),
        // 로그인 전이라 토큰 등록 요청은 보내지 않아요 (화면 동작만 확인)
        tokenStorageProvider.overrideWithValue(InMemoryTokenStorage()),
        // 끝나면 10 약속 상세로 가요. 약속을 불러오지 않고 바로 끝나게 해요
        appointmentRepositoryProvider.overrideWithValue(
          FakeAppointmentRepository(),
        ),
      ],
    );
    addTearDown(container.dispose);
    await tester.pumpWidget(
      UncontrolledProviderScope(
        container: container,
        child: const KkuLevelApp(),
      ),
    );
    await tester.pumpAndSettle();
  }

  testWidgets('이유를 먼저 보여 주고 버튼 두 개를 둔다', (tester) async {
    await pumpAt(tester, '/home/notification-permission');

    expect(find.text('약속 알림을 받아 볼까요?'), findsOneWidget);
    expect(find.text('알림 켜기'), findsOneWidget);
    expect(find.text('나중에'), findsOneWidget);
    // 화면이 뜨는 것만으로 OS 팝업을 띄우지 않아요
    expect(messaging.requestCount, 0);
  });

  testWidgets('[알림 켜기]는 OS 팝업을 띄우고 약속 상세로 간다', (tester) async {
    await pumpAt(tester, '/home/notification-permission?appointment_id=7');

    await tester.tap(find.text('알림 켜기'));
    await tester.pumpAndSettle();

    expect(messaging.requestCount, 1);
    expect(router.state.uri.path, '/home/appointments/7');
  });

  testWidgets('[나중에]는 OS 팝업 없이 7일 미루고 약속 상세로 간다', (tester) async {
    await pumpAt(tester, '/home/notification-permission?appointment_id=7');

    await tester.tap(find.text('나중에'));
    await tester.pumpAndSettle();

    expect(messaging.requestCount, 0);
    expect(router.state.uri.path, '/home/appointments/7');
    expect(
      await tester.runAsync(
        () => container.read(notificationPromptProvider).shouldAsk(),
      ),
      isFalse,
    );
  });
}
