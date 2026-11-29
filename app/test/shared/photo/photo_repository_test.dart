import 'dart:convert';
import 'dart:io';
import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:kkulevel/core/api/api_providers.dart';
import 'package:kkulevel/shared/photo/level_photo.dart';
import 'package:kkulevel/shared/photo/photo_repository.dart';

class _Adapter implements HttpClientAdapter {
  _Adapter(this.respond);

  final Object? Function(RequestOptions) respond;
  final requests = <RequestOptions>[];

  @override
  Future<ResponseBody> fetch(
    RequestOptions options,
    Stream<Uint8List>? requestStream,
    Future<void>? cancelFuture,
  ) async {
    requests.add(options);
    final body = respond(options);
    return body == null
        ? ResponseBody.fromString('', 204)
        : ResponseBody.fromString(
            jsonEncode(body),
            200,
            headers: {
              Headers.contentTypeHeader: [Headers.jsonContentType],
            },
          );
  }

  @override
  void close({bool force = false}) {}
}

Map<String, Object> _photoJson(int id, int level, int slot) => {
  'id': id,
  'level': level,
  'slot': slot,
  'image_url': '/photos/$id/image?v=1',
  'thumb_url': '/photos/$id/thumb?v=1',
  'created_at': '2026-11-18T12:00:00+09:00',
};

void main() {
  late _Adapter adapter;
  late ApiPhotoRepository repo;
  late File file;

  setUp(() async {
    adapter = _Adapter(
      (o) => o.method == 'DELETE' ? null : _photoJson(7, 3, 1),
    );
    final dio = createDio(
      baseUrl: 'http://test.local',
      tokenStorage: InMemoryTokenStorage('t'),
      onUnauthorized: () {},
    )..httpClientAdapter = adapter;
    repo = ApiPhotoRepository(ApiClient(dio));
    file = File('${Directory.systemTemp.createTempSync().path}/p.jpg')
      ..writeAsBytesSync([0xFF, 0xD8, 0xFF]);
  });

  group('ApiPhotoRepository (#22 API)', () {
    test('레벨 조회도 같은 저장소에서 level 쿼리로 보낸다', () async {
      adapter = _Adapter(
        (_) => {
          'items': [_photoJson(7, 3, 1)],
        },
      );
      final dio = createDio(
        baseUrl: 'http://test.local',
        tokenStorage: InMemoryTokenStorage('t'),
        onUnauthorized: () {},
      )..httpClientAdapter = adapter;

      final photos = await ApiPhotoRepository(ApiClient(dio))
          .fetchAll(level: 3);

      expect(photos.single.level, 3);
      expect(adapter.requests.single.path, '/photos');
      expect(adapter.requests.single.queryParameters, {'level': 3});
    });

    test('GET /photos의 items를 모델로 바꾼다', () async {
      adapter = _Adapter(
        (_) => {
          'items': [_photoJson(1, 1, 1), _photoJson(2, 3, 2)],
        },
      );
      final dio = createDio(
        baseUrl: 'http://test.local',
        tokenStorage: InMemoryTokenStorage('t'),
        onUnauthorized: () {},
      )..httpClientAdapter = adapter;

      final photos = await ApiPhotoRepository(ApiClient(dio)).fetchAll();

      expect(photos.map((p) => (p.id, p.level, p.slot)), [
        (1, 1, 1),
        (2, 3, 2),
      ]);
      expect(photos.last.thumbUrl, '/photos/2/thumb?v=1');
    });

    test('업로드는 POST /photos multipart에 level과 JPEG 파일을 보낸다', () async {
      await repo.upload(level: 3, filePath: file.path);

      final r = adapter.requests.single;
      expect((r.method, r.path), ('POST', '/photos'));
      final form = r.data as FormData;
      expect(form.fields.map((e) => '${e.key}=${e.value}'), ['level=3']);
      expect(form.files.single.key, 'file');
      expect(form.files.single.value.contentType.toString(), 'image/jpeg');
    });

    test('칸을 고르면 slot도 같이 보낸다', () async {
      await repo.upload(level: 3, slot: 2, filePath: file.path);

      final form = adapter.requests.single.data as FormData;
      expect(form.fields.map((e) => '${e.key}=${e.value}'), contains('slot=2'));
    });

    test('레벨 이동은 PATCH /photos/{id}에 준 값만 보낸다', () async {
      await repo.move(7, level: 5);

      final r = adapter.requests.single;
      expect((r.method, r.path), ('PATCH', '/photos/7'));
      expect(r.data, {'level': 5});
    });

    test('교체는 PUT /photos/{id}/file, 삭제는 DELETE /photos/{id}', () async {
      await repo.replaceFile(7, filePath: file.path);
      await repo.delete(7);

      expect(adapter.requests.map((r) => '${r.method} ${r.path}'), [
        'PUT /photos/7/file',
        'DELETE /photos/7',
      ]);
    });
  });

  group('FakePhotoRepository는 서버와 같은 규칙을 따른다', () {
    test('레벨로 필터링하고 칸 순서를 유지한다', () async {
      final fake = FakePhotoRepository();
      await fake.upload(level: 3, slot: 3, filePath: '/third.jpg');
      await fake.upload(level: 2, slot: 1, filePath: '/other.jpg');
      await fake.upload(level: 3, slot: 1, filePath: '/first.jpg');

      expect((await fake.fetchAll(level: 3)).map((p) => p.slot), [1, 3]);
      expect(await fake.fetchAll(level: 5), isEmpty);
    });

    test('칸을 안 고르면 앞쪽 빈 칸, 3장이 다 차면 PHOTO_SLOT_FULL', () async {
      final fake = FakePhotoRepository();
      final slots = [
        for (var i = 0; i < 3; i++)
          (await fake.upload(level: 2, filePath: '/x$i.jpg')).slot,
      ];

      expect(slots, [1, 2, 3]);
      await expectLater(
        fake.upload(level: 2, filePath: '/y.jpg'),
        throwsA(
          isA<ApiException>().having((e) => e.code, 'code', 'PHOTO_SLOT_FULL'),
        ),
      );
    });

    test('찬 칸을 고르면 PHOTO_SLOT_TAKEN', () async {
      final fake = FakePhotoRepository([
        const LevelPhoto(
          id: 1,
          level: 1,
          slot: 2,
          imageUrl: 'a',
          thumbUrl: 'a',
        ),
      ]);

      await expectLater(
        fake.upload(level: 1, slot: 2, filePath: '/y.jpg'),
        throwsA(
          isA<ApiException>().having((e) => e.code, 'code', 'PHOTO_SLOT_TAKEN'),
        ),
      );
    });
  });
}
