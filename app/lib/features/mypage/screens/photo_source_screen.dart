import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../shared/widgets/placeholder_screen.dart';

/// 08-C 사진 추가 (출처 선택)
class PhotoSourceScreen extends StatelessWidget {
  const PhotoSourceScreen({super.key});

  @override
  Widget build(BuildContext context) {
    // TODO: 화면 구현 (placeholder)
    return PlaceholderScreen(
      route: AppRoute.photoSource,
      note: '담당 손의권 · 카메라 / 앨범 선택. 사진 권한은 처음 1회 OS 팝업.',
      links: const [PlaceholderLink('사진 선택', AppRoute.photoRegister)],
    );
  }
}
