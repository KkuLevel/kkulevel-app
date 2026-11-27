import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../router/app_route.dart';
import 'push_service.dart';

final notificationPromptProvider = Provider<NotificationPrompt>(
  (ref) => NotificationPrompt(ref.watch(pushMessagingProvider)),
);

/// 04-C(알림 권한 soft ask)를 띄울지 정해요.
///
/// - 이미 허용했거나 푸시를 쓸 수 없으면 띄우지 않아요.
/// - OS 팝업을 한 번 띄웠으면(허용이든 거절이든) 다시 띄우지 않아요. 거절한 사람에게 계속 묻지 않아요.
/// - [나중에]를 누르면 [snoozeDays]일 동안 띄우지 않아요.
class NotificationPrompt {
  NotificationPrompt(this._messaging, {DateTime Function()? now})
    : _now = now ?? DateTime.now;

  static const snoozeDays = 7;
  static const _askedKey = 'push_prompt.asked';
  static const _snoozedUntilKey = 'push_prompt.snoozed_until';

  final PushMessaging _messaging;
  final DateTime Function() _now;

  Future<bool> shouldAsk() async {
    if (!_messaging.isSupported) return false;
    if (await _messaging.permission() == PushPermission.granted) return false;
    final prefs = await SharedPreferences.getInstance();
    if (prefs.getBool(_askedKey) ?? false) return false;
    final until = prefs.getInt(_snoozedUntilKey);
    return until == null || _now().millisecondsSinceEpoch >= until;
  }

  /// [나중에]
  Future<void> snooze() async {
    final until = _now().add(const Duration(days: snoozeDays));
    final prefs = await SharedPreferences.getInstance();
    await prefs.setInt(_snoozedUntilKey, until.millisecondsSinceEpoch);
  }

  /// OS 팝업을 띄운 뒤
  Future<void> markAsked() async {
    final prefs = await SharedPreferences.getInstance();
    await prefs.setBool(_askedKey, true);
  }
}

/// 약속을 만들거나(04) 참여한(04-B) 직후에 불러요. 필요하면 04-C를 거쳐 10 약속 상세로 가요.
///
/// ```dart
/// final id = await repo.create(...);
/// if (context.mounted) await goToAppointmentAfterJoin(context, ref, id);
/// ```
Future<void> goToAppointmentAfterJoin(
  BuildContext context,
  WidgetRef ref,
  int appointmentId,
) async {
  final ask = await ref.read(notificationPromptProvider).shouldAsk();
  if (!context.mounted) return;
  if (ask) {
    context.goNamed(
      AppRoute.notificationPermission.name,
      queryParameters: {'appointment_id': '$appointmentId'},
    );
  } else {
    context.goRoute(
      AppRoute.appointmentDetail,
      params: {'appointmentId': '$appointmentId'},
    );
  }
}
