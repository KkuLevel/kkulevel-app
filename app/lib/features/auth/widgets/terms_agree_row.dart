import 'package:material_ui/material_ui.dart';

import '../../../core/theme/app_theme.dart';

/// (필수) 약관 동의 체크 (01-B, 01-C). 글자를 눌러도 체크돼요.
class TermsAgreeRow extends StatelessWidget {
  const TermsAgreeRow({
    super.key,
    required this.value,
    required this.onChanged,
  });

  static const label = '(필수) 서비스 이용약관 및 개인정보 처리방침 동의';

  final bool value;
  final ValueChanged<bool>? onChanged;

  @override
  Widget build(BuildContext context) {
    // TODO(legal): 약관·개인정보 처리방침 전문 보기 링크 추가 (auth-contract Q5).
    return InkWell(
      onTap: onChanged == null ? null : () => onChanged!(!value),
      borderRadius: BorderRadius.circular(AppRadius.badge),
      child: Padding(
        padding: const EdgeInsets.symmetric(vertical: AppSpacing.xs),
        child: Row(
          children: [
            SizedBox.square(
              dimension: 20,
              child: Checkbox(
                value: value,
                onChanged: onChanged == null
                    ? null
                    : (v) => onChanged!(v ?? false),
                activeColor: AppColors.primary,
                side: const BorderSide(
                  color: AppColors.textDisabled,
                  width: 1.5,
                ),
                shape: RoundedRectangleBorder(
                  borderRadius: BorderRadius.circular(4),
                ),
                materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
                visualDensity: VisualDensity.compact,
              ),
            ),
            const SizedBox(width: 10),
            Expanded(
              child: Text(
                label,
                style: AppTextStyles.caption.copyWith(
                  color: AppColors.textSecondary,
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}
