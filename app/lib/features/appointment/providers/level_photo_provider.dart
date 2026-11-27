import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../data/level_photo_lookup.dart';

/// 그 레벨의 내 사진 주소. 없으면 `null`.
///
/// 05·06을 떠나면 버려요. 06에서 [내 사진 등록하기]로 사진을 올린 뒤 다시 들어오면 새로 불러와요.
final levelPhotoUrlProvider = FutureProvider.autoDispose.family<String?, int>(
  (ref, level) => ref.watch(levelPhotoLookupProvider).firstImageUrl(level),
);
