// 임시: #189가 병합되면 지운다
package com.kkulevel.kkulevel.stub

import android.os.Bundle
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import dagger.hilt.android.AndroidEntryPoint

/** `adb shell am start -n com.kkulevel.kkulevel/.stub.StubSettingsActivity`로 열어요 */
@AndroidEntryPoint
class StubSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 흰 배경에 어두운 상태바 아이콘
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(Color.WHITE, Color.WHITE))
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize(), color = androidx.compose.ui.graphics.Color.White) { StubSettingsNavGraph() }
            }
        }
    }
}
