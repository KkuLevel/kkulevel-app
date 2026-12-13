package com.kkulevel.kkulevel.feature.auth.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.kkulevel.kkulevel.core.designsystem.KkuSize

/** (필수) 약관 동의 체크 (01-B, 01-C). 글자를 눌러도 체크돼요. 이 Issue(#199)의 요소라 남겨요. */
@Composable
fun TermsAgreeRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) = RequiredCheckRow("(필수) 서비스 이용약관 및 개인정보 처리방침 동의", checked, onCheckedChange, enabled, modifier)

/** (필수) 만 14세 이상 확인 (01-B, 01-C). 약관이 만 14세 미만 가입을 막아서 넣었어요 (#317). */
@Composable
fun AgeConfirmRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) = RequiredCheckRow("(필수) 만 14세 이상입니다", checked, onCheckedChange, enabled, modifier)

@Composable
private fun RequiredCheckRow(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean,
    modifier: Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = KkuSize.TouchTarget)
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}
