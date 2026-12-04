import '../../../core/api/api_exception.dart';
import '../../../shared/appointment/appointment.dart';
import '../../../shared/appointment/appointment_repository.dart';

/// 레벨 구간 설명 (정책서 S-4, S-5). 02가 서버에서 받는 `level_labels`(V9 시드)와 같은 문구예요.
/// 05·06은 이 문구를 서버에서 받지 않아서, 서버 문구가 바뀌면 여기도 같이 바꿔요.
const levelLabels = {
  1: '집 앞 편의점',
  2: '동네 카페',
  3: '친구랑 저녁 약속',
  4: '데이트·소개팅',
  5: '꾸꾸꾸꾸꾸',
};

/// 참여자를 부르는 이름. 닉네임 API가 없어서 순서로 불러요.
/// 나는 "나", 만든 사람은 "만든 사람", 나머지는 참여한 순서대로 "참여자 1", "참여자 2".
// TODO(api): 참여자 닉네임이 응답에 생기면 교체 (auth의 사용자 조회 이후).
List<String> participantNames(List<Participant> participants) {
  var n = 0;
  return [
    for (final p in participants)
      if (p.isMe) '나' else if (p.isCreator) '만든 사람' else '참여자 ${++n}',
  ];
}

/// API 에러를 사용자에게 보여 줄 문구로 바꿔요. `e.message`는 보여 주지 않아요.
String appointmentErrorText(Object error) {
  if (error is! ApiException) return '잠시 후 다시 시도해 주세요';
  return switch (error.code) {
    AppointmentErrorCode.notFound => '없는 약속이에요',
    AppointmentErrorCode.scaleRequired => '기준 착장 평가가 필요해요',
    AppointmentErrorCode.forbidden => '참여 중인 약속이 아니에요',
    AppointmentErrorCode.notCollecting => '레벨을 받는 중인 약속이 아니에요',
    AppointmentErrorCode.alreadyCancelled => '이미 취소된 약속이에요',
    AppointmentErrorCode.alreadyJoined => '이미 참여 중인 약속이에요',
    AppointmentErrorCode.inviteCodeNotFound => '없는 초대 코드예요',
    AppointmentErrorCode.notResulted => '아직 결과가 나오지 않았어요',
    AppointmentErrorCode.tooFewSubmissions => '2명 이상 레벨을 입력해야 결과를 낼 수 있어요',
    AppointmentErrorCode.scaleNotFound => '기준 착장 평가를 마치지 않은 참여자가 있어요',
    ApiErrorCode.network || ApiErrorCode.timeout => '인터넷 연결을 확인해 주세요',
    _ => '잠시 후 다시 시도해 주세요',
  };
}

/// 10 [공유]로 보내는 초대 문구. 받은 사람이 문구만 보고 04-B에서 코드를 넣을 수 있게 입장 방법까지 적어요.
/// 링크 공유는 확장 범위라 코드만 보내요 (N-2).
String inviteShareText(AppointmentDetail a) => [
  "[꾸레벨] '${a.title}' 약속에 초대해요",
  '일시: ${formatAppointmentDateTime(a.startsAt)}',
  if (a.place case final place? when place.isNotEmpty) '장소: $place',
  '초대 코드: ${a.inviteCode}',
  '꾸레벨 앱 홈 > + > 초대 코드로 입장에서 코드를 넣어 주세요',
].join('\n');

/// 입력받는 중이 아닌 약속의 안내 문구. 입력받는 중이면 `null`.
String? closedNotice(AppointmentStatus status) => switch (status) {
  AppointmentStatus.collecting => null,
  AppointmentStatus.resulted => '결과가 나온 약속이에요',
  AppointmentStatus.cancelled => '취소된 약속이에요',
  AppointmentStatus.done => '끝난 약속이에요',
};
