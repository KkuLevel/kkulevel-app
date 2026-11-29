import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/api/api_exception.dart';
import '../../../core/router/app_route.dart';
import '../../../core/theme/app_theme.dart';
import '../../../shared/widgets/widgets.dart';
import '../../../shared/feedback/feedback_answer.dart';
import '../../../shared/feedback/feedback_repository.dart';
import '../../../shared/feedback/pending_feedback.dart';
import '../../../shared/feedback/pending_feedback_provider.dart';
import '../widgets/feedback_option_card.dart';
import '../widgets/feedback_texts.dart';

/// 07-B 약속 후 피드백
///
/// 07-A 피드백 요청 푸시를 탭하면 여기로 와요 (`core/push/push_routes.dart`의 `feedback`).
/// 그룹 전체가 나보다 더/비슷/덜 꾸몄는지 하나를 골라 제출해요. 결과는 상대에게 공개되지 않아요.
class FeedbackScreen extends ConsumerWidget {
  const FeedbackScreen({super.key, required this.appointmentId});

  final int appointmentId;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final pending = ref.watch(pendingFeedbackProvider(appointmentId));
    return Scaffold(
      appBar: AppBar(
        centerTitle: false,
        leading: IconButton(
          icon: const Icon(Icons.close),
          tooltip: '닫기',
          onPressed: () => _leave(context),
        ),
        titleSpacing: 0,
        title: const Text('피드백'),
      ),
      body: SafeArea(
        top: false,
        child: switch (pending) {
          AsyncData(value: final item?) => _FeedbackForm(item: item),
          AsyncData() => const _Message(
            text: '이미 피드백을 남겼거나\n피드백을 남길 수 없는 약속이에요',
          ),
          AsyncError(:final error) => _Message(
            text: feedbackErrorText(error),
            retry: () => ref.invalidate(pendingFeedbacksProvider),
          ),
          _ => const Center(child: CircularProgressIndicator()),
        },
      ),
    );
  }
}

/// 닫기: 쌓인 화면이 있으면 뒤로, 푸시로 바로 들어왔으면 홈으로.
void _leave(BuildContext context) {
  if (context.canPop()) {
    context.pop();
  } else {
    context.goRoute(AppRoute.home);
  }
}

class _FeedbackForm extends ConsumerStatefulWidget {
  const _FeedbackForm({required this.item});

  final PendingFeedback item;

  @override
  ConsumerState<_FeedbackForm> createState() => _FeedbackFormState();
}

class _FeedbackFormState extends ConsumerState<_FeedbackForm> {
  FeedbackAnswer? _answer;
  bool _submitting = false;

  Future<void> _submit(FeedbackAnswer answer) async {
    setState(() => _submitting = true);
    final messenger = ScaffoldMessenger.of(context);
    // 제출 중 화면을 닫아도 앱의 대기 목록은 갱신해요.
    final container = ProviderScope.containerOf(context);
    try {
      await ref
          .read(feedbackRepositoryProvider)
          .submit(appointmentId: widget.item.appointmentId, answer: answer);
      container.invalidate(pendingFeedbacksProvider);
      if (!mounted) return;
      _done(messenger, '피드백을 남겼어요. 다음 결과에 반영할게요');
    } on ApiException catch (e) {
      if (e.code == feedbackAlreadySubmitted || e.code == feedbackNotAllowed) {
        container.invalidate(pendingFeedbacksProvider);
      }
      if (!mounted) return;
      if (e.code == feedbackAlreadySubmitted) {
        _done(messenger, feedbackErrorText(e));
        return;
      }
      setState(() => _submitting = false);
      if (e.code == feedbackScaleNotFound) {
        unawaited(showScaleRequiredDialog(context));
        return;
      }
      messenger
        ..hideCurrentSnackBar()
        ..showSnackBar(SnackBar(content: Text(feedbackErrorText(e))));
    }
  }

  void _done(ScaffoldMessengerState messenger, String text) {
    if (mounted) context.goRoute(AppRoute.home);
    messenger
      ..hideCurrentSnackBar()
      ..showSnackBar(SnackBar(content: Text(text)));
  }

  @override
  Widget build(BuildContext context) {
    final item = widget.item;
    final answer = _answer;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Expanded(
          child: ListView(
            padding: const EdgeInsets.fromLTRB(
              AppSpacing.screenHorizontal,
              AppSpacing.xs,
              AppSpacing.screenHorizontal,
              AppSpacing.xl,
            ),
            children: [
              _Summary(item: item),
              const SizedBox(height: AppSpacing.xxxl),
              const Text('만나 보니, 상대는 나보다…', style: AppTextStyles.title),
              const SizedBox(height: AppSpacing.s),
              Text(
                othersPrompt(item.otherNicknames),
                style: AppTextStyles.body,
              ),
              const SizedBox(height: AppSpacing.xxxl),
              for (final a in FeedbackAnswer.values) ...[
                if (a != FeedbackAnswer.values.first)
                  const SizedBox(height: AppSpacing.l),
                FeedbackOptionCard(
                  answer: a,
                  selected: a == answer,
                  onTap: _submitting ? null : () => setState(() => _answer = a),
                ),
              ],
              const SizedBox(height: 18),
              const Text(
                '피드백은 다음 레벨 추천을 보정하는 데만 쓰이고, 상대에게 공개되지 않아요',
                style: AppTextStyles.helper,
                textAlign: TextAlign.center,
              ),
            ],
          ),
        ),
        Padding(
          padding: const EdgeInsets.fromLTRB(
            AppSpacing.screenHorizontal,
            0,
            AppSpacing.screenHorizontal,
            AppSpacing.xl,
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              AppPrimaryButton(
                label: '제출',
                isLoading: _submitting,
                onPressed: answer == null ? null : () => _submit(answer),
              ),
              const SizedBox(height: AppSpacing.xxs),
              TextButton(
                onPressed: _submitting
                    ? null
                    : () => context.goRoute(AppRoute.home),
                style: TextButton.styleFrom(
                  foregroundColor: AppColors.textHelper,
                  textStyle: AppTextStyles.body,
                ),
                child: const Text('건너뛰기'),
              ),
            ],
          ),
        ),
      ],
    );
  }
}

/// "어제 · 토요일 성수 브런치  나는 Lv 4로 감"
class _Summary extends StatelessWidget {
  const _Summary({required this.item});

  final PendingFeedback item;

  @override
  Widget build(BuildContext context) {
    final level = item.myLevel;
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
              '${relativeDayLabel(item.startsAt, DateTime.now())} · ${item.title}',
              style: AppTextStyles.caption.copyWith(
                fontWeight: FontWeight.w700,
                color: AppColors.textPrimary,
              ),
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
            ),
          ),
          if (level != null) ...[
            const SizedBox(width: AppSpacing.m),
            Text(myLevelLabel(level), style: AppTextStyles.caption),
          ],
        ],
      ),
    );
  }
}

class _Message extends StatelessWidget {
  const _Message({required this.text, this.retry});

  final String text;
  final VoidCallback? retry;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.symmetric(
        horizontal: AppSpacing.screenHorizontal,
        vertical: AppSpacing.xl,
      ),
      child: Column(
        children: [
          Expanded(
            child: Center(
              child: Text(
                text,
                style: AppTextStyles.body,
                textAlign: TextAlign.center,
              ),
            ),
          ),
          if (retry != null) ...[
            AppSecondaryButton(label: '다시 불러오기', onPressed: retry),
            const SizedBox(height: AppSpacing.l),
          ],
          AppPrimaryButton(
            label: '홈으로',
            onPressed: () => context.goRoute(AppRoute.home),
          ),
        ],
      ),
    );
  }
}
