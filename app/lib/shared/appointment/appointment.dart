/// 약속 모델이에요. 03 홈(`home`)과 04~10 약속 화면(`appointment`)이 같이 써서 `shared/`에 둬요.
///
/// 다른 참여자의 선택 레벨은 서버 응답에 없어요 (A-8). 그래서 모델에도 내 레벨([AppointmentDetail.myLevel])만 있고,
/// 참여자는 제출했는지([Participant.submitted])만 알아요.
library;

/// 약속 상태 (A-5). 서버 값은 소문자예요.
enum AppointmentStatus {
  collecting('collecting'),
  resulted('resulted'),
  cancelled('cancelled'),
  done('done');

  const AppointmentStatus(this.apiValue);

  final String apiValue;

  /// 모르는 값이 오면 [collecting]으로 봐요 (앱이 먼저 배포됐을 때 화면이 깨지지 않게).
  static AppointmentStatus fromApi(Object? value) => values.firstWhere(
    (s) => s.apiValue == value,
    orElse: () => AppointmentStatus.collecting,
  );
}

/// 초대 코드로 들어온 사람의 응답 (A-4).
enum ParticipantStatus {
  joined('joined'),
  declined('declined');

  const ParticipantStatus(this.apiValue);

  final String apiValue;

  static ParticipantStatus? fromApi(Object? value) {
    for (final s in values) {
      if (s.apiValue == value) return s;
    }
    return null;
  }
}

/// `GET /appointments`의 항목 (03 홈 카드).
///
/// ```json
/// {
///   "id": 7, "title": "토요일 성수 브런치", "starts_at": "2026-12-05T11:30:00+09:00",
///   "place": "성수역 3번 출구", "status": "collecting", "created_by_me": true,
///   "my_submitted": false, "submitted_count": 1, "participant_count": 2
/// }
/// ```
class AppointmentSummary {
  const AppointmentSummary({
    required this.id,
    required this.title,
    required this.startsAt,
    required this.place,
    required this.status,
    required this.createdByMe,
    required this.mySubmitted,
    required this.submittedCount,
    required this.participantCount,
  });

  factory AppointmentSummary.fromJson(Map<String, dynamic> json) =>
      AppointmentSummary(
        id: json['id'] as int,
        title: json['title'] as String,
        startsAt: DateTime.parse(json['starts_at'] as String),
        place: json['place'] as String?,
        status: AppointmentStatus.fromApi(json['status']),
        createdByMe: json['created_by_me'] as bool? ?? false,
        mySubmitted: json['my_submitted'] as bool? ?? false,
        submittedCount: json['submitted_count'] as int? ?? 0,
        participantCount: json['participant_count'] as int? ?? 0,
      );

  final int id;
  final String title;
  final DateTime startsAt;
  final String? place;
  final AppointmentStatus status;
  final bool createdByMe;
  final bool mySubmitted;
  final int submittedCount;
  final int participantCount;
}

/// 참여자 한 명. 레벨 값은 없고 제출 여부만 있어요.
class Participant {
  const Participant({
    required this.isMe,
    required this.isCreator,
    required this.submitted,
  });

  factory Participant.fromJson(Map<String, dynamic> json) => Participant(
    isMe: json['is_me'] as bool? ?? false,
    isCreator: json['is_creator'] as bool? ?? false,
    submitted: json['submitted'] as bool? ?? false,
  );

  final bool isMe;
  final bool isCreator;
  final bool submitted;
}

/// `GET /appointments/{id}` 등 약속 하나 (05, 05-B, 10).
///
/// 생성(`POST /appointments`), 참여(`POST /appointments/join`), 수정(`PATCH`), 레벨 제출(`PUT .../my-level`)도
/// 같은 형식으로 돌려줘요.
class AppointmentDetail {
  const AppointmentDetail({
    required this.id,
    required this.title,
    required this.startsAt,
    required this.place,
    required this.status,
    required this.inviteCode,
    required this.createdByMe,
    required this.myLevel,
    required this.participants,
  });

  factory AppointmentDetail.fromJson(Map<String, dynamic> json) =>
      AppointmentDetail(
        id: json['id'] as int,
        title: json['title'] as String,
        startsAt: DateTime.parse(json['starts_at'] as String),
        place: json['place'] as String?,
        status: AppointmentStatus.fromApi(json['status']),
        inviteCode: json['invite_code'] as String? ?? '',
        createdByMe: json['created_by_me'] as bool? ?? false,
        myLevel: json['my_level'] as int?,
        participants: [
          for (final p in json['participants'] as List? ?? const [])
            Participant.fromJson(Map<String, dynamic>.from(p as Map)),
        ],
      );

  final int id;
  final String title;
  final DateTime startsAt;
  final String? place;
  final AppointmentStatus status;
  final String inviteCode;
  final bool createdByMe;

  /// 내가 고른 선택 레벨. 아직 제출하지 않았으면 `null`이에요.
  final int? myLevel;

  /// 참여 중인 사람, 참여한 순서. 나와 만든 사람도 들어 있어요.
  final List<Participant> participants;

  int get participantCount => participants.length;
  int get submittedCount => participants.where((p) => p.submitted).length;
  bool get mySubmitted => myLevel != null;
  bool get isCollecting => status == AppointmentStatus.collecting;
}

/// `GET /appointments/invites/{invite_code}` (04-B 미리보기).
class InvitePreview {
  const InvitePreview({
    required this.id,
    required this.title,
    required this.startsAt,
    required this.place,
    required this.status,
    required this.participantCount,
    required this.myStatus,
  });

  factory InvitePreview.fromJson(Map<String, dynamic> json) => InvitePreview(
    id: json['id'] as int,
    title: json['title'] as String,
    startsAt: DateTime.parse(json['starts_at'] as String),
    place: json['place'] as String?,
    status: AppointmentStatus.fromApi(json['status']),
    participantCount: json['participant_count'] as int? ?? 0,
    myStatus: ParticipantStatus.fromApi(json['my_status']),
  );

  final int id;
  final String title;
  final DateTime startsAt;
  final String? place;
  final AppointmentStatus status;
  final int participantCount;

  /// 이미 응답했으면 `joined` 또는 `declined`, 처음이면 `null`.
  final ParticipantStatus? myStatus;
}

/// `GET /appointments/{id}/result` (06). 내 결과만 있어요 (A-9).
///
/// 결과 레벨은 공통 레벨을 내 스케일로 되돌린 값이라, 같은 약속이어도 사람마다 달라요 (C-5).
/// 다른 참여자의 결과 레벨은 서버가 보내지 않아요.
///
/// ```json
/// { "result_level": 4, "participant_count": 3 }
/// ```
class AppointmentResult {
  const AppointmentResult({
    required this.resultLevel,
    required this.participantCount,
  });

  factory AppointmentResult.fromJson(Map<String, dynamic> json) =>
      AppointmentResult(
        resultLevel: json['result_level'] as int?,
        participantCount: json['participant_count'] as int? ?? 0,
      );

  /// 1~5. 내가 레벨을 내지 않았는데 결과가 나왔으면 `null`이에요 (#36).
  final int? resultLevel;

  /// 결과 계산에 들어간 인원. 전원이 제출했으면 참여 인원과 같아요.
  final int participantCount;
}

/// 약속 날짜와 시각: "11.7 (토) 오후 1:00" (Figma 카드 메타 정보).
String formatAppointmentDateTime(DateTime dateTime) =>
    '${formatAppointmentDate(dateTime)} ${formatAppointmentTime(dateTime)}';

/// "11.7 (토)"
String formatAppointmentDate(DateTime dateTime) {
  final t = dateTime.toLocal();
  const weekdays = ['월', '화', '수', '목', '금', '토', '일'];
  return '${t.month}.${t.day} (${weekdays[t.weekday - 1]})';
}

/// "오후 1:00", "오전 12:30"
String formatAppointmentTime(DateTime dateTime) {
  final t = dateTime.toLocal();
  final period = t.hour < 12 ? '오전' : '오후';
  final hour = t.hour % 12 == 0 ? 12 : t.hour % 12;
  return '$period $hour:${t.minute.toString().padLeft(2, '0')}';
}

/// 카드와 요약 줄의 "11.7 (토) 오후 1:00 · 성수". 장소가 없으면 일시만.
String appointmentMeta(DateTime startsAt, String? place) {
  final when = formatAppointmentDateTime(startsAt);
  return place == null || place.isEmpty ? when : '$when · $place';
}
