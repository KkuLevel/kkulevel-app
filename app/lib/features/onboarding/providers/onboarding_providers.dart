import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../shared/auth/session_provider.dart';

import '../data/onboarding_models.dart';
import '../data/onboarding_repository.dart';

export '../../../shared/appointment/pending_invite_code_provider.dart';

/// 기준 착장 목록 + 구간 문구. 02-0에서 미리 불러와서 02에서 그대로 써요.
final onboardingSetProvider = FutureProvider<OnboardingSet>(
  (ref) => ref.watch(onboardingRepositoryProvider).fetchSet(),
);

/// 02에서 제출한 결과. 02-9가 읽어요. 아직 제출 전이거나 서버가 요약을 안 주면 `null`.
final onboardingSummaryProvider =
    NotifierProvider<OnboardingSummaryNotifier, OnboardingSummary?>(
      OnboardingSummaryNotifier.new,
    );

class OnboardingSummaryNotifier extends Notifier<OnboardingSummary?> {
  @override
  OnboardingSummary? build() {
    ref.watch(sessionProvider.select((session) => session?.user.id));
    return null;
  }

  void set(OnboardingSummary? summary) => state = summary;
}
