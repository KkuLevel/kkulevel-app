import 'dart:convert';
import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:kkulevel/app.dart';
import 'package:kkulevel/core/api/api_providers.dart';
import 'package:kkulevel/core/push/push_routes.dart';
import 'package:kkulevel/core/push/push_service.dart';
import 'package:kkulevel/core/router/app_router.dart';
import 'package:kkulevel/shared/appointment/appointment_repository.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'fake_push_messaging.dart';

/// 서버 대신 요청을 기록하고 204를 돌려줘요. [fail]이면 500이에요.
class _RecordingAdapter implements HttpClientAdapter {
  final requests = <RequestOptions>[];
  bool fail = false;

  @override
  Future<ResponseBody> fetch(
    RequestOptions options,
    Stream<Uint8List>? requestStream,
    Future<void>? cancelFuture,
  ) async {
    requests.add(options);
    return fail
        ? ResponseBody.fromString(
            jsonEncode({
              'error': {'code': 'INTERNAL_ERROR', 'message': 'x'},
            }),
            500,
            headers: {
              Headers.contentTypeHeader: [Headers.jsonContentType],
            },
          )
        : ResponseBody.fromString('', 204);
  }

  @override
  void close({bool force = false}) {}
}

void main() {
  late FakePushMessaging messaging;
  late InMemoryTokenStorage authTokens;
  late _RecordingAdapter adapter;
  late ProviderContainer container;

  setUp(() {
    SharedPreferences.setMockInitialValues({});
    messaging = FakePushMessaging(current: PushPermission.granted);
    authTokens = InMemoryTokenStorage('access-token');
    adapter = _RecordingAdapter();
    final dio = createDio(
      baseUrl: 'http://test.local',
      tokenStorage: authTokens,
      onUnauthorized: () {},
    )..httpClientAdapter = adapter;
    container = ProviderContainer(
      overrides: [
        pushMessagingProvider.overrideWithValue(messaging),
        tokenStorageProvider.overrideWithValue(authTokens),
        apiClientProvider.overrideWithValue(ApiClient(dio)),
        // 03 홈이 약속 목록을 불러와요. 이 테스트가 기록하는 요청에 섞이지 않게 가짜로 바꿔요
        appointmentRepositoryProvider.overrideWithValue(
          FakeAppointmentRepository(),
        ),
        routerProvider.overrideWithValue(
          createRouter(initialLocation: '/home'),
        ),
      ],
    );
    addTearDown(container.dispose);
  });

  PushService service() => container.read(pushServiceProvider);

  /// `POST /devices {token: ...}`처럼 한 줄로 바꿔 비교해요 (record 안의 Map은 값으로 비교되지 않아요)
  List<String> calls() => [
    for (final r in adapter.requests)
      '${r.method} ${r.path} ${jsonEncode(r.data)}',
  ];

  group('토큰 등록', () {
    test('권한이 있고 로그인했으면 POST /devices로 토큰과 플랫폼을 보낸다', () async {
      await service().syncToken();

      expect(calls(), [
        'POST /devices {"token":"fcm-token-1","platform":"android"}',
      ]);
    });

    for (final failure in ['permission', 'token']) {
      test('$failure 조회가 실패해도 로그인 호출에 예외를 전달하지 않는다', () async {
        if (failure == 'permission') {
          messaging.permissionError = StateError('permission unavailable');
        } else {
          messaging.tokenError = StateError('token unavailable');
        }
        await service().syncToken();
        expect(await authTokens.readToken(), 'access-token');
        expect(calls(), isEmpty);
      });
    }

    test('로그인 전이거나 권한이 없으면 보내지 않는다', () async {
      await authTokens.deleteToken();
      await service().syncToken();

      await authTokens.writeToken('access-token');
      messaging.current = PushPermission.denied;
      await service().syncToken();

      expect(calls(), isEmpty);
    });

    test('서버가 실패해도 예외를 던지지 않는다', () async {
      adapter.fail = true;

      await expectLater(service().syncToken(), completes);
    });

    test('토큰이 바뀌면 새 토큰을 다시 등록한다', () async {
      await service().start();
      messaging.tokenRefresh.add('fcm-token-2');
      await pumpEventQueue();

      expect(
        calls().last,
        'POST /devices {"token":"fcm-token-2","platform":"android"}',
      );
    });
  });

  group('04-C 알림 켜기', () {
    setUp(() => messaging.current = PushPermission.notDetermined);

    test('허용하면 토큰을 등록하고 다시 묻지 않는다', () async {
      expect(await service().enable(), isTrue);

      expect(messaging.requestCount, 1);
      expect(calls().single, startsWith('POST /devices'));
      expect(
        await container.read(notificationPromptProvider).shouldAsk(),
        isFalse,
      );
    });

    test('거절하면 등록하지 않고, 거절한 사람에게 다시 묻지 않는다', () async {
      messaging.afterRequest = PushPermission.denied;

      expect(await service().enable(), isFalse);

      expect(calls(), isEmpty);
      expect(
        await container.read(notificationPromptProvider).shouldAsk(),
        isFalse,
      );
    });
  });

  test('로그아웃 전에 DELETE /devices로 이 기기의 토큰을 해제한다', () async {
    await service().unregister();

    expect(calls(), ['DELETE /devices {"token":"fcm-token-1"}']);
  });

  testWidgets('푸시를 탭하면 data.screen의 화면으로 이동한다', (tester) async {
    final router = container.read(routerProvider);
    // KkuLevelApp이 첫 화면을 그린 뒤 PushService.start()를 불러요
    await tester.pumpWidget(
      UncontrolledProviderScope(
        container: container,
        child: const KkuLevelApp(),
      ),
    );
    await tester.pumpAndSettle();

    messaging.opened.add(
      const PushNotice(data: {'screen': 'result', 'appointment_id': '7'}),
    );
    await tester.pumpAndSettle();

    expect(router.state.uri.path, '/home/appointments/7/result');
  });

  testWidgets('앱이 켜져 있을 때 온 푸시는 SnackBar로 보여 준다', (tester) async {
    await tester.pumpWidget(
      UncontrolledProviderScope(
        container: container,
        child: const KkuLevelApp(),
      ),
    );
    await tester.pumpAndSettle();

    messaging.foreground.add(
      const PushNotice(
        title: '결과가 나왔어요',
        data: {'screen': 'result', 'appointment_id': '7'},
      ),
    );
    // 스트림 이벤트 전달 → SnackBar 등장 애니메이션
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 500));

    expect(find.text('결과가 나왔어요'), findsOneWidget);
    expect(find.text('보기'), findsOneWidget);
  });

  group('routeForPush', () {
    test('screen과 appointment_id로 화면을 고른다', () {
      final target = routeForPush({
        'screen': 'level_input',
        'appointment_id': '3',
      });
      expect(target?.route, AppRoute.levelInput);
      expect(target?.params, {'appointmentId': '3'});
      expect(
        routeForPush({'screen': 'feedback', 'appointment_id': '3'})?.route,
        AppRoute.feedback,
      );
    });

    test('모르는 화면이거나 약속 id가 없으면 이동하지 않는다', () {
      expect(
        routeForPush({'screen': 'unknown', 'appointment_id': '3'}),
        isNull,
      );
      expect(routeForPush({'screen': 'result'}), isNull);
      expect(routeForPush(const {}), isNull);
    });
  });
}
