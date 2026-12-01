import 'package:material_ui/material_ui.dart';

import '../../../core/theme/app_theme.dart';
import '../../../shared/photo/level_photo.dart';
import '../providers/my_photos_provider.dart';
import 'photo_thumb.dart';

/// 08-A의 한 줄: "레벨 N" + 사진 칸 3개. 빈 칸은 +로 보여 줘요.
class LevelPhotoRow extends StatelessWidget {
  const LevelPhotoRow({
    super.key,
    required this.level,
    required this.photos,
    required this.onTapPhoto,
    required this.onTapEmpty,
  });

  static const slotSize = 88.0;

  final int level;
  final List<LevelPhoto> photos;
  final ValueChanged<LevelPhoto> onTapPhoto;
  final VoidCallback onTapEmpty;

  @override
  Widget build(BuildContext context) {
    final count = photos.ofLevel(level).length;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Row(
          children: [
            Text('레벨 $level', style: AppTextStyles.subtitle),
            const SizedBox(width: AppSpacing.m),
            Text(
              '$count/${LevelPhoto.slotsPerLevel}',
              style: AppTextStyles.caption,
            ),
          ],
        ),
        const SizedBox(height: AppSpacing.m),
        Row(
          children: [
            for (var slot = 1; slot <= LevelPhoto.slotsPerLevel; slot++) ...[
              if (slot > 1) const SizedBox(width: AppSpacing.m),
              _Slot(
                photo: photos.at(level, slot),
                label: '레벨 $level $slot번째 칸',
                onTapPhoto: onTapPhoto,
                onTapEmpty: onTapEmpty,
              ),
            ],
          ],
        ),
      ],
    );
  }
}

class _Slot extends StatelessWidget {
  const _Slot({
    required this.photo,
    required this.label,
    required this.onTapPhoto,
    required this.onTapEmpty,
  });

  final LevelPhoto? photo;
  final String label;
  final ValueChanged<LevelPhoto> onTapPhoto;
  final VoidCallback onTapEmpty;

  @override
  Widget build(BuildContext context) {
    final p = photo;
    const size = LevelPhotoRow.slotSize;
    return Semantics(
      button: true,
      label: p == null ? '$label, 사진 추가' : '$label, 사진 보기',
      child: InkWell(
        borderRadius: BorderRadius.circular(AppRadius.input),
        onTap: p == null ? onTapEmpty : () => onTapPhoto(p),
        child: p == null
            ? Container(
                width: size,
                height: size,
                decoration: BoxDecoration(
                  color: AppColors.surfaceMuted,
                  borderRadius: BorderRadius.circular(AppRadius.input),
                  border: Border.all(color: AppColors.borderLight),
                ),
                child: const Icon(Icons.add, color: AppColors.textHelper),
              )
            : PhotoThumb(url: p.thumbUrl, size: size),
      ),
    );
  }
}
