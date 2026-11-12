import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../shared/widgets/placeholder_screen.dart';

/// 07-B 약속 후 피드백
class FeedbackScreen extends StatelessWidget {
  const FeedbackScreen({super.key, required this.appointmentId});

  final int appointmentId;

  @override
  Widget build(BuildContext context) {
    // TODO: 화면 구현 (placeholder)
    return PlaceholderScreen(
      route: AppRoute.feedback,
      appointmentId: appointmentId,
      note: '담당 손의권 · "만나 보니, 상대들은 나보다…" 더/비슷/덜. 07-A 피드백 푸시를 탭하면 여기로.',
      links: const [PlaceholderLink('제출', AppRoute.home, replace: true)],
    );
  }
}
