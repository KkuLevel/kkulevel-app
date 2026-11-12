import 'package:material_ui/material_ui.dart';

import '../../core/router/app_route.dart';
import '../../core/theme/app_theme.dart';
import 'app_button.dart';

/// 흐름 확인용 샘플 약속 id. 실제 화면에서는 API 응답의 id를 써요.
const kSampleAppointmentId = '1';

/// placeholder 화면에서 다른 화면으로 가는 버튼 하나.
class PlaceholderLink {
  const PlaceholderLink(this.label, this.route, {this.replace = false});

  final String label;
  final AppRoute route;

  /// `true`면 `go`(스택을 경로대로 다시 만듦), `false`면 `push`(위에 쌓음).
  final bool replace;
}

/// 아직 구현하지 않은 화면. 화면 번호·이름과 다음 화면으로 가는 버튼만 보여요.
///
/// 화면을 구현할 때는 이 위젯을 지우고 실제 UI로 바꿔요.
class PlaceholderScreen extends StatelessWidget {
  const PlaceholderScreen({
    super.key,
    required this.route,
    this.links = const [],
    this.note,
    this.appointmentId,
  });

  final AppRoute route;
  final List<PlaceholderLink> links;

  /// 화면이 할 일 메모 (handoff 문서 요약).
  final String? note;

  /// 경로에서 받은 약속 id (약속 관련 화면만).
  final int? appointmentId;

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: Text(route.title),
        actions: [
          IconButton(
            tooltip: '개발 메뉴',
            icon: const Icon(Icons.widgets_outlined),
            onPressed: () => context.pushRoute(AppRoute.devMenu),
          ),
        ],
      ),
      body: SafeArea(
        child: ListView(
          padding: const EdgeInsets.fromLTRB(
            AppSpacing.screenHorizontal,
            AppSpacing.xxxl,
            AppSpacing.screenHorizontal,
            AppSpacing.screenBottom,
          ),
          children: [
            Text(route.id, style: AppTextStyles.display),
            const SizedBox(height: AppSpacing.xs),
            Text(route.title, style: AppTextStyles.title),
            if (appointmentId != null) ...[
              const SizedBox(height: AppSpacing.m),
              Text(
                'appointmentId = $appointmentId',
                style: AppTextStyles.caption,
              ),
            ],
            if (note != null) ...[
              const SizedBox(height: AppSpacing.l),
              Text(note!, style: AppTextStyles.body),
            ],
            const SizedBox(height: AppSpacing.xxxl),
            for (final link in links) ...[
              AppSecondaryButton(
                label: '${link.label}  →  ${link.route.id}',
                onPressed: () => _open(context, link),
              ),
              const SizedBox(height: AppSpacing.m),
            ],
          ],
        ),
      ),
    );
  }

  void _open(BuildContext context, PlaceholderLink link) {
    final params = link.route.needsAppointmentId
        ? {'appointmentId': '${appointmentId ?? kSampleAppointmentId}'}
        : const <String, String>{};
    if (link.replace) {
      context.goRoute(link.route, params: params);
    } else {
      context.pushRoute(link.route, params: params);
    }
  }
}
