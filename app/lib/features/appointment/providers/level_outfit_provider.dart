import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_providers.dart';
import '../data/level_outfit_repository.dart';

/// 레벨(1~5) → 내 사진 대신 보여 줄 기준 착장 경로 (P-4, #161).
///
/// 05에서 레벨을 바꿀 때마다 부르지 않게 다섯 개를 한 번에 받아 둬요.
/// 05·06을 떠나면 버려서, 08-A에서 다시 매기거나 다른 계정으로 들어와도 새로 받아요.
/// 받지 못하면 빈 Map이라 지금처럼 빈 카드가 보여요 (사진 대신 보여 주는 것이라 다시 시도하지 않아요).
final levelOutfitUrlsProvider = FutureProvider.autoDispose<Map<int, String>>((
  ref,
) async {
  try {
    return await ref.watch(levelOutfitRepositoryProvider).fetchAll();
  } on ApiException {
    return const {};
  }
});
