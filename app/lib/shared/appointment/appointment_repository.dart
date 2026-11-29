import 'dart:math';

import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/api/api_providers.dart';
import 'appointment.dart';

/// `--dart-define=FAKE_APPOINTMENTS=true`로 실행하면 서버 없이 기기 안의 샘플 약속으로 03~10을 확인해요.
/// 로그인(auth) 서버가 생기기 전에 화면을 볼 때 써요.
const _useFakeAppointments = bool.fromEnvironment('FAKE_APPOINTMENTS');

final appointmentRepositoryProvider = Provider<AppointmentRepository>(
  (ref) => _useFakeAppointments
      ? FakeAppointmentRepository.sample()
      : ApiAppointmentRepository(ref.watch(apiClientProvider)),
);

/// 서버 에러 코드 (#52). 화면은 `ApiException.code`를 이 값과 비교해요.
abstract final class AppointmentErrorCode {
  /// 404. 없는 약속
  static const notFound = 'APPOINTMENT_NOT_FOUND';

  /// 409. 기준 착장 평가(스케일)가 없는데 약속을 만들거나 참여함 (scale 코드, #17). 02-0 온보딩으로 보내요.
  static const scaleRequired = 'SCALE_REQUIRED';

  /// 403. 참여 중이 아닌 약속을 봄, 만든 사람이 아닌데 수정·취소
  static const forbidden = 'APPOINTMENT_FORBIDDEN';

  /// 409. 입력받는 중이 아닌 약속에 참여·거절·레벨 제출 (결과가 나온 뒤 수정 포함)
  static const notCollecting = 'APPOINTMENT_NOT_COLLECTING';

  /// 409. 이미 취소된 약속을 취소하거나 수정
  static const alreadyCancelled = 'APPOINTMENT_ALREADY_CANCELLED';

  /// 409. 참여 중인 사람이 거절
  static const alreadyJoined = 'APPOINTMENT_ALREADY_JOINED';

  /// 404. 없는 초대 코드
  static const inviteCodeNotFound = 'INVITE_CODE_NOT_FOUND';

  /// 409. 결과가 아직 나오지 않은 약속의 결과를 봄
  static const notResulted = 'APPOINTMENT_NOT_RESULTED';

  /// 409. 레벨을 낸 사람이 2명보다 적은데 만든 사람이 결과를 냄 (#36)
  static const tooFewSubmissions = 'APPOINTMENT_TOO_FEW_SUBMISSIONS';

  /// 404. 만든 사람이 결과를 낼 때 스케일이 없는 **다른 제출자**가 있음 (scale 코드, C-8).
  /// 결과 내기에서만 써요. 내 스케일이 없다는 뜻이 아니라서 온보딩으로 보내지 않아요.
  static const scaleNotFound = 'SCALE_NOT_FOUND';
}

/// 약속 API (#52). 실패하면 `ApiException`을 던져요. 에러 코드는 [AppointmentErrorCode].
abstract interface class AppointmentRepository {
  /// GET /appointments → 참여 중인 약속, 시작 시각 순. 취소된 약속은 빠져요.
  Future<List<AppointmentSummary>> fetchMine();

  /// GET /appointments/{id}
  Future<AppointmentDetail> fetch(int id);

  /// POST /appointments `{title, starts_at, place?}`. 만든 사람도 참여자가 돼요.
  /// 기준 착장 평가를 하지 않았으면 409 [AppointmentErrorCode.scaleRequired].
  Future<AppointmentDetail> create({
    required String title,
    required DateTime startsAt,
    String? place,
  });

  /// PATCH /appointments/{id}. 만든 사람만. 값을 모두 보내요 (`place`가 없으면 지워져요).
  Future<AppointmentDetail> update(
    int id, {
    required String title,
    required DateTime startsAt,
    String? place,
  });

  /// POST /appointments/{id}/cancel. 만든 사람만.
  Future<void> cancel(int id);

  /// GET /appointments/invites/{invite_code}
  Future<InvitePreview> fetchInvite(String inviteCode);

  /// POST /appointments/join `{invite_code}`. 이미 참여 중이면 그대로 돌려줘요.
  /// 기준 착장 평가를 하지 않았으면 409 [AppointmentErrorCode.scaleRequired].
  Future<AppointmentDetail> join(String inviteCode);

  /// POST /appointments/{id}/decline
  Future<void> decline(int id);

  /// PUT /appointments/{id}/my-level `{level}`. 처음 제출과 수정이 같아요.
  Future<AppointmentDetail> submitLevel(int id, int level);

  /// POST /appointments/{id}/close. 만든 사람이 레벨을 낸 사람만으로 결과를 내요 (C-2, #36).
  /// 내지 않은 사람은 결과 레벨 없이 끝나요. 낸 사람이 2명보다 적으면 409 [AppointmentErrorCode.tooFewSubmissions].
  Future<AppointmentDetail> close(int id);

  /// GET /appointments/{id}/result → 내 결과 레벨과 계산 인원.
  /// 결과가 나오기 전이면 409 [AppointmentErrorCode.notResulted].
  Future<AppointmentResult> fetchResult(int id);
}

class ApiAppointmentRepository implements AppointmentRepository {
  ApiAppointmentRepository(this._api);

  final ApiClient _api;

  @override
  Future<List<AppointmentSummary>> fetchMine() =>
      _api.getItems('/appointments', AppointmentSummary.fromJson);

  @override
  Future<AppointmentDetail> fetch(int id) =>
      _api.getObject('/appointments/$id', AppointmentDetail.fromJson);

  @override
  Future<AppointmentDetail> create({
    required String title,
    required DateTime startsAt,
    String? place,
  }) async => _detail(
    await _api.post('/appointments', data: _body(title, startsAt, place)),
  );

  @override
  Future<AppointmentDetail> update(
    int id, {
    required String title,
    required DateTime startsAt,
    String? place,
  }) async => _detail(
    await _api.patch('/appointments/$id', data: _body(title, startsAt, place)),
  );

  @override
  Future<void> cancel(int id) async {
    await _api.post('/appointments/$id/cancel');
  }

  @override
  Future<InvitePreview> fetchInvite(String inviteCode) => _api.getObject(
    '/appointments/invites/${Uri.encodeComponent(inviteCode.trim())}',
    InvitePreview.fromJson,
  );

  @override
  Future<AppointmentDetail> join(String inviteCode) async => _detail(
    await _api.post(
      '/appointments/join',
      data: {'invite_code': inviteCode.trim()},
    ),
  );

  @override
  Future<void> decline(int id) async {
    await _api.post('/appointments/$id/decline');
  }

  @override
  Future<AppointmentDetail> submitLevel(int id, int level) async => _detail(
    await _api.put('/appointments/$id/my-level', data: {'level': level}),
  );

  @override
  Future<AppointmentDetail> close(int id) async =>
      _detail(await _api.post('/appointments/$id/close'));

  @override
  Future<AppointmentResult> fetchResult(int id) =>
      _api.getObject('/appointments/$id/result', AppointmentResult.fromJson);

  static AppointmentDetail _detail(Object? body) =>
      ApiClient.parseObject(body, AppointmentDetail.fromJson);

  /// 시각은 시간대가 붙은 ISO 8601로 보내요 (`2026-12-05T11:30:00+09:00`).
  static Map<String, dynamic> _body(
    String title,
    DateTime startsAt,
    String? place,
  ) => {
    'title': title.trim(),
    'starts_at': _isoWithOffset(startsAt),
    'place': (place == null || place.trim().isEmpty) ? null : place.trim(),
  };

  static String _isoWithOffset(DateTime dateTime) {
    final local = dateTime.toLocal();
    final offset = local.timeZoneOffset;
    final sign = offset.isNegative ? '-' : '+';
    String two(int n) => n.abs().toString().padLeft(2, '0');
    final base = local.toIso8601String().split('.').first;
    return '$base$sign${two(offset.inHours)}:${two(offset.inMinutes % 60)}';
  }
}

/// 기기 안에서만 동작하는 가짜 저장소예요. 테스트와 `FAKE_APPOINTMENTS`에서 써요.
///
/// 서버(#52)와 같은 규칙으로 동작해요. 나는 [me]이고, 다른 사람은 레벨만 정해 둔 가짜 참여자예요.
class FakeAppointmentRepository implements AppointmentRepository {
  FakeAppointmentRepository({this.me = 1, this.hasScale = true});

  /// 개발 메뉴의 샘플 약속(id 1)과 초대 코드 `MV4KZ8`로 03~10 흐름을 볼 수 있는 데이터.
  factory FakeAppointmentRepository.sample({
    DateTime? now,
    bool hasScale = true,
  }) {
    final today = now ?? DateTime.now();
    DateTime at(int days, int hour, [int minute = 0]) =>
        DateTime(today.year, today.month, today.day + days, hour, minute);
    return FakeAppointmentRepository(hasScale: hasScale)
      ..addSample(
        id: 1,
        title: '토요일 성수 브런치',
        startsAt: at(3, 11, 30),
        place: '성수역 3번 출구',
        inviteCode: 'K7Q2MX',
        creator: 1,
        levels: {1: null, 2: 4, 3: null},
      )
      ..addSample(
        id: 2,
        title: '동아리 회식',
        startsAt: at(7, 19),
        place: '흑석역 근처',
        inviteCode: 'DNG24H',
        creator: 2,
        levels: {2: 3, 1: 3, 4: null, 5: 2},
      )
      ..addSample(
        id: 3,
        title: '을지로 저녁',
        startsAt: at(-1, 19),
        place: '을지로3가',
        inviteCode: 'ELJ23R',
        creator: 3,
        levels: {3: 4, 1: 4},
        status: AppointmentStatus.resulted,
      )
      ..addSample(
        id: 4,
        title: '지훈이랑 영화',
        startsAt: at(2, 15),
        place: '용산 CGV',
        inviteCode: 'MV4KZ8',
        creator: 6,
        levels: {6: null},
      );
  }

  /// 로그인한 사용자 id
  final int me;

  /// 기준 착장 평가를 마쳤는지. false면 서버(#86)처럼 생성·입장이 409 `SCALE_REQUIRED`예요.
  final bool hasScale;

  final _items = <int, _FakeAppointment>{};
  var _nextId = 100;
  final _random = Random();

  /// 테스트에서 상태를 바꿀 때 써요 (예: 결과가 나온 약속).
  void addSample({
    required int id,
    required String title,
    required DateTime startsAt,
    String? place,
    required String inviteCode,
    required int creator,
    required Map<int, int?> levels,
    AppointmentStatus status = AppointmentStatus.collecting,
  }) {
    _items[id] =
        _FakeAppointment(
            id: id,
            title: title,
            startsAt: startsAt,
            place: place,
            inviteCode: inviteCode,
            creator: creator,
            status: status,
          )
          ..members.addAll({
            for (final e in levels.entries) e.key: _Member(e.value),
          });
  }

  /// 약속 상태를 바꿔요 (결과 계산은 서버 일이라 테스트에서 직접 바꿔요).
  void setStatus(int id, AppointmentStatus status) => _get(id).status = status;

  @override
  Future<List<AppointmentSummary>> fetchMine() async {
    final mine =
        _items.values
            .where(
              (a) =>
                  a.status != AppointmentStatus.cancelled &&
                  a.members[me]?.joined == true,
            )
            .toList()
          ..sort((a, b) => a.startsAt.compareTo(b.startsAt));
    return [
      for (final a in mine)
        AppointmentSummary(
          id: a.id,
          title: a.title,
          startsAt: a.startsAt,
          place: a.place,
          status: a.status,
          createdByMe: a.creator == me,
          mySubmitted: a.members[me]?.level != null,
          submittedCount: a.joined.where((m) => m.level != null).length,
          participantCount: a.joined.length,
        ),
    ];
  }

  @override
  Future<AppointmentDetail> fetch(int id) async {
    final a = _get(id);
    _requireJoined(a);
    return _detail(a);
  }

  @override
  Future<AppointmentDetail> create({
    required String title,
    required DateTime startsAt,
    String? place,
  }) async {
    _requireScale();
    final id = _nextId++;
    addSample(
      id: id,
      title: title.trim(),
      startsAt: startsAt,
      place: _place(place),
      inviteCode: _newCode(),
      creator: me,
      levels: {me: null},
    );
    return _detail(_get(id));
  }

  @override
  Future<AppointmentDetail> update(
    int id, {
    required String title,
    required DateTime startsAt,
    String? place,
  }) async {
    final a = _createdByMe(id);
    if (a.status == AppointmentStatus.cancelled) {
      throw _error(409, AppointmentErrorCode.alreadyCancelled);
    }
    a
      ..title = title.trim()
      ..startsAt = startsAt
      ..place = _place(place);
    return _detail(a);
  }

  @override
  Future<void> cancel(int id) async {
    final a = _createdByMe(id);
    if (a.status == AppointmentStatus.cancelled) {
      throw _error(409, AppointmentErrorCode.alreadyCancelled);
    }
    a.status = AppointmentStatus.cancelled;
  }

  @override
  Future<InvitePreview> fetchInvite(String inviteCode) async {
    final a = _byCode(inviteCode);
    final mine = a.members[me];
    return InvitePreview(
      id: a.id,
      title: a.title,
      startsAt: a.startsAt,
      place: a.place,
      status: a.status,
      participantCount: a.joined.length,
      myStatus: mine == null
          ? null
          : (mine.joined
                ? ParticipantStatus.joined
                : ParticipantStatus.declined),
    );
  }

  @override
  Future<AppointmentDetail> join(String inviteCode) async {
    final a = _byCode(inviteCode);
    final mine = a.members[me];
    if (mine?.joined == true) return _detail(a);
    _requireCollecting(a);
    _requireScale();
    if (mine == null) {
      a.members[me] = _Member(null);
    } else {
      mine.joined = true;
    }
    return _detail(a);
  }

  @override
  Future<void> decline(int id) async {
    final a = _get(id);
    _requireCollecting(a);
    final mine = a.members[me];
    if (mine == null) {
      a.members[me] = _Member(null, joined: false);
    } else if (mine.joined) {
      throw _error(409, AppointmentErrorCode.alreadyJoined);
    }
  }

  @override
  Future<AppointmentDetail> submitLevel(int id, int level) async {
    final a = _get(id);
    final mine = _requireJoined(a);
    _requireCollecting(a);
    mine.level = level;
    // 서버처럼 참여 중인 사람이 2명 이상이고 전원이 냈으면 결과가 나와요 (#80)
    final joined = a.joined.toList();
    if (joined.length >= 2 && joined.every((m) => m.level != null)) {
      a.status = AppointmentStatus.resulted;
    }
    return _detail(a);
  }

  @override
  Future<AppointmentDetail> close(int id) async {
    final a = _createdByMe(id);
    _requireCollecting(a);
    if (a.joined.where((m) => m.level != null).length < 2) {
      throw _error(409, AppointmentErrorCode.tooFewSubmissions);
    }
    a.status = AppointmentStatus.resulted;
    return _detail(a);
  }

  @override
  Future<AppointmentResult> fetchResult(int id) async {
    final a = _get(id);
    final mine = _requireJoined(a);
    if (a.status != AppointmentStatus.resulted &&
        a.status != AppointmentStatus.done) {
      throw _error(409, AppointmentErrorCode.notResulted);
    }
    // 가짜 스케일은 모두 a=1, b=0이라, 결과 레벨은 제출한 레벨 평균을 반올림한 값이에요
    // (internal-api §2의 가짜 Service와 같아요). 레벨을 내지 않은 사람은 결과가 없어요.
    final levels = [for (final m in a.joined) ?m.level];
    final common = levels.isEmpty
        ? null
        : (levels.reduce((x, y) => x + y) / levels.length + 0.5).floor();
    return AppointmentResult(
      resultLevel: mine.level == null ? null : common,
      participantCount: levels.length,
    );
  }

  AppointmentDetail _detail(_FakeAppointment a) => AppointmentDetail(
    id: a.id,
    title: a.title,
    startsAt: a.startsAt,
    place: a.place,
    status: a.status,
    inviteCode: a.inviteCode,
    createdByMe: a.creator == me,
    myLevel: a.members[me]?.joined == true ? a.members[me]?.level : null,
    participants: [
      for (final e in a.members.entries)
        if (e.value.joined)
          Participant(
            isMe: e.key == me,
            isCreator: e.key == a.creator,
            submitted: e.value.level != null,
          ),
    ],
  );

  _FakeAppointment _get(int id) =>
      _items[id] ?? (throw _error(404, AppointmentErrorCode.notFound));

  _FakeAppointment _byCode(String code) {
    final normalized = code.trim().toUpperCase();
    for (final a in _items.values) {
      if (a.inviteCode == normalized) return a;
    }
    throw _error(404, AppointmentErrorCode.inviteCodeNotFound);
  }

  _FakeAppointment _createdByMe(int id) {
    final a = _get(id);
    if (a.creator != me) throw _error(403, AppointmentErrorCode.forbidden);
    return a;
  }

  _Member _requireJoined(_FakeAppointment a) {
    final mine = a.members[me];
    if (mine == null || !mine.joined) {
      throw _error(403, AppointmentErrorCode.forbidden);
    }
    return mine;
  }

  void _requireScale() {
    if (!hasScale) throw _error(409, AppointmentErrorCode.scaleRequired);
  }

  void _requireCollecting(_FakeAppointment a) {
    if (a.status != AppointmentStatus.collecting) {
      throw _error(409, AppointmentErrorCode.notCollecting);
    }
  }

  String? _place(String? place) =>
      (place == null || place.trim().isEmpty) ? null : place.trim();

  String _newCode() {
    const alphabet = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
    return String.fromCharCodes(
      List.generate(
        6,
        (_) => alphabet.codeUnitAt(_random.nextInt(alphabet.length)),
      ),
    );
  }

  static ApiException _error(int status, String code) =>
      ApiException(statusCode: status, code: code, message: code);
}

class _FakeAppointment {
  _FakeAppointment({
    required this.id,
    required this.title,
    required this.startsAt,
    required this.place,
    required this.inviteCode,
    required this.creator,
    required this.status,
  });

  final int id;
  String title;
  DateTime startsAt;
  String? place;
  final String inviteCode;
  final int creator;
  AppointmentStatus status;

  /// 사용자 id → 참여 상태. 참여한 순서를 지켜요.
  final members = <int, _Member>{};

  Iterable<_Member> get joined => members.values.where((m) => m.joined);
}

class _Member {
  _Member(this.level, {this.joined = true});

  int? level;
  bool joined;
}
