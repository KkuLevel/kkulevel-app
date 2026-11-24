package com.kkulevel.photo.domain

import com.kkulevel.common.error.ApiException
import com.kkulevel.common.error.ErrorCode
import com.kkulevel.photo.TestImages
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO

class PhotoImageProcessorTest {
    @Test
    fun `큰 사진은 원본 긴 변 1280px, 썸네일 긴 변 320px JPEG로 줄인다`() {
        val result = PhotoImageProcessor.process(TestImages.jpeg(4000, 3000))

        assertThat(size(result.image)).isEqualTo(1280 to 960)
        assertThat(size(result.thumb)).isEqualTo(320 to 240)
        assertThat(isJpeg(result.image)).isTrue()
        assertThat(isJpeg(result.thumb)).isTrue()
    }

    @Test
    fun `작은 사진은 키우지 않는다`() {
        val result = PhotoImageProcessor.process(TestImages.jpeg(200, 100))

        assertThat(size(result.image)).isEqualTo(200 to 100)
        assertThat(size(result.thumb)).isEqualTo(200 to 100)
    }

    @Test
    fun `PNG도 받아서 JPEG로 바꾼다`() {
        val result = PhotoImageProcessor.process(TestImages.png(640, 640))

        assertThat(isJpeg(result.image)).isTrue()
        assertThat(size(result.thumb)).isEqualTo(320 to 320)
    }

    @Test
    fun `EXIF 방향이 6이면 시계 방향으로 90도 돌려서 저장한다`() {
        val result = PhotoImageProcessor.process(TestImages.jpegWithOrientation(1600, 1200, orientation = 6))

        assertThat(size(result.image)).isEqualTo(960 to 1280)
    }

    @Test
    fun `EXIF 방향 값을 읽는다`() {
        assertThat(ExifOrientation.read(TestImages.jpegWithOrientation(10, 10, orientation = 8))).isEqualTo(8)
        assertThat(ExifOrientation.read(TestImages.jpeg(10, 10))).isEqualTo(1)
        assertThat(ExifOrientation.read(byteArrayOf(1, 2, 3))).isEqualTo(1)
    }

    @Test
    fun `방향 변환은 픽셀 위치를 맞게 옮긴다`() {
        // 2x1 이미지: 왼쪽 빨강, 오른쪽 파랑
        val source = BufferedImage(2, 1, BufferedImage.TYPE_INT_RGB)
        source.setRGB(0, 0, RED)
        source.setRGB(1, 0, BLUE)

        val rotated = PhotoImageProcessor.applyOrientation(source, 6)

        // 시계 방향 90도: 1x2가 되고 빨강이 위, 파랑이 아래
        assertThat(rotated.width to rotated.height).isEqualTo(1 to 2)
        assertThat(rotated.getRGB(0, 0) and 0xFFFFFF).isEqualTo(RED)
        assertThat(rotated.getRGB(0, 1) and 0xFFFFFF).isEqualTo(BLUE)

        val counterRotated = PhotoImageProcessor.applyOrientation(source, 8)
        assertThat(counterRotated.getRGB(0, 0) and 0xFFFFFF).isEqualTo(BLUE)
        assertThat(counterRotated.getRGB(0, 1) and 0xFFFFFF).isEqualTo(RED)
    }

    @Test
    fun `이미지가 아니면 PHOTO_INVALID_FILE로 실패한다`() {
        assertThatThrownBy { PhotoImageProcessor.process("not an image".toByteArray()) }
            .isInstanceOf(ApiException::class.java)
            .extracting { (it as ApiException).errorCode }
            .isEqualTo(ErrorCode.PHOTO_INVALID_FILE)
    }

    private fun size(bytes: ByteArray): Pair<Int, Int> {
        val image = ImageIO.read(ByteArrayInputStream(bytes))
        return image.width to image.height
    }

    private fun isJpeg(bytes: ByteArray) = bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()

    companion object {
        private const val RED = 0xFF0000
        private const val BLUE = 0x0000FF
    }
}
