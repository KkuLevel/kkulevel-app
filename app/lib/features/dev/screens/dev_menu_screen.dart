import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/push/push_service.dart';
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
          const _PushTokenTile(),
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

/// 이 기기의 FCM 토큰. Firebase 콘솔 → Messaging → 테스트 메시지 전송에 붙여 넣어요.
class _PushTokenTile extends ConsumerWidget {
  const _PushTokenTile();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return FutureBuilder<String?>(
      future: ref.read(pushServiceProvider).currentToken(),
      builder: (context, snapshot) {
        final token = snapshot.data;
        return ListTile(
          leading: const Icon(Icons.notifications_outlined),
          title: const Text('FCM 토큰', style: AppTextStyles.subtitle),
          subtitle: Text(
            switch (snapshot.connectionState) {
              ConnectionState.done when token != null => token,
              ConnectionState.done => '토큰 없음 (Firebase 미설정 또는 권한 없음)',
              _ => '불러오는 중…',
            },
            maxLines: 2,
            overflow: TextOverflow.ellipsis,
          ),
          trailing: token == null ? null : const Icon(Icons.copy),
          onTap: token == null
              ? null
              : () async {
                  await Clipboard.setData(ClipboardData(text: token));
                  if (context.mounted) {
                    ScaffoldMessenger.of(
                      context,
                    ).showSnackBar(const SnackBar(content: Text('토큰을 복사했어요')));
                  }
                },
        );
      },
    );
  }
}
