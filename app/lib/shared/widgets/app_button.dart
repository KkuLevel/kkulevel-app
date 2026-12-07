import 'package:material_ui/material_ui.dart';

import '../../core/theme/app_theme.dart';

/// 주 버튼 (Figma `WF/Button/Primary`): 분홍→살구 그라데이션, 진한 글자, 높이 52, 가로 꽉 참.
///
/// [onPressed]가 `null`이면 비활성, [isLoading]이면 스피너를 보여 주고 눌리지 않아요.
class AppPrimaryButton extends StatelessWidget {
  const AppPrimaryButton({
    super.key,
    required this.label,
    required this.onPressed,
    this.isLoading = false,
  });

  final String label;
  final VoidCallback? onPressed;
  final bool isLoading;

  @override
  Widget build(BuildContext context) {
    final radius = BorderRadius.circular(AppRadius.button);
    // 로딩 중에는 눌리지 않지만 켜진 모양을 유지해요.
    final dimmed = onPressed == null && !isLoading;
    return SizedBox(
      width: double.infinity,
      height: AppSizes.primaryButtonHeight,
      // FilledButton은 그라데이션을 못 칠해서, 뒤에서 칠하고 버튼 배경은 비워요.
      child: DecoratedBox(
        decoration: BoxDecoration(
          color: dimmed ? AppColors.primaryDisabled : null,
          gradient: dimmed
              ? null
              : const LinearGradient(colors: AppColors.buttonGradient),
          borderRadius: radius,
        ),
        child: FilledButton(
          onPressed: isLoading ? null : onPressed,
          style: FilledButton.styleFrom(
            backgroundColor: Colors.transparent,
            foregroundColor: AppColors.onPrimaryFill,
            disabledBackgroundColor: Colors.transparent,
            disabledForegroundColor: AppColors.textPlaceholder,
            textStyle: AppTextStyles.subtitle,
            shape: RoundedRectangleBorder(borderRadius: radius),
          ),
          child: isLoading
              ? const SizedBox.square(
                  dimension: 20,
                  child: CircularProgressIndicator(
                    strokeWidth: 2,
                    color: AppColors.onPrimaryFill,
                  ),
                )
              : Text(label),
        ),
      ),
    );
  }
}

/// 보조 버튼 (Figma `WF/Button/Secondary`): 흰 배경, 연한 테두리, 높이 48, 아이콘 선택.
class AppSecondaryButton extends StatelessWidget {
  const AppSecondaryButton({
    super.key,
    required this.label,
    required this.onPressed,
    this.icon,
  });

  final String label;
  final VoidCallback? onPressed;

  /// 글자 왼쪽 20×20 아이콘 (Figma에서는 소셜 로그인 로고 자리).
  final Widget? icon;

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      width: double.infinity,
      height: AppSizes.secondaryButtonHeight,
      child: OutlinedButton(
        onPressed: onPressed,
        style: OutlinedButton.styleFrom(
          backgroundColor: AppColors.surface,
          foregroundColor: AppColors.textPrimary,
          disabledForegroundColor: AppColors.textPlaceholder,
          textStyle: AppTextStyles.button,
          side: const BorderSide(color: AppColors.border),
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(AppRadius.button),
          ),
        ),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            if (icon != null) ...[
              SizedBox.square(dimension: 20, child: icon),
              const SizedBox(width: 10),
            ],
            Text(label),
          ],
        ),
      ),
    );
  }
}
