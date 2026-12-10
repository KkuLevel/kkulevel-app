package com.kkulevel.kkulevel.data.remote

import com.kkulevel.kkulevel.data.model.LevelPhoto
import com.kkulevel.kkulevel.data.model.UpdatePhotoRequest
import com.kkulevel.kkulevel.stub.StubItemsResponse
import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

/** 서버 `PhotoController`와 경로·메서드가 같아요. multipart의 문자 필드는 Part로 직접 만들어 넘겨요. */
interface PhotoApi {
    @GET("photos")
    suspend fun list(
        @Query("level") level: Int?,
    ): StubItemsResponse<LevelPhoto>

    /** [slot]이 null이면 필드를 보내지 않아요 */
    @Multipart
    @POST("photos")
    suspend fun upload(
        @Part level: MultipartBody.Part,
        @Part slot: MultipartBody.Part?,
        @Part file: MultipartBody.Part,
    ): LevelPhoto

    @PATCH("photos/{id}")
    suspend fun move(
        @Path("id") id: Long,
        @Body request: UpdatePhotoRequest,
    ): LevelPhoto

    @Multipart
    @PUT("photos/{id}/file")
    suspend fun replaceFile(
        @Path("id") id: Long,
        @Part file: MultipartBody.Part,
    ): LevelPhoto

    @DELETE("photos/{id}")
    suspend fun delete(
        @Path("id") id: Long,
    )
}
