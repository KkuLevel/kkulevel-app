import 'package:flutter_test/flutter_test.dart';
import 'package:kkulevel/core/push/push_service.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'fake_push_messaging.dart';

void main() {
  late FakePushMessaging messaging;
  late DateTime now;

  NotificationPrompt prompt() => NotificationPrompt(messaging, now: () => now);

  setUp(() {
    SharedPreferences.setMockInitialValues({});
    messaging = FakePushMessaging();
    now = DateTime(2026, 11, 18, 12);
  });

  test('아직 묻지 않았으면 04-C를 띄운다', () async {
    expect(await prompt().shouldAsk(), isTrue);
  });

  test('이미 알림을 허용했으면 띄우지 않는다 (Android 12 이하 포함)', () async {
    messaging.current = PushPermission.granted;

    expect(await prompt().shouldAsk(), isFalse);
  });

  test('푸시를 쓸 수 없으면(Firebase 미설정) 띄우지 않는다', () async {
    expect(
      await NotificationPrompt(const DisabledPushMessaging()).shouldAsk(),
      isFalse,
    );
  });

  test('[나중에]를 누르면 7일 동안 띄우지 않는다', () async {
    await prompt().snooze();

    now = now.add(const Duration(days: 6, hours: 23));
    expect(await prompt().shouldAsk(), isFalse);

    now = now.add(const Duration(hours: 1));
    expect(await prompt().shouldAsk(), isTrue);
  });

  test('OS 팝업을 띄운 뒤에는 거절했어도 다시 띄우지 않는다', () async {
    messaging.current = PushPermission.denied;
    await prompt().markAsked();

    expect(await prompt().shouldAsk(), isFalse);
  });
}
