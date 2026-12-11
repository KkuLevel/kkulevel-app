package com.kkulevel.kkulevel.data.repository

import com.kkulevel.kkulevel.data.model.LevelPhoto
import com.kkulevel.kkulevel.data.model.PhotoFile
import kotlinx.coroutines.flow.StateFlow

/**
 * 레벨별 내 사진 API.
 *
 * 화면끼리 같은 사진 목록을 보도록 상태를 저장소가 들고 있어요. 사진을 올리거나 옮기거나 지우면
 * 바뀐 레벨만 서버에서 다시 불러와 [photosByLevel]에 반영해요 (08-C·08-D 저장 → 05·06, 마이페이지).
 */
interface PhotoRepository {
    suspend fun clearAccountState()

    /** 레벨(1~5) → 그 레벨의 사진 (칸 순서). 아직 불러오지 않은 레벨은 키가 없어요. */
    val photosByLevel: StateFlow<Map<Int, List<LevelPhoto>>>

    /** `GET /photos?level=`. [level]이 null이면 전체. 불러온 결과를 [photosByLevel]에 반영하고 돌려줘요. */
    suspend fun refresh(level: Int? = null): List<LevelPhoto>

    /** `POST /photos` (multipart). [slot]을 비우면 그 레벨의 앞쪽 빈 칸에 들어가요. */
    suspend fun upload(
        level: Int,
        file: PhotoFile,
        slot: Int? = null,
    ): LevelPhoto

    /** `PATCH /photos/{id}`. [level]만 주면 그 레벨의 빈 칸으로 옮겨요. */
    suspend fun move(
        id: Long,
        level: Int? = null,
        slot: Int? = null,
    ): LevelPhoto

    /** `PUT /photos/{id}/file` (multipart). 같은 칸의 사진 파일을 바꿔요. */
    suspend fun replaceFile(
        id: Long,
        file: PhotoFile,
    ): LevelPhoto

    /** `DELETE /photos/{id}` */
    suspend fun delete(id: Long)
}
