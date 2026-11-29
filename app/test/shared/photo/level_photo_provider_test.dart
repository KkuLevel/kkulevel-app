import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:kkulevel/shared/photo/level_photo.dart';
import 'package:kkulevel/shared/photo/level_photo_provider.dart';
import 'package:kkulevel/shared/photo/photo_repository.dart';

class _CountingRepository extends FakePhotoRepository {
  _CountingRepository(super.initial);
  final calls = <int?>[];

  @override
  Future<List<LevelPhoto>> fetchAll({int? level}) {
    calls.add(level);
    return super.fetchAll(level: level);
  }
}

const _photo = LevelPhoto(
  id: 7,
  level: 3,
  slot: 1,
  imageUrl: '/photos/7/image?v=1',
  thumbUrl: '/photos/7/thumb?v=1',
);

void main() {
  test('공유 저장소로 레벨 사진을 조회하고 FAKE_APPOINTMENTS면 조회하지 않는다', () async {
    final repo = _CountingRepository([_photo]);
    final container = ProviderContainer(
      overrides: [photoRepositoryProvider.overrideWithValue(repo)],
    );
    addTearDown(container.dispose);

    final url = await container.read(levelPhotoUrlProvider(3).future);

    if (const bool.fromEnvironment('FAKE_APPOINTMENTS')) {
      expect(url, isNull);
      expect(repo.calls, isEmpty);
    } else {
      expect(url, _photo.imageUrl);
      expect(repo.calls, [3]);
    }
  });

  test('레벨별 조회를 유지하다 invalidate하면 같은 저장소의 바뀐 사진을 읽는다', () async {
    final repo = _CountingRepository([_photo]);
    final container = ProviderContainer(
      overrides: [photoRepositoryProvider.overrideWithValue(repo)],
    );
    addTearDown(container.dispose);
    expect(
      await container.read(levelPhotoUrlProvider(3).future),
      _photo.imageUrl,
    );

    final replaced = await repo.replaceFile(7, filePath: '/replacement.jpg');
    expect(
      await container.read(levelPhotoUrlProvider(3).future),
      _photo.imageUrl,
    );
    expect(repo.calls, [3]);
    container.invalidate(levelPhotoUrlProvider(3));
    expect(
      await container.read(levelPhotoUrlProvider(3).future),
      replaced.imageUrl,
    );
    expect(repo.calls, [3, 3]);
  });
}
