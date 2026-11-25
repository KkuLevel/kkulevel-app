import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/api/api_exception.dart';
import '../../../core/router/app_route.dart';
import '../../../core/theme/app_theme.dart';
import '../../../shared/appointment/appointment.dart';
import '../../../shared/appointment/appointment_providers.dart';
import '../../../shared/appointment/appointment_repository.dart';
import '../../../shared/widgets/widgets.dart';
import '../providers/level_photo_provider.dart';
import '../widgets/appointment_parts.dart';
import '../widgets/appointment_texts.dart';

/// 05 레벨 입력
///
/// 오늘 내 꾸밈 레벨을 1~5로 고르고 제출해요. 결과가 나오기 전까지 다시 들어와 고칠 수 있어요 (A-7).
/// 참여자 현황은 제출 여부만 보여 줘요. 다른 사람의 레벨은 서버가 보내지 않아요 (A-8).
class LevelInputScreen extends ConsumerStatefulWidget {
  const LevelInputScreen({super.key, required this.appointmentId});

  final int appointmentId;

  @override
  ConsumerState<LevelInputScreen> createState() => _LevelInputScreenState();
}

class _LevelInputScreenState extends ConsumerState<LevelInputScreen> {
  /// 사용자가 고른 값. 고르기 전에는 서버의 내 레벨(수정할 때)을 보여 줘요.
  int? _picked;
  var _submitting = false;

  Future<void> _submit(int level) async {
    setState(() => _submitting = true);
    try {
      await ref
          .read(appointmentRepositoryProvider)
          .submitLevel(widget.appointmentId, level);
      refreshAppointments(ref, id: widget.appointmentId);
      if (mounted) {
        context.goRoute(
          AppRoute.levelWaiting,
          params: {'appointmentId': '${widget.appointmentId}'},
        );
      }
    } on ApiException catch (e) {
      if (!mounted) return;
      showAppointmentMessage(context, appointmentErrorText(e));
      // 그사이 결과가 나왔으면 새 상태를 보여 줘요
      if (e.code == AppointmentErrorCode.notCollecting) {
        refreshAppointments(ref, id: widget.appointmentId);
      }
    } finally {
      if (mounted) setState(() => _submitting = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final appointment = ref.watch(appointmentProvider(widget.appointmentId));
    return Scaffold(
      appBar: AppBar(title: const Text('레벨 입력'), centerTitle: false),
      body: AppointmentLoader(
        value: appointment,
        onRetry: () => refreshAppointments(ref, id: widget.appointmentId),
        builder: _content,
      ),
    );
  }

  Widget _content(AppointmentDetail appointment) {
    final level = _picked ?? appointment.myLevel;
    final notice = closedNotice(appointment.status);
    return Column(
      children: [
        Expanded(
          child: ListView(
            padding: const EdgeInsets.fromLTRB(
              AppSpacing.screenHorizontal,
              AppSpacing.l,
              AppSpacing.screenHorizontal,
              AppSpacing.xl,
            ),
            children: [
              AppointmentSummaryBar(appointment: appointment),
              const SizedBox(height: AppSpacing.xxl),
              const Text('이번 약속에 얼마나 꾸미고 갈까?', style: AppTextStyles.title),
              const SizedBox(height: AppSpacing.l),
              _LevelImage(level: level),
              const SizedBox(height: AppSpacing.xl),
              _ScoreLine(level: level),
              const SizedBox(height: AppSpacing.l),
              LevelSlider(
                value: level,
                onChanged: notice == null && !_submitting
                    ? (v) => setState(() => _picked = v)
                    : null,
                startLabel: levelLabels[1],
                endLabel: levelLabels[5],
              ),
              const SizedBox(height: AppSpacing.xxl),
              ParticipantProgress(
                title: '참여자 입력 현황',
                participants: appointment.participants,
                meLabel: '입력 중',
                footnote: '누가 몇 점을 골랐는지는 공개되지 않아요',
              ),
            ],
          ),
        ),
        BottomActions(
          children: [
            if (notice != null) ...[
              Text(notice, style: AppTextStyles.helper),
              if (appointment.status == AppointmentStatus.resulted)
                AppPrimaryButton(
                  label: '결과 보기',
                  onPressed: () => context.goRoute(
                    AppRoute.result,
                    params: {'appointmentId': '${appointment.id}'},
                  ),
                ),
            ] else
              AppPrimaryButton(
                label: appointment.mySubmitted ? '이 레벨로 수정' : '이 레벨로 제출',
                isLoading: _submitting,
                onPressed: level == null ? null : () => _submit(level),
              ),
          ],
        ),
      ],
    );
  }
}

/// 슬라이더 값에 맞춘 내 Lv N 사진. 없으면 그 레벨의 기준 착장 자리를 보여 줘요 (P-4).
class _LevelImage extends ConsumerWidget {
  const _LevelImage({required this.level});

  final int? level;

  static const _height = 200.0;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final level = this.level;
    final photoUrl = level == null
        ? null
        : ref.watch(levelPhotoUrlProvider(level)).value;
    return ClipRRect(
      borderRadius: BorderRadius.circular(AppRadius.image),
      child: SizedBox(
        height: _height,
        width: double.infinity,
        child: Stack(
          fit: StackFit.expand,
          children: [
            if (photoUrl != null)
              AppAuthImage(url: photoUrl, height: _height)
            else
              ColoredBox(
                color: AppColors.surfaceMuted,
                child: Center(
                  child: Column(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      Text(
                        level == null ? '레벨을 골라 주세요' : '내 기준 Lv $level 착장',
                        style: AppTextStyles.body,
                      ),
                      const SizedBox(height: AppSpacing.xs),
                      Text(
                        level == null
                            ? '슬라이더를 움직이면 사진이 바뀌어요'
                            : '레벨 사진을 등록하면 여기에 보여요',
                        style: AppTextStyles.helper,
                      ),
                    ],
                  ),
                ),
              ),
            // TODO(api): 내 사진이 없으면 온보딩 기준 착장 중 그 레벨에 가까운 것 (기준 착장 API가 생기면)
            if (level != null)
              Positioned(
                left: AppSpacing.l,
                top: AppSpacing.l,
                child: AppBadge(label: 'Lv $level'),
              ),
          ],
        ),
      ),
    );
  }
}

/// "3 / 5 · 친구 약속"
class _ScoreLine extends StatelessWidget {
  const _ScoreLine({required this.level});

  final int? level;

  @override
  Widget build(BuildContext context) {
    final level = this.level;
    return Row(
      mainAxisAlignment: MainAxisAlignment.center,
      crossAxisAlignment: CrossAxisAlignment.baseline,
      textBaseline: TextBaseline.alphabetic,
      children: [
        Text(level == null ? '-' : '$level', style: AppTextStyles.display),
        const SizedBox(width: AppSpacing.xs),
        const Text('/ 5', style: AppTextStyles.body),
        if (level != null) ...[
          const SizedBox(width: AppSpacing.m),
          Text(
            '· ${levelLabels[level]}',
            style: AppTextStyles.body.copyWith(color: AppColors.textPrimary),
          ),
        ],
      ],
    );
  }
}
