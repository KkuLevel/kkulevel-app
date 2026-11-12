import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../shared/widgets/placeholder_screen.dart';

/// 05 레벨 입력
class LevelInputScreen extends StatelessWidget {
  const LevelInputScreen({super.key, required this.appointmentId});

  final int appointmentId;

  @override
  Widget build(BuildContext context) {
    // TODO: 화면 구현 (placeholder)
    return PlaceholderScreen(
      route: AppRoute.levelInput,
      appointmentId: appointmentId,
      note: '담당 최서준 · 오늘 내 꾸밈 레벨 1~5 선택 (LevelSlider). 레벨별 내 사진(GET /photos?level=N) 참고.',
      links: const [
        PlaceholderLink('제출', AppRoute.levelWaiting, replace: true),
      ],
    );
  }
}
