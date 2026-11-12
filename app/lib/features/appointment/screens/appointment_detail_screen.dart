import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../shared/widgets/placeholder_screen.dart';

/// 10 약속 상세
class AppointmentDetailScreen extends StatelessWidget {
  const AppointmentDetailScreen({super.key, required this.appointmentId});

  final int appointmentId;

  @override
  Widget build(BuildContext context) {
    // TODO: 화면 구현 (placeholder)
    return PlaceholderScreen(
      route: AppRoute.appointmentDetail,
      appointmentId: appointmentId,
      note: '담당 최서준 · 약속 정보, 수정·취소, 초대 코드 공유.',
      links: const [
        PlaceholderLink('레벨 입력', AppRoute.levelInput),
        PlaceholderLink('결과 보기', AppRoute.result),
        PlaceholderLink('피드백', AppRoute.feedback),
      ],
    );
  }
}
