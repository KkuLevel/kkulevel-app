import 'dart:convert';

import 'package:dio/dio.dart';

/// 서버 에러를 앱에서 다루기 쉽게 바꾼 예외예요.
///
/// 서버 에러 응답 형식 (PLAN §5):
/// ```json
/// { "error": { "code": "APPOINTMENT_NOT_FOUND", "message": "..." } }
/// ```
///
/// 화면에서는 [code]로 분기하고, [message]는 그대로 보여 주지 말고 화면에 맞는 문구로 바꿔요.
class ApiException implements Exception {
  const ApiException({
    required this.statusCode,
    required this.code,
    required this.message,
  });

  /// HTTP 상태 코드. 서버에 닿지 못했으면 (네트워크 끊김, 타임아웃) `null`.
  final int? statusCode;

  /// 서버가 준 에러 코드 (예: `APPOINTMENT_NOT_FOUND`) 또는 [ApiErrorCode]의 앱 쪽 코드.
  final String code;

  /// 서버가 준 설명. 개발자용이라 사용자에게 그대로 보여 주지 않는 걸 권장해요.
  final String message;

  bool get isUnauthorized => statusCode == 401;
  bool get isNotFound => statusCode == 404;
  bool get isConflict => statusCode == 409;
  bool get isNetworkError => statusCode == null;

  /// Dio 예외를 [ApiException]으로 바꿔요. [ApiClient]가 모든 요청에 자동으로 적용해요.
  factory ApiException.fromDioException(DioException e) {
    final response = e.response;
    if (response == null) {
      final isTimeout =
          e.type == DioExceptionType.connectionTimeout ||
          e.type == DioExceptionType.sendTimeout ||
          e.type == DioExceptionType.receiveTimeout;
      return ApiException(
        statusCode: null,
        code: isTimeout ? ApiErrorCode.timeout : ApiErrorCode.network,
        message: e.message ?? e.type.name,
      );
    }
    return ApiException.fromResponse(response.statusCode, response.data);
  }

  /// 상태 코드와 응답 body로 [ApiException]을 만들어요.
  /// body가 약속한 형식이 아니면 code를 [ApiErrorCode.unknown]으로 채워요.
  factory ApiException.fromResponse(int? statusCode, Object? body) {
    final error = _errorObject(body);
    final code = error?['code'];
    final message = error?['message'];
    return ApiException(
      statusCode: statusCode,
      code: code is String && code.isNotEmpty ? code : ApiErrorCode.unknown,
      message: message is String ? message : 'HTTP $statusCode',
    );
  }

  static Map<String, dynamic>? _errorObject(Object? body) {
    var decoded = body;
    if (decoded is String) {
      try {
        decoded = jsonDecode(decoded);
      } on FormatException {
        return null;
      }
    }
    if (decoded is Map && decoded['error'] is Map) {
      return Map<String, dynamic>.from(decoded['error'] as Map);
    }
    return null;
  }

  @override
  String toString() => 'ApiException($statusCode, $code, $message)';
}

/// 서버가 아니라 앱이 붙이는 에러 코드예요.
/// 서버 에러 코드는 각 서비스 문서를 보세요.
abstract final class ApiErrorCode {
  /// 서버에 연결하지 못함 (오프라인, DNS 실패, 서버 꺼짐).
  static const network = 'NETWORK_ERROR';

  /// 응답이 제시간에 오지 않음.
  static const timeout = 'TIMEOUT';

  /// 에러 응답이 `{"error": {...}}` 형식이 아님.
  static const unknown = 'UNKNOWN';

  /// 응답 body가 예상한 형식이 아님 (예: `items`가 없음).
  static const invalidResponse = 'INVALID_RESPONSE';
}
