package com.kkulevel.kkulevel.data

import com.kkulevel.kkulevel.data.model.AppointmentDetail
import com.kkulevel.kkulevel.data.model.AppointmentResult
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import com.kkulevel.kkulevel.data.model.AppointmentSummary
import com.kkulevel.kkulevel.data.model.CreateAppointmentRequest
import com.kkulevel.kkulevel.data.model.FeedbackAnswer
import com.kkulevel.kkulevel.data.model.FeedbackResponse
import com.kkulevel.kkulevel.data.model.InvitePreview
import com.kkulevel.kkulevel.data.model.LevelOutfit
import com.kkulevel.kkulevel.data.model.LevelPhoto
import com.kkulevel.kkulevel.data.model.MeResponse
import com.kkulevel.kkulevel.data.model.OutfitsResponse
import com.kkulevel.kkulevel.data.model.ParticipantStatus
import com.kkulevel.kkulevel.data.model.PendingFeedback
import com.kkulevel.kkulevel.data.model.RatingItem
import com.kkulevel.kkulevel.data.model.SubmitFeedbackRequest
import com.kkulevel.kkulevel.data.model.SubmitRatingsRequest
import com.kkulevel.kkulevel.data.model.UpdateMeRequest
import com.kkulevel.kkulevel.data.model.UpdatePhotoRequest
import com.kkulevel.kkulevel.core.network.ApiItems
import com.kkulevel.kkulevel.core.network.KkuNetworkJson
import kotlinx.serialization.encodeToString
import java.time.OffsetDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ModelParsingTest {
    private val detailJson =
        """
        {
          "id": 7, "title": "토요일 성수 브런치", "starts_at": "2026-12-06T11:30:00+09:00",
          "place": "성수동 카페", "status": "collecting", "invite_code": "MV4KZ8",
          "created_by_me": true, "my_level": 3, "submitted_count": 2, "participant_count": 3,
          "participants": [
            %s
          ],
          "future_field": {"a": 1}
        }
        """.trimIndent()

    @Test
    fun 약속_상세를_닉네임_없이_읽는다() {
        val json =
            detailJson.format(
                """{"is_me": true, "is_creator": true, "submitted": true, "extra": 1},
                   {"is_me": false, "is_creator": false, "submitted": false}""",
            )
        val detail = KkuNetworkJson.decodeFromString<AppointmentDetail>(json)

        assertEquals(7L, detail.id)
        assertEquals(AppointmentStatus.COLLECTING, detail.status)
        assertEquals(OffsetDateTime.parse("2026-12-06T11:30:00+09:00"), detail.startsAt)
        assertEquals(3, detail.myLevel)
        assertEquals(2, detail.participants.size)
        assertNull(detail.participants[0].nickname)
        assertEquals(true, detail.participants[0].isCreator)
    }

    @Test
    fun 약속_상세를_닉네임과_함께_읽는다() {
        val json = detailJson.format("""{"is_me": false, "is_creator": false, "submitted": true, "nickname": "민지"}""")
        val detail = KkuNetworkJson.decodeFromString<AppointmentDetail>(json)

        assertEquals("민지", detail.participants.single().nickname)
    }

    @Test
    fun 장소와_내_레벨이_없는_약속_상세를_읽는다() {
        val json =
            """
            {"id": 8, "title": "점심", "starts_at": "2026-12-07T12:00:00+09:00", "place": null,
             "status": "resulted", "invite_code": "ABC123", "created_by_me": false, "my_level": null,
             "submitted_count": 0, "participant_count": 1, "participants": []}
            """.trimIndent()
        val detail = KkuNetworkJson.decodeFromString<AppointmentDetail>(json)

        assertNull(detail.place)
        assertNull(detail.myLevel)
        assertEquals(AppointmentStatus.RESULTED, detail.status)
    }

    @Test
    fun 약속_목록_항목과_초대_미리보기를_읽는다() {
        val list =
            KkuNetworkJson.decodeFromString<ApiItems<AppointmentSummary>>(
                """{"items": [{"id": 1, "title": "회식", "starts_at": "2026-12-10T19:00:00+09:00", "place": null,
                    "status": "done", "created_by_me": false, "my_submitted": true, "submitted_count": 2,
                    "participant_count": 4, "unknown": true}]}""",
            )
        assertEquals(AppointmentStatus.DONE, list.items.single().status)
        assertEquals(true, list.items.single().mySubmitted)

        val invite =
            KkuNetworkJson.decodeFromString<InvitePreview>(
                """{"id": 7, "title": "브런치", "starts_at": "2026-12-06T11:30:00+09:00", "place": "성수",
                    "status": "collecting", "participant_count": 3, "my_status": "declined"}""",
            )
        assertEquals(ParticipantStatus.DECLINED, invite.myStatus)

        val firstSeen =
            KkuNetworkJson.decodeFromString<InvitePreview>(
                """{"id": 7, "title": "브런치", "starts_at": "2026-12-06T11:30:00+09:00", "place": "성수",
                    "status": "collecting", "participant_count": 3, "my_status": null}""",
            )
        assertNull(firstSeen.myStatus)
    }

    @Test
    fun 약속_결과에서_레벨이_없어도_읽는다() {
        val result = KkuNetworkJson.decodeFromString<AppointmentResult>("""{"result_level": null, "participant_count": 3}""")
        assertNull(result.resultLevel)
        assertEquals(3, result.participantCount)
        assertEquals(4, KkuNetworkJson.decodeFromString<AppointmentResult>("""{"result_level": 4, "participant_count": 3}""").resultLevel)
    }

    @Test
    fun 사진_목록을_읽는다() {
        val photos =
            KkuNetworkJson.decodeFromString<ApiItems<LevelPhoto>>(
                """{"items": [
                  {"id": 7, "level": 3, "slot": 1, "image_url": "/photos/7/image?v=1763452800000",
                   "thumb_url": "/photos/7/thumb?v=1763452800000", "created_at": "2026-11-18T17:20:00+09:00", "x": 1},
                  {"id": 9, "level": 3, "slot": 2, "image_url": "/photos/9/image?v=1", "thumb_url": "/photos/9/thumb?v=1",
                   "created_at": "2026-11-19T09:00:00+09:00"}
                ]}""",
            ).items

        assertEquals(listOf(7L, 9L), photos.map { it.id })
        assertEquals("/photos/7/thumb?v=1763452800000", photos[0].thumbUrl)
        assertEquals(OffsetDateTime.parse("2026-11-18T17:20:00+09:00"), photos[0].createdAt)
    }

    @Test
    fun 대기_중인_피드백_목록을_읽는다() {
        val items =
            KkuNetworkJson.decodeFromString<ApiItems<PendingFeedback>>(
                """{"items": [
                  {"appointment_id": 7, "title": "브런치", "starts_at": "2026-11-21T11:30:00+09:00",
                   "status": "resulted", "my_level": 4, "other_nicknames": ["민지", "서연"], "extra": 0},
                  {"appointment_id": 8, "title": "저녁", "starts_at": "2026-11-20T19:00:00+09:00",
                   "status": "done", "my_level": null, "other_nicknames": []}
                ]}""",
            ).items

        assertEquals(listOf("민지", "서연"), items[0].otherNicknames)
        assertNull(items[1].myLevel)
        assertEquals(AppointmentStatus.DONE, items[1].status)
    }

    @Test
    fun 피드백_응답을_읽는다() {
        val response =
            KkuNetworkJson.decodeFromString<FeedbackResponse>(
                """{"appointment_id": 7, "answer": "similar", "created_at": "2026-11-22T10:05:00+09:00"}""",
            )
        assertEquals(FeedbackAnswer.SIMILAR, response.answer)
    }

    @Test
    fun 기준_착장_응답은_items와_레벨_문구를_함께_읽는다() {
        val response =
            KkuNetworkJson.decodeFromString<OutfitsResponse>(
                """{"items": [{"id": 1, "image_url": "/onboarding/outfits/1/image", "tags": ["셔츠", "슬랙스"], "display_order": 1}],
                    "level_labels": [{"level": 1, "label": "집 앞 편의점"}, {"level": 5, "label": "꾸꾸꾸꾸꾸"}]}""",
            )
        assertEquals(listOf("셔츠", "슬랙스"), response.items.single().tags)
        assertEquals("꾸꾸꾸꾸꾸", response.levelLabels.last().label)
    }

    @Test
    fun 레벨별_기준_착장과_내_정보를_읽는다() {
        val outfits =
            KkuNetworkJson.decodeFromString<ApiItems<LevelOutfit>>(
                """{"items": [{"level": 1, "image_url": "/onboarding/outfits/12/image"}]}""",
            ).items
        assertEquals("/onboarding/outfits/12/image", outfits.single().imageUrl)

        val me =
            KkuNetworkJson.decodeFromString<MeResponse>(
                """{"id": 1, "nickname": null, "profile_image_path": null, "login_type": "kakao",
                    "onboarded": false, "terms_agreed": true}""",
            )
        assertNull(me.nickname)
        assertEquals(true, me.termsAgreed)
    }

    @Test
    fun 약속_만들기_요청은_시각을_시간대와_함께_쓴다() {
        val request =
            CreateAppointmentRequest(
                title = "크리스마스 이브 저녁",
                startsAt = OffsetDateTime.parse("2026-12-24T19:00:00+09:00"),
                place = "강남역",
            )
        val json = KkuNetworkJson.encodeToString(request)

        assertEquals(
            """{"title":"크리스마스 이브 저녁","starts_at":"2026-12-24T19:00:00+09:00","place":"강남역"}""",
            json,
        )
    }

    @Test
    fun 장소가_없으면_요청에서_빠진다() {
        val json =
            KkuNetworkJson.encodeToString(
                CreateAppointmentRequest("점심", OffsetDateTime.parse("2026-12-24T12:00:00+09:00")),
            )
        assertFalse(json.contains("place"))
    }

    @Test
    fun 다른_요청들도_서버_이름으로_쓴다() {
        assertEquals(
            """{"appointment_id":7,"answer":"more"}""",
            KkuNetworkJson.encodeToString(SubmitFeedbackRequest(7, FeedbackAnswer.MORE)),
        )
        assertEquals(
            """{"ratings":[{"outfit_id":1,"score":4}]}""",
            KkuNetworkJson.encodeToString(SubmitRatingsRequest(listOf(RatingItem(1, 4)))),
        )
        assertEquals("""{"level":2}""", KkuNetworkJson.encodeToString(UpdatePhotoRequest(level = 2)))
        assertEquals(
            """{"nickname":"꾸꾸","terms_agreed":true}""",
            KkuNetworkJson.encodeToString(UpdateMeRequest(nickname = "꾸꾸", termsAgreed = true)),
        )
    }
}
