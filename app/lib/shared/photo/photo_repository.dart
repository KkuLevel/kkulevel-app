import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/api/api_providers.dart';
import 'level_photo.dart';

/// `--dart-define=FAKE_PHOTOS=true`로 실행하면 서버 없이 기기 안에서만 사진을 관리해요.
/// 사진 API(#22)가 없는 서버로 화면을 확인할 때 써요.
const _useFakePhotos = bool.fromEnvironment('FAKE_PHOTOS');

final photoRepositoryProvider = Provider<PhotoRepository>(
  (ref) => _useFakePhotos
      ? FakePhotoRepository()
      : ApiPhotoRepository(ref.watch(apiClientProvider)),
);

/// 레벨별 내 사진 API (#22). 실패하면 `ApiException`을 던져요.
///
/// | 에러 코드 | 언제 |
/// |---|---|
/// | `PHOTO_SLOT_FULL` (409) | 그 레벨에 3장이 다 있는데 칸을 안 고르고 올림 |
/// | `PHOTO_SLOT_TAKEN` (409) | 고른 칸에 이미 사진이 있음 |
/// | `PHOTO_INVALID_FILE` (400) | JPEG·PNG가 아님 |
abstract interface class PhotoRepository {
  /// GET /photos → level, slot 순
  Future<List<LevelPhoto>> fetchAll({int? level});

  /// POST /photos (multipart). [slot]을 비우면 그 레벨의 앞쪽 빈 칸에 들어가요.
  Future<LevelPhoto> upload({
    required int level,
    int? slot,
    required String filePath,
  });

  /// PATCH /photos/{id}. [level]만 주면 그 레벨의 빈 칸으로 옮겨요.
  Future<LevelPhoto> move(int id, {int? level, int? slot});

  /// PUT /photos/{id}/file. 같은 칸의 사진을 바꿔요.
  Future<LevelPhoto> replaceFile(int id, {required String filePath});

  /// DELETE /photos/{id}
  Future<void> delete(int id);
}

class ApiPhotoRepository implements PhotoRepository {
  ApiPhotoRepository(this._api);

  final ApiClient _api;

  @override
  Future<List<LevelPhoto>> fetchAll({int? level}) =>
      _api.getItems('/photos', LevelPhoto.fromJson, query: {'level': ?level});

  @override
  Future<LevelPhoto> upload({
    required int level,
    int? slot,
    required String filePath,
  }) async {
    final body = await _api.post(
      '/photos',
      data: FormData.fromMap({
        'level': level,
        'slot': ?slot,
        'file': await _jpeg(filePath),
      }),
    );
    return ApiClient.parseObject(body, LevelPhoto.fromJson);
  }

  @override
  Future<LevelPhoto> move(int id, {int? level, int? slot}) async {
    final body = await _api.patch(
      '/photos/$id',
      data: {'level': ?level, 'slot': ?slot},
    );
    return ApiClient.parseObject(body, LevelPhoto.fromJson);
  }

  @override
  Future<LevelPhoto> replaceFile(int id, {required String filePath}) async {
    final body = await _api.put(
      '/photos/$id/file',
      data: FormData.fromMap({'file': await _jpeg(filePath)}),
    );
    return ApiClient.parseObject(body, LevelPhoto.fromJson);
  }

  @override
  Future<void> delete(int id) => _api.delete('/photos/$id');

  /// 08-C에서 JPEG로 받아 오지만(`imageQuality`), 확장자가 달라도 서버가 내용으로 판단해요.
  Future<MultipartFile> _jpeg(String path) => MultipartFile.fromFile(
    path,
    filename: 'photo.jpg',
    contentType: DioMediaType('image', 'jpeg'),
  );
}

/// 서버 없이 메모리에만 저장해요. 테스트와 `FAKE_PHOTOS` 실행용이에요.
/// 서버와 같은 규칙(빈 칸 자동 배정, 409 코드)을 따라요.
class FakePhotoRepository implements PhotoRepository {
  FakePhotoRepository([List<LevelPhoto> initial = const []])
    : _photos = [...initial],
      _nextId = initial.fold(0, (max, p) => p.id > max ? p.id : max) + 1;

  final List<LevelPhoto> _photos;
  int _nextId;

  @override
  Future<List<LevelPhoto>> fetchAll({int? level}) async =>
      [
        for (final photo in _photos)
          if (level == null || photo.level == level) photo,
      ]..sort(
        (a, b) => a.level != b.level
            ? a.level.compareTo(b.level)
            : a.slot.compareTo(b.slot),
      );

  @override
  Future<LevelPhoto> upload({
    required int level,
    int? slot,
    required String filePath,
  }) async {
    final target = _target(level, slot);
    final url = Uri.file(filePath).toString();
    final photo = LevelPhoto(
      id: _nextId++,
      level: level,
      slot: target,
      imageUrl: url,
      thumbUrl: url,
    );
    _photos.add(photo);
    return photo;
  }

  @override
  Future<LevelPhoto> move(int id, {int? level, int? slot}) async {
    final current = _find(id);
    final targetLevel = level ?? current.level;
    if (targetLevel == current.level &&
        (slot == null || slot == current.slot)) {
      return current;
    }
    final moved = current.copyWith(
      level: targetLevel,
      slot: _target(targetLevel, slot),
    );
    _photos[_photos.indexOf(current)] = moved;
    return moved;
  }

  @override
  Future<LevelPhoto> replaceFile(int id, {required String filePath}) async {
    final current = _find(id);
    final url = Uri.file(filePath).toString();
    final replaced = current.copyWith(imageUrl: url, thumbUrl: url);
    _photos[_photos.indexOf(current)] = replaced;
    return replaced;
  }

  @override
  Future<void> delete(int id) async => _photos.remove(_find(id));

  int _target(int level, int? slot) {
    final used = {
      for (final p in _photos)
        if (p.level == level) p.slot,
    };
    if (slot != null) {
      if (used.contains(slot)) throw _conflict('PHOTO_SLOT_TAKEN');
      return slot;
    }
    for (var s = 1; s <= LevelPhoto.slotsPerLevel; s++) {
      if (!used.contains(s)) return s;
    }
    throw _conflict('PHOTO_SLOT_FULL');
  }

  LevelPhoto _find(int id) => _photos.firstWhere(
    (p) => p.id == id,
    orElse: () => throw const ApiException(
      statusCode: 404,
      code: 'PHOTO_NOT_FOUND',
      message: 'photo not found',
    ),
  );

  static ApiException _conflict(String code) =>
      ApiException(statusCode: 409, code: code, message: code.toLowerCase());
}
