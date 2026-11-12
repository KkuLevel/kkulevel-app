import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../shared/widgets/placeholder_screen.dart';

/// 01-A 로그인
class LoginScreen extends StatelessWidget {
  const LoginScreen({super.key});

  @override
  Widget build(BuildContext context) {
    // TODO: 화면 구현 (placeholder)
    return PlaceholderScreen(
      route: AppRoute.login,
      note: '담당 김준엽 · 이메일·비밀번호 로그인. 성공하면 토큰을 저장하고 03 홈으로 (온보딩 전이면 02-0).',
      links: const [
        PlaceholderLink('로그인', AppRoute.home, replace: true),
        PlaceholderLink('회원가입', AppRoute.signup),
      ],
    );
  }
}
