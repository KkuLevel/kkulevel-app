package com.kkulevel.common.auth

import com.kkulevel.common.error.ApiException
import com.kkulevel.common.error.ErrorCode
import org.springframework.core.MethodParameter
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.stereotype.Component
import org.springframework.web.bind.support.WebDataBinderFactory
import org.springframework.web.context.request.NativeWebRequest
import org.springframework.web.method.support.HandlerMethodArgumentResolver
import org.springframework.web.method.support.ModelAndViewContainer

/** [LoginUser]가 붙은 `Long` 파라미터에 토큰의 `sub`를 넣어요. */
@Component
class LoginUserArgumentResolver : HandlerMethodArgumentResolver {
    override fun supportsParameter(parameter: MethodParameter): Boolean =
        parameter.hasParameterAnnotation(LoginUser::class.java) &&
            (parameter.parameterType == Long::class.java || parameter.parameterType == java.lang.Long::class.java)

    override fun resolveArgument(
        parameter: MethodParameter,
        mavContainer: ModelAndViewContainer?,
        webRequest: NativeWebRequest,
        binderFactory: WebDataBinderFactory?,
    ): Long {
        // 인증 없이 여는 경로(/auth/** 등)에서 @LoginUser를 쓰면 토큰이 없어서 여기로 와요
        val authentication =
            SecurityContextHolder.getContext().authentication as? JwtAuthenticationToken
                ?: throw ApiException(ErrorCode.UNAUTHORIZED)
        // sub가 숫자인지는 JwtConfig의 검증에서 이미 확인했어요
        return authentication.token.subject
            ?.toLongOrNull()
            ?: throw ApiException(ErrorCode.UNAUTHORIZED, "invalid token subject")
    }
}
