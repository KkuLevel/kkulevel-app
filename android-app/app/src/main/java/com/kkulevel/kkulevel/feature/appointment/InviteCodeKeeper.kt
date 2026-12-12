package com.kkulevel.kkulevel.feature.appointment

import com.kkulevel.kkulevel.core.di.KkuApplicationScope
import com.kkulevel.kkulevel.core.session.SessionStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 04-B가 초대 코드를 보관하는 곳이에요.
 * 로그인(01-A)은 보관한 코드로 04-B를 다시 열고, 02-9는 [초대받은 약속 보기]로 이어 줘요 (`PendingInviteCode`).
 */
interface InviteCodeKeeper {
    fun keep(code: String)

    /**
     * 세션이 끝난 뒤에 보관해요. 401이면 네트워크가 세션을 끝내면서 보관한 코드까지 지우고,
     * 앱이 01-A로 가면서 04-B도 사라져서 앱 범위에서 기다려요.
     */
    fun keepAfterSignOut(code: String)
}

/** 세션이 끝나기를 이만큼까지 기다려요. 끝나지 않으면 보관하지 않아요. */
private const val SIGN_OUT_WAIT_MILLIS = 5_000L

@Module
@InstallIn(SingletonComponent::class)
object AppointmentModule {
    @Provides
    @Singleton
    fun inviteCodeKeeper(sessions: SessionStore, @KkuApplicationScope scope: CoroutineScope): InviteCodeKeeper =
        SessionInviteCodeKeeper(sessions, scope)
}

internal class SessionInviteCodeKeeper(
    private val sessions: SessionStore,
    private val scope: CoroutineScope,
) : InviteCodeKeeper {
    override fun keep(code: String) = sessions.keepInvite(code)

    override fun keepAfterSignOut(code: String) {
        scope.launch {
            val signedOut = withTimeoutOrNull(SIGN_OUT_WAIT_MILLIS) {
                sessions.state.first { it == null }
                true
            }
            if (signedOut == true) sessions.keepInvite(code)
        }
    }
}
