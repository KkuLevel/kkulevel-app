/// 기준 착장 하나 (`GET /onboarding/outfits`의 `items[]`).
///
/// 평가가 기준 쪽으로 쏠리지 않게 서버는 **기준 레벨을 주지 않아요**. 이 모델에도 필드가 없어요.
class ReferenceOutfit {
  const ReferenceOutfit({
    required this.id,
    required this.imageUrl,
    required this.displayOrder,
    this.tags = const [],
  });

  factory ReferenceOutfit.fromJson(Map<String, dynamic> json) =>
      ReferenceOutfit(
        id: json['id'] as int,
        imageUrl: json['image_url'] as String? ?? '',
        displayOrder: json['display_order'] as int? ?? 0,
        tags: [for (final t in json['tags'] as List? ?? const []) t as String],
      );

  final int id;

  /// 비어 있으면 placeholder를 보여 줘요.
  final String imageUrl;
  final int displayOrder;

  /// 이미지로 아이템이 잘 안 보일 때를 위한 보조 정보 (`#셔츠`).
  final List<String> tags;
}

/// 온보딩에 필요한 데이터: 기준 착장 목록 + 레벨별 구간 문구.
class OnboardingSet {
  const OnboardingSet({required this.outfits, required this.levelLabels});

  /// `display_order` 순서로 정렬돼 있어요.
  final List<ReferenceOutfit> outfits;

  /// 레벨(1~5) → 구간 문구 ("집 앞 편의점").
  final Map<int, String> levelLabels;
}

/// 레벨 구간 문구 기본값 (PLAN §3).
///
/// TODO(api): `level_labels`를 앱에 주는 방법이 정해지면 서버 값으로 교체 (auth-contract Q9).
/// TODO(design): 2~4 문구는 아직 정하지 않았어요 (PLAN §3 "가운데 문구는 추후 확정").
const kDefaultLevelLabels = <int, String>{
  1: '집 앞 편의점',
  2: '가벼운 외출',
  3: '꽤 신경 쓴 외출',
  4: '힘 준 외출',
  5: '꾸꾸꾸꾸꾸',
};

/// 02-9 스케일 요약.
///
/// TODO(api): 지금 계약은 `PUT /onboarding/ratings`가 204라 이 값이 없어요.
/// 응답에 요약을 넣을지 정해야 해요 (auth-contract Q10).
class OnboardingSummary {
  const OnboardingSummary({required this.meanOffset});

  factory OnboardingSummary.fromJson(Map<String, dynamic> json) =>
      OnboardingSummary(meanOffset: (json['mean_offset'] as num).toDouble());

  /// 같은 착장에 기준보다 평균 몇 점 높게(+)·낮게(-) 줬는지.
  final double meanOffset;
}
