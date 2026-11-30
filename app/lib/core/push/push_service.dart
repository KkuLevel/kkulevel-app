import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../api/api_providers.dart';
import '../router/app_router.dart';
import 'notification_prompt.dart';
import 'push_messaging.dart';
import 'push_routes.dart';

export 'notification_prompt.dart';
export 'push_messaging.dart';

/// `main()`에서 Firebase 초기화에 성공하면 `true`로 덮어써요.
final firebaseReadyProvider = Provider<bool>((ref) => false);

final pushMessagingProvider = Provider<PushMessaging>(
  (ref) => ref.watch(firebaseReadyProvider)
      ? FirebasePushMessaging()
      : const DisabledPushMessaging(),
);

/// 앱이 켜져 있을 때 온 푸시를 SnackBar로 보여 줄 때 써요. `MaterialApp.router`에 연결돼 있어요.
final scaffoldMessengerKeyProvider =
    Provider<GlobalKey<ScaffoldMessengerState>>(
      (ref) =>
          GlobalKey<ScaffoldMessengerState>(debugLabel: 'scaffoldMessenger'),
    );

/// 푸시 토큰 등록·해제와 푸시 탭 처리.
///
/// | 언제 | 부를 것 |
/// |---|---|
/// | 앱 시작 | [start] (`KkuLevelApp`이 불러요) |
/// | 로그인 성공 직후 | [syncToken] |
/// | 04-C [알림 켜기] | [enable] |
/// | 로그아웃 (토큰을 지우기 **전**) | [unregister] |
final pushServiceProvider = Provider<PushService>((ref) {
  final service = PushService(ref);
  ref.onDispose(service.dispose);
  return service;
});

class PushService {
  PushService(this._ref);

  final Ref _ref;
  final _subscriptions = <StreamSubscription<Object?>>[];
  bool _started = false;

  PushMessaging get _messaging => _ref.read(pushMessagingProvider);

  /// 토큰 갱신, 푸시 탭, 앱이 켜져 있을 때 온 푸시를 듣기 시작해요. 여러 번 불러도 한 번만 시작해요.
  Future<void> start() async {
    if (_started || !_messaging.isSupported) return;
    _started = true;
    _subscriptions
      ..add(_messaging.onTokenRefresh.listen(_register))
      ..add(_messaging.onOpened.listen(_open))
      ..add(_messaging.onForeground.listen(_showForeground));
    final initial = await _messaging.initialNotice();
    if (initial != null) _open(initial);
    if (kDebugMode && await _messaging.permission() == PushPermission.granted) {
      // Firebase 콘솔 테스트 메시지용. debug 빌드에서만 찍혀요
      debugPrint('FCM token: ${await _messaging.getToken()}');
    }
    await syncToken();
  }

  /// 04-C [알림 켜기]: OS 팝업을 띄우고, 허용하면 토큰을 등록해요. 허용했으면 `true`.
  Future<bool> enable() async {
    if (!_messaging.isSupported) return false;
    final permission = await _messaging.requestPermission();
    await _ref.read(notificationPromptProvider).markAsked();
    if (permission != PushPermission.granted) return false;
    await syncToken();
    return true;
  }

  /// 권한이 있고 로그인한 상태면 이 기기의 토큰을 서버에 등록해요. 실패해도 예외를 던지지 않아요.
  Future<void> syncToken() async {
    try {
      if (!_messaging.isSupported) return;
      if (await _messaging.permission() != PushPermission.granted) return;
      final token = await _messaging.getToken();
      if (token != null) await _register(token);
    } on Object catch (e) {
      // FCM 준비 실패로 이미 성공한 로그인·가입을 실패로 표시하지 않아요.
      debugPrint('push: token sync failed (${e.runtimeType})');
    }
  }

  /// 로그아웃할 때 토큰을 지우기 **전에** 불러요 (`DELETE /devices`에 인증이 필요해요).
  Future<void> unregister() async {
    if (!_messaging.isSupported || !await _loggedIn()) return;
    try {
      final token = await _messaging.getToken();
      if (token == null) return;
      await _ref
          .read(apiClientProvider)
          .delete('/devices', data: {'token': token});
    } on Object catch (e) {
      debugPrint('push: unregister failed: $e');
    }
  }

  /// 개발 메뉴에서 Firebase 콘솔 테스트 메시지용으로 보여 줘요.
  Future<String?> currentToken() =>
      _messaging.isSupported ? _messaging.getToken() : Future.value(null);

  void dispose() {
    for (final s in _subscriptions) {
      unawaited(s.cancel());
    }
  }

  Future<void> _register(String token) async {
    if (!await _loggedIn()) return;
    try {
      await _ref
          .read(apiClientProvider)
          .post('/devices', data: {'token': token, 'platform': _platform});
    } on Object catch (e) {
      // 다음 앱 시작이나 토큰 갱신 때 다시 시도해요
      debugPrint('push: register failed: $e');
    }
  }

  Future<bool> _loggedIn() async {
    final token = await _ref.read(tokenStorageProvider).readToken();
    return token != null && token.isNotEmpty;
  }

  void _open(PushNotice notice) {
    final target = routeForPush(notice.data);
    if (target == null) return;
    _ref
        .read(routerProvider)
        .goNamed(target.route.name, pathParameters: target.params);
  }

  void _showForeground(PushNotice notice) {
    final text = notice.title ?? notice.body;
    if (text == null) return;
    final canOpen = routeForPush(notice.data) != null;
    _ref
        .read(scaffoldMessengerKeyProvider)
        .currentState
        ?.showSnackBar(
          SnackBar(
            content: Text(text),
            action: canOpen
                ? SnackBarAction(label: '보기', onPressed: () => _open(notice))
                : null,
          ),
        );
  }

  static String get _platform =>
      defaultTargetPlatform == TargetPlatform.iOS ? 'ios' : 'android';
}
