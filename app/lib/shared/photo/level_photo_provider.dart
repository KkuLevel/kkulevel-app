import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'photo_repository.dart';

/// `FAKE_APPOINTMENTS`는 기존처럼 사진 서버를 조회하지 않고 사진 없이 보여 줘요.
const _useFakeAppointments = bool.fromEnvironment('FAKE_APPOINTMENTS');

/// 그 레벨의 내 사진 주소. 없으면 `null`. 레벨별 조회 결과를 유지해요.
/// 06에서 사진 등록 후 돌아오면 그 레벨만 다시 불러요 (`ref.invalidate`).
final levelPhotoUrlProvider = FutureProvider.family<String?, int>((
  ref,
  level,
) async {
  if (_useFakeAppointments) return null;
  final photos = await ref
      .watch(photoRepositoryProvider)
      .fetchAll(level: level);
  return photos.isEmpty ? null : photos.first.imageUrl;
});
