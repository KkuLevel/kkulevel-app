package com.kkulevel.kkulevel.data.repository

import com.kkulevel.kkulevel.data.model.LevelPhoto
import com.kkulevel.kkulevel.data.model.PhotoFile
import com.kkulevel.kkulevel.data.model.PhotoLimits
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 사진 상태를 들고 있고, 바뀐 레벨만 다시 불러오는 규칙을 한 곳에 둔 기본 클래스예요.
 * 가짜와 서버 구현이 이 클래스를 상속해서 서버를 부르는 부분만 채워요.
 *
 * 불러오기와 변경(+다시 불러오기)은 하나씩 차례로 해요. 겹치면 먼저 시작한 요청의 오래된 응답이
 * 나중에 상태를 덮어쓸 수 있어서예요.
 */
abstract class SharedStatePhotoRepository : PhotoRepository {
    private val state = MutableStateFlow<Map<Int, List<LevelPhoto>>>(emptyMap())
    override val photosByLevel: StateFlow<Map<Int, List<LevelPhoto>>> = state.asStateFlow()
    private val mutex = Mutex()

    override suspend fun clearAccountState() {
        mutex.withLock {
            resetAccountData()
            state.value = emptyMap()
        }
    }

    protected open fun resetAccountData() = Unit

    protected abstract suspend fun fetchPhotos(level: Int?): List<LevelPhoto>

    protected abstract suspend fun uploadPhoto(
        level: Int,
        file: PhotoFile,
        slot: Int?,
    ): LevelPhoto

    protected abstract suspend fun movePhoto(
        id: Long,
        level: Int?,
        slot: Int?,
    ): LevelPhoto

    protected abstract suspend fun replacePhotoFile(
        id: Long,
        file: PhotoFile,
    ): LevelPhoto

    protected abstract suspend fun deletePhoto(id: Long)

    override suspend fun refresh(level: Int?): List<LevelPhoto> = mutex.withLock { load(level) }

    override suspend fun upload(
        level: Int,
        file: PhotoFile,
        slot: Int?,
    ): LevelPhoto =
        mutex.withLock {
            val photo = uploadPhoto(level, file, slot)
            applyResult(photo)
            reloadQuietly(photo.level)
            photo
        }

    override suspend fun move(
        id: Long,
        level: Int?,
        slot: Int?,
    ): LevelPhoto =
        mutex.withLock {
            val from = knownLevelOf(id)
            val moved = movePhoto(id, level, slot)
            applyResult(moved)
            // 레벨을 옮겼으면 떠난 레벨과 도착한 레벨을 모두 다시 불러요. 떠난 레벨을 모르면 전체를 불러요
            if (from == null) reloadQuietly(null) else reloadQuietly(from, moved.level)
            moved
        }

    override suspend fun replaceFile(
        id: Long,
        file: PhotoFile,
    ): LevelPhoto =
        mutex.withLock {
            val photo = replacePhotoFile(id, file)
            applyResult(photo)
            reloadQuietly(photo.level)
            photo
        }

    override suspend fun delete(id: Long) {
        mutex.withLock {
            val from = knownLevelOf(id)
            deletePhoto(id)
            state.update { current -> current.mapValues { (_, list) -> list.filterNot { it.id == id } } }
            if (from == null) reloadQuietly(null) else reloadQuietly(from)
        }
    }

    /** 잠금 안에서만 불러요 */
    private suspend fun load(level: Int?): List<LevelPhoto> {
        require(level == null || level in PhotoLimits.levels) { "level must be in ${PhotoLimits.levels}" }
        val photos = fetchPhotos(level).sortedWith(compareBy({ it.level }, { it.slot }))
        state.update { current ->
            if (level == null) {
                // 전체를 받았으니 사진이 없는 레벨도 빈 목록으로 채워요
                PhotoLimits.levels.associateWith { lv -> photos.filter { it.level == lv } }
            } else {
                current + (level to photos.filter { it.level == level })
            }
        }
        return photos
    }

    /** 서버가 돌려준 사진을 바로 상태에 넣어요. 불러온 적 없는 레벨은 일부만 보이지 않게 건드리지 않아요. */
    private fun applyResult(photo: LevelPhoto) {
        state.update { current ->
            val without = current.mapValues { (_, list) -> list.filterNot { it.id == photo.id } }
            if (photo.level in without) {
                without + (photo.level to (without.getValue(photo.level) + photo).sortedBy { it.slot })
            } else {
                without
            }
        }
    }

    private fun knownLevelOf(id: Long): Int? =
        state.value.values
            .flatten()
            .firstOrNull { it.id == id }
            ?.level

    // 변경은 이미 서버에 반영됐어요. 화면을 떠나 취소돼도 다시 불러오기는 끝까지 하고,
    // 실패해도 변경 자체를 실패로 알리지 않아요. 상태에는 위에서 넣은 결과가 남아 있어요.
    private suspend fun reloadQuietly(vararg levels: Int?) {
        withContext(NonCancellable) {
            for (level in levels.distinct()) {
                try {
                    load(level)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
            }
        }
    }
}
