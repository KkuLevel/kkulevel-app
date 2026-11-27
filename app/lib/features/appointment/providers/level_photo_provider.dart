import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../data/level_photo_lookup.dart';

/// 그 레벨의 내 사진 주소. 없으면 `null`. 슬라이더를 움직일 때마다 레벨별로 한 번씩 불러요.
///
/// 06에서 [내 사진 등록하기]로 다녀오면 그 레벨만 다시 불러요 (`ref.invalidate`).
final levelPhotoUrlProvider = FutureProvider.family<String?, int>(
  (ref, level) => ref.watch(levelPhotoLookupProvider).firstImageUrl(level),
);
