import 'dart:async';
import 'dart:convert';
import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:flutter_cache_manager/flutter_cache_manager.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:kkulevel/core/api/api_providers.dart';
import 'package:kkulevel/core/push/push_service.dart';
import 'package:kkulevel/core/router/app_router.dart';
import 'package:kkulevel/features/auth/data/auth_repository.dart';
import 'package:kkulevel/features/auth/providers/session_provider.dart';
import 'package:kkulevel/features/appointment/providers/appointment_result_provider.dart';
import 'package:kkulevel/features/mypage/providers/my_photos_provider.dart';
import 'package:kkulevel/features/onboarding/data/onboarding_models.dart';
import 'package:kkulevel/features/onboarding/providers/onboarding_providers.dart';
import 'package:kkulevel/shared/appointment/appointment_providers.dart';
import 'package:kkulevel/shared/feedback/pending_feedback_provider.dart';
import 'package:kkulevel/shared/photo/level_photo_provider.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/push/fake_push_messaging.dart';
import '../test_app.dart';

class _ImageCache extends Fake implements BaseCacheManager {
  int clears = 0;

  @override
  Future<void> emptyCache() async => clears++;
}

/// HTTP와 FCM만 대체하고 실제 repository·세션·화면을 함께 검증해요.
class _AccountServer implements HttpClientAdapter {
  final requests = <RequestOptions>[];
  int logoutStatus = 204;
  int unregisterStatus = 204;
  String? nickname;
  Completer<void>? logoutGate;
  Completer<void>? nicknameGate;
  final nicknameStarted = Completer<void>();
  final logoutStarted = Completer<void>();

  ResponseBody json(Object body, [int status = 200]) => ResponseBody.fromString(
    jsonEncode(body),
    status,
    headers: {
      Headers.contentTypeHeader: [Headers.jsonContentType],
    },
  );

  @override
  Future<ResponseBody> fetch(
    RequestOptions options,
    Stream<Uint8List>? requestStream,
    Future<void>? cancelFuture,
  ) async {
    requests.add(options);
    final second = options.headers['Authorization'] == 'Bearer session-2';
    final id = second ? 2 : 1;
    final level = second ? 4 : 2;
    if (options.path == '/auth/login') {
      final id = (options.data as Map)['email'] == 'second@example.com' ? 2 : 1;
      return json({
        'access_token': 'session-$id',
        'user': {
          'id': id,
          'nickname': nickname ?? (id == 1 ? '의권' : '두번째'),
          'onboarded': true,
        },
      });
    }
    if (options.path == '/appointments/invites/NEW123') {
      if (options.headers['Authorization'] == null) {
        return json({
          'error': {'code': 'UNAUTHORIZED', 'message': 'login required'},
        }, 401);
      }
      return json({
        'id': 7,
        'title': '가입 초대 약속',
        'starts_at': '2026-12-05T12:00:00+09:00',
        'status': 'collecting',
        'participant_count': 1,
      });
    }
    if (options.path == '/users/me' && options.method == 'PATCH') {
      if (!nicknameStarted.isCompleted) nicknameStarted.complete();
      await nicknameGate?.future;
      return json({'id': id, 'nickname': '이전닉네임', 'onboarded': true});
    }
    if (options.path == '/auth/signup') {
      return json({
        'access_token': 'session-2',
        'user': {
          'id': 2,
          'nickname': (options.data as Map)['nickname'],
          'onboarded': false,
          'is_new': true,
        },
      });
    }
    if (options.path == '/auth/logout') {
      if (!logoutStarted.isCompleted) logoutStarted.complete();
      await logoutGate?.future;
      return ResponseBody.fromString('', logoutStatus);
    }
    if (options.path == '/devices') {
      return ResponseBody.fromString(
        '',
        options.method == 'DELETE' ? unregisterStatus : 204,
      );
    }
    if (options.path == '/photos') {
      return json({
        'items': [
          {
            'id': id,
            'level': level,
            'slot': 1,
            'image_url': 'file:///nowhere/account-$id.jpg',
            'thumb_url': 'file:///nowhere/account-$id-thumb.jpg',
          },
        ],
      });
    }
    if (options.path == '/feedback/pending') {
      return json({
        'items': [
          {
            'appointment_id': id,
            'title': '계정 $id 피드백',
            'starts_at': '2026-11-20T12:00:00+09:00',
            'my_level': level,
          },
        ],
      });
    }
    final appointment = {
      'id': 7,
      'title': '계정 $id 약속',
      'starts_at': '2026-12-05T12:00:00+09:00',
      'status': 'resulted',
      'invite_code': 'ABCD12',
    };
    if (options.path == '/appointments') {
      return json({
        'items': [appointment],
      });
    }
    if (options.path == '/appointments/7') return json(appointment);
    if (options.path == '/appointments/7/result') {
      return json({'result_level': level, 'participant_count': 2});
    }
    throw StateError('Unexpected request: ${options.method} ${options.path}');
  }

  @override
  void close({bool force = false}) {}
}

void main() {
  late _AccountServer server;
  late InMemoryTokenStorage tokens;
  late _ImageCache cache;
  late ProviderContainer container;
  late GoRouter router;

  Future<void> start(WidgetTester tester, {String? nickname}) async {
    server = _AccountServer()..nickname = nickname;
    tokens = InMemoryTokenStorage();
    cache = _ImageCache();
    final messaging = FakePushMessaging(current: PushPermission.granted);
    addTearDown(() async {
      await messaging.tokenRefresh.close();
      await messaging.foreground.close();
      await messaging.opened.close();
    });
    final dio = createDio(
      baseUrl: 'http://test.local',
      tokenStorage: tokens,
      onUnauthorized: () {},
    )..httpClientAdapter = server;
    final api = ApiClient(dio);
    final app = await pumpTestApp(
      tester,
      start: AppRoute.login,
      tokenStorage: tokens,
      overrides: [
        apiClientProvider.overrideWithValue(api),
        authRepositoryProvider.overrideWithValue(ApiAuthRepository(api)),
        authImageCacheManagerProvider.overrideWithValue(cache),
        pushMessagingProvider.overrideWithValue(messaging),
      ],
    );
    container = app.container;
    router = app.router;
    tester.view.physicalSize = const Size(1200, 4800);
    await tester.runAsync(() async {
      await container
          .read(sessionProvider.notifier)
          .loginWithEmail(email: 'first@example.com', password: 'password');
      await container.read(myPhotosProvider.future);
    });
    router.goNamed(AppRoute.mypage.name);
    await tester.pumpAndSettle();
    server.requests.clear();
  }

  testWidgets('로그아웃하면 이전 계정의 보관된 초대 코드를 지운다', (tester) async {
    await start(tester);
    container.read(pendingInviteCodeProvider.notifier).remember('OLD123');
    expect(container.read(pendingInviteCodeProvider), 'OLD123');

    await tapText(tester, '로그아웃');

    expect(container.read(pendingInviteCodeProvider), isNull);
  });

  testWidgets('로그인 전에 받은 초대 코드는 API 가입 뒤에도 유지하고 새 계정으로 기기를 등록한다', (
    tester,
  ) async {
    await start(tester);
    await tapText(tester, '로그아웃');
    router.goNamed(
      AppRoute.appointmentJoin.name,
      queryParameters: {'code': 'NEW123'},
    );
    await tester.pumpAndSettle();
    expect(router.state.name, AppRoute.login.name);
    expect(container.read(pendingInviteCodeProvider), 'NEW123');
    server.requests.clear();

    await tester.runAsync(
      () => container
          .read(sessionProvider.notifier)
          .signup(
            email: 'new@example.com',
            password: 'abcd1234',
            nickname: '가입계정',
          ),
    );
    router.goNamed(AppRoute.onboardingDone.name);
    await tester.pumpAndSettle();
    await tapText(tester, '초대받은 약속 보기');
    expect(router.state.uri.queryParameters['code'], 'NEW123');
    expect(find.text('가입 초대 약속'), findsOneWidget);
    expect(container.read(pendingInviteCodeProvider), isNull);
    router.goNamed(AppRoute.mypage.name);
    await tester.pumpAndSettle();

    expect(find.text('가입계정'), findsOneWidget);
    expect(await tokens.readToken(), 'session-2');
    final signup = server.requests.firstWhere((r) => r.path == '/auth/signup');
    expect(signup.headers['Authorization'], isNull);
    expect(signup.data, {
      'email': 'new@example.com',
      'password': 'abcd1234',
      'nickname': '가입계정',
      'terms_agreed': true,
    });
    final registration = server.requests.firstWhere(
      (r) => r.path == '/devices',
    );
    expect(registration.method, 'POST');
    expect(registration.headers['Authorization'], 'Bearer session-2');
    await tapText(tester, '로그아웃');
    expect(await tokens.readToken(), isNull);
    expect(container.read(pendingInviteCodeProvider), isNull);
  });

  testWidgets('로그인 전 초대 링크는 기존 계정으로 로그인해도 그 약속 미리보기로 돌아간다', (tester) async {
    await start(tester);
    await tapText(tester, '로그아웃');
    router.goNamed(
      AppRoute.appointmentJoin.name,
      queryParameters: {'code': 'NEW123'},
    );
    await tester.pumpAndSettle();
    expect(router.state.name, AppRoute.login.name);
    await tester.enterText(find.byType(TextField).at(0), 'first@example.com');
    await tester.enterText(find.byType(TextField).at(1), 'password');
    await tester.pump();
    await tapText(tester, '로그인');
    expect(router.state.name, AppRoute.appointmentJoin.name);
    expect(find.text('가입 초대 약속'), findsOneWidget);
    expect(container.read(pendingInviteCodeProvider), isNull);
  });

  for (final signInAgain in [false, true]) {
    testWidgets(
      '이전 닉네임 저장 응답이 로그아웃 뒤 ${signInAgain ? '새 계정을 덮어쓰지' : '세션을 되살리지'} 않는다',
      (tester) async {
        await start(tester);
        final gate = Completer<void>();
        server.nicknameGate = gate;
        late Future<Object?> update;
        update = container
            .read(sessionProvider.notifier)
            .updateNickname('이전닉네임');
        await tester.pumpAndSettle();
        expect(server.nicknameStarted.isCompleted, isTrue);
        await tapText(tester, '로그아웃');
        if (signInAgain) {
          await tester.runAsync(
            () => container
                .read(sessionProvider.notifier)
                .loginWithEmail(
                  email: 'second@example.com',
                  password: 'password',
                ),
          );
        }
        gate.complete();
        await tester.pumpAndSettle();
        await update;
        expect(
          container.read(sessionProvider)?.user.id,
          signInAgain ? 2 : null,
        );
        expect(
          container.read(sessionProvider)?.user.nickname,
          signInAgain ? '두번째' : null,
        );
        expect(await tokens.readToken(), signInAgain ? 'session-2' : null);
      },
    );
  }

  testWidgets('08-A에 로그인한 사용자의 실제 닉네임을 표시한다', (tester) async {
    await start(tester);
    expect(find.text('의권'), findsOneWidget);
    expect(find.text('내 프로필'), findsNothing);
  });

  testWidgets('닉네임이 비어 있으면 기본 문구를 쓰고 긴 닉네임도 화면을 넘치지 않는다', (tester) async {
    await start(tester, nickname: ' ');
    expect(find.text('내 프로필'), findsOneWidget);
    server.nickname = List.filled(40, '긴닉네임').join();
    await tester.runAsync(() async {
      await container
          .read(sessionProvider.notifier)
          .loginWithEmail(email: 'first@example.com', password: 'password');
      await container.read(myPhotosProvider.future);
    });
    await tester.pumpAndSettle();
    expect(find.text(server.nickname!), findsOneWidget);
    expect(tester.takeException(), isNull);
  });

  testWidgets('기기 해제 → 서버 로그아웃 후 토큰·세션·사진 캐시를 지우고 로그인으로 간다', (tester) async {
    await start(tester);
    expect(await container.read(authImageHeadersProvider.future), {
      'Authorization': 'Bearer session-1',
    });
    await tapText(tester, '로그아웃');

    expect(
      server.requests.map((r) => '${r.method} ${r.path}'),
      containsAllInOrder(['DELETE /devices', 'POST /auth/logout']),
    );
    final authenticated = server.requests.where(
      (r) => r.path == '/devices' || r.path == '/auth/logout',
    );
    expect(
      authenticated.map((r) => r.headers['Authorization']),
      everyElement('Bearer session-1'),
    );
    expect(authenticated.first.data, {'token': 'fcm-token-1'});
    expect(await tokens.readToken(), isNull);
    expect(container.read(sessionProvider), isNull);
    expect(await container.read(authImageHeadersProvider.future), isEmpty);
    expect(cache.clears, greaterThan(0));
    expect(router.state.name, AppRoute.login.name);
    expect(router.canPop(), isFalse);
  });

  testWidgets('기기 해제와 서버 로그아웃이 실패해도 로컬 세션을 종료한다', (tester) async {
    await start(tester);
    server
      ..unregisterStatus = 500
      ..logoutStatus = 500;
    await tapText(tester, '로그아웃');

    expect(server.requests.any((r) => r.path == '/auth/logout'), isTrue);
    expect(await tokens.readToken(), isNull);
    expect(container.read(sessionProvider), isNull);
    expect(cache.clears, greaterThan(0));
    expect(router.state.name, AppRoute.login.name);
    expect(tester.takeException(), isNull);
  });

  testWidgets('로그아웃 응답을 기다리는 동안 중복 요청을 보내지 않는다', (tester) async {
    await start(tester);
    final gate = Completer<void>();
    server.logoutGate = gate;
    await tester.ensureVisible(find.text('로그아웃'));
    await tester.tap(find.text('로그아웃'));
    await tester.pumpAndSettle();
    final button = find.widgetWithText(TextButton, '로그아웃');
    expect(tester.widget<TextButton>(button).onPressed, isNull);
    final repeated = container.read(sessionProvider.notifier).logout();
    await tester.pumpAndSettle();
    expect(
      server.requests.where((r) => r.path == '/auth/logout'),
      hasLength(1),
    );
    gate.complete();
    await tester.pumpAndSettle();
    await repeated;
    expect(router.state.name, AppRoute.login.name);
  });

  testWidgets('로그아웃 응답 전에 마이페이지를 닫아도 세션·토큰 정리를 완료한다', (tester) async {
    await start(tester);
    final gate = Completer<void>();
    server.logoutGate = gate;
    await tester.tap(find.text('로그아웃'));
    await tester.pumpAndSettle();
    router.goNamed(AppRoute.login.name);
    await tester.pumpAndSettle();
    gate.complete();
    await tester.pumpAndSettle();
    expect(await tokens.readToken(), isNull);
    expect(container.read(sessionProvider), isNull);
    expect(cache.clears, greaterThan(0));
    expect(tester.takeException(), isNull);
  });

  test('이전 로그아웃 중 시작한 새 로그인은 정리가 끝난 뒤 새 세션을 저장한다', () async {
    final server = _AccountServer();
    final tokens = InMemoryTokenStorage();
    final gate = Completer<void>();
    server.logoutGate = gate;
    final dio = createDio(
      baseUrl: 'http://test.local',
      tokenStorage: tokens,
      onUnauthorized: () {},
    )..httpClientAdapter = server;
    final api = ApiClient(dio);
    final container = ProviderContainer(
      overrides: [
        tokenStorageProvider.overrideWithValue(tokens),
        apiClientProvider.overrideWithValue(api),
        authRepositoryProvider.overrideWithValue(ApiAuthRepository(api)),
        authImageCacheManagerProvider.overrideWithValue(_ImageCache()),
      ],
    );
    addTearDown(container.dispose);
    final session = container.read(sessionProvider.notifier);
    await session.loginWithEmail(
      email: 'first@example.com',
      password: 'password',
    );
    final logout = session.logout();
    await server.logoutStarted.future;
    final login = session.loginWithEmail(
      email: 'second@example.com',
      password: 'password',
    );
    await pumpEventQueue();
    final tokenDuringLogout = await tokens.readToken();
    gate.complete();
    await logout;
    await login;
    expect(tokenDuringLogout, 'session-1');
    expect(await tokens.readToken(), 'session-2');
    expect(container.read(sessionProvider)?.user.id, 2);
    expect(await container.read(authImageHeadersProvider.future), {
      'Authorization': 'Bearer session-2',
    });
  });

  testWidgets('다른 계정으로 로그인하면 이전 사진·약속·피드백·온보딩 요약을 재사용하지 않는다', (tester) async {
    await start(tester);
    await tester.runAsync(() async {
      expect((await container.read(myPhotosProvider.future)).single.id, 1);
      expect(
        await container.read(levelPhotoUrlProvider(2).future),
        'file:///nowhere/account-1.jpg',
      );
      expect(
        (await container.read(myAppointmentsProvider.future)).single.title,
        '계정 1 약속',
      );
      expect(
        (await container.read(appointmentProvider(7).future)).title,
        '계정 1 약속',
      );
      expect(
        (await container.read(appointmentResultProvider(7).future)).resultLevel,
        2,
      );
      expect(
        (await container.read(pendingFeedbackProvider(1).future))?.title,
        '계정 1 피드백',
      );
      container
          .read(onboardingSummaryProvider.notifier)
          .set(const OnboardingSummary(meanOffset: 0.5));
    });

    await tapText(tester, '로그아웃');
    await tester.runAsync(
      () => container
          .read(sessionProvider.notifier)
          .loginWithEmail(email: 'second@example.com', password: 'password'),
    );
    router.goNamed(AppRoute.mypage.name);
    await tester.pumpAndSettle();

    expect(find.text('두번째'), findsOneWidget);
    expect(find.text('의권'), findsNothing);
    await tester.runAsync(() async {
      expect((await container.read(myPhotosProvider.future)).single.id, 2);
      expect(
        await container.read(levelPhotoUrlProvider(2).future),
        'file:///nowhere/account-2.jpg',
      );
      expect(
        (await container.read(myAppointmentsProvider.future)).single.title,
        '계정 2 약속',
      );
      expect(
        (await container.read(appointmentProvider(7).future)).title,
        '계정 2 약속',
      );
      expect(
        (await container.read(appointmentResultProvider(7).future)).resultLevel,
        4,
      );
      expect(await container.read(pendingFeedbackProvider(1).future), isNull);
      expect(
        (await container.read(pendingFeedbacksProvider.future)).single.title,
        '계정 2 피드백',
      );
      expect(container.read(onboardingSummaryProvider), isNull);
      expect(await container.read(authImageHeadersProvider.future), {
        'Authorization': 'Bearer session-2',
      });
    });
  });
}
