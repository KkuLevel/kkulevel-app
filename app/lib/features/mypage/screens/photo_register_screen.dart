import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../shared/widgets/placeholder_screen.dart';

/// 08-D 사진 등록 (레벨 확인)
class PhotoRegisterScreen extends StatelessWidget {
  const PhotoRegisterScreen({super.key});

  @override
  Widget build(BuildContext context) {
    // TODO: 화면 구현 (placeholder)
    return PlaceholderScreen(
      route: AppRoute.photoRegister,
      note: '담당 손의권 · 레벨 확인 후 저장. 3장이 다 차 있으면 교체할 칸 선택.',
      links: const [PlaceholderLink('저장', AppRoute.photoManage, replace: true)],
    );
  }
}
