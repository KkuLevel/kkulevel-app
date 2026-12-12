package com.kkulevel.kkulevel.feature.mypage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KkuPhotoTest {
    @Test
    fun selectsRequestedEmptySlotOrFirstOpenSlotAndRejectsAFullLevel() {
        val photo = KkuLevelPhoto(1, 3, 2, "/image", "/thumb")
        assertEquals(3, openSlot(listOf(photo), 3, 3))
        assertEquals(1, openSlot(listOf(photo), 3, 2))
        assertNull(openSlot((1..3).map { photo.copy(id = it.toLong(), slot = it) }, 3))
    }

    @Test
    fun jpegDimensionsKeepAspectRatioWithoutUpscalingOrExceeding2048() {
        assertEquals(2048 to 1536, scaledPhotoSize(4000, 3000))
        assertEquals(1536 to 2048, scaledPhotoSize(3000, 4000))
        assertEquals(800 to 600, scaledPhotoSize(800, 600))
    }
}
