package com.kkulevel.kkulevel.core.session

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

interface TokenPersistence {
    suspend fun read(): String?
    suspend fun save(token: String)
    suspend fun clear()
}

class Session internal constructor(val user: SessionUser, internal val token: String, internal val identity: String = java.util.UUID.randomUUID().toString())

class SessionStore(
    private val persistence: TokenPersistence,
    private val clearAccountData: suspend () -> Unit = {},
) {
    private val mutex = Mutex()
    private val active = MutableStateFlow<Session?>(null)
    val state = active.asStateFlow()
    private val invite = MutableStateFlow<String?>(null)
    val pendingInvite = invite.asStateFlow()

    internal fun snapshot(): Session? = active.value

    fun keepInvite(code: String?) {
        invite.value = code?.trim()?.takeIf { it.isNotEmpty() }
    }

    internal suspend fun restore(fetchUser: suspend (String) -> SessionUser?): SessionUser? = mutex.withLock {
        active.value?.let { return@withLock it.user }
        val token = persistence.read()?.takeIf(String::isNotBlank) ?: return@withLock null
        val user = fetchUser(token)
        if (user == null) {
            persistence.clear()
        } else {
            active.value = Session(user, token)
        }
        user
    }

    suspend fun install(result: SignInResult) = mutex.withLock {
        require(result.accessToken.isNotBlank())
        val previous = active.value
        persistence.save(result.accessToken)
        active.value = Session(result.user, result.accessToken)
        // 새 계정으로 바꾼 다음에 비워요. 비운 뒤 시작하는 조회가 이전 계정 토큰으로 나가지 않게 하려는 거예요
        if (previous != null && previous.user.id != result.user.id) {
            invite.value = null
            clearAccountData()
        }
    }

    suspend fun updateNickname(nickname: String) = mutex.withLock {
        val previous = active.value ?: return@withLock
        active.value = Session(previous.user.copy(nickname = nickname, isNew = false), previous.token, previous.identity)
    }

    internal suspend fun updateUser(expected: Session, user: SessionUser) = mutex.withLock {
        if (active.value?.identity == expected.identity) {
            active.value = Session(user, expected.token, expected.identity)
        }
    }

    internal suspend fun expire(session: Session) = mutex.withLock {
        if (active.value?.identity === session.identity) clear()
    }

    internal suspend fun whileActive(expected: Session, action: suspend () -> Unit) = mutex.withLock {
        if (active.value?.identity === expected.identity) action()
    }

    internal suspend fun end(serverLogout: suspend (Session) -> Unit) {
        val ending = active.value ?: return
        mutex.withLock {
            if (active.value?.identity !== ending.identity) return@withLock
            try {
                serverLogout(ending)
            } finally {
                withContext(NonCancellable) { clear() }
            }
        }
    }

    private suspend fun clear() {
        try {
            persistence.clear()
        } finally {
            invite.value = null
            active.value = null
            clearAccountData()
        }
    }
}
