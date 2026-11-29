/// 07-B 문구를 만드는 함수들이에요.
library;

import '../../../core/api/api_exception.dart';
import '../../../shared/feedback/feedback_repository.dart';

String feedbackErrorText(Object error) => switch (error) {
  ApiException(code: feedbackAlreadySubmitted) => '이미 피드백을 남긴 약속이에요',
  ApiException(code: feedbackNotAllowed) => '피드백을 남길 수 없는 약속이에요',
  ApiException(isNetworkError: true) => '인터넷 연결을 확인해 주세요',
  _ => '잠시 후 다시 시도해 주세요',
};

/// 약속 날짜를 오늘 기준으로 짧게: 오늘, 어제, 3일 전, 11월 2일.
String relativeDayLabel(DateTime startsAt, DateTime now) {
  final start = startsAt.toLocal();
  final days = DateTime(
    now.year,
    now.month,
    now.day,
  ).difference(DateTime(start.year, start.month, start.day)).inDays;
  return switch (days) {
    <= 0 => '오늘',
    1 => '어제',
    < 7 => '$days일 전',
    _ => '${start.month}월 ${start.day}일',
  };
}

/// "나는 Lv 4로 감". 3은 "삼"이라 "Lv 3으로".
String myLevelLabel(int level) => '나는 Lv $level${level == 3 ? '으로' : '로'} 감';

/// "민지, 서연을 떠올리며 골라 주세요". 4명 이상이면 "민지, 서연 외 2명을".
String othersPrompt(List<String> nicknames) {
  if (nicknames.isEmpty) return '함께한 사람들을 떠올리며 골라 주세요';
  final names = nicknames.length <= 3
      ? nicknames.join(', ')
      : '${nicknames.take(2).join(', ')} 외 ${nicknames.length - 2}명';
  return '$names${objectParticle(names)} 떠올리며 골라 주세요';
}

/// 목적격 조사 "을"/"를". 마지막 글자가 한글이 아니면 "을(를)".
String objectParticle(String word) {
  if (word.isEmpty) return '을(를)';
  final code = word.codeUnitAt(word.length - 1);
  if (code < 0xAC00 || code > 0xD7A3) return '을(를)';
  return (code - 0xAC00) % 28 == 0 ? '를' : '을';
}
