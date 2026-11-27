import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_providers.dart';

/// `FAKE_APPOINTMENTS`로 실행할 때는 사진 서버도 없다고 보고 사진 없이 보여 줘요.
const _useFakeAppointments = bool.fromEnvironment('FAKE_APPOINTMENTS');

final levelPhotoLookupProvider = Provider<LevelPhotoLookup>(
  (ref) => _useFakeAppointments
      ? const NoLevelPhotoLookup()
      : ApiLevelPhotoLookup(ref.watch(apiClientProvider)),
);

/// 05 레벨 입력에서 그 레벨의 내 사진 한 장을 찾아요 (P-4).
///
/// 사진 관리(08)는 `mypage`의 `PhotoRepository`가 맡아요. 다른 기능 폴더를 import하지 않으려고
/// 여기서는 `GET /photos?level=N`의 첫 장 주소만 읽어요.
// TODO(api): 지금은 사진 API가 바뀌면 여기와 mypage 두 곳을 고쳐야 해요.
//   사진을 여러 기능이 쓰게 되면 mypage의 사진 조회와 합쳐 shared/photo/로 옮겨요.
abstract interface class LevelPhotoLookup {
  /// 그 레벨 사진의 `image_url`. 사진이 없으면 `null`.
  Future<String?> firstImageUrl(int level);
}

class ApiLevelPhotoLookup implements LevelPhotoLookup {
  ApiLevelPhotoLookup(this._api);

  final ApiClient _api;

  @override
  Future<String?> firstImageUrl(int level) async {
    final urls = await _api.getItems(
      '/photos',
      (json) => json['image_url'] as String,
      query: {'level': level},
    );
    return urls.isEmpty ? null : urls.first;
  }
}

/// 사진이 하나도 없는 것처럼 동작해요. 테스트와 `FAKE_APPOINTMENTS`에서 써요.
class NoLevelPhotoLookup implements LevelPhotoLookup {
  const NoLevelPhotoLookup();

  @override
  Future<String?> firstImageUrl(int level) async => null;
}
