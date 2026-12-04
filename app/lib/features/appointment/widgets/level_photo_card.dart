import 'package:material_ui/material_ui.dart';

import '../../../core/theme/app_theme.dart';
import '../../../shared/widgets/widgets.dart';

/// 레벨 사진 카드 (05 레벨 입력, 06 결과).
///
/// [photoUrl]이 있으면 그 사진을 보여 줘요. 없으면 [outfitUrl](내가 그 점수를 준 기준 착장, P-4)을
/// "기준 착장" 뱃지와 함께 보여 주고, 그것도 없으면 회색 자리에 [emptyTitle]·[emptySubtitle]을 보여 줘요.
/// 레벨이 있으면 왼쪽 위에 "Lv N" 뱃지를 붙여요.
class LevelPhotoCard extends StatelessWidget {
  const LevelPhotoCard({
    super.key,
    required this.level,
    required this.photoUrl,
    required this.emptyTitle,
    required this.emptySubtitle,
    this.outfitUrl,
    this.height = 200,
  });

  final int? level;
  final String? photoUrl;
  final String emptyTitle;
  final String emptySubtitle;
  final String? outfitUrl;
  final double height;

  @override
  Widget build(BuildContext context) {
    final level = this.level;
    final photoUrl = this.photoUrl;
    final outfitUrl = photoUrl == null ? this.outfitUrl : null;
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
            else if (outfitUrl != null)
              AppAuthImage(url: outfitUrl, height: height)
            else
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
            if (outfitUrl != null)
              const Positioned(
                right: AppSpacing.l,
                top: AppSpacing.l,
                child: AppBadge.muted(label: '기준 착장'),
              ),
          ],
        ),
      ),
    );
  }
}
