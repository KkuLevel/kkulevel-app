import 'package:flutter_test/flutter_test.dart';
import 'package:kkulevel/core/api/api_exception.dart';
import 'package:kkulevel/features/feedback/data/feedback_answer.dart';
import 'package:kkulevel/features/feedback/data/feedback_repository.dart';
import 'package:kkulevel/features/feedback/data/pending_feedback.dart';
import 'package:kkulevel/features/feedback/widgets/feedback_texts.dart';

void main() {
  group('PendingFeedback.fromJson', () {
    test('snake_case 필드를 읽는다', () {
      final p = PendingFeedback.fromJson({
        'appointment_id': 7,
        'title': '토요일 성수 브런치',
        'starts_at': '2026-11-21T11:00:00+09:00',
        'status': 'resulted',
        'my_level': 4,
        'other_nicknames': ['민지', '서연'],
      });
      expect(p.appointmentId, 7);
      expect(p.startsAt, DateTime.utc(2026, 11, 21, 2));
      expect(p.myLevel, 4);
      expect(p.otherNicknames, ['민지', '서연']);
    });

    test('my_level과 other_nicknames는 없어도 된다', () {
      final p = PendingFeedback.fromJson({
        'appointment_id': 7,
        'title': 't',
        'starts_at': '2026-11-21T11:00:00+09:00',
        'my_level': null,
      });
      expect(p.myLevel, isNull);
      expect(p.otherNicknames, isEmpty);
    });
  });

  test('answer는 API 값으로 소문자를 쓴다', () {
    expect(FeedbackAnswer.values.map((a) => a.apiValue), [
      'more',
      'similar',
      'less',
    ]);
  });

  test('가짜 저장소는 같은 약속을 두 번 받으면 409를 낸다', () async {
    final repo = FakeFeedbackRepository.sample();
    await repo.submit(appointmentId: 1, answer: FeedbackAnswer.more);
    expect(await repo.fetchPending(), isEmpty);
    await expectLater(
      repo.submit(appointmentId: 1, answer: FeedbackAnswer.more),
      throwsA(
        isA<ApiException>().having(
          (e) => e.code,
          'code',
          feedbackAlreadySubmitted,
        ),
      ),
    );
  });

  test('가짜 저장소는 대상이 아닌 약속에 403을 내고 대기 목록을 유지한다', () async {
    final repo = FakeFeedbackRepository.sample();
    await expectLater(
      repo.submit(appointmentId: 99, answer: FeedbackAnswer.more),
      throwsA(
        isA<ApiException>()
            .having((e) => e.statusCode, 'statusCode', 403)
            .having((e) => e.code, 'code', 'FEEDBACK_NOT_ALLOWED'),
      ),
    );
    expect((await repo.fetchPending()).single.appointmentId, 1);
    expect(repo.submitted, isEmpty);
  });

  group('문구', () {
    final now = DateTime(2026, 11, 24, 10);

    test('약속 날짜', () {
      expect(relativeDayLabel(DateTime(2026, 11, 24, 9), now), '오늘');
      expect(relativeDayLabel(DateTime(2026, 11, 23, 23), now), '어제');
      expect(relativeDayLabel(DateTime(2026, 11, 20, 12), now), '4일 전');
      expect(relativeDayLabel(DateTime(2026, 11, 2, 12), now), '11월 2일');
    });

    test('참여자와 조사', () {
      expect(othersPrompt(['민지', '서연']), '민지, 서연을 떠올리며 골라 주세요');
      expect(othersPrompt(['서연', '민지']), '서연, 민지를 떠올리며 골라 주세요');
      expect(othersPrompt(['a', 'b', 'c', 'd']), 'a, b 외 2명을 떠올리며 골라 주세요');
      expect(othersPrompt(['Alex']), 'Alex을(를) 떠올리며 골라 주세요');
      expect(othersPrompt([]), '함께한 사람들을 떠올리며 골라 주세요');
    });

    test('내 레벨', () {
      expect(myLevelLabel(4), '나는 Lv 4로 감');
      expect(myLevelLabel(3), '나는 Lv 3으로 감');
      expect(myLevelLabel(1), '나는 Lv 1로 감');
    });
  });
}
