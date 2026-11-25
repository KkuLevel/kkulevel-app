import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../core/theme/app_theme.dart';
import '../../../shared/appointment/appointment.dart';
import '../../../shared/appointment/appointment_providers.dart';
import '../../../shared/widgets/widgets.dart';
import '../widgets/appointment_parts.dart';
import '../widgets/appointment_texts.dart';

/// 05-B 제출 후 대기
///
/// 내가 고른 레벨과 입력 현황(제출 여부만)을 보여 줘요. 결과가 나오기 전까지 [레벨 수정하기]가 돼요.
/// 결과가 나오면 결과 푸시를 탭해 06으로 가요. 당겨서 새로고침해도 돼요.
class LevelWaitingScreen extends ConsumerWidget {
  const LevelWaitingScreen({super.key, required this.appointmentId});

  final int appointmentId;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final appointment = ref.watch(appointmentProvider(appointmentId));
    return Scaffold(
      appBar: AppBar(title: const Text('레벨 입력'), centerTitle: false),
      body: AppointmentLoader(
        value: appointment,
        onRetry: () => refreshAppointments(ref, id: appointmentId),
        builder: (a) => _Content(appointment: a),
      ),
    );
  }
}

class _Content extends ConsumerWidget {
  const _Content({required this.appointment});

  final AppointmentDetail appointment;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final resulted = appointment.status == AppointmentStatus.resulted;
    final notice = closedNotice(appointment.status);
    final params = {'appointmentId': '${appointment.id}'};
    final myLevel = appointment.myLevel;
    return Column(
      children: [
        Expanded(
          child: RefreshIndicator(
            onRefresh: () =>
                ref.refresh(appointmentProvider(appointment.id).future),
            child: ListView(
              physics: const AlwaysScrollableScrollPhysics(),
              padding: const EdgeInsets.fromLTRB(
                AppSpacing.screenHorizontal,
                AppSpacing.l,
                AppSpacing.screenHorizontal,
                AppSpacing.xl,
              ),
              children: [
                AppointmentSummaryBar(appointment: appointment),
                const SizedBox(height: 40),
                const Center(child: CheckAvatar(checked: true, size: 56)),
                const SizedBox(height: AppSpacing.xl),
                Text(
                  resulted
                      ? '결과가 나왔어요'
                      : myLevel == null
                      ? '아직 레벨을 내지 않았어요'
                      : '제출했어요',
                  style: AppTextStyles.title,
                  textAlign: TextAlign.center,
                ),
                if (myLevel != null) ...[
                  const SizedBox(height: AppSpacing.m),
                  Center(child: AppBadge.muted(label: '내가 고른 레벨 $myLevel')),
                ],
                const SizedBox(height: AppSpacing.xxxl),
                ParticipantProgress(
                  title: '입력 현황',
                  participants: appointment.participants,
                  showBar: true,
                  footnote:
                      notice ??
                      '참여한 사람이 모두 입력하면 결과가 나와요. 누가 몇 점을 골랐는지는 공개되지 않아요',
                ),
              ],
            ),
          ),
        ),
        BottomActions(
          children: [
            if (resulted)
              AppPrimaryButton(
                label: '결과 보기',
                onPressed: () =>
                    context.goRoute(AppRoute.result, params: params),
              )
            else
              AppPrimaryButton(
                label: '홈으로',
                onPressed: () => context.goRoute(AppRoute.home),
              ),
            if (appointment.isCollecting)
              AppSecondaryButton(
                label: myLevel == null ? '레벨 입력하기' : '레벨 수정하기',
                onPressed: () =>
                    context.goRoute(AppRoute.levelInput, params: params),
              ),
          ],
        ),
      ],
    );
  }
}
