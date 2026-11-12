import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../shared/widgets/placeholder_screen.dart';

/// 04-B 초대 수락 (코드 입장)
class AppointmentJoinScreen extends StatelessWidget {
  const AppointmentJoinScreen({super.key});

  @override
  Widget build(BuildContext context) {
    // TODO: 화면 구현 (placeholder)
    return PlaceholderScreen(
      route: AppRoute.appointmentJoin,
      note: '담당 최서준 · 초대 코드 입력 후 입장. 첫 참여면 04-C로.',
      links: const [PlaceholderLink('입장', AppRoute.notificationPermission)],
    );
  }
}
