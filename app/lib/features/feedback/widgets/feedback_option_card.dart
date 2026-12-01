import 'package:material_ui/material_ui.dart';

import '../../../core/theme/app_theme.dart';
import '../../../shared/feedback/feedback_answer.dart';

/// 07-B 선택지 카드 (Figma `Option/더 꾸몄어` 등).
///
/// 고르면 테두리가 굵고 진해지고, 왼쪽 동그라미가 검은색으로 바뀌어요.
class FeedbackOptionCard extends StatelessWidget {
  const FeedbackOptionCard({
    super.key,
    required this.answer,
    required this.selected,
    required this.onTap,
  });

  final FeedbackAnswer answer;
  final bool selected;
  final VoidCallback? onTap;

  static const _iconSize = 40.0;

  @override
  Widget build(BuildContext context) {
    final radius = BorderRadius.circular(AppRadius.card);
    return Semantics(
      button: true,
      selected: selected,
      inMutuallyExclusiveGroup: true,
      label: '${answer.label}, ${answer.description}',
      excludeSemantics: true,
      child: Material(
        color: selected ? AppColors.chipBackground : AppColors.surface,
        shape: RoundedRectangleBorder(
          borderRadius: radius,
          side: selected
              ? const BorderSide(color: AppColors.primary, width: 2)
              : const BorderSide(color: AppColors.borderLight),
        ),
        child: InkWell(
          borderRadius: radius,
          onTap: onTap,
          child: Padding(
            // 선택되면 테두리가 1 두꺼워지니 안쪽 여백을 1 줄여서 크기를 그대로 둬요
            padding: EdgeInsets.symmetric(
              horizontal: selected ? 17 : 18,
              vertical: selected ? 15 : 16,
            ),
            child: Row(
              children: [
                Container(
                  width: _iconSize,
                  height: _iconSize,
                  alignment: Alignment.center,
                  decoration: BoxDecoration(
                    shape: BoxShape.circle,
                    color: selected
                        ? AppColors.primary
                        : AppColors.surfaceMuted,
                  ),
                  child: Text(
                    answer.symbol,
                    style: AppTextStyles.subtitle.copyWith(
                      fontSize: 18,
                      color: selected
                          ? AppColors.onPrimary
                          : AppColors.textTertiary,
                    ),
                  ),
                ),
                const SizedBox(width: 14),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(answer.label, style: AppTextStyles.subtitle),
                      const SizedBox(height: AppSpacing.xxs),
                      Text(
                        answer.description,
                        style: AppTextStyles.caption.copyWith(
                          color: AppColors.textHelper,
                        ),
                      ),
                    ],
                  ),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
