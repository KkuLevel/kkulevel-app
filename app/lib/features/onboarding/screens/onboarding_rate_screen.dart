import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../shared/widgets/placeholder_screen.dart';

/// 02 기준 착장 평가
class OnboardingRateScreen extends StatelessWidget {
  const OnboardingRateScreen({super.key});

  @override
  Widget build(BuildContext context) {
    // TODO: 화면 구현 (placeholder)
    return PlaceholderScreen(
      route: AppRoute.onboardingRate,
      note: '담당 김준엽 · 기준 착장마다 1~5 점수 매기기 (LevelSlider). 08-A에서 재평가로도 들어와요.',
      links: const [
        PlaceholderLink('평가 완료', AppRoute.onboardingDone, replace: true),
      ],
    );
  }
}
