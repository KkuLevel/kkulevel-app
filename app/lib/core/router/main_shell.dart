import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../shared/widgets/app_tab_bar.dart';

/// 하단 탭바가 있는 화면(03 홈, 08-A 마이)을 감싸는 셸.
///
/// Figma 탭바는 홈·친구·마이 3개인데, 친구(09)는 확장 범위라 MVP에서는 빼고 2개만 둬요.
/// 친구 탭을 넣을 때는 `app_router.dart`에 branch를 추가하고 아래 [_tabs]에 항목을 넣어요.
class MainShell extends StatelessWidget {
  const MainShell({super.key, required this.navigationShell});

  final StatefulNavigationShell navigationShell;

  // TODO(design): Figma 아이콘이 회색 사각형 placeholder라 Material 아이콘을 임시로 써요.
  static const _tabs = [
    AppTabItem(icon: Icons.home_outlined, activeIcon: Icons.home, label: '홈'),
    AppTabItem(
      icon: Icons.person_outline,
      activeIcon: Icons.person,
      label: '마이',
    ),
  ];

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: navigationShell,
      bottomNavigationBar: AppTabBar(
        items: _tabs,
        currentIndex: navigationShell.currentIndex,
        onTap: (index) => navigationShell.goBranch(
          index,
          // 이미 선택된 탭을 다시 누르면 그 탭의 첫 화면으로 돌아가요.
          initialLocation: index == navigationShell.currentIndex,
        ),
      ),
    );
  }
}
