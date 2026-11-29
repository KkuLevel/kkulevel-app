package com.kkulevel.common.auth

import com.kkulevel.common.error.ApiException
import com.kkulevel.common.error.ErrorCode
import org.springframework.core.MethodParameter
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import org.springframework.web.bind.support.WebDataBinderFactory
import org.springframework.web.context.request.NativeWebRequest
import org.springframework.web.method.support.HandlerMethodArgumentResolver
import org.springframework.web.method.support.ModelAndViewContainer

/** [LoginUser]가 붙은 `Long` 파라미터에 로그인 세션의 user_id를 넣어요. */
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
        // 인증 없이 여는 경로(/auth/oauth/** 등)에서 @LoginUser를 쓰면 세션이 없어서 여기로 와요
        val authentication =
            SecurityContextHolder.getContext().authentication as? UsernamePasswordAuthenticationToken
                ?: throw ApiException(ErrorCode.UNAUTHORIZED)
        // 세션을 만들 때(SessionTokenService.issue) principal에 user_id(Long)를 넣어요
        return authentication.principal as? Long
            ?: throw ApiException(ErrorCode.UNAUTHORIZED, "invalid session principal")
    }
}
