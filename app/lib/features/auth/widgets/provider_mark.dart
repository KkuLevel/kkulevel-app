import 'package:material_ui/material_ui.dart';

import '../../../core/theme/app_theme.dart';
import '../data/auth_user.dart';

/// 소셜 제공자 로고 자리. Figma 와이어프레임처럼 회색 원이에요.
///
/// TODO(design): 카카오·구글 로고와 공식 로그인 버튼 가이드(배경색, 문구)에 맞춰 교체.
class ProviderMark extends StatelessWidget {
  const ProviderMark({super.key, required this.provider, this.size = 20});

  final SocialProvider provider;
  final double size;

  @override
  Widget build(BuildContext context) {
    return ExcludeSemantics(
      child: SizedBox.square(
        dimension: size,
        child: const DecoratedBox(
          decoration: BoxDecoration(
            color: AppColors.iconPlaceholder,
            shape: BoxShape.circle,
          ),
        ),
      ),
    );
  }
}
