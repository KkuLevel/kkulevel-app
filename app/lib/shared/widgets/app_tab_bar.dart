import 'package:material_ui/material_ui.dart';

import '../../core/theme/app_theme.dart';

class AppTabItem {
  const AppTabItem({required this.icon, required this.label, this.activeIcon});

  final IconData icon;
  final IconData? activeIcon;
  final String label;
}

/// 하단 탭바 (Figma `WF/TabBar`): 흰 배경, 위쪽 구분선, 아이콘 24 + 라벨 11.
///
/// 보통 직접 쓰지 않고 `MainShell`이 그려요. 탭 화면 추가는 `main_shell.dart` 주석을 보세요.
class AppTabBar extends StatelessWidget {
  const AppTabBar({
    super.key,
    required this.items,
    required this.currentIndex,
    required this.onTap,
  });

  final List<AppTabItem> items;
  final int currentIndex;
  final ValueChanged<int> onTap;

  @override
  Widget build(BuildContext context) {
    return DecoratedBox(
      decoration: const BoxDecoration(
        color: AppColors.surface,
        border: Border(top: BorderSide(color: AppColors.divider)),
      ),
      child: SafeArea(
        top: false,
        child: SizedBox(
          height: AppSizes.tabBarHeight,
          child: Row(
            children: [
              for (var i = 0; i < items.length; i++)
                Expanded(
                  child: _Tab(
                    item: items[i],
                    selected: i == currentIndex,
                    onTap: () => onTap(i),
                  ),
                ),
            ],
          ),
        ),
      ),
    );
  }
}

class _Tab extends StatelessWidget {
  const _Tab({required this.item, required this.selected, required this.onTap});

  final AppTabItem item;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final color = selected ? AppColors.tabActive : AppColors.textDisabled;
    return Semantics(
      button: true,
      selected: selected,
      child: InkResponse(
        onTap: onTap,
        highlightShape: BoxShape.rectangle,
        child: Center(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Icon(
                selected ? (item.activeIcon ?? item.icon) : item.icon,
                size: AppSizes.tabIcon,
                color: color,
              ),
              const SizedBox(height: AppSpacing.xs),
              Text(item.label, style: AppTextStyles.tab.copyWith(color: color)),
            ],
          ),
        ),
      ),
    );
  }
}
