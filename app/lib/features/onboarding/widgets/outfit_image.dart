import 'package:material_ui/material_ui.dart';

import '../../../core/theme/app_theme.dart';

/// 이미지 자리 (Figma 와이어프레임의 X 박스 + 가운데 라벨).
///
/// 02-0 일러스트, 02 착장 이미지가 아직 없거나 불러오지 못했을 때 써요.
class ImagePlaceholder extends StatelessWidget {
  const ImagePlaceholder({
    super.key,
    required this.height,
    this.title,
    this.subtitle,
  });

  final double height;
  final String? title;
  final String? subtitle;

  @override
  Widget build(BuildContext context) {
    return ClipRRect(
      borderRadius: BorderRadius.circular(AppRadius.image),
      child: SizedBox(
        height: height,
        width: double.infinity,
        child: Stack(
          fit: StackFit.expand,
          children: [
            const ColoredBox(color: AppColors.surfaceMuted),
            CustomPaint(painter: _CrossPainter()),
            if (title != null)
              Center(
                child: DecoratedBox(
                  decoration: BoxDecoration(
                    color: AppColors.surfaceMuted,
                    borderRadius: BorderRadius.circular(AppSpacing.m),
                  ),
                  child: Padding(
                    padding: const EdgeInsets.symmetric(
                      horizontal: AppSpacing.l,
                      vertical: AppSpacing.s,
                    ),
                    child: Column(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        Text(
                          title!,
                          style: AppTextStyles.body.copyWith(
                            fontWeight: FontWeight.w500,
                            color: AppColors.textHelper,
                          ),
                        ),
                        if (subtitle != null) ...[
                          const SizedBox(height: AppSpacing.xxs),
                          Text(
                            subtitle!,
                            style: AppTextStyles.helper.copyWith(
                              color: AppColors.textPlaceholder,
                            ),
                          ),
                        ],
                      ],
                    ),
                  ),
                ),
              ),
          ],
        ),
      ),
    );
  }
}

class _CrossPainter extends CustomPainter {
  @override
  void paint(Canvas canvas, Size size) {
    final paint = Paint()
      ..color = AppColors.border
      ..strokeWidth = 1;
    canvas
      ..drawLine(Offset.zero, Offset(size.width, size.height), paint)
      ..drawLine(Offset(size.width, 0), Offset(0, size.height), paint);
  }

  @override
  bool shouldRepaint(_CrossPainter oldDelegate) => false;
}

/// 02 기준 착장 이미지. 전신이 다 보이도록 잘라내지 않고 맞춰 넣어요.
class OutfitImage extends StatelessWidget {
  const OutfitImage({
    super.key,
    required this.imageUrl,
    required this.semanticLabel,
    this.height = 300,
  });

  final String imageUrl;
  final String semanticLabel;
  final double height;

  static const _placeholderTitle = '착장 이미지';
  static const _placeholderSubtitle = '옷 + 신발, 전신';

  @override
  Widget build(BuildContext context) {
    if (imageUrl.isEmpty) {
      return Semantics(
        label: semanticLabel,
        image: true,
        child: ImagePlaceholder(
          height: height,
          title: _placeholderTitle,
          subtitle: _placeholderSubtitle,
        ),
      );
    }
    return ClipRRect(
      borderRadius: BorderRadius.circular(AppRadius.image),
      child: ColoredBox(
        color: AppColors.surfaceMuted,
        child: Image.network(
          imageUrl,
          height: height,
          width: double.infinity,
          fit: BoxFit.contain,
          semanticLabel: semanticLabel,
          loadingBuilder: (context, child, progress) =>
              progress == null ? child : ImagePlaceholder(height: height),
          errorBuilder: (context, error, stackTrace) => ImagePlaceholder(
            height: height,
            title: _placeholderTitle,
            subtitle: '이미지를 불러오지 못했어요',
          ),
        ),
      ),
    );
  }
}
