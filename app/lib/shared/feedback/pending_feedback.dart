/// 피드백을 아직 남기지 않은 지난 약속이에요. `GET /feedback/pending`의 항목.
///
/// ```json
/// {
///   "appointment_id": 7,
///   "title": "토요일 성수 브런치",
///   "starts_at": "2026-11-21T11:00:00+09:00",
///   "status": "resulted",
///   "my_level": 4,
///   "other_nicknames": ["민지", "서연"]
/// }
/// ```
class PendingFeedback {
  const PendingFeedback({
    required this.appointmentId,
    required this.title,
    required this.startsAt,
    required this.myLevel,
    required this.otherNicknames,
  });

  factory PendingFeedback.fromJson(Map<String, dynamic> json) =>
      PendingFeedback(
        appointmentId: json['appointment_id'] as int,
        title: json['title'] as String,
        startsAt: DateTime.parse(json['starts_at'] as String),
        myLevel: json['my_level'] as int?,
        otherNicknames: [
          for (final n in json['other_nicknames'] as List? ?? const []) '$n',
        ],
      );

  final int appointmentId;
  final String title;
  final DateTime startsAt;

  /// 내 결과 레벨. 레벨을 내지 않아 결과가 없으면 `null`이에요.
  final int? myLevel;

  /// 나를 뺀 참여자 닉네임.
  final List<String> otherNicknames;
}
