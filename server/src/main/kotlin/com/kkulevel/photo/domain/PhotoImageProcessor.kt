package com.kkulevel.photo.domain

import com.kkulevel.common.error.ApiException
import com.kkulevel.common.error.ErrorCode
import java.awt.Color
import java.awt.RenderingHints
import java.awt.geom.AffineTransform
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam

/** 업로드한 사진을 원본(긴 변 [IMAGE_MAX_SIDE])과 썸네일(긴 변 [THUMB_MAX_SIDE]) JPEG로 바꿔요. */
data class ProcessedPhoto(
    val image: ByteArray,
    val thumb: ByteArray,
)

/**
 * Spring 없이 도는 이미지 변환 로직이에요.
 *
 * - 입력은 JPEG, PNG만 받아요. JVM ImageIO는 WebP, HEIC를 읽지 못해요. 앱은 JPEG로 올려요.
 * - 휴대폰 사진의 EXIF 방향(Orientation)을 픽셀에 반영해요. 출력 JPEG에는 EXIF를 남기지 않아요 (위치 정보 제거).
 * - 작은 사진은 키우지 않아요.
 */
object PhotoImageProcessor {
    const val IMAGE_MAX_SIDE = 1280
    const val THUMB_MAX_SIDE = 320
    private const val JPEG_QUALITY = 0.85f

    /** 이보다 픽셀이 많은 사진은 디코딩하지 않아요 (메모리 보호). 48MP 카메라 사진까지 받아요. */
    private const val MAX_PIXELS = 50_000_000L
    private val SUPPORTED_FORMATS = setOf("jpeg", "png")

    fun process(bytes: ByteArray): ProcessedPhoto {
        val decoded = decode(bytes)
        val oriented = applyOrientation(decoded, ExifOrientation.read(bytes))
        val image = scaleToFit(oriented, IMAGE_MAX_SIDE)
        val thumb = scaleToFit(image, THUMB_MAX_SIDE)
        return ProcessedPhoto(image = encodeJpeg(image), thumb = encodeJpeg(thumb))
    }

    private fun decode(bytes: ByteArray): BufferedImage {
        try {
            ImageIO.createImageInputStream(ByteArrayInputStream(bytes)).use { input ->
                val reader = ImageIO.getImageReaders(input).asSequence().firstOrNull() ?: throw invalid("not an image")
                try {
                    if (reader.formatName.lowercase() !in SUPPORTED_FORMATS) {
                        throw invalid("only jpeg and png are supported")
                    }
                    reader.input = input
                    val pixels = reader.getWidth(0).toLong() * reader.getHeight(0)
                    if (pixels > MAX_PIXELS) throw invalid("image is too large")
                    return toRgb(reader.read(0))
                } finally {
                    reader.dispose()
                }
            }
        } catch (e: IOException) {
            throw invalid("cannot read image")
        }
    }

    /** 투명 배경(PNG)은 흰색으로 채워요. JPEG에는 알파 채널이 없어요. */
    private fun toRgb(source: BufferedImage): BufferedImage {
        if (source.type == BufferedImage.TYPE_INT_RGB) return source
        val rgb = BufferedImage(source.width, source.height, BufferedImage.TYPE_INT_RGB)
        val g = rgb.createGraphics()
        try {
            g.color = Color.WHITE
            g.fillRect(0, 0, source.width, source.height)
            g.drawImage(source, 0, 0, null)
        } finally {
            g.dispose()
        }
        return rgb
    }

    internal fun applyOrientation(
        source: BufferedImage,
        orientation: Int,
    ): BufferedImage {
        val w = source.width.toDouble()
        val h = source.height.toDouble()
        // AffineTransform(m00, m10, m01, m11, m02, m12): x' = m00·x + m01·y + m02, y' = m10·x + m11·y + m12
        val transform =
            when (orientation) {
                2 -> AffineTransform(-1.0, 0.0, 0.0, 1.0, w, 0.0)

                // 좌우 반전
                3 -> AffineTransform(-1.0, 0.0, 0.0, -1.0, w, h)

                // 180도
                4 -> AffineTransform(1.0, 0.0, 0.0, -1.0, 0.0, h)

                // 상하 반전
                5 -> AffineTransform(0.0, 1.0, 1.0, 0.0, 0.0, 0.0)

                // 대각선 반전
                6 -> AffineTransform(0.0, 1.0, -1.0, 0.0, h, 0.0)

                // 시계 방향 90도
                7 -> AffineTransform(0.0, -1.0, -1.0, 0.0, h, w)

                // 반대 대각선 반전
                8 -> AffineTransform(0.0, -1.0, 1.0, 0.0, 0.0, w)

                // 반시계 방향 90도
                else -> return source
            }
        val swapsSides = orientation >= 5
        val result =
            BufferedImage(
                if (swapsSides) source.height else source.width,
                if (swapsSides) source.width else source.height,
                BufferedImage.TYPE_INT_RGB,
            )
        val g = result.createGraphics()
        try {
            g.drawImage(source, transform, null)
        } finally {
            g.dispose()
        }
        return result
    }

    /** 긴 변이 [maxSide] 이하가 되게 줄여요. 한 번에 크게 줄이면 화질이 떨어져서 절반씩 나눠 줄여요. */
    internal fun scaleToFit(
        source: BufferedImage,
        maxSide: Int,
    ): BufferedImage {
        val longSide = maxOf(source.width, source.height)
        if (longSide <= maxSide) return source

        val ratio = maxSide.toDouble() / longSide
        val targetW = maxOf(1, Math.round(source.width * ratio).toInt())
        val targetH = maxOf(1, Math.round(source.height * ratio).toInt())

        var current = source
        while (current.width / 2 >= targetW && current.height / 2 >= targetH) {
            current = resize(current, current.width / 2, current.height / 2)
        }
        return if (current.width == targetW && current.height == targetH) current else resize(current, targetW, targetH)
    }

    private fun resize(
        source: BufferedImage,
        width: Int,
        height: Int,
    ): BufferedImage {
        val result = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        val g = result.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            g.drawImage(source, 0, 0, width, height, null)
        } finally {
            g.dispose()
        }
        return result
    }

    private fun encodeJpeg(image: BufferedImage): ByteArray {
        val writer = ImageIO.getImageWritersByFormatName("jpeg").next()
        val out = ByteArrayOutputStream()
        try {
            ImageIO.createImageOutputStream(out).use { output ->
                writer.output = output
                val param =
                    writer.defaultWriteParam.apply {
                        compressionMode = ImageWriteParam.MODE_EXPLICIT
                        compressionQuality = JPEG_QUALITY
                    }
                writer.write(null, IIOImage(image, null, null), param)
            }
        } finally {
            writer.dispose()
        }
        return out.toByteArray()
    }

    private fun invalid(reason: String) = ApiException(ErrorCode.PHOTO_INVALID_FILE, reason)
}

/** JPEG의 EXIF에서 방향 값(1~8)만 읽어요. 없거나 읽을 수 없으면 1(그대로)이에요. */
internal object ExifOrientation {
    private const val ORIENTATION_TAG = 0x0112
    private const val DEFAULT = 1

    fun read(bytes: ByteArray): Int =
        try {
            findInJpeg(bytes) ?: DEFAULT
        } catch (e: IndexOutOfBoundsException) {
            DEFAULT
        }

    private fun findInJpeg(b: ByteArray): Int? {
        if (b.size < 4 || u8(b, 0) != 0xFF || u8(b, 1) != 0xD8) return null
        var pos = 2
        while (pos + 4 <= b.size) {
            if (u8(b, pos) != 0xFF) return null
            val marker = u8(b, pos + 1)
            // SOS(이미지 데이터 시작)나 EOI를 만나면 더 볼 메타데이터가 없어요
            if (marker == 0xDA || marker == 0xD9) return null
            val length = u16(b, pos + 2, bigEndian = true)
            if (marker == 0xE1 && isExifHeader(b, pos + 4)) {
                return findInTiff(b, pos + 10)
            }
            pos += 2 + length
        }
        return null
    }

    private fun isExifHeader(
        b: ByteArray,
        at: Int,
    ): Boolean = String(b, at, 4, Charsets.US_ASCII) == "Exif" && b[at + 4].toInt() == 0 && b[at + 5].toInt() == 0

    private fun findInTiff(
        b: ByteArray,
        tiff: Int,
    ): Int? {
        val bigEndian =
            when (String(b, tiff, 2, Charsets.US_ASCII)) {
                "MM" -> true
                "II" -> false
                else -> return null
            }
        val ifd0 = tiff + u32(b, tiff + 4, bigEndian)
        val entries = u16(b, ifd0, bigEndian)
        for (i in 0 until entries) {
            val entry = ifd0 + 2 + i * 12
            if (u16(b, entry, bigEndian) == ORIENTATION_TAG) {
                val value = u16(b, entry + 8, bigEndian)
                return value.takeIf { it in 1..8 }
            }
        }
        return null
    }

    private fun u8(
        b: ByteArray,
        at: Int,
    ): Int = b[at].toInt() and 0xFF

    private fun u16(
        b: ByteArray,
        at: Int,
        bigEndian: Boolean,
    ): Int = if (bigEndian) (u8(b, at) shl 8) or u8(b, at + 1) else (u8(b, at + 1) shl 8) or u8(b, at)

    private fun u32(
        b: ByteArray,
        at: Int,
        bigEndian: Boolean,
    ): Int =
        if (bigEndian) {
            (u16(b, at, true) shl 16) or u16(b, at + 2, true)
        } else {
            (u16(b, at + 2, false) shl 16) or u16(b, at, false)
        }
}
