import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../shared/widgets/placeholder_screen.dart';

/// 05-B 제출 후 대기
class LevelWaitingScreen extends StatelessWidget {
  const LevelWaitingScreen({super.key, required this.appointmentId});

  final int appointmentId;

  @override
  Widget build(BuildContext context) {
    // TODO: 화면 구현 (placeholder)
    return PlaceholderScreen(
      route: AppRoute.levelWaiting,
      appointmentId: appointmentId,
      note: '담당 최서준 · 다른 참여자 제출 대기 (2/3). 다른 사람 레벨은 보이지 않음.',
      links: const [
        PlaceholderLink('결과 나옴 (시뮬레이션)', AppRoute.result, replace: true),
      ],
    );
  }
}
