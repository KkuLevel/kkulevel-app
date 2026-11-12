import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/theme/app_theme.dart';

/// 라벨 + 입력칸 + 도움말 (Figma `WF/Input`).
///
/// ```dart
/// AppTextField(
///   label: '이메일',
///   hint: 'example@cau.ac.kr',
///   helper: '로그인에 사용할 이메일',
///   controller: _emailController,
///   keyboardType: TextInputType.emailAddress,
/// )
/// ```
/// [errorText]가 있으면 도움말 자리에 빨간 글자로 보여요.
class AppTextField extends StatelessWidget {
  const AppTextField({
    super.key,
    this.label,
    this.hint,
    this.helper,
    this.errorText,
    this.controller,
    this.onChanged,
    this.onSubmitted,
    this.keyboardType,
    this.textInputAction,
    this.obscureText = false,
    this.enabled = true,
    this.autofocus = false,
    this.maxLength,
    this.inputFormatters,
  });

  final String? label;
  final String? hint;
  final String? helper;
  final String? errorText;
  final TextEditingController? controller;
  final ValueChanged<String>? onChanged;
  final ValueChanged<String>? onSubmitted;
  final TextInputType? keyboardType;
  final TextInputAction? textInputAction;
  final bool obscureText;
  final bool enabled;
  final bool autofocus;
  final int? maxLength;
  final List<TextInputFormatter>? inputFormatters;

  @override
  Widget build(BuildContext context) {
    final bottomText = errorText ?? helper;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      mainAxisSize: MainAxisSize.min,
      children: [
        if (label != null) ...[
          Text(label!, style: AppTextStyles.label),
          const SizedBox(height: AppSpacing.s),
        ],
        TextField(
          controller: controller,
          onChanged: onChanged,
          onSubmitted: onSubmitted,
          keyboardType: keyboardType,
          textInputAction: textInputAction,
          obscureText: obscureText,
          enabled: enabled,
          autofocus: autofocus,
          maxLength: maxLength,
          inputFormatters: inputFormatters,
          style: AppTextStyles.input,
          decoration: InputDecoration(
            hintText: hint,
            counterText: '',
            // 테두리만 빨갛게 하고 문구는 아래 Text로 직접 그려요 (Figma 레이아웃 유지).
            error: errorText == null ? null : const SizedBox.shrink(),
            constraints: const BoxConstraints(minHeight: AppSizes.inputHeight),
          ),
        ),
        if (bottomText != null) ...[
          const SizedBox(height: AppSpacing.s),
          Text(
            bottomText,
            style: errorText != null
                ? AppTextStyles.helper.copyWith(color: AppColors.error)
                : AppTextStyles.helper,
          ),
        ],
      ],
    );
  }
}
