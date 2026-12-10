// 임시: #189(내비게이션)가 병합되면 지운다
package com.kkulevel.kkulevel.stub

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import dagger.hilt.android.AndroidEntryPoint

/** `adb shell am start -n com.kkulevel.kkulevel/.stub.StubNotificationsActivity` 로 11 알림 화면을 열어요 */
@AndroidEntryPoint
class StubNotificationsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                StubNotificationsNavGraph()
            }
        }
    }
}
