import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../shared/widgets/placeholder_screen.dart';

/// 04-C 알림 권한 요청
class NotificationPermissionScreen extends StatelessWidget {
  const NotificationPermissionScreen({super.key});

  @override
  Widget build(BuildContext context) {
    // TODO: 화면 구현 (placeholder)
    return PlaceholderScreen(
      route: AppRoute.notificationPermission,
      note: '담당 손의권 · OS 팝업 전에 이유 설명 (soft ask). [알림 켜기] → OS 팝업 → 토큰 등록, [나중에] → 7일 뒤 다시.',
      links: const [
        PlaceholderLink('알림 켜기', AppRoute.appointmentDetail, replace: true),
        PlaceholderLink('나중에', AppRoute.appointmentDetail, replace: true),
      ],
    );
  }
}
