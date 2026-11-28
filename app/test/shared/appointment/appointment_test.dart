import 'package:flutter_test/flutter_test.dart';
import 'package:kkulevel/core/api/api_exception.dart';
import 'package:kkulevel/shared/appointment/appointment.dart';
import 'package:kkulevel/shared/appointment/appointment_repository.dart';

void main() {
  group('모델', () {
    test('상세 응답의 snake_case 필드를 읽는다', () {
      final a = AppointmentDetail.fromJson({
        'id': 7,
        'title': '토요일 성수 브런치',
        'starts_at': '2026-12-05T11:30:00+09:00',
        'place': null,
        'status': 'collecting',
        'invite_code': 'K7Q2MX',
        'created_by_me': true,
        'my_level': 3,
        'submitted_count': 1,
        'participant_count': 2,
        'participants': [
          {'is_me': true, 'is_creator': true, 'submitted': true},
          {'is_me': false, 'is_creator': false, 'submitted': false},
        ],
      });

      expect(a.id, 7);
      expect(a.startsAt, DateTime.utc(2026, 12, 5, 2, 30));
      expect(a.place, isNull);
      expect(a.status, AppointmentStatus.collecting);
      expect(a.inviteCode, 'K7Q2MX');
      expect(a.myLevel, 3);
      expect(a.participantCount, 2);
      expect(a.submittedCount, 1);
      expect(a.participants.first.isCreator, isTrue);
    });

    test('목록·미리보기 응답을 읽고, 모르는 상태 값은 collecting으로 본다', () {
      final s = AppointmentSummary.fromJson({
        'id': 1,
        'title': '브런치',
        'starts_at': '2026-12-05T11:30:00+09:00',
        'status': 'resulted',
        'created_by_me': false,
        'my_submitted': true,
        'submitted_count': 3,
        'participant_count': 3,
      });
      expect(s.status, AppointmentStatus.resulted);
      expect(s.mySubmitted, isTrue);

      final p = InvitePreview.fromJson({
        'id': 1,
        'title': '브런치',
        'starts_at': '2026-12-05T11:30:00+09:00',
        'status': 'archived',
        'participant_count': 2,
        'my_status': 'declined',
      });
      expect(p.status, AppointmentStatus.collecting);
      expect(p.myStatus, ParticipantStatus.declined);
    });

    test('일시는 "11.7 (토) 오후 1:00" 형식이다', () {
      expect(
        formatAppointmentDateTime(DateTime(2026, 11, 7, 13)),
        '11.7 (토) 오후 1:00',
      );
      expect(formatAppointmentTime(DateTime(2026, 11, 7, 0, 5)), '오전 12:05');
      expect(formatAppointmentTime(DateTime(2026, 11, 7, 12, 30)), '오후 12:30');
      expect(
        appointmentMeta(DateTime(2026, 12, 6, 9), null),
        '12.6 (일) 오전 9:00',
      );
      expect(
        appointmentMeta(DateTime(2026, 12, 6, 9), '성수'),
        '12.6 (일) 오전 9:00 · 성수',
      );
    });
  });

  group('FakeAppointmentRepository (서버 #52와 같은 규칙)', () {
    late FakeAppointmentRepository repo;

    setUp(() => repo = FakeAppointmentRepository.sample());

    Future<String> codeOf(int id) async => (await repo.fetch(id)).inviteCode;

    test('만들면 나도 참여자가 되고 목록에 나온다', () async {
      final created = await repo.create(
        title: ' 새 약속 ',
        startsAt: DateTime.now().add(const Duration(days: 1)),
        place: '  ',
      );

      expect(created.title, '새 약속');
      expect(created.place, isNull);
      expect(created.createdByMe, isTrue);
      expect(created.participantCount, 1);
      expect(created.inviteCode, matches(RegExp(r'^[A-Z2-9]{6}$')));
      expect((await repo.fetchMine()).map((a) => a.id), contains(created.id));
    });

    test('코드로 미리보고 참여하면 한 번만 들어가고, 참여 중인 사람은 거절할 수 없다', () async {
      final preview = await repo.fetchInvite('mv4kz8');
      expect(preview.myStatus, isNull);
      expect(preview.participantCount, 1);

      expect((await repo.join('MV4KZ8')).participantCount, 2);
      expect((await repo.join('MV4KZ8')).participantCount, 2);
      expect(
        (await repo.fetchInvite('MV4KZ8')).myStatus,
        ParticipantStatus.joined,
      );
      await expectLater(
        repo.decline(preview.id),
        throwsA(
          isA<ApiException>().having(
            (e) => e.code,
            'code',
            AppointmentErrorCode.alreadyJoined,
          ),
        ),
      );
    });

    test(
      '없는 코드는 INVITE_CODE_NOT_FOUND, 남의 약속 상세는 APPOINTMENT_FORBIDDEN',
      () async {
        await expectLater(
          repo.fetchInvite('ZZZZZZ'),
          throwsA(
            isA<ApiException>().having(
              (e) => e.code,
              'code',
              AppointmentErrorCode.inviteCodeNotFound,
            ),
          ),
        );
        await expectLater(
          repo.fetch(4),
          throwsA(
            isA<ApiException>().having((e) => e.statusCode, 'status', 403),
          ),
        );
      },
    );

    test('결과가 나온 약속에는 레벨을 낼 수 없다', () async {
      await expectLater(
        repo.submitLevel(3, 2),
        throwsA(
          isA<ApiException>().having(
            (e) => e.code,
            'code',
            AppointmentErrorCode.notCollecting,
          ),
        ),
      );
    });

    test('만든 사람만 수정·취소하고, 취소한 약속은 목록에서 빠진다', () async {
      await expectLater(
        repo.cancel(2),
        throwsA(
          isA<ApiException>().having(
            (e) => e.code,
            'code',
            AppointmentErrorCode.forbidden,
          ),
        ),
      );

      await repo.cancel(1);
      expect((await repo.fetchMine()).map((a) => a.id), isNot(contains(1)));
      await expectLater(
        repo.update(1, title: '바꿈', startsAt: DateTime.now()),
        throwsA(
          isA<ApiException>().having(
            (e) => e.code,
            'code',
            AppointmentErrorCode.alreadyCancelled,
          ),
        ),
      );
      expect(await codeOf(2), 'DNG24H');
    });

    test('결과는 결과가 나온 약속에서만 보고, 입력받는 중이면 409', () async {
      // 을지로 저녁: 나 4, 만든 사람 4
      final result = await repo.fetchResult(3);
      expect(result.resultLevel, 4);
      expect(result.participantCount, 2);

      await expectLater(
        repo.fetchResult(1),
        throwsA(
          isA<ApiException>().having(
            (e) => e.code,
            'code',
            AppointmentErrorCode.notResulted,
          ),
        ),
      );
    });

    test('기준 착장 평가를 하지 않았으면 만들거나 참여할 수 없고, 미리보기는 된다', () async {
      final noScale = FakeAppointmentRepository.sample(hasScale: false);
      final isScaleRequired = throwsA(
        isA<ApiException>().having(
          (e) => e.code,
          'code',
          AppointmentErrorCode.scaleRequired,
        ),
      );

      await expectLater(
        noScale.create(title: '브런치', startsAt: DateTime.now()),
        isScaleRequired,
      );
      expect((await noScale.fetchInvite('MV4KZ8')).title, '지훈이랑 영화');
      await expectLater(noScale.join('MV4KZ8'), isScaleRequired);
      // 이미 참여 중인 약속은 그대로 돌려줘요
      expect((await noScale.join('K7Q2MX')).id, 1);
    });

    test('레벨을 내지 않고 결과가 나온 약속은 내 결과가 없고, 계산 인원에서 빠진다', () async {
      repo.addSample(
        id: 9,
        title: '미제출',
        startsAt: DateTime.now(),
        inviteCode: 'NOSUB9',
        creator: 2,
        levels: {2: 2, 3: 5, 1: null},
        status: AppointmentStatus.resulted,
      );

      final result = await repo.fetchResult(9);
      expect(result.resultLevel, isNull);
      expect(result.participantCount, 2);
    });

    test('참여 중인 사람이 2명 이상이고 전원이 내면 결과가 나온다 (#80)', () async {
      repo.addSample(
        id: 9,
        title: '둘이 저녁',
        startsAt: DateTime.now(),
        inviteCode: 'TWO999',
        creator: 1,
        levels: {1: null, 2: 4},
      );

      expect((await repo.submitLevel(9, 3)).status, AppointmentStatus.resulted);
    });

    test('혼자 있는 약속은 내도 결과가 나오지 않는다', () async {
      final created = await repo.create(title: '혼자', startsAt: DateTime.now());

      final submitted = await repo.submitLevel(created.id, 3);
      expect(submitted.status, AppointmentStatus.collecting);
    });

    test('만든 사람만 결과를 내고, 낸 사람이 2명보다 적으면 409', () async {
      await expectLater(
        repo.close(2),
        throwsA(
          isA<ApiException>().having(
            (e) => e.code,
            'code',
            AppointmentErrorCode.forbidden,
          ),
        ),
      );
      // 1번 약속은 3명 중 1명만 냈어요
      await expectLater(
        repo.close(1),
        throwsA(
          isA<ApiException>().having(
            (e) => e.code,
            'code',
            AppointmentErrorCode.tooFewSubmissions,
          ),
        ),
      );

      await repo.submitLevel(1, 3);
      expect((await repo.close(1)).status, AppointmentStatus.resulted);
      await expectLater(
        repo.close(1),
        throwsA(
          isA<ApiException>().having(
            (e) => e.code,
            'code',
            AppointmentErrorCode.notCollecting,
          ),
        ),
      );
    });
  });

  group('결과 모델', () {
    test('내 결과 레벨과 계산 인원을 읽고, 레벨이 없으면 null', () {
      final result = AppointmentResult.fromJson({
        'result_level': 4,
        'participant_count': 3,
      });
      expect(result.resultLevel, 4);
      expect(result.participantCount, 3);

      expect(
        AppointmentResult.fromJson({
          'result_level': null,
          'participant_count': 2,
        }).resultLevel,
        isNull,
      );
    });
  });
}
