import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../core/theme/app_theme.dart';
import '../../../shared/widgets/widgets.dart';
import '../providers/onboarding_providers.dart';
import '../widgets/outfit_image.dart';

/// 02-0 온보딩 안내
///
/// 기준 착장 목록을 여기서 미리 불러와 둬요. 02에서는 바로 보여요.
class OnboardingIntroScreen extends ConsumerWidget {
  const OnboardingIntroScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final count = ref.watch(onboardingSetProvider).value?.outfits.length;
    final outfits = count == null ? '착장을' : '착장 $count개를';
    return Scaffold(
      body: SafeArea(
        child: Column(
          children: [
            Expanded(
              child: SingleChildScrollView(
                padding: const EdgeInsets.symmetric(
                  horizontal: AppSpacing.screenHorizontal,
                ),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    const SizedBox(height: AppSpacing.xxxl),
                    // TODO(design): 온보딩 일러스트가 나오면 교체.
                    const ImagePlaceholder(
                      height: 240,
                      title: '온보딩 일러스트',
                      subtitle: '착장 카드 + 슬라이더 느낌',
                    ),
                    const SizedBox(height: 28),
                    const Text(
                      '먼저 내 꾸밈 기준을 알려 주세요',
                      style: AppTextStyles.headline,
                    ),
                    const SizedBox(height: AppSpacing.m),
                    Text(
                      '$outfits 보고, 내가 이렇게 입고 나간다면 몇 점일지 1~5로 골라 주세요.',
                      style: AppTextStyles.lead,
                    ),
                    const SizedBox(height: AppSpacing.xxxl),
                    const _Point(
                      number: 1,
                      title: '남 기준 말고 내 기준으로',
                      description: '같은 착장도 사람마다 점수가 달라요. 그 차이가 핵심이에요',
                    ),
                    const SizedBox(height: 14),
                    const _Point(
                      number: 2,
                      title: '정답은 없어요',
                      description: '오래 고민하지 말고 감으로 골라 주세요',
                    ),
                    const SizedBox(height: 14),
                    const _Point(
                      number: 3,
                      title: '약 1분이면 끝나요',
                      description: '마이페이지에서 언제든 다시 할 수 있어요',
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
                label: '시작하기',
                onPressed: () => context.pushRoute(AppRoute.onboardingRate),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

/// 번호 동그라미 + 제목 + 설명.
class _Point extends StatelessWidget {
  const _Point({
    required this.number,
    required this.title,
    required this.description,
  });

  final int number;
  final String title;
  final String description;

  @override
  Widget build(BuildContext context) {
    return Row(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Container(
          width: AppSizes.tabIcon,
          height: AppSizes.tabIcon,
          alignment: Alignment.center,
          decoration: const BoxDecoration(
            color: AppColors.primary,
            shape: BoxShape.circle,
          ),
          child: Text(
            '$number',
            style: AppTextStyles.badge.copyWith(fontWeight: FontWeight.w700),
          ),
        ),
        const SizedBox(width: AppSpacing.l),
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                title,
                style: AppTextStyles.button.copyWith(
                  fontWeight: FontWeight.w700,
                ),
              ),
              const SizedBox(height: AppSpacing.xxs),
              Text(
                description,
                style: AppTextStyles.caption.copyWith(
                  color: AppColors.textHelper,
                ),
              ),
            ],
          ),
        ),
      ],
    );
  }
}
