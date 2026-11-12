import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../shared/widgets/placeholder_screen.dart';

/// 01-B 회원가입
class SignupScreen extends StatelessWidget {
  const SignupScreen({super.key});

  @override
  Widget build(BuildContext context) {
    // TODO: 화면 구현 (placeholder)
    return PlaceholderScreen(
      route: AppRoute.signup,
      note: '담당 김준엽 · 이메일 회원가입. 가입 후 온보딩으로.',
      links: const [
        PlaceholderLink('가입 완료', AppRoute.onboardingIntro, replace: true),
      ],
    );
  }
}
