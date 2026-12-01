import 'package:material_ui/material_ui.dart';

/// Figma `_Components (wireframe)`(3:2)와 02 온보딩 화면(5:38)에서 뽑은 색이에요.
/// Figma에 Variables가 정의돼 있지 않아서 레이어에 쓰인 hex 값을 그대로 옮겼어요.
/// 와이어프레임 단계라 회색 계열뿐이에요. 브랜드 색이 정해지면 여기만 바꾸면 돼요.
abstract final class AppColors {
  // ── 기본 ───────────────────────────────────────────
  /// 주 버튼 배경, 상태 뱃지, 슬라이더 채움, 진행 막대(완료).
  static const primary = Color(0xFF222222);
  static const onPrimary = Color(0xFFFFFFFF);

  /// 화면 배경. 카드·입력칸·보조 버튼 배경도 흰색이에요.
  static const background = Color(0xFFFFFFFF);
  static const surface = Color(0xFFFFFFFF);

  /// 이미지 placeholder 배경 (02 착장 이미지).
  static const surfaceMuted = Color(0xFFEFEFEF);

  /// 태그 칩 배경 (02 `#셔츠` 칩).
  static const chipBackground = Color(0xFFF2F2F2);

  /// 안내 카드 배경 (02-9 스케일 요약 카드).
  static const surfaceSubtle = Color(0xFFF7F7F7);

  // ── 텍스트 ─────────────────────────────────────────
  /// 제목, 본문, 카드 제목.
  static const textPrimary = Color(0xFF1A1A1A);

  /// 입력칸 라벨, 카드 참여자 이름.
  static const textSecondary = Color(0xFF444444);

  /// 부제목, 네비게이션 진행 표시("3 / 8"), 칩 글자.
  static const textTertiary = Color(0xFF666666);

  /// 카드 날짜·장소 등 메타 정보.
  static const textMeta = Color(0xFF777777);

  /// 입력칸 도움말, 슬라이더 양 끝 문구.
  static const textHelper = Color(0xFF8A8A8A);

  /// 탭바 비활성 라벨.
  static const textDisabled = Color(0xFF9A9A9A);

  /// 입력칸 placeholder, 슬라이더 눈금(비선택).
  static const textPlaceholder = Color(0xFFA0A0A0);

  // ── 선 ─────────────────────────────────────────────
  /// 입력칸·보조 버튼 테두리.
  static const border = Color(0xFFD0D0D0);

  /// 카드 테두리, 슬라이더 남은 구간, 진행 막대(미완료).
  static const borderLight = Color(0xFFE0E0E0);

  /// 탭바 위 구분선.
  static const divider = Color(0xFFE6E6E6);

  /// 탭바 아이콘 placeholder (Figma에서는 회색 사각형).
  static const iconPlaceholder = Color(0xFFCFCFCF);

  // ── Figma에 없는 값 ────────────────────────────────
  // TODO(design): 에러 색이 Figma에 없어요. 정해지면 교체.
  static const error = Color(0xFFD93025);

  // TODO(design): 비활성 주 버튼 색이 Figma에 없어요. 정해지면 교체.
  static const primaryDisabled = Color(0xFFCFCFCF);

  // TODO(design): 탭바 활성 상태가 Figma에 없어요. 일단 본문 색으로 둠.
  static const tabActive = textPrimary;
}
