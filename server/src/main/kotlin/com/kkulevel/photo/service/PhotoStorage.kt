package com.kkulevel.photo.service

import com.kkulevel.common.config.KkulevelProperties
import org.springframework.core.io.FileSystemResource
import org.springframework.core.io.Resource
import org.springframework.stereotype.Component
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.BasicFileAttributes
import java.time.Instant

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

    /** 사용자 폴더(`{user_id}/`)가 있는 사용자 id예요. 이름이 사용자 id 형식인 폴더만 세고, 심볼릭 링크는 빼요. */
    fun listUserIds(): List<Long>

    /** 사용자 폴더 안의 파일이에요. 심볼릭 링크는 따라가지 않고 링크 자체를 파일 하나로 봐요. 도는 동안 지워진 파일은 빠져요. */
    fun listFiles(userId: Long): List<StoredPhotoFile>

    /** 사용자 폴더를 통째로 지우고 지운 파일 수를 돌려줘요. 폴더가 없으면 0이에요. */
    fun deleteUserDir(userId: Long): Int
}

/** 저장된 파일이에요. [path]는 [PhotoStorage]의 상대 경로 형식이에요 (예: `42/7.jpg`). */
data class StoredPhotoFile(
    val path: String,
    val modifiedAt: Instant,
)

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

    override fun listUserIds(): List<Long> {
        if (!Files.isDirectory(root)) return emptyList()
        return Files.list(root).use { entries ->
            entries
                .toList()
                .filter { Files.isDirectory(it, LinkOption.NOFOLLOW_LINKS) }
                .mapNotNull { userIdOf(it.fileName.toString()) }
        }
    }

    override fun listFiles(userId: Long): List<StoredPhotoFile> {
        val dir = userDir(userId) ?: return emptyList()
        val files = mutableListOf<StoredPhotoFile>()
        walk(dir) { file, attrs ->
            files += StoredPhotoFile(root.relativize(file).joinToString("/"), attrs.lastModifiedTime().toInstant())
        }
        return files
    }

    override fun deleteUserDir(userId: Long): Int {
        val dir = userDir(userId) ?: return 0
        var deleted = 0
        walk(dir, afterDir = { Files.deleteIfExists(it) }) { file, _ ->
            if (Files.deleteIfExists(file)) deleted++
        }
        return deleted
    }

    /**
     * [dir] 아래 파일마다 [onFile]을 불러요. FOLLOW_LINKS 없이 돌아서 심볼릭 링크는 링크 자체를 파일로 넘기고 가리키는 곳은 보지 않아요.
     * 도는 동안 다른 요청(사진 삭제, 탈퇴)이 지운 파일·폴더는 [NoSuchFileException]을 조용히 건너뛰어요.
     */
    private fun walk(
        dir: Path,
        afterDir: (Path) -> Unit = {},
        onFile: (Path, BasicFileAttributes) -> Unit,
    ) {
        Files.walkFileTree(
            dir,
            object : SimpleFileVisitor<Path>() {
                override fun visitFile(
                    file: Path,
                    attrs: BasicFileAttributes,
                ): FileVisitResult {
                    onFile(file, attrs)
                    return FileVisitResult.CONTINUE
                }

                override fun visitFileFailed(
                    file: Path,
                    exc: IOException,
                ): FileVisitResult {
                    if (exc is NoSuchFileException) return FileVisitResult.CONTINUE
                    throw exc
                }

                override fun postVisitDirectory(
                    dir: Path,
                    exc: IOException?,
                ): FileVisitResult {
                    if (exc != null && exc !is NoSuchFileException) throw exc
                    afterDir(dir)
                    return FileVisitResult.CONTINUE
                }
            },
        )
    }

    /** 심볼릭 링크가 아닌 실제 사용자 폴더예요. 없으면 null이에요. */
    private fun userDir(userId: Long): Path? = resolve(userId.toString()).takeIf { Files.isDirectory(it, LinkOption.NOFOLLOW_LINKS) }

    private fun resolve(path: String): Path {
        val resolved = root.resolve(path).normalize()
        require(resolved.startsWith(root)) { "photo path must stay inside PHOTO_DIR" }
        return resolved
    }

    private companion object {
        // 폴더 이름이 사용자 id를 그대로 쓴 것만 사용자 폴더로 봐요. `007`, `-1` 같은 이름은 건드리지 않아요
        fun userIdOf(name: String): Long? = name.toLongOrNull()?.takeIf { it > 0 && it.toString() == name }
    }
}
