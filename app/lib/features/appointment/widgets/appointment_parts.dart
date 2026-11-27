import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/api/api_exception.dart';
import '../../../core/router/app_route.dart';
import '../../../core/theme/app_theme.dart';
import '../../../shared/appointment/appointment.dart';
import '../../../shared/appointment/appointment_repository.dart';
import '../../../shared/widgets/widgets.dart';
import 'appointment_texts.dart';

/// 05, 05-B 맨 위 회색 요약 줄: "토요일 성수 브런치  11.7 (토) 오후 1:00 · 성수"
class AppointmentSummaryBar extends StatelessWidget {
  const AppointmentSummaryBar({super.key, required this.appointment});

  final AppointmentDetail appointment;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
      decoration: BoxDecoration(
        color: AppColors.chipBackground,
        borderRadius: BorderRadius.circular(AppRadius.input),
      ),
      child: Row(
        children: [
          Flexible(
            child: Text(
              appointment.title,
              style: AppTextStyles.caption.copyWith(
                fontWeight: FontWeight.w700,
                color: AppColors.textPrimary,
              ),
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
            ),
          ),
          const SizedBox(width: AppSpacing.m),
          Flexible(
            flex: 2,
            child: Text(
              appointmentMeta(appointment.startsAt, appointment.place),
              style: AppTextStyles.helper,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
            ),
          ),
        ],
      ),
    );
  }
}

/// 라벨 + 값 한 줄 (04-B 미리보기, 10 상세): "날짜   11.7 (토) 오후 1:00"
class InfoRow extends StatelessWidget {
  const InfoRow({super.key, required this.label, required this.value});

  final String label;
  final String value;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: AppSpacing.xs),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          SizedBox(width: 72, child: Text(label, style: AppTextStyles.body)),
          Expanded(
            child: Text(
              value,
              style: AppTextStyles.body.copyWith(color: AppColors.textPrimary),
            ),
          ),
        ],
      ),
    );
  }
}

/// 참여자 입력 현황 (05, 05-B). 제출 여부만 보여 주고 레벨은 보여 주지 않아요 (A-8).
///
/// ```
/// 참여자 입력 현황                 2/3 완료
/// [━━━━][━━━━][    ]              (showBar)
/// (✓) 나 완료  (✓) 참여자 1 완료  ( ) 참여자 2 대기
/// 누가 몇 점을 골랐는지는 공개되지 않아요
/// ```
class ParticipantProgress extends StatelessWidget {
  const ParticipantProgress({
    super.key,
    required this.title,
    required this.participants,
    required this.footnote,
    this.showBar = false,
    this.meLabel,
  });

  final String title;
  final List<Participant> participants;
  final String footnote;
  final bool showBar;

  /// 내가 아직 안 냈을 때 내 이름 옆 문구. 기본은 "대기" (05에서는 "입력 중").
  final String? meLabel;

  @override
  Widget build(BuildContext context) {
    final names = participantNames(participants);
    final done = participants.where((p) => p.submitted).length;
    return AppCard(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Text(
                title,
                style: AppTextStyles.label.copyWith(
                  color: AppColors.textPrimary,
                  fontWeight: FontWeight.w700,
                ),
              ),
              Text(
                '$done/${participants.length} 완료',
                style: AppTextStyles.label,
              ),
            ],
          ),
          if (showBar) ...[
            const SizedBox(height: AppSpacing.m),
            Row(
              children: [
                for (var i = 0; i < participants.length; i++) ...[
                  if (i > 0) const SizedBox(width: AppSpacing.xs),
                  Expanded(
                    child: Container(
                      height: 4,
                      decoration: BoxDecoration(
                        color: i < done
                            ? AppColors.primary
                            : AppColors.borderLight,
                        borderRadius: BorderRadius.circular(2),
                      ),
                    ),
                  ),
                ],
              ],
            ),
          ],
          const SizedBox(height: AppSpacing.l),
          Wrap(
            spacing: AppSpacing.l,
            runSpacing: AppSpacing.m,
            children: [
              for (var i = 0; i < participants.length; i++)
                _PersonChip(
                  name: names[i],
                  submitted: participants[i].submitted,
                  pendingLabel: participants[i].isMe ? (meLabel ?? '대기') : '대기',
                ),
            ],
          ),
          const SizedBox(height: AppSpacing.l),
          Text(footnote, style: AppTextStyles.helper),
        ],
      ),
    );
  }
}

class _PersonChip extends StatelessWidget {
  const _PersonChip({
    required this.name,
    required this.submitted,
    required this.pendingLabel,
  });

  final String name;
  final bool submitted;
  final String pendingLabel;

  @override
  Widget build(BuildContext context) {
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        CheckAvatar(checked: submitted, size: 22),
        const SizedBox(width: AppSpacing.s),
        Text(
          '$name ${submitted ? '완료' : pendingLabel}',
          style: AppTextStyles.label.copyWith(
            color: submitted
                ? AppColors.textPrimary
                : AppColors.textPlaceholder,
          ),
        ),
      ],
    );
  }
}

/// 동그란 아바타. [checked]면 검은 바탕에 체크 표시 (제출 완료).
class CheckAvatar extends StatelessWidget {
  const CheckAvatar({super.key, required this.checked, this.size = 36});

  final bool checked;
  final double size;

  @override
  Widget build(BuildContext context) {
    return Container(
      width: size,
      height: size,
      decoration: BoxDecoration(
        shape: BoxShape.circle,
        color: checked ? AppColors.primary : AppColors.borderLight,
      ),
      child: checked
          ? Icon(Icons.check, size: size * 0.6, color: AppColors.onPrimary)
          : null,
    );
  }
}

/// 약속을 불러오는 동안·실패했을 때의 공통 화면. 성공하면 [builder]로 그려요.
class AppointmentLoader extends StatelessWidget {
  const AppointmentLoader({
    super.key,
    required this.value,
    required this.onRetry,
    required this.builder,
  });

  final AsyncValue<AppointmentDetail> value;
  final VoidCallback onRetry;
  final Widget Function(AppointmentDetail appointment) builder;

  @override
  Widget build(BuildContext context) {
    return switch (value) {
      AsyncValue(:final value?, hasValue: true) => builder(value),
      AsyncValue(:final error?) => ErrorRetry(
        message: appointmentErrorText(error),
        onRetry: onRetry,
      ),
      _ => const Center(child: CircularProgressIndicator()),
    };
  }
}

/// 문구 + [다시 시도]
class ErrorRetry extends StatelessWidget {
  const ErrorRetry({super.key, required this.message, required this.onRetry});

  final String message;
  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Padding(
        padding: const EdgeInsets.all(AppSpacing.screenHorizontal),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Text(message, style: AppTextStyles.body),
            const SizedBox(height: AppSpacing.l),
            TextButton(onPressed: onRetry, child: const Text('다시 시도')),
          ],
        ),
      ),
    );
  }
}

/// 화면 아래 버튼 영역. 키보드·홈 인디케이터를 피하고 좌우 여백을 맞춰요.
class BottomActions extends StatelessWidget {
  const BottomActions({super.key, required this.children});

  final List<Widget> children;

  @override
  Widget build(BuildContext context) {
    return SafeArea(
      top: false,
      child: Padding(
        padding: const EdgeInsets.fromLTRB(
          AppSpacing.screenHorizontal,
          AppSpacing.m,
          AppSpacing.screenHorizontal,
          AppSpacing.screenBottom,
        ),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            for (var i = 0; i < children.length; i++) ...[
              if (i > 0) const SizedBox(height: AppSpacing.m),
              children[i],
            ],
          ],
        ),
      ),
    );
  }
}

/// SnackBar로 짧게 알려요.
void showAppointmentMessage(BuildContext context, String text) {
  ScaffoldMessenger.of(context)
    ..hideCurrentSnackBar()
    ..showSnackBar(SnackBar(content: Text(text)));
}

/// 약속 API 에러를 알려요. 기준 착장 평가를 하지 않아 막힌 경우(`SCALE_REQUIRED`, #17)는
/// 안내창을 띄우고 [평가하러 가기]를 누르면 02-0 온보딩으로 가요. 나머지는 스낵바예요.
///
/// 부르는 쪽은 기다리지 않아도 돼요. 기다리면 안내창이 떠 있는 동안 버튼의 로딩 표시가 계속 돌아요.
Future<void> showAppointmentError(
  BuildContext context,
  ApiException error,
) async {
  if (error.code != AppointmentErrorCode.scaleRequired) {
    showAppointmentMessage(context, appointmentErrorText(error));
    return;
  }
  final go = await showDialog<bool>(
    context: context,
    builder: (dialogContext) => AlertDialog(
      title: const Text('기준 착장 평가를 먼저 해 주세요'),
      content: const Text('약속에 들어가려면 내 꾸밈 기준이 필요해요. 기준 착장 몇 개에 점수를 매기면 돼요.'),
      actions: [
        TextButton(
          onPressed: () => Navigator.of(dialogContext).pop(false),
          child: const Text('나중에'),
        ),
        TextButton(
          onPressed: () => Navigator.of(dialogContext).pop(true),
          child: const Text('평가하러 가기'),
        ),
      ],
    ),
  );
  // TODO(api): 04-B에서 막혔으면 입력한 초대 코드를 보관했다가, 온보딩을 마친 뒤 04-B로 돌아오게 해요 (02-9 흐름, 김준엽 님과 맞춰요)
  if (go == true && context.mounted) context.goRoute(AppRoute.onboardingIntro);
}
