/// 간격·크기·모서리 값이에요. Figma 와이어프레임의 spacer 프레임과 컴포넌트 크기에서 가져왔어요.
abstract final class AppSpacing {
  static const xxs = 2.0;
  static const xs = 4.0;
  static const s = 6.0;
  static const m = 8.0;
  static const l = 12.0;
  static const xl = 16.0;
  static const xxl = 20.0;
  static const xxxl = 24.0;

  /// 화면 좌우 여백 (모든 화면 Body의 x=24).
  static const screenHorizontal = 24.0;

  /// 화면 맨 아래 버튼과 하단 사이 여백 (02 하단 spacer 20).
  static const screenBottom = 20.0;
}

abstract final class AppRadius {
  /// 입력칸 (WF/Input Field).
  static const input = 10.0;

  /// 주·보조 버튼.
  static const button = 12.0;

  /// 상태 뱃지, 태그 칩 (pill 모양).
  static const badge = 12.0;

  /// 카드 (WF/Appointment Card).
  static const card = 14.0;

  /// 큰 이미지 (02 착장 이미지).
  static const image = 16.0;
}

abstract final class AppSizes {
  /// 주 버튼 높이 (WF/Button/Primary).
  static const primaryButtonHeight = 52.0;

  /// 보조 버튼 높이 (WF/Button/Secondary).
  static const secondaryButtonHeight = 48.0;

  /// 입력칸 높이 (WF/Input Field).
  static const inputHeight = 52.0;

  /// 탭바 높이 (하단 안전 영역 제외). Figma는 83인데 iPhone 홈 인디케이터를 포함한 값이에요.
  /// 내용(위 여백 10 + 아이콘 24 + 4 + 라벨 ~16)이 들어가도록 56으로 두고, 아래는 SafeArea가 채워요.
  // TODO(design): 홈 인디케이터를 뺀 실제 탭바 높이를 디자인에서 확인.
  static const tabBarHeight = 56.0;

  /// 탭바 아이콘 크기.
  static const tabIcon = 24.0;

  /// 슬라이더 트랙 두께와 thumb 반지름 (WF/Slider SVG).
  static const sliderTrack = 6.0;
  static const sliderThumbRadius = 13.0;
}
