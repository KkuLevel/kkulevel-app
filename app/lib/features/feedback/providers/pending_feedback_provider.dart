import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../data/feedback_repository.dart';
import '../data/pending_feedback.dart';

/// 피드백을 안 남긴 지난 약속 전체. 제출한 뒤에는 `ref.invalidate`로 다시 불러요.
final pendingFeedbacksProvider = FutureProvider<List<PendingFeedback>>(
  (ref) => ref.watch(feedbackRepositoryProvider).fetchPending(),
);

/// 약속 하나의 피드백 대상 정보. 이미 남겼거나 대상이 아니면 `null`이에요.
final pendingFeedbackProvider = FutureProvider.family<PendingFeedback?, int>((
  ref,
  appointmentId,
) async {
  final items = await ref.watch(pendingFeedbacksProvider.future);
  for (final p in items) {
    if (p.appointmentId == appointmentId) return p;
  }
  return null;
});
