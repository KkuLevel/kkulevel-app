package com.kkulevel.auth.controller

import com.kkulevel.auth.dto.MeResponse
import com.kkulevel.auth.dto.UpdateMeRequest
import com.kkulevel.auth.service.UserService
import com.kkulevel.common.auth.LoginUser
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/** 내 정보 (01-C 닉네임·약관, 08-A). */
@RestController
@RequestMapping("/users/me")
class UserController(
    private val userService: UserService,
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
}
