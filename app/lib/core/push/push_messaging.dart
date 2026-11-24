import 'dart:async';

import 'package:firebase_messaging/firebase_messaging.dart';

/// 알림 권한 상태. Android 12 이하는 권한을 묻지 않고 처음부터 [granted]예요.
enum PushPermission { granted, denied, notDetermined }

/// 받은 푸시 한 건. [data]는 서버가 넣은 화면 정보예요 (`screen`, `appointment_id`).
class PushNotice {
  const PushNotice({this.title, this.body, this.data = const {}});

  final String? title;
  final String? body;
  final Map<String, String> data;
}

/// FCM을 감싼 인터페이스. 테스트와 Firebase가 없는 환경(iOS 설정 전)에서는 가짜로 바꿔 끼워요.
abstract interface class PushMessaging {
  /// Firebase가 준비됐는지. `false`면 푸시를 아예 쓰지 않아요 (04-C도 띄우지 않아요).
  bool get isSupported;

  Future<PushPermission> permission();

  /// OS 권한 팝업을 띄워요. 이미 정해졌으면 팝업 없이 현재 상태를 돌려줘요.
  Future<PushPermission> requestPermission();

  Future<String?> getToken();

  Stream<String> get onTokenRefresh;

  /// 앱이 켜져 있을 때 온 푸시. OS가 알림을 띄우지 않아서 앱이 직접 보여 줘요.
  Stream<PushNotice> get onForeground;

  /// 백그라운드에 있던 앱을 푸시를 탭해서 연 경우
  Stream<PushNotice> get onOpened;

  /// 꺼져 있던 앱을 푸시를 탭해서 켠 경우 (한 번만 값이 있어요)
  Future<PushNotice?> initialNotice();
}

class FirebasePushMessaging implements PushMessaging {
  FirebasePushMessaging([FirebaseMessaging? messaging])
    : _messaging = messaging ?? FirebaseMessaging.instance;

  final FirebaseMessaging _messaging;

  @override
  bool get isSupported => true;

  @override
  Future<PushPermission> permission() async =>
      _map((await _messaging.getNotificationSettings()).authorizationStatus);

  @override
  Future<PushPermission> requestPermission() async =>
      _map((await _messaging.requestPermission()).authorizationStatus);

  // firebase_messaging 17부터 토큰 대신 FID(register, onRegistered)를 권해요. 서버(PR #26)가
  // FCM 토큰으로 보내고 Firebase 콘솔 테스트 메시지도 토큰을 받아서, 지금은 토큰 API를 그대로 써요.
  // TODO(push): FID로 옮길 때 서버 FcmPushSender도 addAllFids로 같이 바꿔요.
  @override
  // ignore: deprecated_member_use
  Future<String?> getToken() => _messaging.getToken();

  @override
  // ignore: deprecated_member_use
  Stream<String> get onTokenRefresh => _messaging.onTokenRefresh;

  @override
  Stream<PushNotice> get onForeground =>
      FirebaseMessaging.onMessage.map(_notice);

  @override
  Stream<PushNotice> get onOpened =>
      FirebaseMessaging.onMessageOpenedApp.map(_notice);

  @override
  Future<PushNotice?> initialNotice() async {
    final message = await _messaging.getInitialMessage();
    return message == null ? null : _notice(message);
  }

  static PushPermission _map(AuthorizationStatus status) => switch (status) {
    AuthorizationStatus.authorized ||
    AuthorizationStatus.provisional => PushPermission.granted,
    // Android 13+에서 두 번 거절하면 설정에서만 켤 수 있어요
    AuthorizationStatus.denied ||
    AuthorizationStatus.deniedPermanently => PushPermission.denied,
    AuthorizationStatus.notDetermined => PushPermission.notDetermined,
  };

  static PushNotice _notice(RemoteMessage m) => PushNotice(
    title: m.notification?.title,
    body: m.notification?.body,
    data: m.data.map((k, v) => MapEntry(k, '$v')),
  );
}

/// Firebase를 초기화하지 못했을 때(iOS 설정 전, 테스트) 쓰는 가짜예요. 아무것도 하지 않아요.
class DisabledPushMessaging implements PushMessaging {
  const DisabledPushMessaging();

  @override
  bool get isSupported => false;

  @override
  Future<PushPermission> permission() async => PushPermission.denied;

  @override
  Future<PushPermission> requestPermission() async => PushPermission.denied;

  @override
  Future<String?> getToken() async => null;

  @override
  Stream<String> get onTokenRefresh => const Stream.empty();

  @override
  Stream<PushNotice> get onForeground => const Stream.empty();

  @override
  Stream<PushNotice> get onOpened => const Stream.empty();

  @override
  Future<PushNotice?> initialNotice() async => null;
}
