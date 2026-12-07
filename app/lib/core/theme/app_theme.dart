import 'package:material_ui/material_ui.dart';

import 'app_colors.dart';
import 'app_spacing.dart';
import 'app_text_styles.dart';

export 'app_colors.dart';
export 'app_spacing.dart';
export 'app_text_styles.dart';

/// 앱 전체 [ThemeData]. 화면에서는 `core/theme/app_theme.dart` 하나만 import하면
/// 색·간격·글자 상수까지 같이 쓸 수 있어요.
abstract final class AppTheme {
  static ThemeData get light {
    // 지정하지 않은 자리(다이얼로그, 바텀 시트, 날짜 선택 등)에 Material 기본 보라색이
    // 나오지 않도록 분홍에서 만든 색을 바탕에 깔고, 팔레트 값으로 덮어써요.
    final colorScheme = ColorScheme.fromSeed(seedColor: AppColors.primary)
        .copyWith(
          primary: AppColors.primary,
          onPrimary: AppColors.onPrimary,
          primaryContainer: AppColors.chipBackground,
          onPrimaryContainer: AppColors.textPrimary,
          secondary: AppColors.primary,
          onSecondary: AppColors.onPrimary,
          secondaryContainer: AppColors.chipBackground,
          onSecondaryContainer: AppColors.textPrimary,
          surface: AppColors.background,
          onSurface: AppColors.textPrimary,
          onSurfaceVariant: AppColors.textTertiary,
          surfaceContainerLowest: AppColors.background,
          surfaceContainerLow: AppColors.background,
          surfaceContainer: AppColors.background,
          surfaceContainerHigh: AppColors.background,
          surfaceContainerHighest: AppColors.surface,
          surfaceTint: Colors.transparent,
          inverseSurface: AppColors.darkSurface,
          onInverseSurface: AppColors.onPrimary,
          inversePrimary: AppColors.darkLink,
          outline: AppColors.border,
          outlineVariant: AppColors.borderLight,
          error: AppColors.error,
        );

    return ThemeData(
      useMaterial3: true,
      colorScheme: colorScheme,
      scaffoldBackgroundColor: AppColors.background,
      dividerColor: AppColors.divider,
      appBarTheme: const AppBarTheme(
        backgroundColor: AppColors.background,
        foregroundColor: AppColors.textPrimary,
        elevation: 0,
        scrolledUnderElevation: 0,
        centerTitle: true,
        titleTextStyle: AppTextStyles.button,
      ),
      textTheme: const TextTheme(
        displaySmall: AppTextStyles.display,
        headlineSmall: AppTextStyles.title,
        titleMedium: AppTextStyles.subtitle,
        bodyLarge: AppTextStyles.input,
        bodyMedium: AppTextStyles.body,
        bodySmall: AppTextStyles.caption,
        labelLarge: AppTextStyles.button,
        labelMedium: AppTextStyles.label,
        labelSmall: AppTextStyles.helper,
      ),
      snackBarTheme: const SnackBarThemeData(
        backgroundColor: AppColors.darkSurface,
        actionTextColor: AppColors.darkLink,
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: AppColors.surface,
        hintStyle: AppTextStyles.input.copyWith(
          color: AppColors.textPlaceholder,
        ),
        contentPadding: const EdgeInsets.symmetric(
          horizontal: AppSpacing.xl,
          vertical: 15,
        ),
        border: _outline(AppColors.border),
        enabledBorder: _outline(AppColors.border),
        // TODO(design): 포커스 테두리가 Figma에 없어요. 일단 primary.
        focusedBorder: _outline(AppColors.primary),
        errorBorder: _outline(AppColors.error),
        focusedErrorBorder: _outline(AppColors.error),
      ),
    );
  }

  static OutlineInputBorder _outline(Color color) => OutlineInputBorder(
    borderRadius: BorderRadius.circular(AppRadius.input),
    borderSide: BorderSide(color: color),
  );
}
