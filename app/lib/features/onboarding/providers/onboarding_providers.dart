import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../data/onboarding_models.dart';
import '../data/onboarding_repository.dart';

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
  OnboardingSummary? build() => null;

  void set(OnboardingSummary? summary) => state = summary;
}

/// 초대 코드로 약속에 들어오다가 온보딩으로 온 사람의 코드 (handoff: 02-9 → 04-B, 가입 과정 동안 보관).
///
/// 04-B에서 기준 착장 평가가 없어 막히면(`SCALE_REQUIRED`) [PendingInviteCode.remember]로 남기고,
/// 02-9가 [초대받은 약속 보기]로 그 코드를 들고 04-B로 돌려보내요. 앱 메모리에만 둬요.
final pendingInviteCodeProvider = NotifierProvider<PendingInviteCode, String?>(
  PendingInviteCode.new,
);

class PendingInviteCode extends Notifier<String?> {
  @override
  String? build() => null;

  void remember(String code) {
    final trimmed = code.trim();
    state = trimmed.isEmpty ? null : trimmed;
  }

  void clear() => state = null;
}
