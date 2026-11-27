package com.kkulevel.photo.service

import com.kkulevel.common.config.KkulevelProperties
import org.springframework.core.io.FileSystemResource
import org.springframework.core.io.Resource
import org.springframework.stereotype.Component
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/**
 * 사진 파일을 저장하는 곳이에요. `path`는 저장소 안의 상대 경로예요 (예: `42/7.jpg`).
 * 지금은 VM 볼륨([LocalPhotoStorage])만 있어요. 배포 환경에서 파일을 어떻게 내려줄지 정해지면 구현을 바꿔요.
 */
interface PhotoStorage {
    fun save(
        path: String,
        bytes: ByteArray,
    )

    /** 파일이 없으면 null이에요. */
    fun load(path: String): Resource?

    /** 파일이 없어도 실패하지 않아요. */
    fun delete(path: String)
}

/** `PHOTO_DIR` 폴더에 저장해요. */
@Component
class LocalPhotoStorage(
    properties: KkulevelProperties,
) : PhotoStorage {
    private val root: Path = Path.of(properties.photo.dir).toAbsolutePath().normalize()

    override fun save(
        path: String,
        bytes: ByteArray,
    ) {
        val target = resolve(path)
        Files.createDirectories(target.parent)
        // 임시 파일에 다 쓴 뒤 옮겨서, 교체 도중에 반쯤 쓴 파일이 내려가지 않게 해요
        val temp = Files.createTempFile(target.parent, ".upload-", ".tmp")
        try {
            Files.write(temp, bytes)
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } finally {
            Files.deleteIfExists(temp)
        }
    }

    override fun load(path: String): Resource? = resolve(path).takeIf { Files.isRegularFile(it) }?.let { FileSystemResource(it) }

    override fun delete(path: String) {
        Files.deleteIfExists(resolve(path))
    }

    private fun resolve(path: String): Path {
        val resolved = root.resolve(path).normalize()
        require(resolved.startsWith(root)) { "photo path must stay inside PHOTO_DIR" }
        return resolved
    }
}
