package com.kkulevel.kkulevel.data.server

import com.kkulevel.kkulevel.data.model.LevelPhoto
import com.kkulevel.kkulevel.data.model.PhotoFile
import com.kkulevel.kkulevel.data.model.UpdatePhotoRequest
import com.kkulevel.kkulevel.data.remote.PhotoApi
import com.kkulevel.kkulevel.data.repository.SharedStatePhotoRepository
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

/** 서버 사진 API예요. 상태와 다시 불러오기 규칙은 [SharedStatePhotoRepository]가 해요. */
class ServerPhotoRepository(
    private val api: PhotoApi,
) : SharedStatePhotoRepository() {
    override suspend fun fetchPhotos(level: Int?): List<LevelPhoto> = api.list(level).items

    override suspend fun uploadPhoto(
        level: Int,
        file: PhotoFile,
        slot: Int?,
    ): LevelPhoto =
        api.upload(
            level = MultipartBody.Part.createFormData("level", level.toString()),
            slot = slot?.let { MultipartBody.Part.createFormData("slot", it.toString()) },
            file = file.toPart(),
        )

    override suspend fun movePhoto(
        id: Long,
        level: Int?,
        slot: Int?,
    ): LevelPhoto = api.move(id, UpdatePhotoRequest(level, slot))

    override suspend fun replacePhotoFile(
        id: Long,
        file: PhotoFile,
    ): LevelPhoto = api.replaceFile(id, file.toPart())

    override suspend fun deletePhoto(id: Long) = api.delete(id)

    // Flutter처럼 이름과 형식을 고정해요. 서버는 파일 내용으로 JPEG·PNG를 판단해서 [PhotoFile.mimeType]은 쓰지 않아요.
    private fun PhotoFile.toPart(): MultipartBody.Part =
        MultipartBody.Part.createFormData("file", "photo.jpg", bytes.toRequestBody("image/jpeg".toMediaType()))
}
