import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_providers.dart';
import 'feedback_answer.dart';
import 'pending_feedback.dart';

/// `--dart-define=FAKE_FEEDBACK=true`로 실행하면 서버 없이 가짜 약속으로 07-B를 확인해요.
/// 서버 없이 화면을 볼 때 써요.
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
/// | `FEEDBACK_ALREADY_SUBMITTED` (409) | 이 약속에 이미 피드백을 남김 |
/// | `FEEDBACK_NOT_ALLOWED` (403) | 참여 중인, 시작이 지난 resulted·done 약속이 아님 |
/// | `SCALE_NOT_FOUND` (404) | 내 스케일이 없음. 피드백은 저장되지 않음 |
abstract interface class FeedbackRepository {
  /// GET /feedback/pending → {items: [...]}. my_level은 내 결과 레벨이고 없으면 null이에요.
  /// status(resulted/done)는 화면에서 쓰지 않아 모델에 담지 않아요.
  /// other_nicknames는 users 연동 전까지 빈 목록이에요.
  Future<List<PendingFeedback>> fetchPending();

  /// POST /feedback `{appointment_id, answer}` → 201 {appointment_id, answer, created_at}.
  /// 화면에서 응답 필드는 쓰지 않아요.
  Future<void> submit({
    required int appointmentId,
    required FeedbackAnswer answer,
  });
}

/// [FeedbackRepository.submit]에서 이미 남긴 약속일 때의 에러 코드.
const feedbackAlreadySubmitted = 'FEEDBACK_ALREADY_SUBMITTED';

/// 403. 피드백을 남길 수 없는 약속.
const feedbackNotAllowed = 'FEEDBACK_NOT_ALLOWED';

/// 피드백 제출에서만 내 스케일이 없다는 뜻이에요. 결과 내기의 같은 코드는 다른 참여자를 뜻해요.
const feedbackScaleNotFound = 'SCALE_NOT_FOUND';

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
    if (submitted.containsKey(appointmentId)) {
      throw const ApiException(
        statusCode: 409,
        code: feedbackAlreadySubmitted,
        message: 'already submitted',
      );
    }
    final removed = _pending.length;
    _pending.removeWhere((p) => p.appointmentId == appointmentId);
    if (_pending.length == removed) {
      throw const ApiException(
        statusCode: 403,
        code: feedbackNotAllowed,
        message: 'feedback not allowed',
      );
    }
    submitted[appointmentId] = answer;
  }
}
