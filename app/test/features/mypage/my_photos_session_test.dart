import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:kkulevel/features/mypage/providers/my_photos_provider.dart';
import 'package:kkulevel/shared/photo/level_photo.dart';
import 'package:kkulevel/shared/photo/photo_repository.dart';

LevelPhoto _photo(int id) => LevelPhoto(
  id: id,
  level: 2,
  slot: 1,
  imageUrl: 'file:///$id.jpg',
  thumbUrl: 'file:///$id-thumb.jpg',
);

class _DelayedPhotos extends FakePhotoRepository {
  _DelayedPhotos() : super([_photo(1)]);

  final started = Completer<void>();
  final finish = Completer<void>();
  bool delay = false;

  Future<T> _response<T>(T result) async {
    if (delay) {
      started.complete();
      await finish.future;
    }
    return result;
  }

  @override
  Future<List<LevelPhoto>> fetchAll({int? level}) async =>
      _response(await super.fetchAll(level: level));

  @override
  Future<LevelPhoto> upload({
    required int level,
    int? slot,
    required String filePath,
  }) async => _response(
    await super.upload(level: level, slot: slot, filePath: filePath),
  );

  @override
  Future<LevelPhoto> replaceFile(int id, {required String filePath}) async =>
      _response(await super.replaceFile(id, filePath: filePath));

  @override
  Future<LevelPhoto> move(int id, {int? level, int? slot}) async =>
      _response(await super.move(id, level: level, slot: slot));

  @override
  Future<void> delete(int id) async {
    await super.delete(id);
    await _response(null);
  }
}

void main() {
  final operations = <String, Future<void> Function(MyPhotosNotifier)>{
    '새로고침': (n) => n.refresh(),
    '업로드': (n) async {
      await n.upload(level: 3, filePath: '/tmp/new.jpg');
    },
    '교체': (n) async {
      await n.replaceFile(1, '/tmp/new.jpg');
    },
    '레벨 이동': (n) async {
      await n.move(1, level: 3);
    },
    '삭제': (n) => n.delete(1),
  };

  for (final operation in operations.entries) {
    test('계정 변경 뒤 늦게 끝난 이전 계정의 ${operation.key} 응답을 반영하지 않는다', () async {
      final first = _DelayedPhotos();
      PhotoRepository current = first;
      final container = ProviderContainer(
        overrides: [photoRepositoryProvider.overrideWith((ref) => current)],
      );
      addTearDown(container.dispose);
      expect((await container.read(myPhotosProvider.future)).single.id, 1);
      first.delay = true;
      final pending = operation.value(
        container.read(myPhotosProvider.notifier),
      );
      await first.started.future;

      // 로그인/로그아웃이 저장소를 invalidate하는 것과 같은 경계예요.
      current = FakePhotoRepository([_photo(2)]);
      container.invalidate(photoRepositoryProvider);
      expect((await container.read(myPhotosProvider.future)).single.id, 2);
      first.finish.complete();
      await pending;

      final photos = await container.read(myPhotosProvider.future);
      expect(photos.map((p) => p.id), [2]);
      expect(photos.single.level, 2);
    });
  }
}
