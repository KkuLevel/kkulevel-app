import 'package:material_ui/material_ui.dart';

import '../../../core/theme/app_theme.dart';

/// 02-9 스케일 요약 카드: "같은 착장을 다른 사람보다 평균 1.5점 낮게 주는 편이에요".
class ScaleSummaryCard extends StatelessWidget {
  const ScaleSummaryCard({super.key, required this.meanOffset});

  /// 기준보다 평균 몇 점 높게(+)·낮게(-) 줬는지.
  final double meanOffset;

  /// 차이가 이보다 작으면 "평균과 비슷하게"라고 해요.
  static const similarThreshold = 0.25;

  /// 1~5 척도에서 나올 수 있는 가장 큰 차이. 막대 양 끝이에요.
  static const maxOffset = 4.0;

  bool get _similar => meanOffset.abs() < similarThreshold;

  String get _valueText {
    if (_similar) return '평균과 비슷하게';
    final rounded = (meanOffset.abs() * 10).round() / 10;
    final number = rounded == rounded.roundToDouble()
        ? rounded.toInt().toString()
        : rounded.toString();
    return '평균 $number점 ${meanOffset < 0 ? '낮게' : '높게'}';
  }

  String get _explanation {
    if (_similar) return '→ 다른 사람들과 비슷한 눈으로 꾸밈 정도를 보고 있어요';
    return meanOffset < 0
        ? '→ 남들이 "꽤 꾸몄다"고 할 옷도 나에겐 평범한 외출일 수 있어요'
        : '→ 남들이 평범하다고 할 옷도 나에겐 꽤 꾸민 외출일 수 있어요';
  }

  @override
  Widget build(BuildContext context) {
    return DecoratedBox(
      decoration: BoxDecoration(
        color: AppColors.surfaceSubtle,
        borderRadius: BorderRadius.circular(AppRadius.card),
      ),
      child: Padding(
        padding: const EdgeInsets.all(18),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const Text('같은 착장을 다른 사람보다', style: AppTextStyles.caption),
            const SizedBox(height: AppSpacing.l),
            Text.rich(
              TextSpan(
                text: _valueText,
                style: AppTextStyles.title,
                children: [
                  TextSpan(
                    text: '  주는 편이에요',
                    style: AppTextStyles.lead.copyWith(
                      color: AppColors.textSecondary,
                    ),
                  ),
                ],
              ),
            ),
            const SizedBox(height: AppSpacing.l),
            _ScaleBar(
              position: (meanOffset / maxOffset).clamp(-1.0, 1.0),
              semanticLabel: '$_valueText 주는 편',
            ),
            const SizedBox(height: AppSpacing.l),
            Text(
              _explanation,
              style: AppTextStyles.caption.copyWith(
                fontWeight: FontWeight.w500,
                color: AppColors.textSecondary,
              ),
            ),
          ],
        ),
      ),
    );
  }
}

/// 가운데가 평균, [position](-1~1)이 나. 왼쪽이 "덜 꾸민 걸로 봄".
class _ScaleBar extends StatelessWidget {
  const _ScaleBar({required this.position, required this.semanticLabel});

  final double position;
  final String semanticLabel;

  static const _height = 74.0;
  static const _dot = 16.0;
  static const _trackTop = 24.0;
  static const _track = 6.0;
  static const _labelWidth = 40.0;

  @override
  Widget build(BuildContext context) {
    return Semantics(
      label: semanticLabel,
      child: ExcludeSemantics(
        child: LayoutBuilder(
          builder: (context, constraints) {
            final width = constraints.maxWidth;
            final average = width / 2;
            final me = average + position * (average - _dot / 2);
            const dotTop = _trackTop + _track / 2 - _dot / 2;
            // '나'는 점 바로 아래, 양 끝 문구는 그 아래 줄에 둬서 차이가 커도 겹치지 않게 해요
            const meLabelTop = 40.0;
            const endLabelTop = 58.0;
            return SizedBox(
              height: _height,
              child: Stack(
                clipBehavior: Clip.none,
                children: [
                  Positioned(
                    left: 0,
                    right: 0,
                    top: _trackTop,
                    height: _track,
                    child: DecoratedBox(
                      decoration: BoxDecoration(
                        color: AppColors.borderLight,
                        borderRadius: BorderRadius.circular(_track / 2),
                      ),
                    ),
                  ),
                  const Positioned(
                    left: 0,
                    top: endLabelTop,
                    child: Text('덜 꾸민 걸로 봄', style: AppTextStyles.tick),
                  ),
                  const Positioned(
                    right: 0,
                    top: endLabelTop,
                    child: Text('더 꾸민 걸로 봄', style: AppTextStyles.tick),
                  ),
                  _label(
                    center: average,
                    width: width,
                    top: 0,
                    text: '평균',
                    style: AppTextStyles.helper.copyWith(
                      color: AppColors.textMeta,
                    ),
                  ),
                  _dotAt(center: average, top: dotTop, filled: false),
                  _dotAt(center: me, top: dotTop, filled: true),
                  _label(
                    center: me,
                    width: width,
                    top: meLabelTop,
                    text: '나',
                    style: AppTextStyles.helper.copyWith(
                      color: AppColors.textPrimary,
                      fontWeight: FontWeight.w700,
                    ),
                  ),
                ],
              ),
            );
          },
        ),
      ),
    );
  }

  Widget _dotAt({
    required double center,
    required double top,
    required bool filled,
  }) => Positioned(
    left: center - _dot / 2,
    top: top,
    width: _dot,
    height: _dot,
    child: DecoratedBox(
      decoration: BoxDecoration(
        shape: BoxShape.circle,
        color: filled ? AppColors.primary : AppColors.surface,
        border: Border.all(color: AppColors.primary, width: 2),
      ),
    ),
  );

  /// [center] 아래 가운데 정렬 글자. 막대 끝에서도 카드 밖으로 나가지 않게 [width] 안으로 맞춰요.
  Widget _label({
    required double center,
    required double width,
    required double top,
    required String text,
    required TextStyle style,
  }) => Positioned(
    left: (center - _labelWidth / 2).clamp(0.0, width - _labelWidth),
    top: top,
    width: _labelWidth,
    child: Text(text, textAlign: TextAlign.center, style: style),
  );
}
