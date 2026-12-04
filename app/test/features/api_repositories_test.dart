import 'dart:convert';
import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:kkulevel/core/api/api_client.dart';
import 'package:kkulevel/core/api/api_exception.dart';
import 'package:kkulevel/core/api/token_storage.dart';
import 'package:kkulevel/features/auth/data/auth_repository.dart';
import 'package:kkulevel/features/auth/data/auth_user.dart';
import 'package:kkulevel/features/auth/data/social_sign_in.dart';
import 'package:kkulevel/features/onboarding/data/onboarding_models.dart';
import 'package:kkulevel/features/onboarding/data/onboarding_repository.dart';

/// 요청을 기록하고 정해진 응답을 돌려주는 어댑터.
class _FakeAdapter implements HttpClientAdapter {
  _FakeAdapter(this.respond);

  final ResponseBody Function(RequestOptions options) respond;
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

({ApiClient api, _FakeAdapter adapter}) _client(
  ResponseBody Function(RequestOptions) respond,
) {
  final dio = createDio(
    baseUrl: 'http://test.local',
    tokenStorage: InMemoryTokenStorage(),
    onUnauthorized: () {},
  );
  final adapter = _FakeAdapter(respond);
  dio.httpClientAdapter = adapter;
  return (api: ApiClient(dio), adapter: adapter);
}

void main() {
  group('ApiAuthRepository (auth-contract §2.1)', () {
    test('POST /auth/oauth/{provider} {id_token, nonce} → 토큰과 사용자', () async {
      final c = _client(
        (_) => _json(200, {
          'access_token': 'session-abc',
          'token_type': 'Bearer',
          'user': {'id': 42, 'onboarded': false, 'is_new': true},
        }),
      );

      final result = await ApiAuthRepository(c.api).loginWithSocial(
        SocialProvider.kakao,
        const SocialCredential(idToken: 'id-token', nonce: 'n-1'),
      );

      final req = c.adapter.requests.single;
      expect(req.method, 'POST');
      expect(req.path, '/auth/oauth/kakao');
      expect(req.data, {'id_token': 'id-token', 'nonce': 'n-1'});
      expect(result.accessToken, 'session-abc');
      expect(result.user.id, 42);
      expect(result.user.nickname, isNull);
      expect(result.user.isNew, isTrue);
    });

    test('nonce가 없으면 바디에서 뺌', () async {
      final c = _client(
        (_) => _json(200, {
          'access_token': 't',
          'token_type': 'Bearer',
          'user': {'id': 1, 'nickname': 'a', 'onboarded': true},
        }),
      );

      await ApiAuthRepository(c.api).loginWithSocial(
        SocialProvider.google,
        const SocialCredential(idToken: 'x'),
      );

      expect(c.adapter.requests.single.path, '/auth/oauth/google');
      expect(c.adapter.requests.single.data, {'id_token': 'x'});
    });

    test(
      'POST /auth/signup {email, password, nickname, terms_agreed}',
      () async {
        final c = _client(
          (_) => _json(201, {
            'access_token': 's-1',
            'token_type': 'Bearer',
            'user': {
              'id': 9,
              'nickname': '꾸밈초보',
              'onboarded': false,
              'is_new': true,
            },
          }),
        );

        final result = await ApiAuthRepository(c.api)
            .signup(email: 'a@b.com', password: 'abcd1234', nickname: '꾸밈초보');

        final req = c.adapter.requests.single;
        expect(req.path, '/auth/signup');
        expect(req.data, {
          'email': 'a@b.com',
          'password': 'abcd1234',
          'nickname': '꾸밈초보',
          'terms_agreed': true,
        });
        expect(result.user.isNew, isTrue);
      },
    );

    test(
      'PATCH /users/me {nickname, terms_agreed} → 내 정보 (is_new 없음)',
      () async {
        final c = _client(
          (_) => _json(200, {
            'id': 42,
            'nickname': '꾸밈초보',
            'login_type': 'kakao',
            'onboarded': false,
          }),
        );

        final user = await ApiAuthRepository(c.api).updateNickname('꾸밈초보');

        final req = c.adapter.requests.single;
        expect(req.method, 'PATCH');
        expect(req.path, '/users/me');
        expect(req.data, {'nickname': '꾸밈초보', 'terms_agreed': true});
        expect(user.nickname, '꾸밈초보');
        expect(user.isNew, isFalse);
      },
    );
  });

  group('ApiOnboardingRepository (auth-contract §2.3)', () {
    test('GET /onboarding/outfits → display_order 순서로 정렬', () async {
      final c = _client(
        (_) => _json(200, {
          'items': [
            {
              'id': 2,
              'image_url': 'https://h/2.jpg',
              'tags': [],
              'display_order': 2,
            },
            {
              'id': 1,
              'image_url': 'https://h/1.jpg',
              'tags': ['셔츠'],
              'display_order': 1,
            },
          ],
        }),
      );

      final set = await ApiOnboardingRepository(c.api).fetchSet();

      expect(c.adapter.requests.single.path, '/onboarding/outfits');
      expect(set.outfits.map((o) => o.id), [1, 2]);
      expect(set.outfits.first.tags, ['셔츠']);
      expect(set.levelLabels.keys, [1, 2, 3, 4, 5]);
    });

    test('서버가 준 level_labels로 구간 문구를 채운다', () async {
      final c = _client(
        (_) => _json(200, {
          'items': [
            {
              'id': 1,
              'image_url': '/onboarding/outfits/1/image',
              'tags': [],
              'display_order': 1,
            },
          ],
          'level_labels': [
            {'level': 1, 'label': '집 앞 편의점'},
            {'level': 2, 'label': '동네 카페'},
          ],
        }),
      );

      final set = await ApiOnboardingRepository(c.api).fetchSet();

      expect(set.levelLabels[2], '동네 카페');
      // 서버가 안 준 레벨은 기본 문구로 채워요
      expect(set.levelLabels[5], kDefaultLevelLabels[5]);
    });

    test('PUT /onboarding/ratings 응답의 mean_offset을 요약으로 돌려준다', () async {
      final c = _client((_) => _json(200, {'mean_offset': -1.5}));

      final summary = await ApiOnboardingRepository(c.api)
          .submitRatings({1: 2});

      expect(summary?.meanOffset, -1.5);
    });

    test('PUT /onboarding/ratings {ratings:[...]}, 204면 요약 없음', () async {
      final c = _client((_) => ResponseBody.fromString('', 204));

      final summary = await ApiOnboardingRepository(c.api)
          .submitRatings({1: 3, 2: 5});

      final req = c.adapter.requests.single;
      expect(req.method, 'PUT');
      expect(req.path, '/onboarding/ratings');
      expect(req.data, {
        'ratings': [
          {'outfit_id': 1, 'score': 3},
          {'outfit_id': 2, 'score': 5},
        ],
      });
      expect(summary, isNull);
    });
  });

  group('FakeOnboardingRepository', () {
    test('점수가 전부 같으면 서버처럼 422 SCALE_NOT_FITTABLE', () async {
      final repo = FakeOnboardingRepository();
      final outfits = (await repo.fetchSet()).outfits;

      expect(
        () => repo.submitRatings({for (final o in outfits) o.id: 3}),
        throwsA(
          isA<ApiException>().having(
            (e) => e.code,
            'code',
            'SCALE_NOT_FITTABLE',
          ),
        ),
      );
    });
  });
}
