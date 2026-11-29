import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../core/theme/app_theme.dart';
import '../../../shared/appointment/appointment.dart';
import '../../../shared/feedback/pending_feedback.dart';
import '../../../shared/feedback/pending_feedback_provider.dart';

/// 03 상단 배너 (Figma 03 `Feedback Banner`): 피드백을 안 남긴 지난 약속 중 가장 최근 것 하나를 보여 주고,
/// 누르면 07-B로 가요. `GET /feedback/pending`은 최근 약속부터 와요.
///
/// 남길 약속이 없거나 목록을 못 불러왔으면 아무것도 그리지 않아요. 배너 때문에 홈 목록이 막히지 않게 해요.
/// 07-B에서 제출하면 대기 목록을 다시 불러서(#89) 배너가 다음 약속으로 바뀌거나 사라져요.
class FeedbackBanner extends ConsumerWidget {
  const FeedbackBanner({super.key, this.now});

  /// "오늘"·"어제"를 고르는 기준. 테스트에서 고정해요.
  final DateTime? now;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final pending = ref.watch(pendingFeedbacksProvider).value;
    if (pending == null || pending.isEmpty) return const SizedBox.shrink();
    final item = pending.first;
    return Padding(
      padding: const EdgeInsets.only(bottom: AppSpacing.xxl),
      child: Material(
        color: AppColors.surfaceMuted,
        borderRadius: BorderRadius.circular(AppRadius.button),
        clipBehavior: Clip.antiAlias,
        child: InkWell(
          onTap: () => context.pushRoute(
            AppRoute.feedback,
            params: {'appointmentId': '${item.appointmentId}'},
          ),
          child: Padding(
            padding: const EdgeInsets.symmetric(
              horizontal: AppSpacing.l,
              vertical: AppSpacing.m,
            ),
            child: Row(
              children: [
                Expanded(
                  child: Text(
                    feedbackBannerText(item, now ?? DateTime.now()),
                    style: AppTextStyles.caption.copyWith(
                      color: AppColors.textSecondary,
                    ),
                    maxLines: 2,
                    overflow: TextOverflow.ellipsis,
                  ),
                ),
                const SizedBox(width: AppSpacing.s),
                const Icon(
                  Icons.chevron_right,
                  size: 20,
                  color: AppColors.textPlaceholder,
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

/// "어제 '을지로 저녁' 어땠어요? 피드백 남기기". 날짜는 오늘·어제면 그 말로, 그 전이면 "11.21 (토)"로 써요.
String feedbackBannerText(PendingFeedback item, DateTime now) =>
    "${_dayLabel(item.startsAt, now)} '${item.title}' 어땠어요? 피드백 남기기";

String _dayLabel(DateTime startsAt, DateTime now) {
  final s = startsAt.toLocal();
  final n = now.toLocal();
  // 날짜만 비교해요. UTC로 만들어 서머타임이 있는 지역에서도 하루가 23시간이 되지 않게 해요
  final days = DateTime.utc(
    n.year,
    n.month,
    n.day,
  ).difference(DateTime.utc(s.year, s.month, s.day)).inDays;
  return switch (days) {
    0 => '오늘',
    1 => '어제',
    _ => formatAppointmentDate(startsAt),
  };
}
