import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_providers.dart';

/// `FAKE_APPOINTMENTS`는 서버 없이 확인하는 모드라 기준 착장 없이 지금처럼 빈 카드로 보여 줘요.
const _useFakeAppointments = bool.fromEnvironment('FAKE_APPOINTMENTS');

final levelOutfitRepositoryProvider = Provider<LevelOutfitRepository>(
  (ref) => _useFakeAppointments
      ? FakeLevelOutfitRepository()
      : ApiLevelOutfitRepository(ref.watch(apiClientProvider)),
);

/// 05·06에서 그 레벨의 내 사진이 없을 때 대신 보여 줄 기준 착장 (P-4, #161).
///
/// 내가 02에서 그 점수를 준 착장이라 기준 레벨은 알 수 없어요.
abstract interface class LevelOutfitRepository {
  /// GET /onboarding/level-outfits → 레벨(1~5) → 착장 이미지 경로.
  /// 평가하지 않았으면 빈 Map이에요.
  Future<Map<int, String>> fetchAll();
}

class ApiLevelOutfitRepository implements LevelOutfitRepository {
  ApiLevelOutfitRepository(this._api);

  final ApiClient _api;

  @override
  Future<Map<int, String>> fetchAll() async {
    final items = await _api.getItems(
      '/onboarding/level-outfits',
      (json) =>
          (level: json['level'] as int, imageUrl: json['image_url'] as String),
    );
    return {for (final item in items) item.level: item.imageUrl};
  }
}

/// 테스트와 `FAKE_APPOINTMENTS`용이에요. [urls]를 그대로 돌려주고 몇 번 불렀는지 세요.
class FakeLevelOutfitRepository implements LevelOutfitRepository {
  FakeLevelOutfitRepository([this.urls = const {}]);

  final Map<int, String> urls;
  var calls = 0;

  @override
  Future<Map<int, String>> fetchAll() async {
    calls++;
    return urls;
  }
}
