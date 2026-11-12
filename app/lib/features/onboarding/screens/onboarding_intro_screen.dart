import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../shared/widgets/placeholder_screen.dart';

/// 02-0 온보딩 안내
class OnboardingIntroScreen extends StatelessWidget {
  const OnboardingIntroScreen({super.key});

  @override
  Widget build(BuildContext context) {
    // TODO: 화면 구현 (placeholder)
    return PlaceholderScreen(
      route: AppRoute.onboardingIntro,
      note: '담당 김준엽 · 기준 착장 평가를 왜 하는지 안내.',
      links: const [PlaceholderLink('평가 시작', AppRoute.onboardingRate)],
    );
  }
}
