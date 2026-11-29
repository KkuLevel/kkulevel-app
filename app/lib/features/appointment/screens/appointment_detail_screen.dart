import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/api/api_exception.dart';
import '../../../core/router/app_route.dart';
import '../../../core/theme/app_theme.dart';
import '../../../shared/appointment/appointment.dart';
import '../../../shared/appointment/appointment_providers.dart';
import '../../../shared/appointment/appointment_repository.dart';
import '../../../shared/widgets/widgets.dart';
import '../data/invite_sharer.dart';
import '../widgets/appointment_form.dart';
import '../widgets/appointment_parts.dart';
import '../widgets/appointment_texts.dart';

/// 10 약속 상세
///
/// 약속 정보, 초대 코드, 참여자 제출 여부를 보여 줘요. 레벨은 내 것만 보여요 (A-8).
/// [수정]·[약속 취소]는 만든 사람에게만 보여요 (A-3). 04 생성과 04-B 참여(04-C를 거친 경우) 뒤에도 여기로 와요.
/// 입력하지 않은 사람이 있어도, 만든 사람은 2명 이상 냈으면 [지금 결과 보기]로 결과를 낼 수 있어요 (C-2, #36).
class AppointmentDetailScreen extends ConsumerWidget {
  const AppointmentDetailScreen({super.key, required this.appointmentId});

  final int appointmentId;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final appointment = ref.watch(appointmentProvider(appointmentId));
    final loaded = appointment.value;
    final canEdit =
        loaded != null &&
        loaded.createdByMe &&
        loaded.status != AppointmentStatus.cancelled;
    return Scaffold(
      appBar: AppBar(
        title: const Text('약속 상세'),
        centerTitle: false,
        actions: [
          if (canEdit)
            TextButton(
              onPressed: () => _openEdit(context, ref, loaded),
              child: const Text('수정'),
            ),
        ],
      ),
      body: AppointmentLoader(
        value: appointment,
        onRetry: () => refreshAppointments(ref, id: appointmentId),
        builder: (a) => _Content(appointment: a),
      ),
    );
  }

  Future<void> _openEdit(
    BuildContext context,
    WidgetRef ref,
    AppointmentDetail appointment,
  ) => showModalBottomSheet<void>(
    context: context,
    isScrollControlled: true,
    useSafeArea: true,
    showDragHandle: true,
    builder: (sheetContext) => Padding(
      // 키보드가 올라와도 저장 버튼이 보이게 해요
      padding: EdgeInsets.only(
        bottom: MediaQuery.viewInsetsOf(sheetContext).bottom,
      ),
      child: SizedBox(
        height: MediaQuery.sizeOf(sheetContext).height * 0.75,
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const Padding(
              padding: EdgeInsets.symmetric(
                horizontal: AppSpacing.screenHorizontal,
              ),
              child: Text('약속 수정', style: AppTextStyles.title),
            ),
            Expanded(
              child: AppointmentForm(
                submitLabel: '저장',
                initialTitle: appointment.title,
                initialStartsAt: appointment.startsAt,
                initialPlace: appointment.place,
                onSubmit: (title, startsAt, place) async {
                  try {
                    await ref
                        .read(appointmentRepositoryProvider)
                        .update(
                          appointment.id,
                          title: title,
                          startsAt: startsAt,
                          place: place,
                        );
                    refreshAppointments(ref, id: appointment.id);
                    if (sheetContext.mounted) Navigator.of(sheetContext).pop();
                  } on ApiException catch (e) {
                    if (sheetContext.mounted) {
                      showAppointmentMessage(
                        sheetContext,
                        appointmentErrorText(e),
                      );
                    }
                  }
                },
              ),
            ),
          ],
        ),
      ),
    ),
  );
}

class _Content extends ConsumerWidget {
  const _Content({required this.appointment});

  final AppointmentDetail appointment;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final a = appointment;
    final names = participantNames(a.participants);
    final notice = closedNotice(a.status);
    final params = {'appointmentId': '${a.id}'};
    return Column(
      children: [
        Expanded(
          child: RefreshIndicator(
            onRefresh: () => ref.refresh(appointmentProvider(a.id).future),
            child: ListView(
              physics: const AlwaysScrollableScrollPhysics(),
              padding: const EdgeInsets.fromLTRB(
                AppSpacing.screenHorizontal,
                AppSpacing.l,
                AppSpacing.screenHorizontal,
                AppSpacing.xl,
              ),
              children: [
                Text(a.title, style: AppTextStyles.title),
                const SizedBox(height: AppSpacing.l),
                InfoRow(
                  label: '날짜',
                  value: formatAppointmentDateTime(a.startsAt),
                ),
                if (a.place != null) InfoRow(label: '장소', value: a.place!),
                if (notice != null) InfoRow(label: '상태', value: notice),
                if (a.isCollecting) ...[
                  const SizedBox(height: AppSpacing.xxl),
                  _InviteCodeCard(appointment: a),
                ],
                const SizedBox(height: AppSpacing.xxl),
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    Text(
                      '참여자 ${a.participantCount}',
                      style: AppTextStyles.subtitle,
                    ),
                    Text(
                      '${a.submittedCount}/${a.participantCount} 입력 완료',
                      style: AppTextStyles.caption,
                    ),
                  ],
                ),
                const SizedBox(height: AppSpacing.m),
                for (var i = 0; i < a.participants.length; i++)
                  _ParticipantRow(
                    name: a.participants[i].isMe && a.participants[i].isCreator
                        ? '나 (만든 사람)'
                        : names[i],
                    submitted: a.participants[i].submitted,
                    myLevel: a.participants[i].isMe ? a.myLevel : null,
                    isLast: i == a.participants.length - 1,
                  ),
              ],
            ),
          ),
        ),
        BottomActions(
          children: [
            switch (a.status) {
              AppointmentStatus.collecting when !a.mySubmitted =>
                AppPrimaryButton(
                  label: '레벨 입력하기',
                  onPressed: () =>
                      context.pushRoute(AppRoute.levelInput, params: params),
                ),
              AppointmentStatus.collecting => AppSecondaryButton(
                label: '내 레벨 다시 입력',
                onPressed: () =>
                    context.pushRoute(AppRoute.levelInput, params: params),
              ),
              AppointmentStatus.resulted ||
              AppointmentStatus.done => AppPrimaryButton(
                label: '결과 보기',
                onPressed: () =>
                    context.pushRoute(AppRoute.result, params: params),
              ),
              AppointmentStatus.cancelled => AppSecondaryButton(
                label: '홈으로',
                onPressed: () => context.goRoute(AppRoute.home),
              ),
            },
            if (_canClose(a)) _CloseResultButton(appointment: a),
            if (a.createdByMe && a.status != AppointmentStatus.cancelled)
              TextButton(
                onPressed: () => _confirmCancel(context, ref, a.id),
                style: TextButton.styleFrom(foregroundColor: AppColors.error),
                child: const Text('약속 취소'),
              ),
          ],
        ),
      ],
    );
  }

  /// 만든 사람이고, 입력받는 중이고, 2명 이상 냈을 때. 서버도 같은 조건으로 막아요 (#82).
  static bool _canClose(AppointmentDetail a) =>
      a.createdByMe &&
      a.status == AppointmentStatus.collecting &&
      a.submittedCount >= 2;

  Future<void> _confirmCancel(
    BuildContext context,
    WidgetRef ref,
    int id,
  ) async {
    final ok = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: const Text('약속을 취소할까요?'),
        content: const Text('참여자 모두의 약속 목록에서 사라지고, 되돌릴 수 없어요.'),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(dialogContext).pop(false),
            child: const Text('그만두기'),
          ),
          TextButton(
            onPressed: () => Navigator.of(dialogContext).pop(true),
            style: TextButton.styleFrom(foregroundColor: AppColors.error),
            child: const Text('약속 취소'),
          ),
        ],
      ),
    );
    if (ok != true) return;
    try {
      await ref.read(appointmentRepositoryProvider).cancel(id);
      refreshAppointments(ref, id: id);
      if (context.mounted) {
        showAppointmentMessage(context, '약속을 취소했어요');
        context.goRoute(AppRoute.home);
      }
    } on ApiException catch (e) {
      // 그사이 상태가 바뀌었을 수 있어서(예: 이미 취소됨) 다시 불러요
      refreshAppointments(ref, id: id);
      if (context.mounted) {
        showAppointmentMessage(context, appointmentErrorText(e));
      }
    }
  }
}

/// [지금 결과 보기] (C-2, #36). 만든 사람이 확인창에서 [결과 내기]를 누르면 레벨을 낸 사람만으로 결과를 내고 06으로 가요.
/// 요청 중에는 다시 누를 수 없어요.
class _CloseResultButton extends ConsumerStatefulWidget {
  const _CloseResultButton({required this.appointment});

  final AppointmentDetail appointment;

  @override
  ConsumerState<_CloseResultButton> createState() => _CloseResultButtonState();
}

class _CloseResultButtonState extends ConsumerState<_CloseResultButton> {
  var _closing = false;

  @override
  Widget build(BuildContext context) => AppSecondaryButton(
    label: '지금 결과 보기',
    onPressed: _closing ? null : _confirmClose,
  );

  Future<void> _confirmClose() async {
    final a = widget.appointment;
    final waiting = a.participantCount - a.submittedCount;
    final ok = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: const Text('지금 결과를 낼까요?'),
        content: Text(
          waiting > 0
              ? '아직 입력하지 않은 $waiting명은 결과 레벨 없이 끝나요. 이후에는 레벨을 고칠 수 없어요.'
              : '이후에는 레벨을 고칠 수 없어요.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(dialogContext).pop(false),
            child: const Text('그만두기'),
          ),
          TextButton(
            onPressed: () => Navigator.of(dialogContext).pop(true),
            child: const Text('결과 내기'),
          ),
        ],
      ),
    );
    if (ok != true || !mounted) return;
    // 응답 전에 상세 화면을 떠나도 앱의 약속 상태는 갱신해요.
    final container = ProviderScope.containerOf(context);
    setState(() => _closing = true);
    try {
      await ref.read(appointmentRepositoryProvider).close(a.id);
      container.invalidate(myAppointmentsProvider);
      container.invalidate(appointmentProvider(a.id));
      if (mounted) {
        context.pushRoute(
          AppRoute.result,
          params: {'appointmentId': '${a.id}'},
        );
      }
    } on ApiException catch (e) {
      // 10을 연 뒤 다른 참여자가 마지막으로 내서 자동으로 결과가 나왔으면 409 APPOINTMENT_NOT_COLLECTING이 와요.
      // 다시 불러서 10이 [결과 보기]로 바뀌게 해요
      container.invalidate(myAppointmentsProvider);
      container.invalidate(appointmentProvider(a.id));
      if (mounted) showAppointmentMessage(context, appointmentErrorText(e));
    } finally {
      if (mounted) setState(() => _closing = false);
    }
  }
}

/// 초대 코드 + [복사]·[공유]. [공유]는 OS 공유 시트(카톡 등)로 약속 정보와 코드를 보내요 (#101).
/// 링크 공유는 확장 범위라 코드만 보내요 (N-2).
class _InviteCodeCard extends ConsumerStatefulWidget {
  const _InviteCodeCard({required this.appointment});

  final AppointmentDetail appointment;

  @override
  ConsumerState<_InviteCodeCard> createState() => _InviteCodeCardState();
}

class _InviteCodeCardState extends ConsumerState<_InviteCodeCard> {
  /// 공유 시트가 떠 있는 동안 다시 누르지 못하게 해요. Android는 앞 공유가 끝나기 전에 또 열면 실패해요
  bool _sharing = false;

  @override
  Widget build(BuildContext context) {
    final code = widget.appointment.inviteCode;
    return AppCard(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          const Text('초대 코드', style: AppTextStyles.label),
          const SizedBox(height: AppSpacing.xs),
          Text(code, style: AppTextStyles.title.copyWith(letterSpacing: 2)),
          const SizedBox(height: AppSpacing.xs),
          const Text(
            '코드를 보내면 홈 > + > 초대 코드로 입장에서 들어올 수 있어요',
            style: AppTextStyles.helper,
          ),
          const SizedBox(height: AppSpacing.l),
          Row(
            children: [
              Expanded(
                child: OutlinedButton(
                  onPressed: () async {
                    await Clipboard.setData(ClipboardData(text: code));
                    if (context.mounted) {
                      showAppointmentMessage(context, '초대 코드를 복사했어요');
                    }
                  },
                  child: const Text('복사'),
                ),
              ),
              const SizedBox(width: AppSpacing.m),
              Expanded(
                // iPad는 공유 창을 누른 버튼 옆에 띄워서 버튼 위치가 필요해요
                child: Builder(
                  builder: (buttonContext) => OutlinedButton(
                    onPressed: _sharing ? null : () => _share(buttonContext),
                    child: const Text('공유'),
                  ),
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }

  Future<void> _share(BuildContext buttonContext) async {
    final box = buttonContext.findRenderObject() as RenderBox?;
    final origin = box == null
        ? null
        : box.localToGlobal(Offset.zero) & box.size;
    setState(() => _sharing = true);
    try {
      await ref
          .read(inviteSharerProvider)
          .share(inviteShareText(widget.appointment), origin: origin);
    } on Exception {
      if (mounted) {
        showAppointmentMessage(context, '공유하지 못했어요. 코드를 복사해서 보내 주세요');
      }
    } finally {
      if (mounted) setState(() => _sharing = false);
    }
  }
}

/// "나 (만든 사람)    [완료 · Lv 5]" / "참여자 1    [대기]"
class _ParticipantRow extends StatelessWidget {
  const _ParticipantRow({
    required this.name,
    required this.submitted,
    required this.myLevel,
    required this.isLast,
  });

  final String name;
  final bool submitted;

  /// 내 줄에만 내 레벨을 붙여요. 다른 사람 줄은 항상 `null`이에요.
  final int? myLevel;
  final bool isLast;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(vertical: AppSpacing.l),
      decoration: BoxDecoration(
        border: isLast
            ? null
            : const Border(bottom: BorderSide(color: AppColors.divider)),
      ),
      child: Row(
        children: [
          const CheckAvatar(checked: false, size: 32),
          const SizedBox(width: AppSpacing.l),
          Expanded(child: Text(name, style: AppTextStyles.input)),
          if (submitted)
            AppBadge(label: myLevel == null ? '완료' : '완료 · Lv $myLevel')
          else
            const AppBadge.muted(label: '대기'),
        ],
      ),
    );
  }
}
