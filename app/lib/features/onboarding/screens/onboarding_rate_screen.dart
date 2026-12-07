import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/api/api_exception.dart';
import '../../../core/router/app_route.dart';
import '../../../core/theme/app_theme.dart';
import '../../../shared/widgets/widgets.dart';
import '../data/onboarding_models.dart';
import '../data/onboarding_repository.dart';
import '../providers/onboarding_providers.dart';
import '../widgets/outfit_image.dart';
import '../widgets/progress_segments.dart';

/// 02 기준 착장 평가
///
/// - 모든 사용자에게 같은 착장을 같은 순서로 보여 주고, 착장마다 1~5 점수를 받아요.
/// - 슬라이더는 처음에 비어 있고, 골라야 [다음]이 켜져요 (기본값이 있으면 그 값으로 쏠려요).
/// - ← 버튼과 시스템 뒤로 가기는 이전 착장으로 가요. 고른 점수는 남아 있어요.
/// - 마지막 착장에서 [완료]를 누르면 한 번에 제출하고 02-9로 가요.
/// - 08-A [기준 레벨 다시 매기기]로 들어오면(`?from=mypage`) 제출한 뒤 02-9 대신 08-A로 돌아가요.
class OnboardingRateScreen extends ConsumerStatefulWidget {
  const OnboardingRateScreen({super.key, this.fromMypage = false});

  /// 쿼리 `from`에 이 값을 넣으면 다시 매기기로 봐요 (`/onboarding/rate?from=mypage`).
  static const fromMypageQuery = 'mypage';

  /// 08-A에서 다시 매기러 들어왔는지.
  final bool fromMypage;

  @override
  ConsumerState<OnboardingRateScreen> createState() =>
      _OnboardingRateScreenState();
}

class _OnboardingRateScreenState extends ConsumerState<OnboardingRateScreen> {
  final _scroll = ScrollController();

  /// 지금 보고 있는 착장 순서 (0부터).
  int _index = 0;

  /// 착장 id → 고른 점수.
  final _scores = <int, int>{};
  bool _submitting = false;

  @override
  void dispose() {
    _scroll.dispose();
    super.dispose();
  }

  void _goTo(int index) {
    setState(() => _index = index);
    if (_scroll.hasClients) _scroll.jumpTo(0);
  }

  void _back() {
    if (_submitting) return;
    if (_index > 0) {
      _goTo(_index - 1);
    } else {
      Navigator.of(context).maybePop();
    }
  }

  Future<void> _submit(List<ReferenceOutfit> outfits) async {
    setState(() => _submitting = true);
    try {
      final summary = await ref
          .read(onboardingRepositoryProvider)
          .submitRatings({for (final o in outfits) o.id: _scores[o.id]!});
      if (!mounted) return;
      ref.read(onboardingSummaryProvider.notifier).set(summary);
      if (widget.fromMypage) {
        // 다시 매기기는 첫 온보딩 완료 화면(02-9) 대신 들어온 화면(08-A)으로 돌아가요
        final messenger = ScaffoldMessenger.of(context);
        context.pop();
        messenger.showSnackBar(
          const SnackBar(content: Text('내 꾸밈 기준을 다시 매겼어요')),
        );
      } else {
        context.goRoute(AppRoute.onboardingDone);
      }
    } on ApiException catch (e) {
      _showMessage(switch (e.code) {
        // 점수가 전부 같거나, 기준 착장과 거의 반대로 매겨서 기울기가 너무 작을 때 (서버 ScaleFitter)
        'SCALE_NOT_FITTABLE' => '이 점수로는 내 기준을 만들 수 없어요. 착장마다 조금 더 다양하게 골라 주세요',
        ApiErrorCode.network || ApiErrorCode.timeout => '인터넷 연결을 확인해 주세요',
        _ => '저장하지 못했어요. 잠시 후 다시 시도해 주세요',
      });
    } catch (_) {
      // 예상하지 못한 응답(형식이 다른 JSON 등). 안내 없이 버튼만 다시 켜지면 멈춘 것처럼 보여요.
      _showMessage('저장하지 못했어요. 잠시 후 다시 시도해 주세요');
    } finally {
      if (mounted) setState(() => _submitting = false);
    }
  }

  void _showMessage(String text) {
    if (!mounted) return;
    ScaffoldMessenger.of(context)
      ..hideCurrentSnackBar()
      ..showSnackBar(SnackBar(content: Text(text)));
  }

  @override
  Widget build(BuildContext context) {
    return ref
        .watch(onboardingSetProvider)
        .when(
          data: _buildRating,
          loading: () =>
              const Scaffold(body: Center(child: CircularProgressIndicator())),
          error: (error, _) => Scaffold(
            appBar: AppBar(),
            body: _LoadError(
              onRetry: () => ref.invalidate(onboardingSetProvider),
            ),
          ),
        );
  }

  Widget _buildRating(OnboardingSet set) {
    final outfits = set.outfits;
    if (outfits.isEmpty) {
      return Scaffold(
        appBar: AppBar(),
        body: _LoadError(onRetry: () => ref.invalidate(onboardingSetProvider)),
      );
    }
    final total = outfits.length;
    final outfit = outfits[_index];
    final score = _scores[outfit.id];
    final isLast = _index == total - 1;

    return PopScope(
      canPop: _index == 0 && !_submitting,
      onPopInvokedWithResult: (didPop, _) {
        if (!didPop) _back();
      },
      child: Scaffold(
        appBar: AppBar(
          toolbarHeight: 48,
          leading: IconButton(
            tooltip: _index == 0 ? '뒤로' : '이전 착장',
            icon: const Icon(Icons.arrow_back),
            onPressed: _submitting ? null : _back,
          ),
          actions: [
            Padding(
              padding: const EdgeInsets.only(right: AppSpacing.xl),
              child: Text(
                '${_index + 1} / $total',
                style: AppTextStyles.button.copyWith(
                  color: AppColors.textTertiary,
                ),
              ),
            ),
          ],
        ),
        body: SafeArea(
          top: false,
          child: Column(
            children: [
              Expanded(
                child: SingleChildScrollView(
                  controller: _scroll,
                  padding: const EdgeInsets.symmetric(
                    horizontal: AppSpacing.screenHorizontal,
                  ),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      ProgressSegments(total: total, filled: _index + 1),
                      const SizedBox(height: AppSpacing.xxl),
                      const Text('이 착장은 내 기준 몇 점?', style: AppTextStyles.title),
                      const SizedBox(height: AppSpacing.s),
                      const Text(
                        '내가 이렇게 입고 나간다면 얼마나 꾸민 건지 골라 주세요',
                        style: AppTextStyles.body,
                      ),
                      const SizedBox(height: 18),
                      OutfitImage(
                        imageUrl: outfit.imageUrl,
                        semanticLabel: '기준 착장 ${_index + 1}',
                      ),
                      if (outfit.tags.isNotEmpty) ...[
                        const SizedBox(height: 10),
                        Wrap(
                          spacing: AppSpacing.s,
                          runSpacing: AppSpacing.s,
                          children: [
                            for (final tag in outfit.tags)
                              AppBadge.muted(label: '#$tag'),
                          ],
                        ),
                      ],
                      const SizedBox(height: 22),
                      _ScoreDisplay(
                        score: score,
                        label: score == null ? null : set.levelLabels[score],
                      ),
                      const SizedBox(height: 14),
                      LevelSlider(
                        value: score,
                        onChanged: _submitting
                            ? null
                            : (v) => setState(() => _scores[outfit.id] = v),
                        startLabel: set.levelLabels[1],
                        endLabel: set.levelLabels[5],
                      ),
                      const SizedBox(height: AppSpacing.xxxl),
                    ],
                  ),
                ),
              ),
              Padding(
                padding: const EdgeInsets.fromLTRB(
                  AppSpacing.screenHorizontal,
                  AppSpacing.l,
                  AppSpacing.screenHorizontal,
                  AppSpacing.screenBottom,
                ),
                child: AppPrimaryButton(
                  label: isLast ? '완료' : '다음',
                  isLoading: _submitting,
                  onPressed: score == null
                      ? null
                      : isLast
                      ? () => _submit(outfits)
                      : () => _goTo(_index + 1),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

/// 큰 점수 숫자 "3 / 5" + 구간 문구. 고르기 전에는 "-".
class _ScoreDisplay extends StatelessWidget {
  const _ScoreDisplay({required this.score, required this.label});

  final int? score;
  final String? label;

  @override
  Widget build(BuildContext context) {
    return Column(
      children: [
        Row(
          mainAxisAlignment: MainAxisAlignment.center,
          crossAxisAlignment: CrossAxisAlignment.baseline,
          textBaseline: TextBaseline.alphabetic,
          children: [
            Text(
              score?.toString() ?? '-',
              style: AppTextStyles.display.copyWith(color: AppColors.primary),
            ),
            const SizedBox(width: AppSpacing.xs),
            Text(
              '/ 5',
              style: AppTextStyles.subtitle.copyWith(
                fontWeight: FontWeight.w400,
                color: AppColors.textDisabled,
              ),
            ),
          ],
        ),
        const SizedBox(height: AppSpacing.xxs),
        Text(
          score == null ? '아래에서 골라 주세요' : (label ?? ''),
          style: AppTextStyles.body.copyWith(
            fontWeight: FontWeight.w500,
            color: score == null
                ? AppColors.textPlaceholder
                : AppColors.textTertiary,
          ),
        ),
      ],
    );
  }
}

class _LoadError extends StatelessWidget {
  const _LoadError({required this.onRetry});

  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.all(AppSpacing.screenHorizontal),
      child: Column(
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          const Text('착장을 불러오지 못했어요', style: AppTextStyles.subtitle),
          const SizedBox(height: AppSpacing.l),
          AppSecondaryButton(label: '다시 시도', onPressed: onRetry),
        ],
      ),
    );
  }
}
