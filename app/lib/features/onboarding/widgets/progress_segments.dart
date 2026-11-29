import 'package:material_ui/material_ui.dart';

import '../../../core/theme/app_theme.dart';

/// 02 상단 진행 막대. [total]칸 중 앞의 [filled]칸을 채워요 (Figma `Progress (3/8)`).
class ProgressSegments extends StatelessWidget {
  const ProgressSegments({super.key, required this.total, required this.filled})
    : assert(filled >= 0 && filled <= total);

  final int total;
  final int filled;

  @override
  Widget build(BuildContext context) {
    return Semantics(
      label: '진행 $filled / $total',
      child: ExcludeSemantics(
        child: Row(
          children: [
            for (var i = 0; i < total; i++) ...[
              if (i > 0) const SizedBox(width: AppSpacing.xs),
              Expanded(
                child: Container(
                  height: AppSpacing.xs,
                  decoration: BoxDecoration(
                    color: i < filled
                        ? AppColors.primary
                        : AppColors.borderLight,
                    borderRadius: BorderRadius.circular(AppSpacing.xxs),
                  ),
                ),
              ),
            ],
          ],
        ),
      ),
    );
  }
}
