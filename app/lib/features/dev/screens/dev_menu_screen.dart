import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../core/theme/app_theme.dart';
import '../../../shared/widgets/placeholder_screen.dart';

/// 개발 메뉴: 모든 화면으로 바로 가는 목록 + 위젯 데모.
/// 모든 placeholder 화면 오른쪽 위 아이콘으로 들어와요.
class DevMenuScreen extends StatelessWidget {
  const DevMenuScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final screens = AppRoute.values.where(
      (r) => r != AppRoute.devMenu && r != AppRoute.widgetDemo,
    );
    return Scaffold(
      appBar: AppBar(title: Text(AppRoute.devMenu.title)),
      body: ListView(
        children: [
          ListTile(
            leading: const Icon(Icons.widgets_outlined),
            title: Text(
              AppRoute.widgetDemo.title,
              style: AppTextStyles.subtitle,
            ),
            subtitle: const Text('Figma _Components 공통 위젯'),
            trailing: const Icon(Icons.chevron_right),
            onTap: () => context.pushRoute(AppRoute.widgetDemo),
          ),
          const Divider(),
          for (final r in screens)
            ListTile(
              leading: SizedBox(
                width: 48,
                child: Text(r.id, style: AppTextStyles.label),
              ),
              title: Text(r.title),
              trailing: const Icon(Icons.chevron_right),
              onTap: () => context.pushRoute(
                r,
                params: r.needsAppointmentId
                    ? const {'appointmentId': kSampleAppointmentId}
                    : const {},
              ),
            ),
        ],
      ),
    );
  }
}
