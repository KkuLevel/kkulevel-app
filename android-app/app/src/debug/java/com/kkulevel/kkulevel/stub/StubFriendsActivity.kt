// 임시: #189가 병합되면 지운다
package com.kkulevel.kkulevel.stub

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import dagger.hilt.android.AndroidEntryPoint

/** `adb shell am start -n com.kkulevel.kkulevel/.stub.StubFriendsActivity`로 열어요 */
@AndroidEntryPoint
class StubFriendsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 흰 배경에 어두운 상태바 아이콘
        enableEdgeToEdge(SystemBarStyle.light(android.graphics.Color.WHITE, android.graphics.Color.WHITE))
        setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize().background(Color.White)) { StubFriendsNavGraph() }
            }
        }
    }
}
