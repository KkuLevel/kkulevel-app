package com.kkulevel.kkulevel.data

import com.kkulevel.kkulevel.data.fake.FakeApiException
import com.kkulevel.kkulevel.data.fake.FakeAppointmentRepository
import com.kkulevel.kkulevel.data.fake.FakeFeedbackRepository
import com.kkulevel.kkulevel.data.fake.FakeOnboardingRepository
import com.kkulevel.kkulevel.data.fake.FakePhotoRepository
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import com.kkulevel.kkulevel.data.model.CreateAppointmentRequest
import com.kkulevel.kkulevel.data.model.FeedbackAnswer
import com.kkulevel.kkulevel.data.model.PhotoFile
import com.kkulevel.kkulevel.data.model.RatingItem
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset

class FakeRepositoryTest {
    private val clock = Clock.fixed(Instant.parse("2026-12-10T03:00:00Z"), ZoneOffset.ofHours(9))
    private val file = PhotoFile(byteArrayOf(1, 2, 3))

    @Test
    fun 약속_목록은_서버_없이_시작_시각_순으로_오고_취소된_약속은_빠진다() = runTest {
        val repo = FakeAppointmentRepository(clock)
        val list = repo.getAppointments()

        assertTrue(list.isNotEmpty())
        assertEquals(list.map { it.startsAt }.sorted(), list.map { it.startsAt })
        assertTrue(list.none { it.status == AppointmentStatus.CANCELLED })
        assertTrue(list.any { it.status == AppointmentStatus.COLLECTING })
        assertTrue(list.any { it.status == AppointmentStatus.RESULTED })
        assertTrue(list.any { it.status == AppointmentStatus.DONE })
    }

    @Test
    fun 만든_약속이_목록에_나타난다() = runTest {
        val repo = FakeAppointmentRepository(clock)
        val before = repo.getAppointments().size

        val created =
            repo.createAppointment(
                CreateAppointmentRequest("새 약속", OffsetDateTime.parse("2026-12-24T19:00:00+09:00"), " "),
            )

        assertNull(created.place)
        assertEquals(before + 1, repo.getAppointments().size)
        assertTrue(created.createdByMe)
    }

    @Test
    fun 초대_코드로_참여하면_목록에_들어온다() = runTest {
        val repo = FakeAppointmentRepository(clock)
        val preview = repo.getInvite("abc123")
        assertNull(preview.myStatus)
        val before = repo.getAppointments().size

        repo.joinAppointment("ABC123")

        assertEquals(before + 1, repo.getAppointments().size)
        assertEquals(preview.participantCount + 1, repo.getAppointment(preview.id).participantCount)
    }

    @Test
    fun 없는_초대_코드는_404다() = runTest {
        try {
            FakeAppointmentRepository(clock).getInvite("NOPE00")
            fail()
        } catch (e: FakeApiException) {
            assertEquals("INVITE_CODE_NOT_FOUND", e.code)
        }
    }

    @Test
    fun 레벨을_내고_결과를_내면_내_결과를_볼_수_있다() = runTest {
        val repo = FakeAppointmentRepository(clock)
        val submitted = repo.submitMyLevel(1, 2)
        assertEquals(2, submitted.myLevel)
        assertEquals(AppointmentStatus.COLLECTING, submitted.status)

        val closed = repo.closeAppointment(1)

        assertEquals(AppointmentStatus.RESULTED, closed.status)
        // 나(2)와 민지(4)의 평균
        assertEquals(3, repo.getResult(1).resultLevel)
    }

    @Test
    fun 취소하면_목록에서_빠진다() = runTest {
        val repo = FakeAppointmentRepository(clock)
        repo.cancelAppointment(1)
        assertTrue(repo.getAppointments().none { it.id == 1L })
    }

    @Test
    fun 사진_목록을_서버_없이_돌려준다() = runTest {
        val repo = FakePhotoRepository(clock)
        val all = repo.refresh()

        assertTrue(all.isNotEmpty())
        assertTrue(all.groupBy { it.level }.values.all { it.size <= 3 })
        assertEquals(all.filter { it.level == 3 }, repo.refresh(3))
    }

    @Test
    fun 레벨_3에_올리면_레벨_3만_다시_불러온다() = runTest {
        val repo = FakePhotoRepository(clock)
        repo.refresh(1)
        repo.refresh(3)
        val level1Before = repo.photosByLevel.value.getValue(1)
        // 레벨 3에 빈 칸을 만들고 올려요
        repo.delete(repo.photosByLevel.value.getValue(3).first().id)
        assertEquals(2, repo.photosByLevel.value.getValue(3).size)

        val uploaded = repo.upload(3, file)

        assertEquals(3, uploaded.level)
        assertEquals(3, repo.photosByLevel.value.getValue(3).size)
        assertEquals(level1Before, repo.photosByLevel.value.getValue(1))
        // 불러온 적 없는 레벨은 건드리지 않아요
        assertNull(repo.photosByLevel.value[2])
    }

    @Test
    fun 사진을_다른_레벨로_옮기면_두_레벨을_다시_불러온다() = runTest {
        val repo = FakePhotoRepository(clock)
        repo.refresh()
        val photo = repo.photosByLevel.value.getValue(1).first()

        repo.move(photo.id, level = 5)

        assertTrue(repo.photosByLevel.value.getValue(1).none { it.id == photo.id })
        assertEquals(listOf(photo.id), repo.photosByLevel.value.getValue(5).map { it.id })
    }

    @Test
    fun 가득_찬_레벨에_올리면_409다() = runTest {
        val repo = FakePhotoRepository(clock)
        try {
            repo.upload(3, file)
            fail()
        } catch (e: FakeApiException) {
            assertEquals("PHOTO_SLOT_FULL", e.code)
        }
    }

    @Test
    fun 세션을_지우면_사진_캐시와_이전_계정의_등록이_사라진다() = runTest {
        val repo = FakePhotoRepository(clock)
        val initial = repo.refresh()
        repo.upload(5, file)

        repo.clearAccountState()

        assertTrue(repo.photosByLevel.value.isEmpty())
        assertEquals(initial, repo.refresh())
    }

    @Test
    fun 세션을_지우면_피드백_캐시와_이전_계정의_제출이_사라진다() = runTest {
        val repo = FakeFeedbackRepository(clock)
        val initial = repo.refreshPending()
        val appointmentId = initial.first().appointmentId
        repo.submit(appointmentId, FeedbackAnswer.MORE)

        repo.clearAccountState()

        assertNull(repo.pending.value)
        assertEquals(initial, repo.refreshPending())
        assertEquals(FeedbackAnswer.SIMILAR, repo.submit(appointmentId, FeedbackAnswer.SIMILAR).answer)
    }

    @Test
    fun 피드백을_제출하면_대기_목록에서_빠진다() = runTest {
        val repo = FakeFeedbackRepository(clock)
        assertNull(repo.pending.value)
        val pending = repo.refreshPending()
        assertEquals(pending, repo.pending.value)
        val target = pending.first()

        val response = repo.submit(target.appointmentId, FeedbackAnswer.MORE)

        assertEquals(FeedbackAnswer.MORE, response.answer)
        assertNotNull(repo.pending.value)
        assertTrue(repo.pending.value!!.none { it.appointmentId == target.appointmentId })
        assertEquals(pending.size - 1, repo.refreshPending().size)
    }

    @Test
    fun 같은_약속에_두_번_제출하면_409다() = runTest {
        val repo = FakeFeedbackRepository(clock)
        val id = repo.refreshPending().first().appointmentId
        repo.submit(id, FeedbackAnswer.LESS)
        try {
            repo.submit(id, FeedbackAnswer.LESS)
            fail()
        } catch (e: FakeApiException) {
            assertEquals("FEEDBACK_ALREADY_SUBMITTED", e.code)
        }
    }

    @Test
    fun 온보딩은_착장_15개를_주고_평가_뒤에_레벨별_착장을_준다() = runTest {
        val repo = FakeOnboardingRepository()
        val outfits = repo.getOutfits()
        assertEquals(15, outfits.items.size)
        assertEquals(5, outfits.levelLabels.size)
        assertTrue(repo.getLevelOutfits().isEmpty())

        repo.submitRatings(outfits.items.mapIndexed { i, o -> RatingItem(o.id, i % 5 + 1) })

        assertEquals(listOf(1, 2, 3, 4, 5), repo.getLevelOutfits().map { it.level })
    }

    @Test
    fun 점수가_전부_같으면_422다() = runTest {
        val repo = FakeOnboardingRepository()
        try {
            repo.submitRatings(repo.getOutfits().items.map { RatingItem(it.id, 3) })
            fail()
        } catch (e: FakeApiException) {
            assertEquals(422, e.statusCode)
        }
    }

    @Test
    fun 착장을_빠짐없이_한_번씩_매기지_않으면_400이다() = runTest {
        val repo = FakeOnboardingRepository()
        val items = repo.getOutfits().items
        val partial = items.drop(1).mapIndexed { i, o -> RatingItem(o.id, i % 5 + 1) }
        val duplicated = partial + RatingItem(items[1].id, 2)
        for (ratings in listOf(partial, duplicated)) {
            try {
                repo.submitRatings(ratings)
                fail()
            } catch (e: FakeApiException) {
                assertEquals(400, e.statusCode)
            }
        }
    }

    @Test
    fun 사진을_옮길_때_칸_범위를_레벨이_없어도_검사한다() = runTest {
        val repo = FakePhotoRepository(clock)
        try {
            repo.move(1, slot = 4)
            fail()
        } catch (e: FakeApiException) {
            assertEquals(400, e.statusCode)
        }
    }
}
