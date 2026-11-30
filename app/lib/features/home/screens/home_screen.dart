import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/api/api_exception.dart';
import '../../../core/router/app_route.dart';
import '../../../core/theme/app_theme.dart';
import '../../../shared/appointment/appointment.dart';
import '../../../shared/appointment/appointment_providers.dart';
import '../../../shared/feedback/pending_feedback_provider.dart';
import '../../../shared/widgets/widgets.dart';
import '../widgets/appointment_card.dart';
import '../widgets/feedback_banner.dart';

/// 03 홈
///
/// 내가 참여 중인 약속 카드 목록이에요. 카드를 누르면 결과가 나온 약속은 06 결과,
/// 내가 아직 안 냈으면 05 레벨 입력, 냈으면 05-B 대기로 가요.
/// [+]로 04 약속 만들기 또는 04-B 초대 코드 입장을 골라요.
/// 피드백을 안 남긴 지난 약속이 있으면 목록 맨 위에 배너를 띄우고, 누르면 07-B로 가요 ([FeedbackBanner]).
class HomeScreen extends ConsumerWidget {
  const HomeScreen({super.key, this.now});

  /// 다가오는 약속과 지난 약속을 나누는 기준. 테스트에서 고정해요.
  final DateTime? now;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final appointments = ref.watch(myAppointmentsProvider);
    return Scaffold(
      floatingActionButton: appointments.value?.isNotEmpty == true
          ? FloatingActionButton(
              onPressed: () => showStartSheet(context),
              backgroundColor: AppColors.primary,
              foregroundColor: AppColors.onPrimary,
              shape: const CircleBorder(),
              tooltip: '약속 추가',
              child: const Icon(Icons.add),
            )
          : null,
      body: SafeArea(
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            const Padding(
              padding: EdgeInsets.fromLTRB(
                AppSpacing.screenHorizontal,
                AppSpacing.xl,
                AppSpacing.screenHorizontal,
                AppSpacing.m,
              ),
              // TODO(design): 오른쪽 종 아이콘(11 알림 목록)은 확장 범위라 뺐어요.
              child: Text('꾸레벨', style: AppTextStyles.title),
            ),
            Expanded(
              child: switch (appointments) {
                AsyncValue(:final value?, hasValue: true) =>
                  value.isEmpty
                      ? const _EmptyState()
                      : _AppointmentList(items: value, now: now),
                AsyncValue(:final error?) => _ErrorState(error: error),
                _ => const Center(child: CircularProgressIndicator()),
              },
            ),
          ],
        ),
      ),
    );
  }
}

/// [+]를 누르면 띄우는 시트: 약속 만들기 / 초대 코드로 입장
Future<void> showStartSheet(BuildContext context) => showModalBottomSheet<void>(
  context: context,
  showDragHandle: true,
  builder: (sheetContext) => SafeArea(
    child: Column(
      mainAxisSize: MainAxisSize.min,
      children: [
        ListTile(
          leading: const Icon(Icons.edit_calendar_outlined),
          title: const Text('약속 만들기'),
          onTap: () {
            Navigator.of(sheetContext).pop();
            context.pushRoute(AppRoute.appointmentCreate);
          },
        ),
        ListTile(
          leading: const Icon(Icons.vpn_key_outlined),
          title: const Text('초대 코드로 입장'),
          onTap: () {
            Navigator.of(sheetContext).pop();
            context.pushRoute(AppRoute.appointmentJoin);
          },
        ),
        const SizedBox(height: AppSpacing.m),
      ],
    ),
  ),
);

class _AppointmentList extends ConsumerWidget {
  const _AppointmentList({required this.items, this.now});

  final List<AppointmentSummary> items;
  final DateTime? now;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final today = now ?? DateTime.now();
    // 서버는 시작 시각 순이에요. 지난 약속은 최근 것부터 아래에 따로 보여 줘요
    final upcoming = items.where((a) => !a.startsAt.isBefore(today)).toList();
    final past = items.where((a) => a.startsAt.isBefore(today)).toList()
      ..sort((a, b) => b.startsAt.compareTo(a.startsAt));

    return RefreshIndicator(
      onRefresh: () {
        // 배너도 같이 다시 불러요. 배너를 못 불러와도 목록 새로고침은 끝나요
        ref.invalidate(pendingFeedbacksProvider);
        return ref.refresh(myAppointmentsProvider.future);
      },
      child: ListView(
        physics: const AlwaysScrollableScrollPhysics(),
        padding: const EdgeInsets.fromLTRB(
          AppSpacing.screenHorizontal,
          AppSpacing.l,
          AppSpacing.screenHorizontal,
          96, // FAB에 마지막 카드가 가리지 않게
        ),
        children: [
          FeedbackBanner(now: now),
          if (upcoming.isNotEmpty) ...[
            _ListHeader(title: '다가오는 약속', count: upcoming.length),
            for (final a in upcoming) _card(context, a),
          ],
          if (past.isNotEmpty) ...[
            if (upcoming.isNotEmpty) const SizedBox(height: AppSpacing.l),
            _ListHeader(title: '지난 약속', count: past.length),
            for (final a in past) _card(context, a),
          ],
        ],
      ),
    );
  }

  Widget _card(BuildContext context, AppointmentSummary a) => Padding(
    padding: const EdgeInsets.only(bottom: AppSpacing.l),
    child: AppointmentCard(
      appointment: a,
      onTap: () => context.pushRoute(
        switch (homeCardState(a)) {
          HomeCardState.resulted => AppRoute.result,
          HomeCardState.needsMyLevel => AppRoute.levelInput,
          HomeCardState.waitingOthers => AppRoute.levelWaiting,
        },
        params: {'appointmentId': '${a.id}'},
      ),
    ),
  );
}

class _ListHeader extends StatelessWidget {
  const _ListHeader({required this.title, required this.count});

  final String title;
  final int count;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.only(bottom: AppSpacing.l),
      child: Row(
        children: [
          Text(title, style: AppTextStyles.subtitle),
          const SizedBox(width: AppSpacing.s),
          Text(
            '$count',
            style: AppTextStyles.subtitle.copyWith(
              color: AppColors.textPlaceholder,
            ),
          ),
        ],
      ),
    );
  }
}

class _EmptyState extends StatelessWidget {
  const _EmptyState();

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.symmetric(
        horizontal: AppSpacing.screenHorizontal,
      ),
      child: Column(
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          const Text('아직 약속이 없어요', style: AppTextStyles.subtitle),
          const SizedBox(height: AppSpacing.m),
          const Text(
            '약속을 만들거나 받은 초대 코드로 들어가 보세요',
            style: AppTextStyles.body,
            textAlign: TextAlign.center,
          ),
          const SizedBox(height: AppSpacing.xxxl),
          AppPrimaryButton(
            label: '첫 약속 만들기',
            onPressed: () => context.pushRoute(AppRoute.appointmentCreate),
          ),
          const SizedBox(height: AppSpacing.m),
          AppSecondaryButton(
            label: '초대 코드로 입장',
            onPressed: () => context.pushRoute(AppRoute.appointmentJoin),
          ),
        ],
      ),
    );
  }
}

class _ErrorState extends ConsumerWidget {
  const _ErrorState({required this.error});

  final Object error;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final network =
        error is ApiException && (error as ApiException).isNetworkError;
    return Center(
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Text(
            network ? '인터넷 연결을 확인해 주세요' : '약속을 불러오지 못했어요',
            style: AppTextStyles.body,
          ),
          const SizedBox(height: AppSpacing.l),
          TextButton(
            onPressed: () => ref.invalidate(myAppointmentsProvider),
            child: const Text('다시 시도'),
          ),
        ],
      ),
    );
  }
}
