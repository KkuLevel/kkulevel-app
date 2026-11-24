import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/push/push_service.dart';
import '../../../core/router/app_route.dart';
import '../../../core/theme/app_theme.dart';
import '../../../shared/widgets/widgets.dart';

/// 04-C 알림 권한 요청
///
/// OS 팝업 전에 이유를 먼저 설명해요 (soft ask). 첫 약속을 만들거나 참여한 직후 한 번 떠요.
/// 띄울지는 `goToAppointmentAfterJoin`(core/push)이 정해요.
///
/// - [알림 켜기] → OS 팝업 → 허용하면 토큰 등록
/// - [나중에] → 7일 뒤에 다시
///
/// 둘 다 끝나면 [appointmentId]가 있으면 10 약속 상세로, 없으면 이전 화면으로 가요.
class NotificationPermissionScreen extends ConsumerStatefulWidget {
  const NotificationPermissionScreen({super.key, this.appointmentId});

  final int? appointmentId;

  @override
  ConsumerState<NotificationPermissionScreen> createState() =>
      _NotificationPermissionScreenState();
}

class _NotificationPermissionScreenState
    extends ConsumerState<NotificationPermissionScreen> {
  bool _busy = false;

  Future<void> _enable() async {
    setState(() => _busy = true);
    await ref.read(pushServiceProvider).enable();
    _continue();
  }

  Future<void> _later() async {
    setState(() => _busy = true);
    await ref.read(notificationPromptProvider).snooze();
    _continue();
  }

  void _continue() {
    if (!mounted) return;
    final id = widget.appointmentId;
    if (id != null) {
      context.goRoute(
        AppRoute.appointmentDetail,
        params: {'appointmentId': '$id'},
      );
    } else if (context.canPop()) {
      context.pop();
    } else {
      context.goRoute(AppRoute.home);
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: SafeArea(
        child: Padding(
          padding: const EdgeInsets.symmetric(
            horizontal: AppSpacing.screenHorizontal,
            vertical: AppSpacing.xxxl,
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              const Spacer(),
              const Icon(
                Icons.notifications_active_outlined,
                size: 48,
                color: AppColors.textPrimary,
              ),
              const SizedBox(height: AppSpacing.xl),
              const Text('약속 알림을 받아 볼까요?', style: AppTextStyles.title),
              const SizedBox(height: AppSpacing.xl),
              const _Reason(
                icon: Icons.checkroom_outlined,
                text: '모두 레벨을 입력하면 오늘의 꾸밈 레벨을 바로 알려 드려요',
              ),
              const SizedBox(height: AppSpacing.l),
              const _Reason(
                icon: Icons.tune,
                text: '약속 다음 날 만나 본 느낌을 물어봐요. 답할수록 내 기준이 정확해져요',
              ),
              const SizedBox(height: AppSpacing.l),
              const Text(
                '내 레벨과 답변은 다른 사람에게 보이지 않아요. 알림은 휴대폰 설정에서 언제든 끌 수 있어요.',
                style: AppTextStyles.helper,
              ),
              const Spacer(flex: 2),
              AppPrimaryButton(
                label: '알림 켜기',
                isLoading: _busy,
                onPressed: _busy ? null : _enable,
              ),
              const SizedBox(height: AppSpacing.m),
              AppSecondaryButton(
                label: '나중에',
                onPressed: _busy ? null : _later,
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _Reason extends StatelessWidget {
  const _Reason({required this.icon, required this.text});

  final IconData icon;
  final String text;

  @override
  Widget build(BuildContext context) {
    return Row(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Icon(icon, size: 22, color: AppColors.textSecondary),
        const SizedBox(width: AppSpacing.m),
        Expanded(child: Text(text, style: AppTextStyles.body)),
      ],
    );
  }
}
