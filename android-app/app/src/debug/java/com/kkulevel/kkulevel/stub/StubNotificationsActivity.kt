// 임시: #189(내비게이션)가 병합되면 지운다
package com.kkulevel.kkulevel.stub

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color as ComposeColor
import dagger.hilt.android.AndroidEntryPoint

/** `adb shell am start -n com.kkulevel.kkulevel/.stub.StubNotificationsActivity` 로 11 알림 화면을 열어요 */
@AndroidEntryPoint
class StubNotificationsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // 흰 상태바에 어두운 아이콘 (와이어프레임). 화면은 상태바 아래에서 시작해요
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(Color.WHITE, Color.WHITE))
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(color = ComposeColor.White) {
                    StubNotificationsNavGraph()
                }
            }
        }
    }
}
