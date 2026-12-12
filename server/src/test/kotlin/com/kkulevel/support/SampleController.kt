package com.kkulevel.support

import com.kkulevel.common.auth.LoginUser
import com.kkulevel.common.dto.ItemsResponse
import com.kkulevel.common.error.ApiException
import com.kkulevel.common.error.ErrorCode
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.time.OffsetDateTime
import java.time.ZoneOffset

/**
 * 공통 코드(인증, 에러 형식, JSON 형식)를 확인하려고 테스트 소스에만 둔 컨트롤러예요.
 * 운영 코드에는 들어가지 않아요. 실제 테이블 없이 값만 돌려줘요.
 */
@RestController
@RequestMapping("/test-only")
class SampleController {
    @GetMapping("/me")
    fun me(
        @LoginUser userId: Long,
    ) = MeResponse(userId)

    @PostMapping("/samples")
    fun create(
        @LoginUser userId: Long,
        @Valid @RequestBody request: CreateSampleRequest,
    ) = SampleResponse(
        ownerId = userId,
        displayName = request.displayName,
        level = request.level,
        // UTC로 만든 시각이 응답에서 +09:00으로 바뀌는지 보려고 고정값을 써요
        createdAt = OffsetDateTime.of(2026, 11, 17, 1, 0, 0, 0, ZoneOffset.UTC),
    )

    @GetMapping("/samples")
    fun list() = ItemsResponse(listOf(SampleItem(sampleId = 1), SampleItem(sampleId = 2)))

    @GetMapping("/not-found")
    fun notFound(): String = throw ApiException(ErrorCode.NOT_FOUND, "sample 99 not found")

    @GetMapping("/unexpected")
    fun unexpected(): String = throw IllegalStateException("internal detail that must not leak")

    data class MeResponse(
        val userId: Long,
    )

    data class CreateSampleRequest(
        @field:NotBlank
        val displayName: String,
        @field:Min(1) @field:Max(5)
        val level: Int,
    )

    data class SampleResponse(
        val ownerId: Long,
        val displayName: String,
        val level: Int,
        val createdAt: OffsetDateTime,
    )

    data class SampleItem(
        val sampleId: Long,
    )
}
