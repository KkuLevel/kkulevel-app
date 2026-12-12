package com.kkulevel.kkulevel

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kkulevel.kkulevel.core.designsystem.KkuTheme
import com.kkulevel.kkulevel.feature.auth.AuthSession
import com.kkulevel.kkulevel.feature.auth.AuthUser
import com.kkulevel.kkulevel.feature.auth.LoginScreen
import com.kkulevel.kkulevel.feature.auth.LoginViewModel
import com.kkulevel.kkulevel.feature.auth.PendingInviteCode
import com.kkulevel.kkulevel.feature.auth.SignupScreen
import com.kkulevel.kkulevel.feature.auth.SignupViewModel
import com.kkulevel.kkulevel.feature.auth.SocialCredential
import com.kkulevel.kkulevel.feature.auth.SocialProvider
import com.kkulevel.kkulevel.feature.settings.account.EmailChangeScreen
import com.kkulevel.kkulevel.feature.settings.account.EmailChangeUiState
import com.kkulevel.kkulevel.feature.settings.account.PasswordChangeScreen
import com.kkulevel.kkulevel.feature.settings.account.PasswordChangeUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 비밀번호 관리자가 칸을 알아보도록 01·12-A·12-B 입력 칸에 자동완성 종류가 붙는지 봐요 (#314). */
@RunWith(AndroidJUnit4::class)
class AutofillHintsTest {
    @get:Rule
    val compose = createComposeRule()

    private object NoSession : AuthSession {
        override suspend fun loginWithEmail(email: String, password: String): AuthUser = error("호출하지 않아요")

        override suspend fun signup(email: String, password: String, nickname: String): AuthUser = error("호출하지 않아요")

        override suspend fun loginWithSocial(provider: SocialProvider, credential: SocialCredential): AuthUser =
            error("호출하지 않아요")

        override suspend fun updateNickname(nickname: String): AuthUser = error("호출하지 않아요")
    }

    private object NoInvite : PendingInviteCode {
        override fun peek(): String? = null

        override fun clear() = Unit
    }

    // ContentType은 equals가 없고 힌트 목록을 꺼내는 contentHints가 internal이라 리플렉션으로 읽어요
    private val hintsOf = Class.forName("androidx.compose.ui.autofill.ContentType_androidKt")
        .getMethod("getContentHints", ContentType::class.java)

    private fun ContentType.hints(): Set<String> = (hintsOf.invoke(null, this) as Array<*>).map { it as String }.toSet()

    private fun assertHints(label: String, vararg types: ContentType) {
        val config = compose.onNodeWithContentDescription(label).fetchSemanticsNode().config
        val actual = config.getOrNull(SemanticsProperties.ContentType)?.hints()
        assertEquals(label, types.flatMap { it.hints() }.toSet(), actual)
    }

    @Test
    fun loginFields() {
        val viewModel = LoginViewModel(NoSession, NoInvite)
        compose.setContent {
            KkuTheme {
                LoginScreen(
                    viewModel,
                    SnackbarHostState(),
                    signIn = { error("호출하지 않아요") },
                    onNavigate = {},
                    onSignup = {},
                )
            }
        }

        assertHints("이메일", ContentType.EmailAddress, ContentType.Username)
        assertHints("비밀번호", ContentType.Password)
    }

    @Test
    fun signupFields() {
        val viewModel = SignupViewModel(NoSession)
        compose.setContent {
            KkuTheme { SignupScreen(viewModel, SnackbarHostState(), onBack = {}, onNavigate = {}) }
        }

        assertHints("이메일", ContentType.EmailAddress, ContentType.NewUsername)
        assertHints("비밀번호", ContentType.NewPassword)
        assertHints("비밀번호 확인", ContentType.NewPassword)
    }

    @Test
    fun emailChangeFields() {
        compose.setContent {
            KkuTheme {
                EmailChangeScreen(
                    EmailChangeUiState(isLoading = false, currentEmail = "minji@example.com"),
                    onBack = {},
                    onNewEmailChange = {},
                    onPasswordChange = {},
                    onSave = {},
                    onRetry = {},
                    onMessageShown = {},
                )
            }
        }

        assertHints("새 이메일", ContentType.EmailAddress, ContentType.NewUsername)
        assertHints("비밀번호 확인", ContentType.Password)
    }

    @Test
    fun passwordChangeFields() {
        compose.setContent {
            KkuTheme {
                PasswordChangeScreen(
                    PasswordChangeUiState(),
                    onBack = {},
                    onCurrentPasswordChange = {},
                    onNewPasswordChange = {},
                    onConfirmPasswordChange = {},
                    onSave = {},
                    onMessageShown = {},
                )
            }
        }

        assertHints("지금 비밀번호", ContentType.Password)
        assertHints("새 비밀번호", ContentType.NewPassword)
        assertHints("새 비밀번호 확인", ContentType.NewPassword)
    }
}
