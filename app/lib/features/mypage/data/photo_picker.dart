import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:image_picker/image_picker.dart';

/// 08-C에서 고르는 사진 출처
enum PhotoSource { camera, gallery }

/// 카메라·앨범에서 사진 한 장을 골라 파일 경로를 돌려줘요. 취소하면 `null`.
/// 테스트에서는 가짜로 바꿔 끼워요.
final photoPickerProvider = Provider<PhotoPicker>(
  (ref) => ImagePickerPhotoPicker(),
);

abstract interface class PhotoPicker {
  Future<String?> pick(PhotoSource source);
}

class ImagePickerPhotoPicker implements PhotoPicker {
  ImagePickerPhotoPicker([ImagePicker? picker])
    : _picker = picker ?? ImagePicker();

  final ImagePicker _picker;

  /// 서버가 JPEG·PNG만 받아서(HEIC 불가) [imageQuality]를 줘 JPEG로 다시 저장하게 해요.
  /// 서버가 긴 변 1280px로 줄이니까 그보다 조금 크게만 받아서 업로드 시간을 줄여요.
  @override
  Future<String?> pick(PhotoSource source) async {
    final file = await _picker.pickImage(
      source: source == PhotoSource.camera
          ? ImageSource.camera
          : ImageSource.gallery,
      maxWidth: 2048,
      maxHeight: 2048,
      imageQuality: 90,
    );
    return file?.path;
  }
}
