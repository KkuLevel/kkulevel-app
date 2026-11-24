import 'dart:io';

import 'package:material_ui/material_ui.dart';

import '../../../core/api/api_exception.dart';
import '../../../core/theme/app_theme.dart';
import '../../../shared/widgets/widgets.dart';

/// 서버 사진은 [AppAuthImage]로, 가짜 저장소의 `file://` 사진은 기기 파일로 보여 줘요.
class PhotoThumb extends StatelessWidget {
  const PhotoThumb({
    super.key,
    required this.url,
    this.size,
    this.fit = BoxFit.cover,
  });

  final String url;
  final double? size;
  final BoxFit fit;

  @override
  Widget build(BuildContext context) {
    if (url.startsWith('file://')) {
      return ClipRRect(
        borderRadius: BorderRadius.circular(AppRadius.input),
        child: Image.file(
          File(Uri.parse(url).toFilePath()),
          width: size,
          height: size,
          fit: fit,
          errorBuilder: (_, _, _) => SizedBox(width: size, height: size),
        ),
      );
    }
    return AppAuthImage(
      url: url,
      width: size,
      height: size,
      fit: fit,
      borderRadius: AppRadius.input,
    );
  }
}

/// 사진 API 에러를 사용자 문구로 바꿔요.
String photoErrorText(Object error) => switch (error) {
  ApiException(code: 'PHOTO_SLOT_FULL') => '이 레벨에는 사진을 3장까지 둘 수 있어요',
  ApiException(code: 'PHOTO_SLOT_TAKEN') => '이미 사진이 있는 칸이에요',
  ApiException(code: 'PHOTO_INVALID_FILE') => 'JPEG나 PNG 사진만 올릴 수 있어요',
  ApiException(code: 'PHOTO_NOT_FOUND') => '사진을 찾을 수 없어요',
  ApiException(isNetworkError: true) => '인터넷 연결을 확인해 주세요',
  _ => '잠시 후 다시 시도해 주세요',
};
