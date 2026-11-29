import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_providers.dart';
import 'onboarding_models.dart';

/// 온보딩 API (`docs/auth-contract.md` §2.3).
abstract interface class OnboardingRepository {
  /// `GET /onboarding/outfits` + 레벨 구간 문구.
  Future<OnboardingSet> fetchSet();

  /// `PUT /onboarding/ratings` `{ratings: [{outfit_id, score}]}` (전체 덮어쓰기).
  ///
  /// 점수가 전부 같아서 스케일을 만들 수 없으면 422 `SCALE_NOT_FITTABLE`.
  /// 서버가 요약을 주지 않으면 `null`이에요 (auth-contract Q10).
  Future<OnboardingSummary?> submitRatings(Map<int, int> scoreByOutfitId);
}

// TODO(api): 서버가 붙으면 `ApiOnboardingRepository(ref.watch(apiClientProvider))`로 교체.
final onboardingRepositoryProvider = Provider<OnboardingRepository>(
  (ref) => FakeOnboardingRepository(),
);

/// 서버 온보딩 API를 부르는 구현.
class ApiOnboardingRepository implements OnboardingRepository {
  ApiOnboardingRepository(this._api);

  final ApiClient _api;

  @override
  Future<OnboardingSet> fetchSet() async {
    final outfits = await _api.getItems(
      '/onboarding/outfits',
      ReferenceOutfit.fromJson,
    );
    outfits.sort((a, b) => a.displayOrder.compareTo(b.displayOrder));
    return OnboardingSet(outfits: outfits, levelLabels: kDefaultLevelLabels);
  }

  @override
  Future<OnboardingSummary?> submitRatings(
    Map<int, int> scoreByOutfitId,
  ) async {
    final body = await _api.put(
      '/onboarding/ratings',
      data: {
        'ratings': [
          for (final e in scoreByOutfitId.entries)
            {'outfit_id': e.key, 'score': e.value},
        ],
      },
    );
    return body is Map
        ? ApiClient.parseObject(body, OnboardingSummary.fromJson)
        : null;
  }
}

/// 서버가 없을 때 쓰는 가짜 구현.
///
/// 착장 8개(Figma 기준. 실제 개수는 PLAN §3에서 미정)를 주고,
/// 서버처럼 점수가 전부 같으면 422 `SCALE_NOT_FITTABLE`을 던져요.
class FakeOnboardingRepository implements OnboardingRepository {
  static const _outfits = [
    (tags: ['후드티', '조거팬츠', '슬리퍼'], level: 1),
    (tags: ['셔츠', '슬랙스', '로퍼'], level: 3),
    (tags: ['맨투맨', '청바지', '운동화'], level: 2),
    (tags: ['원피스', '샌들'], level: 4),
    (tags: ['니트', '치노 팬츠', '스니커즈'], level: 3),
    (tags: ['블레이저', '슬랙스', '구두'], level: 5),
    (tags: ['반팔티', '반바지'], level: 1),
    (tags: ['셔츠', '청바지', '로퍼'], level: 4),
  ];

  @override
  Future<OnboardingSet> fetchSet() async => OnboardingSet(
    outfits: [
      for (var i = 0; i < _outfits.length; i++)
        ReferenceOutfit(
          id: i + 1,
          imageUrl: '',
          displayOrder: i + 1,
          tags: _outfits[i].tags,
        ),
    ],
    levelLabels: kDefaultLevelLabels,
  );

  @override
  Future<OnboardingSummary?> submitRatings(
    Map<int, int> scoreByOutfitId,
  ) async {
    if (scoreByOutfitId.values.toSet().length < 2) {
      throw const ApiException(
        statusCode: 422,
        code: 'SCALE_NOT_FITTABLE',
        message: 'all scores are equal',
      );
    }
    // 서버 대신 여기서만 기준 레벨을 알아요. 실제로는 서버가 계산해요.
    var diff = 0;
    for (final e in scoreByOutfitId.entries) {
      diff += e.value - _outfits[e.key - 1].level;
    }
    return OnboardingSummary(meanOffset: diff / scoreByOutfitId.length);
  }
}
