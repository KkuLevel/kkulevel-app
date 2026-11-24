package com.kkulevel.photo.controller

import com.kkulevel.common.auth.LoginUser
import com.kkulevel.common.dto.ItemsResponse
import com.kkulevel.photo.dto.LevelPhotoResponse
import com.kkulevel.photo.dto.UpdatePhotoRequest
import com.kkulevel.photo.service.PhotoService
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import org.springframework.core.io.Resource
import org.springframework.http.CacheControl
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import java.time.Duration

/** 레벨별 내 사진 (08-A ~ 08-D, 05·06의 내 사진). 모두 본인 사진만 다뤄요. */
@RestController
@RequestMapping("/photos")
class PhotoController(
    private val photoService: PhotoService,
) {
    @GetMapping
    fun list(
        @LoginUser userId: Long,
        @RequestParam(required = false) @Min(1) @Max(5) level: Int?,
    ) = ItemsResponse(photoService.list(userId, level))

    @PostMapping(consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @ResponseStatus(HttpStatus.CREATED)
    fun create(
        @LoginUser userId: Long,
        @RequestParam @Min(1) @Max(5) level: Int,
        @RequestParam(required = false) @Min(1) @Max(3) slot: Int?,
        @RequestPart("file") file: MultipartFile,
    ): LevelPhotoResponse = photoService.create(userId, level, slot, file.bytes)

    @PatchMapping("/{id}")
    fun move(
        @LoginUser userId: Long,
        @PathVariable id: Long,
        @Valid @RequestBody request: UpdatePhotoRequest,
    ): LevelPhotoResponse = photoService.move(userId, id, request.level, request.slot)

    @PutMapping("/{id}/file", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun replaceFile(
        @LoginUser userId: Long,
        @PathVariable id: Long,
        @RequestPart("file") file: MultipartFile,
    ): LevelPhotoResponse = photoService.replaceFile(userId, id, file.bytes)

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(
        @LoginUser userId: Long,
        @PathVariable id: Long,
    ) = photoService.delete(userId, id)

    @GetMapping("/{id}/image")
    fun image(
        @LoginUser userId: Long,
        @PathVariable id: Long,
    ): ResponseEntity<Resource> = jpeg(photoService.loadImage(userId, id))

    @GetMapping("/{id}/thumb")
    fun thumb(
        @LoginUser userId: Long,
        @PathVariable id: Long,
    ): ResponseEntity<Resource> = jpeg(photoService.loadThumb(userId, id))

    /** URL에 버전(`?v=`)이 있어서 오래 캐시해도 돼요. 본인 사진이라 `private`이에요. */
    private fun jpeg(resource: Resource): ResponseEntity<Resource> =
        ResponseEntity
            .ok()
            .contentType(MediaType.IMAGE_JPEG)
            .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePrivate())
            .body(resource)
}
