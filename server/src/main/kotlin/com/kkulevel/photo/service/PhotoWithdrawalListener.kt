package com.kkulevel.photo.service

import com.kkulevel.common.event.UserWithdrawnEvent
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component

/** 탈퇴한 사람의 레벨 사진 행을 탈퇴 트랜잭션 안에서 지우고, 파일은 커밋한 뒤에 지워요 (internal-api §9). */
@Component
class PhotoWithdrawalListener(
    private val photoService: PhotoService,
) {
    @EventListener
    fun onUserWithdrawn(event: UserWithdrawnEvent) = photoService.deleteAllOf(event.userId)
}
