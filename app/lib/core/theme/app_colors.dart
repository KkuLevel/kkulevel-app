import 'package:material_ui/material_ui.dart';

/// 앱 색 팔레트 "Generic Gradient"예요. 흰 배경에 파스텔 분홍·코랄·살구·노랑을 면으로 써요.
///
/// 파스텔은 흰 배경 위 글자나 얇은 선으로는 거의 안 보여요. 그래서
/// 면(버튼·뱃지·장식)은 파스텔 + 진한 글자, 선·글자·작은 표시는 [primary]를 써요.
/// 처음 값은 Figma 와이어프레임의 회색이었고, 지금은 Figma와 색이 달라요.
/// 색은 여기서만 바꾸고, 화면에서는 hex를 직접 쓰지 않아요.
abstract final class AppColors {
  // ── 기본 ───────────────────────────────────────────
  /// 슬라이더 채움, 진행 막대(완료), 선택 테두리, 체크 표시.
  /// 팔레트의 분홍을 진하게 한 색이에요.
  static const primary = Color(0xFFA8336F);
  static const onPrimary = Color(0xFFFFFFFF);

  /// 상태 뱃지 배경 (팔레트 분홍). 위의 글자는 [onPrimaryFill].
  static const primaryFill = Color(0xFFFFC2E0);
  static const onPrimaryFill = textPrimary;

  /// 주 버튼 배경 (팔레트 분홍 → 코랄 → 살구). 위의 글자는 [onPrimaryFill].
  static const buttonGradient = [
    Color(0xFFFFC2E0),
    Color(0xFFFFC4C0),
    Color(0xFFFFCE9B),
  ];

  /// 태그 칩 배경 (팔레트 살구를 옅게).
  static const tagBackground = Color(0xFFFFEFDD);

  /// 팔레트 6색. 로고처럼 장식 면에만 써요.
  static const brandGradient = [
    Color(0xFFFFC7F3),
    Color(0xFFFFC2E0),
    Color(0xFFFFC4C0),
    Color(0xFFFFCE9B),
    Color(0xFFFFE17C),
    Color(0xFFF9F871),
  ];

  /// 화면 배경.
  static const background = Color(0xFFFFFFFF);

  /// 카드·입력칸·보조 버튼·탭바 배경.
  static const surface = Color(0xFFFFFFFF);

  /// 이미지 placeholder 배경 (02 착장 이미지).
  static const surfaceMuted = Color(0xFFFDF0F1);

  /// 태그 칩 배경 (02 `#셔츠` 칩).
  static const chipBackground = Color(0xFFFFEDF6);

  /// 안내 카드 배경 (02-9 스케일 요약 카드).
  static const surfaceSubtle = Color(0xFFFFF8E3);

  // ── 텍스트 ─────────────────────────────────────────
  /// 제목, 본문, 카드 제목.
  static const textPrimary = Color(0xFF3A1D31);

  /// 입력칸 라벨, 카드 참여자 이름.
  static const textSecondary = Color(0xFF4E3346);

  /// 부제목, 네비게이션 진행 표시("3 / 8"), 칩 글자.
  static const textTertiary = Color(0xFF6A5062);

  /// 카드 날짜·장소 등 메타 정보.
  static const textMeta = Color(0xFF725868);

  /// 입력칸 도움말, 슬라이더 양 끝 문구.
  static const textHelper = Color(0xFF7C6273);

  /// 탭바 비활성 라벨.
  static const textDisabled = Color(0xFF937C8B);

  /// 입력칸 placeholder, 슬라이더 눈금(비선택).
  static const textPlaceholder = Color(0xFF937C8B);

  // ── 선 ─────────────────────────────────────────────
  /// 입력칸·보조 버튼 테두리.
  static const border = Color(0xFFEAD5E1);

  /// 카드 테두리, 슬라이더 남은 구간, 진행 막대(미완료).
  static const borderLight = Color(0xFFF1E1EA);

  /// 탭바 위 구분선.
  static const divider = Color(0xFFF5E9F0);

  /// 탭바 아이콘 placeholder (Figma에서는 회색 사각형).
  static const iconPlaceholder = Color(0xFFF1E1EA);

  // ── 어두운 면 ──────────────────────────────────────
  /// 스낵바처럼 어두운 면의 배경.
  static const darkSurface = textPrimary;

  /// 어두운 면 위의 링크·버튼 글자 (팔레트 노랑).
  static const darkLink = Color(0xFFFFE17C);

  // ── Figma에 없는 값 ────────────────────────────────
  // TODO(design): 에러 색이 Figma에 없어요. 정해지면 교체.
  static const error = Color(0xFFB3261E);

  // TODO(design): 비활성 주 버튼 색이 Figma에 없어요. 정해지면 교체.
  static const primaryDisabled = Color(0xFFFFE4F1);

  // TODO(design): 탭바 활성 상태가 Figma에 없어요. 포인트 색으로 둠.
  static const tabActive = primary;
}
