/// 빌드할 때 `--dart-define`으로 넣는 설정값이에요.
///
/// ```sh
/// flutter run --dart-define=API_BASE_URL=http://10.0.2.2:8080
/// ```
abstract final class AppConfig {
  /// 모든 API 요청의 base URL. reverse proxy 하나만 바라봐요 (PLAN §5).
  ///
  /// Android 에뮬레이터에서 `localhost`는 에뮬레이터 자신이에요.
  /// 내 PC 서버에 붙으려면 `http://10.0.2.2:8080`을 넣거나 `adb reverse tcp:8080 tcp:8080`을 실행해요.
  static const apiBaseUrl = String.fromEnvironment(
    'API_BASE_URL',
    defaultValue: 'http://localhost:8080',
  );

  /// 요청 타임아웃.
  static const connectTimeout = Duration(seconds: 10);
  static const receiveTimeout = Duration(seconds: 20);
}
