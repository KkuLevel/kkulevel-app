package com.kkulevel.kkulevel.feature.auth.social

import java.security.SecureRandom
import java.util.Base64

/** 키가 없는 빌드는 비어 있거나 `disabled`(#184의 카카오 자리값)예요. */
fun isConfiguredKey(key: String): Boolean = key.isNotBlank() && key != "disabled"

/** 로그인마다 새로 만드는 32바이트 난수 (base64url, 패딩 없음). SDK와 서버에 같은 값을 보내요. */
fun newNonce(random: SecureRandom = SecureRandom()): String =
    Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(random::nextBytes))
