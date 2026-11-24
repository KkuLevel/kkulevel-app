package com.kkulevel.photo

import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

/** 테스트용 이미지 바이트를 만들어요. */
object TestImages {
    fun jpeg(
        width: Int,
        height: Int,
    ): ByteArray = encode(image(width, height), "jpeg")

    fun png(
        width: Int,
        height: Int,
    ): ByteArray = encode(image(width, height), "png")

    /** EXIF 방향 값(1~8)이 들어 있는 JPEG를 만들어요. 휴대폰으로 세로로 찍은 사진은 보통 6이에요. */
    fun jpegWithOrientation(
        width: Int,
        height: Int,
        orientation: Int,
    ): ByteArray {
        val jpeg = jpeg(width, height)
        val payload =
            hex(
                // "Exif\0\0"
                "45 78 69 66 00 00",
                // TIFF 헤더 (big endian, IFD0 위치 8)
                "4D 4D 00 2A 00 00 00 08",
                // IFD0: 항목 1개, Orientation(0x0112) SHORT 1개, 값은 아래에서 채워요
                "00 01 01 12 00 03 00 00 00 01 00 00 00 00",
                // 다음 IFD 없음
                "00 00 00 00",
            )
        payload[ORIENTATION_VALUE_OFFSET] = orientation.toByte()
        val length = payload.size + 2
        val app1 = byteArrayOf(0xFF.toByte(), 0xE1.toByte(), (length shr 8).toByte(), length.toByte()) + payload
        // SOI(2바이트) 바로 뒤에 APP1을 넣어요
        return jpeg.copyOfRange(0, 2) + app1 + jpeg.copyOfRange(2, jpeg.size)
    }

    /** payload에서 Orientation 값(SHORT의 아래 바이트)의 위치 */
    private const val ORIENTATION_VALUE_OFFSET = 6 + 8 + 2 + 9

    private fun hex(vararg parts: String): ByteArray =
        parts
            .joinToString(" ")
            .split(" ")
            .map { it.toInt(16).toByte() }
            .toByteArray()

    private fun image(
        width: Int,
        height: Int,
    ): BufferedImage {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        g.color = Color.ORANGE
        g.fillRect(0, 0, width, height)
        g.dispose()
        return image
    }

    private fun encode(
        image: BufferedImage,
        format: String,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        ImageIO.write(image, format, out)
        return out.toByteArray()
    }
}
