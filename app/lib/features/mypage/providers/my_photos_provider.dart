import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../shared/photo/level_photo.dart';
import '../../../shared/photo/photo_repository.dart';

/// 내 레벨 사진 전체. 08-A~D가 같이 봐요.
///
/// 바꾸는 메서드는 서버가 돌려준 값으로 목록을 고쳐요. 실패하면 `ApiException`이 화면까지 올라가요.
final myPhotosProvider =
    AsyncNotifierProvider<MyPhotosNotifier, List<LevelPhoto>>(
      MyPhotosNotifier.new,
    );

class MyPhotosNotifier extends AsyncNotifier<List<LevelPhoto>> {
  PhotoRepository get _repo => ref.read(photoRepositoryProvider);

  @override
  Future<List<LevelPhoto>> build() => _repo.fetchAll();

  /// 당겨서 새로고침. 불러오는 동안에도 지금 목록을 그대로 보여 줘요.
  Future<void> refresh() async {
    state = await AsyncValue.guard(_repo.fetchAll);
  }

  Future<LevelPhoto> upload({
    required int level,
    int? slot,
    required String filePath,
  }) async {
    final photo = await _repo.upload(
      level: level,
      slot: slot,
      filePath: filePath,
    );
    _put(photo);
    return photo;
  }

  Future<LevelPhoto> replaceFile(int id, String filePath) async {
    final photo = await _repo.replaceFile(id, filePath: filePath);
    _put(photo);
    return photo;
  }

  Future<LevelPhoto> move(int id, {int? level, int? slot}) async {
    final photo = await _repo.move(id, level: level, slot: slot);
    _put(photo);
    return photo;
  }

  Future<void> delete(int id) async {
    await _repo.delete(id);
    state = AsyncData([
      for (final p in _current)
        if (p.id != id) p,
    ]);
  }

  List<LevelPhoto> get _current => state.value ?? const [];

  void _put(LevelPhoto photo) {
    final next =
        [
          for (final p in _current)
            if (p.id != photo.id) p,
          photo,
        ]..sort(
          (a, b) => a.level != b.level
              ? a.level.compareTo(b.level)
              : a.slot.compareTo(b.slot),
        );
    state = AsyncData(next);
  }
}

/// 레벨별로 묶은 사진. 칸 번호(1~3)로 찾을 수 있어요.
extension LevelPhotosByLevel on List<LevelPhoto> {
  LevelPhoto? at(int level, int slot) {
    for (final p in this) {
      if (p.level == level && p.slot == slot) return p;
    }
    return null;
  }

  List<LevelPhoto> ofLevel(int level) => [
    for (final p in this)
      if (p.level == level) p,
  ];

  LevelPhoto? byId(int id) {
    for (final p in this) {
      if (p.id == id) return p;
    }
    return null;
  }
}
