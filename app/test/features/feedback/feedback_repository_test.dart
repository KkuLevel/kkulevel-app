import 'dart:convert';
import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:kkulevel/core/api/api_providers.dart';
import 'package:kkulevel/features/feedback/data/feedback_answer.dart';
import 'package:kkulevel/features/feedback/data/feedback_repository.dart';

class _Adapter implements HttpClientAdapter {
  _Adapter(this.respond);

  final ResponseBody Function(RequestOptions) respond;
  final requests = <RequestOptions>[];

  @override
  Future<ResponseBody> fetch(
    RequestOptions options,
    Stream<Uint8List>? requestStream,
    Future<void>? cancelFuture,
  ) async {
    requests.add(options);
    return respond(options);
  }

  @override
  void close({bool force = false}) {}
}

ResponseBody _json(int status, Object body) => ResponseBody.fromString(
  jsonEncode(body),
  status,
  headers: {
    Headers.contentTypeHeader: [Headers.jsonContentType],
  },
);

void main() {
  late _Adapter adapter;

  ApiFeedbackRepository repository(
    ResponseBody Function(RequestOptions) respond,
  ) {
    adapter = _Adapter(respond);
    final dio = createDio(
      baseUrl: 'http://test.local',
      tokenStorage: InMemoryTokenStorage('test-token'),
      onUnauthorized: () {},
    )..httpClientAdapter = adapter;
    return ApiFeedbackRepository(ApiClient(dio));
  }

  test('GET /feedback/pending의 items에서 결과 레벨과 null을 읽는다', () async {
    final repo = repository(
      (_) => _json(200, {
        'items': [
          for (final level in <int?>[4, null])
            {
              'appointment_id': level == null ? 8 : 7,
              'title': '지난 약속',
              'starts_at': '2026-11-21T11:30:00+09:00',
              'status': level == null ? 'done' : 'resulted',
              'my_level': level,
              'other_nicknames': <String>[],
            },
        ],
      }),
    );

    final items = await repo.fetchPending();

    expect(items.map((p) => p.appointmentId), [7, 8]);
    expect(items.map((p) => p.myLevel), [4, null]);
    expect(items.first.startsAt, DateTime.utc(2026, 11, 21, 2, 30));
    expect(items.first.otherNicknames, isEmpty);
    expect(adapter.requests.single.method, 'GET');
    expect(adapter.requests.single.path, '/feedback/pending');
  });

  test('POST /feedback에 세 답을 소문자로 보내고 201을 받는다', () async {
    final repo = repository(
      (o) => _json(201, {
        'appointment_id': 7,
        'answer': (o.data as Map)['answer'],
        'created_at': '2026-11-22T10:05:00+09:00',
      }),
    );

    for (final answer in FeedbackAnswer.values) {
      await repo.submit(appointmentId: 7, answer: answer);
    }

    expect(adapter.requests.map((o) => o.data), [
      {'appointment_id': 7, 'answer': 'more'},
      {'appointment_id': 7, 'answer': 'similar'},
      {'appointment_id': 7, 'answer': 'less'},
    ]);
    for (final request in adapter.requests) {
      expect((request.method, request.path), ('POST', '/feedback'));
    }
  });

  for (final (status, code) in [
    (403, 'FEEDBACK_NOT_ALLOWED'),
    (404, 'SCALE_NOT_FOUND'),
    (409, 'FEEDBACK_ALREADY_SUBMITTED'),
  ]) {
    test('제출의 $status $code를 화면에 전달한다', () async {
      final repo = repository(
        (_) => _json(status, {
          'error': {'code': code, 'message': 'server error'},
        }),
      );

      await expectLater(
        repo.submit(appointmentId: 7, answer: FeedbackAnswer.similar),
        throwsA(
          isA<ApiException>()
              .having((e) => e.statusCode, 'statusCode', status)
              .having((e) => e.code, 'code', code),
        ),
      );
    });
  }
}
