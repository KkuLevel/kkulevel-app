import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../auth/session_provider.dart';

/// 초대 코드로 약속에 들어오다가 온보딩으로 온 사람의 코드 (handoff: 02-9 → 04-B, 가입 과정 동안 보관).
///
/// 04-B에서 기준 착장 평가가 없어 막히면(`SCALE_REQUIRED`) [PendingInviteCode.remember]로 남기고,
/// 02-9가 [초대받은 약속 보기]로 그 코드를 들고 04-B로 돌려보내요. 앱 메모리에만 둬요.
final pendingInviteCodeProvider = NotifierProvider<PendingInviteCode, String?>(
  PendingInviteCode.new,
);

class PendingInviteCode extends Notifier<String?> {
  @override
  String? build() {
    ref.listen(sessionProvider.select((session) => session?.user.id), (
      previous,
      next,
    ) {
      // 로그인 전 받은 코드는 첫 로그인까지 유지하고, 기존 계정이 끝나면 지워요.
      if (previous != null && previous != next) state = null;
    });
    return null;
  }

  void remember(String code) {
    final trimmed = code.trim();
    state = trimmed.isEmpty ? null : trimmed;
  }

  void clear() => state = null;
}
