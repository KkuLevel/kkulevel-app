import 'package:material_ui/material_ui.dart';

import '../../../core/theme/app_theme.dart';
import '../../../shared/appointment/appointment.dart';
import '../../../shared/widgets/widgets.dart';

/// 홈 카드 상태 3가지 (Figma 03 메모): 결과 나옴 / 내 입력 필요 / 다른 사람 기다림.
enum HomeCardState { resulted, needsMyLevel, waitingOthers }

HomeCardState homeCardState(AppointmentSummary a) => switch (a) {
  AppointmentSummary(status: AppointmentStatus.resulted) ||
  AppointmentSummary(status: AppointmentStatus.done) => HomeCardState.resulted,
  AppointmentSummary(mySubmitted: false) => HomeCardState.needsMyLevel,
  _ => HomeCardState.waitingOthers,
};

/// 03 홈의 약속 카드 (Figma `WF/Appointment Card`).
class AppointmentCard extends StatelessWidget {
  const AppointmentCard({
    super.key,
    required this.appointment,
    required this.onTap,
  });

  final AppointmentSummary appointment;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final a = appointment;
    final state = homeCardState(a);
    final progress = '${a.submittedCount}/${a.participantCount} 완료';
    return AppCard(
      onTap: onTap,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Expanded(
                child: Text(
                  a.title,
                  style: AppTextStyles.subtitle,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                ),
              ),
              const SizedBox(width: AppSpacing.m),
              if (state == HomeCardState.resulted)
                const AppBadge(label: '결과 나옴')
              else
                const AppBadge.muted(label: '입력 대기'),
            ],
          ),
          const SizedBox(height: AppSpacing.s),
          Text(
            appointmentMeta(a.startsAt, a.place),
            style: AppTextStyles.caption,
          ),
          const SizedBox(height: AppSpacing.m),
          Row(
            children: [
              _Avatars(count: a.participantCount),
              const SizedBox(width: AppSpacing.s),
              Text(
                '참여자 ${a.participantCount}명',
                style: AppTextStyles.caption.copyWith(
                  color: AppColors.textSecondary,
                ),
              ),
            ],
          ),
          const SizedBox(height: AppSpacing.m),
          Text(
            switch (state) {
              HomeCardState.resulted => '결과가 나왔어요',
              HomeCardState.needsMyLevel => '내 입력이 필요해요 · $progress',
              HomeCardState.waitingOthers => '다른 사람 입력 기다리는 중 · $progress',
            },
            style: AppTextStyles.caption.copyWith(
              color: AppColors.textPrimary,
              fontWeight: FontWeight.w500,
            ),
          ),
        ],
      ),
    );
  }
}

/// 겹친 동그라미 (최대 3개). 프로필 사진은 아직 없어요.
class _Avatars extends StatelessWidget {
  const _Avatars({required this.count});

  final int count;

  static const _size = 20.0;
  static const _overlap = 8.0;

  @override
  Widget build(BuildContext context) {
    final shown = count.clamp(1, 3);
    return SizedBox(
      width: _size + (shown - 1) * (_size - _overlap),
      height: _size,
      child: Stack(
        children: [
          for (var i = 0; i < shown; i++)
            Positioned(
              left: i * (_size - _overlap),
              child: Container(
                width: _size,
                height: _size,
                decoration: BoxDecoration(
                  shape: BoxShape.circle,
                  color: AppColors.borderLight,
                  border: Border.all(color: AppColors.surface, width: 1.5),
                ),
              ),
            ),
        ],
      ),
    );
  }
}
