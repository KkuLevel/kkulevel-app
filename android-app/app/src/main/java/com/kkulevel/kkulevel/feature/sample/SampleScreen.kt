package com.kkulevel.kkulevel.feature.sample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** 내비게이션이 부르는 진입점이에요. ViewModel을 받아 상태와 콜백을 SampleScreen에 넘겨요 */
@Composable
fun SampleRoute(
    modifier: Modifier = Modifier,
    viewModel: SampleViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SampleScreen(
        uiState = uiState,
        onIncrement = viewModel::onIncrement,
        modifier = modifier,
    )
}

/** 상태를 받아 그리기만 해요. ViewModel을 모르니 Preview와 UI 테스트에서 바로 쓸 수 있어요 */
@Composable
fun SampleScreen(
    uiState: SampleUiState,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = "${uiState.count}", style = MaterialTheme.typography.displayMedium)
        Button(onClick = onIncrement) {
            Text(text = "하나 더")
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SampleScreenPreview() {
    MaterialTheme {
        SampleScreen(uiState = SampleUiState(count = 3), onIncrement = {})
    }
}
