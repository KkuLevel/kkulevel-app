import 'package:material_ui/material_ui.dart';

import '../../../core/theme/app_theme.dart';
import '../../../shared/widgets/widgets.dart';

/// 레벨 사진 카드 (05 레벨 입력, 06 결과).
///
/// [photoUrl]이 있으면 그 사진을, 없으면 회색 자리에 [emptyTitle]·[emptySubtitle]을 보여 줘요.
/// 레벨이 있으면 왼쪽 위에 "Lv N" 뱃지를 붙여요.
class LevelPhotoCard extends StatelessWidget {
  const LevelPhotoCard({
    super.key,
    required this.level,
    required this.photoUrl,
    required this.emptyTitle,
    required this.emptySubtitle,
    this.height = 200,
  });

  final int? level;
  final String? photoUrl;
  final String emptyTitle;
  final String emptySubtitle;
  final double height;

  @override
  Widget build(BuildContext context) {
    final level = this.level;
    final photoUrl = this.photoUrl;
    return ClipRRect(
      borderRadius: BorderRadius.circular(AppRadius.image),
      child: SizedBox(
        height: height,
        width: double.infinity,
        child: Stack(
          fit: StackFit.expand,
          children: [
            if (photoUrl != null)
              AppAuthImage(url: photoUrl, height: height)
            else
              // TODO(api): 내 사진이 없으면 온보딩 기준 착장 중 그 레벨에 가까운 것 (기준 착장 API가 생기면)
              ColoredBox(
                color: AppColors.surfaceMuted,
                child: Center(
                  child: Column(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      Text(emptyTitle, style: AppTextStyles.body),
                      const SizedBox(height: AppSpacing.xs),
                      Text(emptySubtitle, style: AppTextStyles.helper),
                    ],
                  ),
                ),
              ),
            if (level != null)
              Positioned(
                left: AppSpacing.l,
                top: AppSpacing.l,
                child: AppBadge(label: 'Lv $level'),
              ),
          ],
        ),
      ),
    );
  }
}
