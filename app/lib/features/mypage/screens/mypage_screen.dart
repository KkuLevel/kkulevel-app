import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../shared/widgets/placeholder_screen.dart';

/// 08-A 마이페이지
class MypageScreen extends StatelessWidget {
  const MypageScreen({super.key});

  @override
  Widget build(BuildContext context) {
    // TODO: 화면 구현 (placeholder)
    return PlaceholderScreen(
      route: AppRoute.mypage,
      note: '담당 손의권 · 프로필, 레벨 1~5별 사진 칸(레벨당 3칸), 기준 레벨 다시 매기기.',
      links: const [
        PlaceholderLink('레벨 사진 관리', AppRoute.photoManage),
        PlaceholderLink('기준 레벨 다시 매기기', AppRoute.onboardingRate),
        PlaceholderLink('로그아웃', AppRoute.login, replace: true),
      ],
    );
  }
}
