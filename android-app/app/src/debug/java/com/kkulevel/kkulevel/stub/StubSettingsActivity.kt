// 임시: #189가 병합되면 지운다
package com.kkulevel.kkulevel.stub

import android.os.Bundle
import androidx.activity.ComponentActivity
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
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) { StubSettingsNavGraph() }
            }
        }
    }
}
