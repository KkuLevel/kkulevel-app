import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../shared/widgets/placeholder_screen.dart';

/// 08-B 레벨 사진 관리
class PhotoManageScreen extends StatelessWidget {
  const PhotoManageScreen({super.key});

  @override
  Widget build(BuildContext context) {
    // TODO: 화면 구현 (placeholder)
    return PlaceholderScreen(
      route: AppRoute.photoManage,
      note: '담당 손의권 · 등록된 사진 보기·교체·삭제·레벨 변경. 디자인은 바텀시트라 나중에 시트로 바꿔도 돼요.',
      links: const [PlaceholderLink('사진 추가 / 교체', AppRoute.photoSource)],
    );
  }
}
