import 'package:material_ui/material_ui.dart';

import 'app_colors.dart';

/// 글자 스타일이에요. Figma는 전부 Noto Sans KR (Regular 400 / Medium 500 / Bold 700)을 써요.
///
/// TODO(design): Noto Sans KR 폰트 파일을 앱에 넣을지 정해야 해요.
/// 지금은 OS 기본 한글 폰트(Android: Noto Sans CJK, iOS: Apple SD Gothic Neo)를 써요.
/// 넣기로 하면 `pubspec.yaml`의 `fonts:`에 등록하고 [fontFamily]를 `ThemeData`에 연결해요.
abstract final class AppTextStyles {
  static const String fontFamily = 'NotoSansKR';

  /// 숫자 크게 보여 줄 때 (02 점수 "6"). 40 Bold.
  static const display = TextStyle(
    fontSize: 40,
    fontWeight: FontWeight.w700,
    color: AppColors.textPrimary,
  );

  /// 안내·완료 화면의 큰 제목 (02-0 "먼저 내 꾸밈 기준을 알려 주세요"). 24 Bold.
  static const headline = TextStyle(
    fontSize: 24,
    fontWeight: FontWeight.w700,
    color: AppColors.textPrimary,
  );

  /// 화면 제목 ("이 착장은 내 기준 몇 점?"). 22 Bold.
  static const title = TextStyle(
    fontSize: 22,
    fontWeight: FontWeight.w700,
    color: AppColors.textPrimary,
  );

  /// 카드 제목, 주 버튼 글자. 16 Bold.
  static const subtitle = TextStyle(
    fontSize: 16,
    fontWeight: FontWeight.w700,
    color: AppColors.textPrimary,
  );

  /// 보조 버튼 글자, 네비게이션 진행 표시. 15 Medium.
  static const button = TextStyle(
    fontSize: 15,
    fontWeight: FontWeight.w500,
    color: AppColors.textPrimary,
  );

  /// 입력칸 값과 placeholder. 15 Regular.
  static const input = TextStyle(
    fontSize: 15,
    fontWeight: FontWeight.w400,
    color: AppColors.textPrimary,
  );

  /// [headline] 아래 설명 (02-0, 02-9). 15 Regular.
  static const lead = TextStyle(
    fontSize: 15,
    fontWeight: FontWeight.w400,
    color: AppColors.textTertiary,
  );

  /// 부제목, 설명 문단. 14 Regular.
  static const body = TextStyle(
    fontSize: 14,
    fontWeight: FontWeight.w400,
    color: AppColors.textMeta,
  );

  /// 입력칸 라벨. 13 Medium.
  static const label = TextStyle(
    fontSize: 13,
    fontWeight: FontWeight.w500,
    color: AppColors.textSecondary,
  );

  /// 카드 메타 정보 ("11.7 (토) 오후 1:00 · 성수"). 13 Regular.
  static const caption = TextStyle(
    fontSize: 13,
    fontWeight: FontWeight.w400,
    color: AppColors.textMeta,
  );

  /// 입력칸 도움말, 슬라이더 양 끝 문구, 태그 칩. 12 Regular.
  static const helper = TextStyle(
    fontSize: 12,
    fontWeight: FontWeight.w400,
    color: AppColors.textHelper,
  );

  /// 상태 뱃지 ("결과 나옴"). 12 Medium.
  static const badge = TextStyle(
    fontSize: 12,
    fontWeight: FontWeight.w500,
    color: AppColors.onPrimary,
  );

  /// 탭바 라벨. 11 Medium.
  static const tab = TextStyle(
    fontSize: 11,
    fontWeight: FontWeight.w500,
    color: AppColors.textDisabled,
  );

  /// 슬라이더 눈금 숫자. 11 Regular.
  static const tick = TextStyle(
    fontSize: 11,
    fontWeight: FontWeight.w400,
    color: AppColors.textPlaceholder,
  );
}
