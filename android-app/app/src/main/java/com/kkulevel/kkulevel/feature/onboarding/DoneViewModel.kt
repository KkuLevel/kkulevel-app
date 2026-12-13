package com.kkulevel.kkulevel.feature.onboarding

import androidx.lifecycle.ViewModel
import com.kkulevel.kkulevel.feature.auth.PendingInviteCode

class DoneViewModel(
    store: OnboardingStore,
    private val invite: PendingInviteCode,
) : ViewModel() {
    val ratedOutfits = store.ratedOutfits

    /** 서버가 요약을 주지 않았으면 `null`이고 카드를 숨겨요. */
    val summary: ScaleSummary? = store.meanOffset?.let(::ScaleSummary)

    /** 있으면 첫 버튼이 [초대받은 약속 보기]예요. */
    val inviteCode: String? = invite.peek()

    /** 04-B로 넘길 코드를 꺼내고 보관한 것은 지워요. */
    fun takeInviteCode(): String? = inviteCode.also { invite.clear() }
}
