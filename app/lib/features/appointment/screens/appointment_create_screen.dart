import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../shared/widgets/placeholder_screen.dart';

/// 04 약속 생성
class AppointmentCreateScreen extends StatelessWidget {
  const AppointmentCreateScreen({super.key});

  @override
  Widget build(BuildContext context) {
    // TODO: 화면 구현 (placeholder)
    return PlaceholderScreen(
      route: AppRoute.appointmentCreate,
      note: '담당 최서준 · 제목·시각·장소 입력, 초대 코드 발급. 첫 약속이면 04-C로.',
      links: const [PlaceholderLink('만들기 완료', AppRoute.notificationPermission)],
    );
  }
}
