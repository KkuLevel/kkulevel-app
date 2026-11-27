import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_providers.dart';
import 'feedback_answer.dart';
import 'pending_feedback.dart';

/// `--dart-define=FAKE_FEEDBACK=true`로 실행하면 서버 없이 가짜 약속으로 07-B를 확인해요.
/// `feedback` 서버 기능이 생기기 전에 화면을 볼 때 써요.
const _useFakeFeedback = bool.fromEnvironment('FAKE_FEEDBACK');

final feedbackRepositoryProvider = Provider<FeedbackRepository>(
  (ref) => _useFakeFeedback
      ? FakeFeedbackRepository.sample()
      : ApiFeedbackRepository(ref.watch(apiClientProvider)),
);

/// 피드백 API. 실패하면 `ApiException`을 던져요.
///
/// | 에러 코드 | 언제 |
/// |---|---|
/// | `FEEDBACK_ALREADY_SUBMITTED` (409) | 이 약속에 이미 피드백을 남김 (#18 제안) |
// TODO(api): feedback 서버 기능과 #18이 확정되면 경로·필드·에러 코드를 맞춰요.
abstract interface class FeedbackRepository {
  /// GET /feedback/pending → 피드백을 안 남긴 지난 약속
  Future<List<PendingFeedback>> fetchPending();

  /// POST /feedback `{appointment_id, answer}`
  Future<void> submit({
    required int appointmentId,
    required FeedbackAnswer answer,
  });
}

/// [FeedbackRepository.submit]에서 이미 남긴 약속일 때의 에러 코드.
const feedbackAlreadySubmitted = 'FEEDBACK_ALREADY_SUBMITTED';

class ApiFeedbackRepository implements FeedbackRepository {
  ApiFeedbackRepository(this._api);

  final ApiClient _api;

  @override
  Future<List<PendingFeedback>> fetchPending() =>
      _api.getItems('/feedback/pending', PendingFeedback.fromJson);

  @override
  Future<void> submit({
    required int appointmentId,
    required FeedbackAnswer answer,
  }) async {
    await _api.post(
      '/feedback',
      data: {'appointment_id': appointmentId, 'answer': answer.apiValue},
    );
  }
}

/// 기기 안에서만 동작하는 가짜 저장소예요. 테스트와 `FAKE_FEEDBACK`에서 써요.
class FakeFeedbackRepository implements FeedbackRepository {
  FakeFeedbackRepository([List<PendingFeedback> pending = const []])
    : _pending = [...pending];

  /// 개발 메뉴의 샘플 약속(id 1)으로 바로 07-B를 볼 수 있는 데이터.
  factory FakeFeedbackRepository.sample() {
    final yesterday = DateTime.now().subtract(const Duration(days: 1));
    return FakeFeedbackRepository([
      PendingFeedback(
        appointmentId: 1,
        title: '토요일 성수 브런치',
        startsAt: DateTime(yesterday.year, yesterday.month, yesterday.day, 11),
        myLevel: 4,
        otherNicknames: const ['민지', '서연'],
      ),
    ]);
  }

  final List<PendingFeedback> _pending;

  /// 지금까지 제출된 답. 테스트에서 확인해요.
  final submitted = <int, FeedbackAnswer>{};

  @override
  Future<List<PendingFeedback>> fetchPending() async => [..._pending];

  @override
  Future<void> submit({
    required int appointmentId,
    required FeedbackAnswer answer,
  }) async {
    final removed = _pending.length;
    _pending.removeWhere((p) => p.appointmentId == appointmentId);
    if (_pending.length == removed) {
      throw const ApiException(
        statusCode: 409,
        code: feedbackAlreadySubmitted,
        message: 'already submitted',
      );
    }
    submitted[appointmentId] = answer;
  }
}
