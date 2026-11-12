import 'package:dio/dio.dart';

import '../config/app_config.dart';
import 'api_exception.dart';
import 'auth_interceptor.dart';
import 'token_storage.dart';

/// JSON 객체 하나를 모델로 바꾸는 함수. 보통 `Model.fromJson`을 넘겨요.
typedef FromJson<T> = T Function(Map<String, dynamic> json);

/// 앱의 모든 HTTP 요청이 지나가는 곳이에요 (PLAN §5 API 공통 규칙).
///
/// - base URL: [AppConfig.apiBaseUrl] (`--dart-define=API_BASE_URL=...`)
/// - 인증: 저장된 토큰을 `Authorization: Bearer <token>`으로 자동 첨부
/// - 401: 토큰을 지우고 01-A 로그인 화면으로 이동
/// - 에러: 모든 실패를 [ApiException]으로 바꿔서 던짐
/// - JSON 필드는 `snake_case` 그대로 받아요. 모델의 `fromJson`에서 `json['appointment_id']`처럼 읽어요.
///
/// 화면에서 직접 쓰지 말고 기능별 repository에서 써요. 사용법은 `docs/flutter-conventions.md`.
class ApiClient {
  ApiClient(this._dio);

  final Dio _dio;

  /// GET. 응답 JSON을 그대로 돌려줘요 (`Map` 또는 `List`).
  Future<dynamic> get(String path, {Map<String, dynamic>? query}) =>
      _send(() => _dio.get<dynamic>(path, queryParameters: query));

  /// POST. [data]는 JSON으로 보낼 `Map` 또는 파일 업로드용 [FormData].
  Future<dynamic> post(
    String path, {
    Object? data,
    Map<String, dynamic>? query,
  }) =>
      _send(() => _dio.post<dynamic>(path, data: data, queryParameters: query));

  Future<dynamic> put(
    String path, {
    Object? data,
    Map<String, dynamic>? query,
  }) =>
      _send(() => _dio.put<dynamic>(path, data: data, queryParameters: query));

  Future<dynamic> patch(
    String path, {
    Object? data,
    Map<String, dynamic>? query,
  }) => _send(
    () => _dio.patch<dynamic>(path, data: data, queryParameters: query),
  );

  Future<dynamic> delete(
    String path, {
    Object? data,
    Map<String, dynamic>? query,
  }) => _send(
    () => _dio.delete<dynamic>(path, data: data, queryParameters: query),
  );

  /// GET으로 객체 하나를 받아 모델로 바꿔요.
  Future<T> getObject<T>(
    String path,
    FromJson<T> fromJson, {
    Map<String, dynamic>? query,
  }) async => parseObject(await get(path, query: query), fromJson);

  /// GET으로 목록 응답 `{"items": [...]}`을 받아 모델 리스트로 바꿔요.
  Future<List<T>> getItems<T>(
    String path,
    FromJson<T> fromJson, {
    Map<String, dynamic>? query,
  }) async => parseItems(await get(path, query: query), fromJson);

  Future<dynamic> _send(Future<Response<dynamic>> Function() request) async {
    try {
      final response = await request();
      return response.data;
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  /// 목록 응답 `{"items": [...]}`을 모델 리스트로 바꿔요.
  /// 형식이 다르면 [ApiErrorCode.invalidResponse] 코드의 [ApiException]을 던져요.
  static List<T> parseItems<T>(Object? body, FromJson<T> fromJson) {
    if (body is Map && body['items'] is List) {
      return (body['items'] as List)
          .map((e) => fromJson(Map<String, dynamic>.from(e as Map)))
          .toList();
    }
    throw const ApiException(
      statusCode: null,
      code: ApiErrorCode.invalidResponse,
      message: 'expected {"items": [...]}',
    );
  }

  /// 객체 응답 `{...}`을 모델로 바꿔요.
  static T parseObject<T>(Object? body, FromJson<T> fromJson) {
    if (body is Map) return fromJson(Map<String, dynamic>.from(body));
    throw const ApiException(
      statusCode: null,
      code: ApiErrorCode.invalidResponse,
      message: 'expected a JSON object',
    );
  }
}

/// 공통 설정을 넣은 [Dio]를 만들어요. 테스트에서는 `httpClientAdapter`를 바꿔 끼워요.
Dio createDio({
  required String baseUrl,
  required TokenStorage tokenStorage,
  required void Function() onUnauthorized,
}) {
  final dio = Dio(
    BaseOptions(
      baseUrl: baseUrl,
      connectTimeout: AppConfig.connectTimeout,
      receiveTimeout: AppConfig.receiveTimeout,
      contentType: Headers.jsonContentType,
      responseType: ResponseType.json,
    ),
  );
  dio.interceptors.add(
    AuthInterceptor(tokenStorage: tokenStorage, onUnauthorized: onUnauthorized),
  );
  return dio;
}
