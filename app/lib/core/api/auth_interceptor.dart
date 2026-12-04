import 'package:dio/dio.dart';

import 'token_storage.dart';

/// 요청마다 저장된 토큰을 `Authorization: Bearer <token>`으로 붙이고,
/// 토큰을 붙인 요청이 401을 받으면 토큰을 지우고 [onUnauthorized]를 불러요 (→ 01-A 로그인).
///
/// 이메일 로그인(`/auth/login`)·회원가입(`/auth/signup`)과 소셜 로그인(`/auth/oauth/**`)에는
/// 토큰을 붙이지 않아요. 기기에 예전 토큰이 남아 있어도 로그인 실패의 401은 그대로 전달하고,
/// 토큰을 지우거나 화면을 옮기지 않아요 (#31). 로그아웃 등 나머지 auth 요청에는 토큰을 붙여요.
class AuthInterceptor extends Interceptor {
  AuthInterceptor({required this._tokenStorage, required this._onUnauthorized});

  final TokenStorage _tokenStorage;
  final void Function() _onUnauthorized;

  static const _sentWithTokenKey = 'auth.sentWithToken';

  @override
  Future<void> onRequest(
    RequestOptions options,
    RequestInterceptorHandler handler,
  ) async {
    if (_isPublic(options)) {
      handler.next(options);
      return;
    }
    final token = await _tokenStorage.readToken();
    if (token != null && token.isNotEmpty) {
      options.headers['Authorization'] = 'Bearer $token';
      options.extra[_sentWithTokenKey] = true;
    }
    handler.next(options);
  }

  @override
  Future<void> onError(
    DioException err,
    ErrorInterceptorHandler handler,
  ) async {
    final sentWithToken = err.requestOptions.extra[_sentWithTokenKey] == true;
    if (err.response?.statusCode == 401 && sentWithToken) {
      final currentToken = await _tokenStorage.readToken();
      final sentHeader = err.requestOptions.headers['Authorization'];
      // 이전 계정 요청의 늦은 401이 새 로그인 토큰을 지우지 않게 해요.
      if (currentToken != null && sentHeader == 'Bearer $currentToken') {
        await _tokenStorage.deleteToken();
        _onUnauthorized();
      }
    }
    handler.next(err);
  }

  /// 토큰 없이 부르는 인증 경로. `/auth/oauth2`처럼 이름만 비슷한 경로는 해당하지 않아요.
  static bool _isPublic(RequestOptions options) {
    final path = options.uri.path;
    return path == '/auth/login' ||
        path == '/auth/signup' ||
        path == '/auth/oauth' ||
        path.startsWith('/auth/oauth/');
  }
}
