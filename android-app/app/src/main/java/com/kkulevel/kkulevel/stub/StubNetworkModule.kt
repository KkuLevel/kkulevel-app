// 임시: #190이 병합되면 지운다
package com.kkulevel.kkulevel.stub

import com.kkulevel.kkulevel.BuildConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.contextual
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

/** #190의 OffsetDateTime 직렬화를 대신하는 임시 구현이에요 */
object StubApiOffsetDateTimeSerializer : KSerializer<OffsetDateTime> {
    override val descriptor = PrimitiveSerialDescriptor("StubApiOffsetDateTime", PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: OffsetDateTime,
    ) = encoder.encodeString(DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(value))

    override fun deserialize(decoder: Decoder): OffsetDateTime =
        OffsetDateTime.parse(decoder.decodeString(), DateTimeFormatter.ISO_OFFSET_DATE_TIME)
}

val StubApiJson: Json =
    Json {
        ignoreUnknownKeys = true
        // 테스트의 StubJson과 같게 맞춰요. 응답에 없는 nullable 키는 null로 읽어요
        explicitNulls = false
        serializersModule = SerializersModule { contextual(StubApiOffsetDateTimeSerializer) }
    }

/** #190의 네트워크 설정이 들어오기 전까지 저장소가 쓰는 임시 Retrofit이에요. 인증 헤더와 401 처리는 #190이 맡아요. */
@Module
@InstallIn(SingletonComponent::class)
object StubNetworkModule {
    @Provides
    @Singleton
    fun provideStubOkHttpClient(): OkHttpClient =
        OkHttpClient
            .Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()

    @Provides
    @Singleton
    fun provideStubJson(): Json = StubApiJson

    @Provides
    @Singleton
    fun provideStubRetrofit(
        client: OkHttpClient,
        json: Json,
    ): Retrofit =
        Retrofit
            .Builder()
            // Retrofit은 주소가 /로 끝나야 해요
            .baseUrl(BuildConfig.API_BASE_URL.trimEnd('/') + "/")
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json; charset=UTF-8".toMediaType()))
            .build()
}
