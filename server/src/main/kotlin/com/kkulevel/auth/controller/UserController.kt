package com.kkulevel.auth.controller

import com.kkulevel.auth.dto.ChangeEmailRequest
import com.kkulevel.auth.dto.ChangePasswordRequest
import com.kkulevel.auth.dto.MeResponse
import com.kkulevel.auth.dto.UpdateMeRequest
import com.kkulevel.auth.service.AuthService
import com.kkulevel.auth.service.UserService
import com.kkulevel.common.auth.LoginUser
import com.kkulevel.common.error.ApiException
import com.kkulevel.common.error.ErrorCode
import io.swagger.v3.oas.annotations.Operation
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/** 내 정보 (01-C 닉네임·약관, 08-A, 12 계정). */
@RestController
@RequestMapping("/users/me")
class UserController(
    private val userService: UserService,
    private val authService: AuthService,
) {
    @GetMapping
    fun me(
        @LoginUser userId: Long,
    ): MeResponse = userService.me(userId)

    @PatchMapping
    fun update(
        @LoginUser userId: Long,
        @Valid @RequestBody request: UpdateMeRequest,
    ): MeResponse = userService.update(userId, request)

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun withdraw(
        @LoginUser userId: Long,
    ) = userService.withdraw(userId)

    @Operation(
        summary = "이메일 변경",
        description =
            "이메일로 가입한 계정만 바꿀 수 있고 바뀐 내 정보를 돌려줘요. 세션은 그대로예요. " +
                "소셜 계정이면 403 AUTH_NOT_EMAIL_ACCOUNT, 지금 비밀번호가 틀리면 400 AUTH_WRONG_PASSWORD, " +
                "지금과 같은 이메일이면 400 INVALID_REQUEST, 이미 가입된 이메일이면 409 AUTH_EMAIL_TAKEN이에요. " +
                "로그인과 같은 IP별 요청 횟수 제한을 받아요(넘으면 429 RATE_LIMITED). " +
                "계정마다 지금 비밀번호를 15분 안에 5번 틀리면 15분 동안 맞는 비밀번호도 429 RATE_LIMITED예요.",
    )
    @PutMapping("/email")
    fun changeEmail(
        @LoginUser userId: Long,
        @Valid @RequestBody request: ChangeEmailRequest,
    ): MeResponse = authService.changeEmail(userId, request)

    @Operation(
        summary = "비밀번호 변경",
        description =
            "이메일로 가입한 계정만 바꿀 수 있어요. 성공하면 204이고, 이 요청의 세션만 남기고 다른 기기의 세션은 모두 끊어요. " +
                "소셜 계정이면 403 AUTH_NOT_EMAIL_ACCOUNT, 지금 비밀번호가 틀리면 400 AUTH_WRONG_PASSWORD, " +
                "새 비밀번호가 지금과 같으면 400 INVALID_REQUEST예요. " +
                "로그인과 같은 IP별 요청 횟수 제한을 받아요(넘으면 429 RATE_LIMITED). " +
                "계정마다 지금 비밀번호를 15분 안에 5번 틀리면 15분 동안 맞는 비밀번호도 429 RATE_LIMITED예요.",
    )
    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun changePassword(
        @LoginUser userId: Long,
        @Valid @RequestBody request: ChangePasswordRequest,
        httpRequest: HttpServletRequest,
    ) {
        // access_token이 곧 세션 ID예요 (BearerSessionIdResolver). 로그인한 요청이라 세션이 있어요
        val sessionId = httpRequest.getSession(false)?.id ?: throw ApiException(ErrorCode.UNAUTHORIZED)
        authService.changePassword(userId, sessionId, request)
    }
}
