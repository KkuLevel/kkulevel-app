import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/router/app_route.dart';
import '../../../core/theme/app_theme.dart';
import '../../../shared/widgets/widgets.dart';
import '../providers/onboarding_providers.dart';
import '../widgets/scale_summary_card.dart';

/// 02-9 온보딩 완료 요약
///
/// 요약값이 없으면(서버가 주지 않음) 카드 없이 완료 문구만 보여요.
/// 초대 코드로 들어오다 온보딩으로 온 사람([pendingInviteCodeProvider])은 첫 버튼이
/// [초대받은 약속 보기](→ 04-B, 코드 채워서)로 바뀌어요.
class OnboardingDoneScreen extends ConsumerWidget {
  const OnboardingDoneScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final summary = ref.watch(onboardingSummaryProvider);
    final inviteCode = ref.watch(pendingInviteCodeProvider);
    // 평가 화면으로 되돌아가지 않도록 시스템 뒤로 가기는 홈으로 보내요.
    return PopScope(
      canPop: false,
      onPopInvokedWithResult: (didPop, _) {
        if (!didPop) context.goRoute(AppRoute.home);
      },
      child: Scaffold(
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
                      const SizedBox(height: 40),
                      const _DoneIcon(),
                      const SizedBox(height: AppSpacing.xxl),
                      const Text(
                        '내 꾸밈 기준이 완성됐어요',
                        style: AppTextStyles.headline,
                      ),
                      const SizedBox(height: AppSpacing.s),
                      const Text(
                        '이제 약속마다 이 기준으로 레벨을 맞춰 드려요',
                        style: AppTextStyles.lead,
                      ),
                      if (summary != null) ...[
                        const SizedBox(height: 28),
                        ScaleSummaryCard(meanOffset: summary.meanOffset),
                      ],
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
                  AppSpacing.m,
                ),
                child: Column(
                  children: [
                    if (inviteCode != null)
                      AppPrimaryButton(
                        label: '초대받은 약속 보기',
                        onPressed: () {
                          ref.read(pendingInviteCodeProvider.notifier).clear();
                          context.goNamed(
                            AppRoute.appointmentJoin.name,
                            queryParameters: {'code': inviteCode},
                          );
                        },
                      )
                    else
                      AppPrimaryButton(
                        label: '첫 약속 만들기',
                        onPressed: () =>
                            context.goRoute(AppRoute.appointmentCreate),
                      ),
                    const SizedBox(height: AppSpacing.xs),
                    TextButton(
                      onPressed: () => context.goRoute(AppRoute.home),
                      style: TextButton.styleFrom(
                        foregroundColor: AppColors.textHelper,
                        textStyle: AppTextStyles.body,
                      ),
                      child: const Text('홈으로'),
                    ),
                  ],
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

/// 진한 분홍 원 안의 체크.
class _DoneIcon extends StatelessWidget {
  const _DoneIcon();

  @override
  Widget build(BuildContext context) {
    return const ExcludeSemantics(
      child: DecoratedBox(
        decoration: BoxDecoration(
          color: AppColors.primary,
          shape: BoxShape.circle,
        ),
        child: SizedBox.square(
          dimension: 64,
          child: Icon(Icons.check, color: AppColors.onPrimary, size: 28),
        ),
      ),
    );
  }
}
