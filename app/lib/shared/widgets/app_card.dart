import 'package:material_ui/material_ui.dart';

import '../../core/theme/app_theme.dart';

/// 카드 틀 (Figma `WF/Appointment Card`의 바깥): 흰 배경, 연한 테두리, 모서리 14, 안쪽 여백 16.
///
/// 안의 내용은 기능마다 다르니 [child]로 넣어요. 약속 카드 조합 예시는 위젯 데모 화면을 보세요.
class AppCard extends StatelessWidget {
  const AppCard({
    super.key,
    required this.child,
    this.onTap,
    this.padding = const EdgeInsets.all(AppSpacing.xl),
  });

  final Widget child;
  final VoidCallback? onTap;
  final EdgeInsetsGeometry padding;

  @override
  Widget build(BuildContext context) {
    final shape = RoundedRectangleBorder(
      borderRadius: BorderRadius.circular(AppRadius.card),
      side: const BorderSide(color: AppColors.borderLight),
    );
    return Material(
      color: AppColors.surface,
      shape: shape,
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: onTap,
        child: Padding(padding: padding, child: child),
      ),
    );
  }
}

/// 작은 상태 뱃지 (Figma 카드의 "결과 나옴"): pill 모양, 기본 분홍 배경.
class AppBadge extends StatelessWidget {
  const AppBadge({
    super.key,
    required this.label,
    this.backgroundColor = AppColors.primaryFill,
    this.foregroundColor = AppColors.onPrimaryFill,
  });

  /// 태그 칩 스타일 (Figma 02 `#셔츠`): 연살구 배경, 진한 글자.
  const AppBadge.muted({super.key, required this.label})
    : backgroundColor = AppColors.tagBackground,
      foregroundColor = AppColors.textTertiary;

  final String label;
  final Color backgroundColor;
  final Color foregroundColor;

  @override
  Widget build(BuildContext context) {
    return DecoratedBox(
      decoration: BoxDecoration(
        color: backgroundColor,
        borderRadius: BorderRadius.circular(AppRadius.badge),
      ),
      child: Padding(
        padding: const EdgeInsets.symmetric(
          horizontal: 10,
          vertical: AppSpacing.xs,
        ),
        child: Text(
          label,
          style: AppTextStyles.badge.copyWith(color: foregroundColor),
        ),
      ),
    );
  }
}
