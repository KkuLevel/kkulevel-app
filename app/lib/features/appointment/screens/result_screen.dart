import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../core/theme/app_theme.dart';
import '../../../shared/appointment/appointment.dart';
import '../../../shared/appointment/appointment_providers.dart';
import '../../../shared/widgets/widgets.dart';
import '../providers/appointment_result_provider.dart';
import '../../../shared/photo/level_photo_provider.dart';
import '../widgets/appointment_parts.dart';
import '../widgets/appointment_texts.dart';
import '../providers/level_outfit_provider.dart';
import '../widgets/level_photo_card.dart';

/// 06 결과
///
/// 내 스케일로 바꾼 결과 레벨, 그 레벨의 내 사진, 계산에 들어간 인원수만 보여 줘요 (A-9).
/// 결과 레벨은 같은 약속이어도 사람마다 달라요 (C-5). 다른 참여자의 레벨이나 결과는 서버가 보내지 않아요 (A-8).
class ResultScreen extends ConsumerStatefulWidget {
  const ResultScreen({super.key, required this.appointmentId});

  final int appointmentId;

  @override
  ConsumerState<ResultScreen> createState() => _ResultScreenState();
}

class _ResultScreenState extends ConsumerState<ResultScreen> {
  int get appointmentId => widget.appointmentId;

  /// 들어온 뒤 약속과 결과를 다시 부르기 시작했는지.
  var _refreshed = false;

  @override
  void initState() {
    super.initState();
    // 05-B나 홈에서 불러 둔 약속은 결과가 나오기 전 상태일 수 있어요.
    // 결과 푸시, 홈 카드, 10 어디서 들어와도 맞도록 들어올 때 다시 불러요.
    // 화면을 그리는 중에는 provider를 바꿀 수 없어서 첫 프레임 뒤에 불러요.
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (!mounted) return;
      ref
        ..invalidate(appointmentProvider(appointmentId))
        ..invalidate(appointmentResultProvider(appointmentId));
      setState(() => _refreshed = true);
    });
  }

  @override
  Widget build(BuildContext context) {
    final appointment = ref.watch(appointmentProvider(appointmentId));
    return Scaffold(
      appBar: AppBar(
        leading: IconButton(
          icon: const Icon(Icons.close),
          tooltip: '닫기',
          onPressed: () => _close(context),
        ),
        title: const Text('결과'),
        centerTitle: false,
      ),
      body: AppointmentLoader(
        value: appointment,
        onRetry: () => refreshAppointments(ref, id: appointmentId),
        builder: (a) => switch (a.status) {
          AppointmentStatus.resulted ||
          AppointmentStatus.done => _ResultBody(appointment: a),
          // 다시 불러오는 동안 예전 상태로 "아직 결과가 나오지 않았어요"를 잠깐 보여 주지 않아요
          _ when !_refreshed || appointment.isLoading => const Center(
            child: CircularProgressIndicator(),
          ),
          _ => _NoResult(appointment: a),
        },
      ),
    );
  }
}

/// 들어온 화면(홈, 10 상세)으로 돌아가요. 돌아갈 곳이 없으면 홈으로 가요.
void _close(BuildContext context) {
  if (context.canPop()) {
    context.pop();
  } else {
    context.goRoute(AppRoute.home);
  }
}

class _ResultBody extends ConsumerWidget {
  const _ResultBody({required this.appointment});

  final AppointmentDetail appointment;

  /// 결과 숫자 (Figma 06의 큰 "4").
  static final _levelStyle = AppTextStyles.display.copyWith(
    fontSize: 96,
    height: 1.15,
  );

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final result = ref.watch(appointmentResultProvider(appointment.id));
    return switch (result) {
      AsyncValue(:final value?, hasValue: true) => _content(context, value),
      AsyncValue(isLoading: true) => const Center(
        child: CircularProgressIndicator(),
      ),
      AsyncValue(:final error?) => ErrorRetry(
        message: appointmentErrorText(error),
        onRetry: () =>
            ref.invalidate(appointmentResultProvider(appointment.id)),
      ),
      _ => const Center(child: CircularProgressIndicator()),
    };
  }

  Widget _content(BuildContext context, AppointmentResult result) {
    final level = result.resultLevel;
    return Column(
      children: [
        Expanded(
          child: ListView(
            padding: const EdgeInsets.fromLTRB(
              AppSpacing.screenHorizontal,
              AppSpacing.xl,
              AppSpacing.screenHorizontal,
              AppSpacing.xl,
            ),
            children: [
              Text(
                '${appointment.title} · '
                '${formatAppointmentDateTime(appointment.startsAt)}',
                style: AppTextStyles.caption,
                textAlign: TextAlign.center,
              ),
              const SizedBox(height: AppSpacing.xxxl),
              if (level != null) ...[
                const Text(
                  '오늘은 너 기준',
                  style: AppTextStyles.title,
                  textAlign: TextAlign.center,
                ),
                Text('$level', style: _levelStyle, textAlign: TextAlign.center),
                Text(
                  '꾸밈 레벨 (1~5) · ${levelLabels[level]}',
                  style: AppTextStyles.body,
                  textAlign: TextAlign.center,
                ),
                const SizedBox(height: AppSpacing.xxxl),
                _MyLevelPhoto(level: level),
              ] else ...[
                const Text(
                  '레벨을 입력하지 않아서\n내 결과가 없어요',
                  style: AppTextStyles.title,
                  textAlign: TextAlign.center,
                ),
                const SizedBox(height: AppSpacing.m),
                const Text(
                  '결과는 레벨을 입력한 사람에게만 보여요',
                  style: AppTextStyles.body,
                  textAlign: TextAlign.center,
                ),
              ],
              const SizedBox(height: AppSpacing.xxl),
              Center(
                child: _InfoPill('참여자 ${result.participantCount}명 기준으로 계산했어요'),
              ),
            ],
          ),
        ),
        BottomActions(
          children: [
            AppPrimaryButton(label: '확인', onPressed: () => _close(context)),
          ],
        ),
      ],
    );
  }
}

/// 결과 레벨의 내 사진. 없으면 자리 표시와 [내 사진 등록하기] → 08-C (그 레벨 칸).
class _MyLevelPhoto extends ConsumerWidget {
  const _MyLevelPhoto({required this.level});

  final int level;

  /// 08-D에서 저장하고 돌아오면 저장한 레벨을 받아요. 그 레벨 사진을 다시 불러 방금 등록한 사진을 보여 줘요.
  /// 저장하지 않고 뒤로 오면 `null`이라 다시 부르지 않아요.
  Future<void> _register(BuildContext context, WidgetRef ref) async {
    final saved = await context.pushNamed<int>(
      AppRoute.photoSource.name,
      queryParameters: {'level': '$level', 'pop_on_save': '1'},
    );
    if (saved != null && context.mounted) {
      ref.invalidate(levelPhotoUrlProvider(saved));
    }
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final photo = ref.watch(levelPhotoUrlProvider(level));
    final url = photo.value;
    final outfits = ref.watch(levelOutfitUrlsProvider).value;
    return Column(
      children: [
        LevelPhotoCard(
          level: level,
          photoUrl: url,
          // 내 사진을 확인한 뒤에만 대신 보여 줘요 (사진이 있는데 착장이 먼저 번쩍이지 않게)
          outfitUrl: photo.isLoading ? null : outfits?[level],
          height: 270,
          emptyTitle: '내 Lv $level 사진이 아직 없어요',
          emptySubtitle: '마이페이지에서 등록하면 여기에 보여요',
        ),
        if (photo.hasValue && url == null) ...[
          const SizedBox(height: AppSpacing.s),
          TextButton(
            onPressed: () => _register(context, ref),
            child: const Text('내 사진 등록하기'),
          ),
        ],
      ],
    );
  }
}

/// "참여자 3명 기준으로 계산했어요" 회색 알약.
class _InfoPill extends StatelessWidget {
  const _InfoPill(this.text);

  final String text;

  @override
  Widget build(BuildContext context) {
    return DecoratedBox(
      decoration: const ShapeDecoration(
        color: AppColors.chipBackground,
        shape: StadiumBorder(),
      ),
      child: Padding(
        padding: const EdgeInsets.symmetric(
          horizontal: AppSpacing.l,
          vertical: AppSpacing.s,
        ),
        child: Text(text, style: AppTextStyles.label),
      ),
    );
  }
}

/// 결과가 아직 없는 약속(입력받는 중, 취소)으로 들어왔을 때.
class _NoResult extends StatelessWidget {
  const _NoResult({required this.appointment});

  final AppointmentDetail appointment;

  @override
  Widget build(BuildContext context) {
    final collecting = appointment.isCollecting;
    final params = {'appointmentId': '${appointment.id}'};
    return Column(
      children: [
        Expanded(
          child: Center(
            child: Padding(
              padding: const EdgeInsets.all(AppSpacing.screenHorizontal),
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  Text(
                    closedNotice(appointment.status) ?? '아직 결과가 나오지 않았어요',
                    style: AppTextStyles.title,
                    textAlign: TextAlign.center,
                  ),
                  if (collecting) ...[
                    const SizedBox(height: AppSpacing.m),
                    const Text(
                      '참여자가 모두 레벨을 입력하면 결과가 나와요',
                      style: AppTextStyles.body,
                      textAlign: TextAlign.center,
                    ),
                  ],
                ],
              ),
            ),
          ),
        ),
        BottomActions(
          children: [
            if (collecting)
              AppPrimaryButton(
                label: appointment.mySubmitted ? '입력 현황 보기' : '레벨 입력하기',
                onPressed: () => context.goRoute(
                  appointment.mySubmitted
                      ? AppRoute.levelWaiting
                      : AppRoute.levelInput,
                  params: params,
                ),
              )
            else
              AppPrimaryButton(
                label: '홈으로',
                onPressed: () => context.goRoute(AppRoute.home),
              ),
          ],
        ),
      ],
    );
  }
}
