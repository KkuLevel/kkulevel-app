import 'package:material_ui/material_ui.dart';

import '../../core/theme/app_theme.dart';

/// 꾸밈 레벨 1~5 슬라이더 (Figma `WF/Slider` + 02 화면의 눈금·양 끝 문구).
///
/// - [value]가 `null`이면 "아직 고르지 않음" 상태예요. 트랙이 전부 연한 색이고 손잡이가 없어요.
///   트랙을 누르거나 끌면 그 위치의 레벨이 선택돼요.
/// - 값은 1~5 정수로만 움직여요 (PLAN §3 꾸밈 척도).
///
/// ```dart
/// LevelSlider(
///   value: _level,               // int? — 처음엔 null
///   onChanged: (v) => setState(() => _level = v),
///   startLabel: '집 앞 편의점',
///   endLabel: '꾸꾸꾸꾸꾸',
/// )
/// ```
///
/// Figma 02 화면은 1~10 눈금이지만 회의에서 1~5로 확정돼서 5칸으로 만들었어요.
class LevelSlider extends StatelessWidget {
  const LevelSlider({
    super.key,
    required this.value,
    required this.onChanged,
    this.min = 1,
    this.max = 5,
    this.showTicks = true,
    this.startLabel,
    this.endLabel,
  }) : assert(value == null || (value >= min && value <= max));

  final int? value;

  /// `null`이면 비활성 (눌러도 반응 없음).
  final ValueChanged<int>? onChanged;
  final int min;
  final int max;

  /// 트랙 아래 숫자 눈금 (선택된 숫자는 굵게).
  final bool showTicks;

  /// 눈금 아래 왼쪽·오른쪽 끝 설명 문구.
  final String? startLabel;
  final String? endLabel;

  static const _thumb = AppSizes.sliderThumbRadius;

  @override
  Widget build(BuildContext context) {
    final steps = max - min;
    return Semantics(
      slider: true,
      label: '꾸밈 레벨',
      value: value == null ? '선택 안 함' : '$value',
      increasedValue: _semanticNext(1),
      decreasedValue: _semanticNext(-1),
      onIncrease: _canStep(1) ? () => onChanged!(_stepFrom(1)) : null,
      onDecrease: _canStep(-1) ? () => onChanged!(_stepFrom(-1)) : null,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        mainAxisSize: MainAxisSize.min,
        children: [
          LayoutBuilder(
            builder: (context, constraints) {
              final width = constraints.maxWidth;
              int levelAt(double dx) {
                final usable = width - _thumb * 2;
                final t = ((dx - _thumb) / usable).clamp(0.0, 1.0);
                return min + (t * steps).round();
              }

              void select(double dx) {
                final next = levelAt(dx);
                if (next != value) onChanged?.call(next);
              }

              return GestureDetector(
                behavior: HitTestBehavior.opaque,
                onTapDown: onChanged == null
                    ? null
                    : (d) => select(d.localPosition.dx),
                onHorizontalDragStart: onChanged == null
                    ? null
                    : (d) => select(d.localPosition.dx),
                onHorizontalDragUpdate: onChanged == null
                    ? null
                    : (d) => select(d.localPosition.dx),
                child: SizedBox(
                  height: 40,
                  width: width,
                  child: CustomPaint(
                    painter: _LevelSliderPainter(
                      fraction: value == null ? null : (value! - min) / steps,
                      enabled: onChanged != null,
                    ),
                  ),
                ),
              );
            },
          ),
          if (showTicks) ...[
            const SizedBox(height: AppSpacing.xxs),
            Padding(
              // 눈금 숫자가 손잡이 중심 아래에 오도록 thumb 반지름만큼 안쪽에서 시작해요.
              padding: const EdgeInsets.symmetric(horizontal: _thumb - 4),
              child: Row(
                mainAxisAlignment: MainAxisAlignment.spaceBetween,
                children: [
                  for (var level = min; level <= max; level++)
                    SizedBox(
                      width: 8,
                      child: Text(
                        '$level',
                        textAlign: TextAlign.center,
                        softWrap: false,
                        overflow: TextOverflow.visible,
                        style: level == value
                            ? AppTextStyles.tick.copyWith(
                                fontWeight: FontWeight.w700,
                                color: AppColors.textPrimary,
                              )
                            : AppTextStyles.tick,
                      ),
                    ),
                ],
              ),
            ),
          ],
          if (startLabel != null || endLabel != null) ...[
            const SizedBox(height: AppSpacing.xxs),
            Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Text(startLabel ?? '', style: AppTextStyles.helper),
                Text(endLabel ?? '', style: AppTextStyles.helper),
              ],
            ),
          ],
        ],
      ),
    );
  }

  /// 값이 없을 때 키보드·스크린리더로 올리면 가운데 값부터 시작해요.
  int _stepFrom(int delta) =>
      value == null ? (min + max) ~/ 2 : (value! + delta).clamp(min, max);

  bool _canStep(int delta) =>
      onChanged != null && (value == null || _stepFrom(delta) != value);

  String? _semanticNext(int delta) =>
      _canStep(delta) ? '${_stepFrom(delta)}' : null;
}

class _LevelSliderPainter extends CustomPainter {
  _LevelSliderPainter({required this.fraction, required this.enabled});

  /// 0.0~1.0. `null`이면 값 없음.
  final double? fraction;
  final bool enabled;

  @override
  void paint(Canvas canvas, Size size) {
    const r = AppSizes.sliderThumbRadius;
    const track = AppSizes.sliderTrack;
    final cy = size.height / 2;
    final left = r;
    final right = size.width - r;
    final trackRect = RRect.fromLTRBR(
      left,
      cy - track / 2,
      right,
      cy + track / 2,
      const Radius.circular(track / 2),
    );

    canvas.drawRRect(trackRect, Paint()..color = AppColors.borderLight);
    if (fraction == null) return;

    final cx = left + (right - left) * fraction!;
    final active = enabled ? AppColors.primary : AppColors.primaryDisabled;
    canvas.drawRRect(
      RRect.fromLTRBR(
        left,
        cy - track / 2,
        cx,
        cy + track / 2,
        const Radius.circular(track / 2),
      ),
      Paint()..color = active,
    );

    // Figma: drop shadow y=2, blur 6, 15% 검정.
    final center = Offset(cx, cy);
    canvas.drawCircle(
      center.translate(0, 2),
      r,
      Paint()
        ..color = const Color(0x26000000)
        ..maskFilter = const MaskFilter.blur(BlurStyle.normal, 3),
    );
    canvas.drawCircle(center, r, Paint()..color = AppColors.surface);
    canvas.drawCircle(
      center,
      r - 1,
      Paint()
        ..color = active
        ..style = PaintingStyle.stroke
        ..strokeWidth = 2,
    );
  }

  @override
  bool shouldRepaint(_LevelSliderPainter old) =>
      old.fraction != fraction || old.enabled != enabled;
}
