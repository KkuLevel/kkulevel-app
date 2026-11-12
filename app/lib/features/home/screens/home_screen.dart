import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../shared/widgets/placeholder_screen.dart';

/// 03 홈
class HomeScreen extends StatelessWidget {
  const HomeScreen({super.key});

  @override
  Widget build(BuildContext context) {
    // TODO: 화면 구현 (placeholder)
    return PlaceholderScreen(
      route: AppRoute.home,
      note: '담당 최서준 · 약속 목록, 피드백 배너 (/feedback/pending).',
      links: const [
        PlaceholderLink('약속 만들기', AppRoute.appointmentCreate),
        PlaceholderLink('초대 코드로 입장', AppRoute.appointmentJoin),
        PlaceholderLink('약속 카드 (상세)', AppRoute.appointmentDetail),
        PlaceholderLink('피드백 배너', AppRoute.feedback),
      ],
    );
  }
}
