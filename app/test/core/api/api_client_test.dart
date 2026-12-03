import 'dart:async';
import 'dart:convert';
import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:kkulevel/core/api/api_client.dart';
import 'package:kkulevel/core/api/api_exception.dart';
import 'package:kkulevel/core/api/token_storage.dart';

/// 실제 네트워크 대신 정해진 응답을 돌려주는 어댑터.
class _FakeAdapter implements HttpClientAdapter {
  _FakeAdapter(this.handler);

  final FutureOr<ResponseBody> Function(RequestOptions options) handler;
  final requests = <RequestOptions>[];

  @override
  Future<ResponseBody> fetch(
    RequestOptions options,
    Stream<Uint8List>? requestStream,
    Future<void>? cancelFuture,
  ) async {
    requests.add(options);
    return handler(options);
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
  late InMemoryTokenStorage storage;
  late int unauthorizedCalls;

  ({ApiClient client, _FakeAdapter adapter}) build(
    FutureOr<ResponseBody> Function(RequestOptions) handler,
  ) {
    final dio = createDio(
      baseUrl: 'http://test.local',
      tokenStorage: storage,
      onUnauthorized: () => unauthorizedCalls++,
    );
    final adapter = _FakeAdapter(handler);
    dio.httpClientAdapter = adapter;
    return (client: ApiClient(dio), adapter: adapter);
  }

  setUp(() {
    storage = InMemoryTokenStorage();
    unauthorizedCalls = 0;
  });

  group('에러 변환', () {
    test(
      '{"error": {code, message}} → ApiException(statusCode, code, message)',
      () async {
        final api = build(
          (_) => _json(404, {
            'error': {
              'code': 'APPOINTMENT_NOT_FOUND',
              'message': 'appointment 7 not found',
            },
          }),
        );

        await expectLater(
          api.client.get('/appointments/7'),
          throwsA(
            isA<ApiException>()
                .having((e) => e.statusCode, 'statusCode', 404)
                .having((e) => e.code, 'code', 'APPOINTMENT_NOT_FOUND')
                .having((e) => e.message, 'message', 'appointment 7 not found'),
          ),
        );
      },
    );

    test('409처럼 다른 상태 코드도 같은 형식으로 변환', () async {
      final api = build(
        (_) => _json(409, {
          'error': {'code': 'PHOTO_SLOT_FULL', 'message': 'level 3 is full'},
        }),
      );

      await expectLater(
        api.client.post('/photos', data: {'level': 3}),
        throwsA(
          isA<ApiException>()
              .having((e) => e.isConflict, 'isConflict', true)
              .having((e) => e.code, 'code', 'PHOTO_SLOT_FULL'),
        ),
      );
    });

    test('에러 body가 약속한 형식이 아니면 code=UNKNOWN', () async {
      final api = build(
        (_) => ResponseBody.fromString(
          'Bad Gateway',
          502,
          headers: {
            Headers.contentTypeHeader: ['text/plain'],
          },
        ),
      );

      await expectLater(
        api.client.get('/health'),
        throwsA(
          isA<ApiException>()
              .having((e) => e.statusCode, 'statusCode', 502)
              .having((e) => e.code, 'code', ApiErrorCode.unknown),
        ),
      );
    });

    test('서버에 닿지 못하면 statusCode=null, code=NETWORK_ERROR', () async {
      final api = build(
        (o) => throw DioException.connectionError(
          requestOptions: o,
          reason: 'connection refused',
        ),
      );

      await expectLater(
        api.client.get('/health'),
        throwsA(
          isA<ApiException>()
              .having((e) => e.statusCode, 'statusCode', isNull)
              .having((e) => e.isNetworkError, 'isNetworkError', true)
              .having((e) => e.code, 'code', ApiErrorCode.network),
        ),
      );
    });

    test('fromResponse는 문자열 JSON body도 파싱', () {
      final e = ApiException.fromResponse(
        400,
        '{"error": {"code": "INVALID_REQUEST", "message": "bad"}}',
      );
      expect(e.code, 'INVALID_REQUEST');
      expect(e.message, 'bad');
    });
  });

  group('인증 헤더', () {
    test('저장된 토큰을 Authorization: Bearer 로 붙임', () async {
      await storage.writeToken('abc.def.ghi');
      final api = build((_) => _json(200, {'ok': true}));

      await api.client.get('/users/me');

      expect(
        api.adapter.requests.single.headers['Authorization'],
        'Bearer abc.def.ghi',
      );
    });

    test('토큰이 없으면 헤더를 붙이지 않음', () async {
      final api = build((_) => _json(200, {'ok': true}));

      await api.client.get('/health');

      expect(
        api.adapter.requests.single.headers.containsKey('Authorization'),
        isFalse,
      );
    });
  });

  group('401 처리', () {
    test('토큰을 붙인 요청이 401이면 토큰 삭제 + onUnauthorized 호출', () async {
      await storage.writeToken('expired');
      final api = build(
        (_) => _json(401, {
          'error': {'code': 'TOKEN_EXPIRED', 'message': 'expired'},
        }),
      );

      await expectLater(
        api.client.get('/users/me'),
        throwsA(
          isA<ApiException>().having((e) => e.isUnauthorized, '401', true),
        ),
      );
      expect(await storage.readToken(), isNull);
      expect(unauthorizedCalls, 1);
    });

    test('이전 계정 요청의 늦은 401은 새 계정의 토큰과 화면을 유지한다', () async {
      await storage.writeToken('account-A');
      final started = Completer<void>();
      final response = Completer<ResponseBody>();
      final api = build((_) {
        started.complete();
        return response.future;
      });
      final pending = expectLater(
        api.client.get('/photos'),
        throwsA(isA<ApiException>()),
      );
      await started.future;
      await storage.writeToken('account-B');
      response.complete(
        _json(401, {
          'error': {'code': 'UNAUTHORIZED', 'message': 'expired'},
        }),
      );
      await pending;
      expect(await storage.readToken(), 'account-B');
      expect(unauthorizedCalls, 0);
    });

    test('토큰 없이 보낸 요청(소셜 로그인 실패)의 401은 이동하지 않음', () async {
      final api = build(
        (_) => _json(401, {
          'error': {'code': 'UNAUTHORIZED', 'message': 'invalid social token'},
        }),
      );

      await expectLater(
        api.client.post('/auth/oauth/google', data: const {}),
        throwsA(
          isA<ApiException>().having((e) => e.code, 'code', 'UNAUTHORIZED'),
        ),
      );
      expect(unauthorizedCalls, 0);
    });

    test('예전 토큰이 남아 있어도 소셜 로그인 실패의 401은 토큰을 지우지 않고 이동하지 않음 (#31)', () async {
      await storage.writeToken('old-token');
      final api = build(
        (_) => _json(401, {
          'error': {'code': 'UNAUTHORIZED', 'message': 'invalid social token'},
        }),
      );

      await expectLater(
        api.client.post('/auth/oauth/google', data: const {}),
        throwsA(
          isA<ApiException>().having((e) => e.code, 'code', 'UNAUTHORIZED'),
        ),
      );
      expect(
        api.adapter.requests.single.headers.containsKey('Authorization'),
        isFalse,
      );
      expect(await storage.readToken(), 'old-token');
      expect(unauthorizedCalls, 0);
    });
  });

  for (final path in ['/auth/login', '/auth/signup']) {
    test('예전 토큰이 남아 있어도 $path 실패 401은 토큰과 화면을 유지한다', () async {
      await storage.writeToken('old-token');
      final api = build(
        (_) => _json(401, {
          'error': {
            'code': 'AUTH_INVALID_CREDENTIALS',
            'message': 'invalid credentials',
          },
        }),
      );
      await expectLater(
        api.client.post(
          path,
          data: {'email': 'user@example.com', 'password': 'wrong'},
        ),
        throwsA(
          isA<ApiException>().having(
            (e) => e.code,
            'code',
            'AUTH_INVALID_CREDENTIALS',
          ),
        ),
      );
      expect(
        api.adapter.requests.single.headers.containsKey('Authorization'),
        isFalse,
      );
      expect(await storage.readToken(), 'old-token');
      expect(unauthorizedCalls, 0);
    });
  }

  test('토큰을 붙인 로그아웃이 401이면 토큰을 지우고 로그인으로 보낸다', () async {
    await storage.writeToken('expired-session');
    final api = build(
      (_) => _json(401, {
        'error': {'code': 'UNAUTHORIZED', 'message': 'session expired'},
      }),
    );

    await expectLater(
      api.client.post('/auth/logout'),
      throwsA(
        isA<ApiException>().having((e) => e.statusCode, 'statusCode', 401),
      ),
    );

    expect(
      api.adapter.requests.single.headers['Authorization'],
      'Bearer expired-session',
    );
    expect(await storage.readToken(), isNull);
    expect(unauthorizedCalls, 1);
  });

  group('토큰을 붙이지 않는 로그인·회원가입 경로', () {
    test('이메일 로그인·회원가입과 OAuth 요청에는 저장된 토큰을 붙이지 않음', () async {
      await storage.writeToken('stored');
      final api = build((_) => _json(200, const <String, Object>{}));

      await api.client.post('/auth/login', data: const {});
      await api.client.post('/auth/login?from=app', data: const {});
      await api.client.post('/auth/signup', data: const {});
      await api.client.post('/auth/signup?from=app', data: const {});
      await api.client.post('/auth/oauth', data: const {});
      await api.client.post('/auth/oauth/', data: const {});
      await api.client.post('/auth/oauth/google', data: const {});
      await api.client.post('/auth/oauth/kakao?from=app', data: const {});

      for (final r in api.adapter.requests) {
        expect(r.headers.containsKey('Authorization'), isFalse, reason: r.path);
      }
    });

    test('로그아웃·이름만 비슷한 경로에는 토큰을 붙임', () async {
      await storage.writeToken('stored');
      final api = build((_) => _json(200, const <String, Object>{}));

      await api.client.post('/auth/logout');
      await api.client.post('/auth/login-extra');
      await api.client.post('/auth/login/other');
      await api.client.post('/auth/signup-extra');
      await api.client.post('/auth/signup/other');
      await api.client.get('/auth');
      await api.client.get('/auth/oauth2');
      await api.client.get('/auth/oauth-extra');
      await api.client.get('/authors');
      await api.client.get('/users/me');

      for (final r in api.adapter.requests) {
        expect(r.headers['Authorization'], 'Bearer stored', reason: r.path);
      }
    });
  });

  group('목록 응답 파싱', () {
    test('{"items": [...]}을 snake_case 그대로 모델로 변환', () async {
      final api = build(
        (_) => _json(200, {
          'items': [
            {'id': 1, 'level': 3, 'thumb_url': '/p/1_thumb.webp'},
            {'id': 2, 'level': 5, 'thumb_url': '/p/2_thumb.webp'},
          ],
        }),
      );

      final photos = await api.client.getItems(
        '/photos',
        (json) =>
            (id: json['id'] as int, thumbUrl: json['thumb_url'] as String),
      );

      expect(photos.map((p) => p.id), [1, 2]);
      expect(photos.first.thumbUrl, '/p/1_thumb.webp');
    });

    test('빈 목록', () {
      expect(ApiClient.parseItems({'items': <Object>[]}, (j) => j), isEmpty);
    });

    test('items가 없으면 INVALID_RESPONSE', () {
      expect(
        () => ApiClient.parseItems({'data': <Object>[]}, (j) => j),
        throwsA(
          isA<ApiException>().having(
            (e) => e.code,
            'code',
            ApiErrorCode.invalidResponse,
          ),
        ),
      );
    });
  });
}
