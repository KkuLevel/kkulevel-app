// 임시: #189가 병합되면 지운다
package com.kkulevel.kkulevel.stub

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.kkulevel.kkulevel.feature.settings.SettingsRoute

private const val MY = "stub_my"
private const val SETTINGS = "stub_settings"
private const val EMAIL = "stub_change_email"
private const val PASSWORD = "stub_change_password"
private const val TERMS = "stub_terms"
private const val PRIVACY = "stub_privacy"

/** 마이 탭과 설정 아래 화면이 없어서 자리 화면으로 이어 줘요 */
@Composable
fun StubSettingsNavGraph() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = MY) {
        composable(MY) {
            StubSettingsPlaceholder("마이 (임시)") {
                Button(onClick = { nav.navigate(SETTINGS) }) { Text("설정") }
            }
        }
        composable(SETTINGS) {
            SettingsRoute(
                onBack = { nav.popBackStack() },
                onChangeEmail = { nav.navigate(EMAIL) },
                onChangePassword = { nav.navigate(PASSWORD) },
                onOpenTerms = { nav.navigate(TERMS) },
                onOpenPrivacy = { nav.navigate(PRIVACY) },
            )
        }
        listOf(EMAIL to "이메일 변경", PASSWORD to "비밀번호 변경", TERMS to "서비스 이용약관", PRIVACY to "개인정보 처리방침").forEach { (route, title) ->
            composable(route) {
                StubSettingsPlaceholder("$title (임시)") {
                    Button(onClick = { nav.popBackStack() }) { Text("뒤로") }
                }
            }
        }
    }
}

@Composable
private fun StubSettingsPlaceholder(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title)
        content()
    }
}
