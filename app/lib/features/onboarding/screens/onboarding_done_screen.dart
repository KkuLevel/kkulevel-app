import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../shared/widgets/placeholder_screen.dart';

/// 02-9 온보딩 완료 요약
class OnboardingDoneScreen extends StatelessWidget {
  const OnboardingDoneScreen({super.key});

  @override
  Widget build(BuildContext context) {
    // TODO: 화면 구현 (placeholder)
    return PlaceholderScreen(
      route: AppRoute.onboardingDone,
      note: '담당 김준엽 · 내 기준 요약.',
      links: const [PlaceholderLink('홈으로', AppRoute.home, replace: true)],
    );
  }
}
