package com.kkulevel.common.auth

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextImpl
import org.springframework.security.web.context.HttpSessionSecurityContextRepository
import org.springframework.session.FindByIndexNameSessionRepository
import org.springframework.session.Session
import org.springframework.stereotype.Component

/**
 * 로그인 세션을 만들고 지워요. 세션 ID가 앱의 `access_token`이에요.
 *
 * - 로그인할 때마다 [issue]로 새 세션을 만들어요. 예전 세션 ID를 이어 쓰지 않아서 세션 고정 공격이 통하지 않아요.
 * - 로그아웃은 [revoke], 탈퇴는 [revokeAll], 비밀번호 변경은 [revokeOthers]로 그 자리에서 무효화해요.
 * - auth 기능(로그인·로그아웃·탈퇴·비밀번호 변경)과 테스트(`TestTokens`)가 써요.
 */
@Component
class SessionTokenService(
    sessionRepository: FindByIndexNameSessionRepository<out Session>,
) {
    // 저장소의 세션 타입(JdbcSession)이 공개되지 않아서 Session으로 다뤄요. createSession()이 만든 세션만 save()에 넘겨요.
    @Suppress("UNCHECKED_CAST")
    private val sessions = sessionRepository as FindByIndexNameSessionRepository<Session>

    /** [userId]로 로그인한 새 세션을 만들고 세션 ID를 돌려줘요. */
    fun issue(userId: Long): String {
        val authentication = UsernamePasswordAuthenticationToken.authenticated(userId, null, emptyList())
        val session = sessions.createSession()
        // Spring Security가 요청마다 이 값을 읽어 인증해요 (HttpSessionSecurityContextRepository)
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, SecurityContextImpl(authentication))
        // 사용자별 세션 조회(revokeAll)에 써요
        session.setAttribute(FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME, userId.toString())
        sessions.save(session)
        return session.id
    }

    /** 세션 하나를 지워요 (로그아웃). 없는 ID면 아무 일도 하지 않아요. */
    fun revoke(sessionId: String) {
        sessions.deleteById(sessionId)
    }

    /** [userId]의 모든 세션을 지워요 (탈퇴, 모든 기기 로그아웃). */
    fun revokeAll(userId: Long) {
        sessions.findByPrincipalName(userId.toString()).keys.forEach(sessions::deleteById)
    }

    /** [userId]의 세션 중 [keepSessionId]만 남기고 지워요 (비밀번호 변경, 다른 기기 로그아웃). */
    fun revokeOthers(
        userId: Long,
        keepSessionId: String,
    ) {
        sessions
            .findByPrincipalName(userId.toString())
            .keys
            .filter { it != keepSessionId }
            .forEach(sessions::deleteById)
    }
}
