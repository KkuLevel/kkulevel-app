import 'dart:async';

import 'package:kkulevel/core/push/push_messaging.dart';

/// 푸시 테스트용 가짜 FCM. 권한, 토큰, 들어오는 푸시를 테스트에서 정해요.
class FakePushMessaging implements PushMessaging {
  FakePushMessaging({
    this.current = PushPermission.notDetermined,
    this.afterRequest = PushPermission.granted,
    this.token = 'fcm-token-1',
  });

  PushPermission current;

  /// OS 팝업에서 사용자가 고를 답
  PushPermission afterRequest;
  String? token;
  Object? tokenError;
  Object? permissionError;
  int requestCount = 0;

  final tokenRefresh = StreamController<String>.broadcast();
  final foreground = StreamController<PushNotice>.broadcast();
  final opened = StreamController<PushNotice>.broadcast();
  PushNotice? initial;

  @override
  bool get isSupported => true;

  @override
  Future<PushPermission> permission() async {
    if (permissionError case final error?) throw error;
    return current;
  }

  @override
  Future<PushPermission> requestPermission() async {
    requestCount++;
    current = afterRequest;
    return current;
  }

  @override
  Future<String?> getToken() async {
    if (tokenError case final error?) throw error;
    return token;
  }

  @override
  Stream<String> get onTokenRefresh => tokenRefresh.stream;

  @override
  Stream<PushNotice> get onForeground => foreground.stream;

  @override
  Stream<PushNotice> get onOpened => opened.stream;

  @override
  Future<PushNotice?> initialNotice() async => initial;
}
