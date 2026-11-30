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

/// `--dart-define=FAKE_ONBOARDING=true`로 실행하면 서버 없이 가짜 착장 8개로 02-0~02-9를 확인해요.
const _useFakeOnboarding = bool.fromEnvironment('FAKE_ONBOARDING');

final onboardingRepositoryProvider = Provider<OnboardingRepository>(
  (ref) => _useFakeOnboarding
      ? FakeOnboardingRepository()
      : ApiOnboardingRepository(ref.watch(apiClientProvider)),
);

/// 서버 온보딩 API를 부르는 구현.
class ApiOnboardingRepository implements OnboardingRepository {
  ApiOnboardingRepository(this._api);

  final ApiClient _api;

  /// 응답: `{"items": [...], "level_labels": [{"level": 1, "label": "..."}]}`
  @override
  Future<OnboardingSet> fetchSet() async {
    final body = await _api.get('/onboarding/outfits');
    final outfits = ApiClient.parseItems(body, ReferenceOutfit.fromJson)
      ..sort((a, b) => a.displayOrder.compareTo(b.displayOrder));
    return OnboardingSet(outfits: outfits, levelLabels: _levelLabels(body));
  }

  /// 서버 문구가 없거나 형식이 다르면 기본 문구를 써요.
  static Map<int, String> _levelLabels(Object? body) {
    final raw = body is Map ? body['level_labels'] : null;
    if (raw is! List || raw.isEmpty) return kDefaultLevelLabels;
    return {
      ...kDefaultLevelLabels,
      for (final e in raw)
        if (e is Map && e['level'] is int && e['label'] is String)
          e['level'] as int: e['label'] as String,
    };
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
