/// 레벨별 내 사진 한 장 (`GET /photos`의 항목).
///
/// [thumbUrl], [imageUrl]은 서버 경로(`/photos/7/thumb?v=...`)예요. `AppAuthImage`에 그대로 넣어요.
/// 서버 없이 쓰는 가짜 저장소에서는 `file://` 경로가 들어와요.
class LevelPhoto {
  const LevelPhoto({
    required this.id,
    required this.level,
    required this.slot,
    required this.imageUrl,
    required this.thumbUrl,
  });

  factory LevelPhoto.fromJson(Map<String, dynamic> json) => LevelPhoto(
    id: json['id'] as int,
    level: json['level'] as int,
    slot: json['slot'] as int,
    imageUrl: json['image_url'] as String,
    thumbUrl: json['thumb_url'] as String,
  );

  /// 레벨 1~5, 레벨마다 칸 1~3 (PLAN §6 `level_photos`)
  static const levels = [1, 2, 3, 4, 5];
  static const slotsPerLevel = 3;

  final int id;
  final int level;
  final int slot;
  final String imageUrl;
  final String thumbUrl;

  LevelPhoto copyWith({
    int? level,
    int? slot,
    String? imageUrl,
    String? thumbUrl,
  }) => LevelPhoto(
    id: id,
    level: level ?? this.level,
    slot: slot ?? this.slot,
    imageUrl: imageUrl ?? this.imageUrl,
    thumbUrl: thumbUrl ?? this.thumbUrl,
  );
}
