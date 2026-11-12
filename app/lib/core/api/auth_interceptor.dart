import 'package:dio/dio.dart';

import 'token_storage.dart';

/// 요청마다 저장된 토큰을 `Authorization: Bearer <token>`으로 붙이고,
/// 토큰을 붙인 요청이 401을 받으면 토큰을 지우고 [onUnauthorized]를 불러요 (→ 01-A 로그인).
///
/// 토큰 없이 보낸 요청(로그인, 회원가입)의 401은 "비밀번호 틀림" 같은 정상 에러라서 건드리지 않아요.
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
      await _tokenStorage.deleteToken();
      _onUnauthorized();
    }
    handler.next(err);
  }
}
