import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../shared/widgets/placeholder_screen.dart';

/// 06 결과
class ResultScreen extends StatelessWidget {
  const ResultScreen({super.key, required this.appointmentId});

  final int appointmentId;

  @override
  Widget build(BuildContext context) {
    // TODO: 화면 구현 (placeholder)
    return PlaceholderScreen(
      route: AppRoute.result,
      appointmentId: appointmentId,
      note: '담당 최서준 · "오늘은 너 기준 4". 결과 푸시를 탭하면 여기로.',
      links: const [
        PlaceholderLink('홈으로', AppRoute.home, replace: true),
        PlaceholderLink('다음 날 피드백', AppRoute.feedback),
      ],
    );
  }
}
