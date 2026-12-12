package com.kkulevel.kkulevel.feature.appointment

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuInput
import com.kkulevel.kkulevel.core.designsystem.KkuRadius
import com.kkulevel.kkulevel.core.designsystem.KkuSize
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuText
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

/** 서버 컬럼 길이와 같아요 (`V7__create_appointments.sql`) */
internal const val APPOINTMENT_TITLE_MAX = 50
internal const val APPOINTMENT_PLACE_MAX = 100

/**
 * 앞에서 [max]개(UTF-16 단위, 서버 `@Size`와 같은 기준)까지 남겨요.
 * 이모지처럼 두 단위로 된 글자가 경계에 걸리면 반쪽만 남지 않게 그 글자까지 빼요.
 */
internal fun String.takeWhole(max: Int): String {
    if (length <= max) return this
    val end = if (max > 0 && this[max - 1].isHighSurrogate()) max - 1 else max
    return substring(0, end)
}

/** 날짜는 오늘부터 1년 뒤까지 고를 수 있어요 (Flutter와 같아요) */
private const val DATE_RANGE_DAYS = 365L

/**
 * 04 약속 만들기와 10 약속 수정이 같이 쓰는 입력값이에요.
 * 이름과 일시는 필수, 장소는 선택이에요 (A-2).
 */
data class AppointmentFormValue(
    val title: String = "",
    val date: LocalDate? = null,
    val time: LocalTime? = null,
    val place: String = "",
) {
    /** 이름, 날짜, 시간을 다 채웠는지 */
    val ready: Boolean
        get() = title.isNotBlank() && date != null && time != null

    /** 서버에 보낼 이름. 앞뒤 공백을 지워요. */
    val trimmedTitle: String
        get() = title.trim()

    /** 서버에 보낼 장소. 비었으면 null(장소 없음)이에요. */
    val placeOrNull: String?
        get() = place.trim().ifEmpty { null }

    fun withTitle(value: String) = copy(title = value.takeWhole(APPOINTMENT_TITLE_MAX))

    fun withPlace(value: String) = copy(place = value.takeWhole(APPOINTMENT_PLACE_MAX))

    /** [zone]의 오프셋을 붙인 시작 시각. 날짜나 시간이 없으면 null이에요. */
    fun startsAt(zone: ZoneId): OffsetDateTime? {
        val date = date ?: return null
        val time = time ?: return null
        return ZonedDateTime.of(date, time, zone).toOffsetDateTime()
    }

    companion object {
        /** 10에서 고칠 때 원래 값으로 채워요. 시각은 [zone]으로 바꿔요. */
        fun of(title: String, startsAt: OffsetDateTime, place: String?, zone: ZoneId): AppointmentFormValue {
            val local = startsAt.atZoneSameInstant(zone)
            return AppointmentFormValue(
                title = title,
                date = local.toLocalDate(),
                time = local.toLocalTime().withSecond(0).withNano(0),
                place = place.orEmpty(),
            )
        }
    }
}

private enum class AppointmentPicker { Date, Time }

/**
 * 약속 이름, 날짜·시간(반반), 장소 입력이에요. 버튼은 화면마다 따로 둬요.
 *
 * [today]보다 앞 날짜는 고를 수 없어요. 단, 지난 약속을 고치는 경우에는 원래 날짜도 고를 수 있어요.
 */
@Composable
fun AppointmentForm(
    value: AppointmentFormValue,
    onValueChange: (AppointmentFormValue) -> Unit,
    today: LocalDate,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var picking by rememberSaveable { mutableStateOf<AppointmentPicker?>(null) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KkuSpacing.Xl)) {
        KkuInput(
            label = "약속 이름",
            value = value.title,
            onValueChange = { onValueChange(value.withTitle(it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "예: 토요일 성수 브런치",
            enabled = enabled,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Md)) {
            AppointmentPickerField(
                label = "날짜",
                hint = "날짜 선택",
                value = value.date?.let(::appointmentDate),
                onClick = { picking = AppointmentPicker.Date },
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
            AppointmentPickerField(
                label = "시간",
                hint = "시간 선택",
                value = value.time?.let(::appointmentTime),
                onClick = { picking = AppointmentPicker.Time },
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
        }
        KkuInput(
            label = "장소 (선택)",
            value = value.place,
            onValueChange = { onValueChange(value.withPlace(it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "예: 성수역 3번 출구",
            enabled = enabled,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        )
    }
    when (picking) {
        AppointmentPicker.Date -> AppointmentDatePicker(
            selected = value.date,
            today = today,
            onPick = {
                onValueChange(value.copy(date = it))
                picking = null
            },
            onDismiss = { picking = null },
        )
        AppointmentPicker.Time -> AppointmentTimePicker(
            selected = value.time,
            onPick = {
                onValueChange(value.copy(time = it))
                picking = null
            },
            onDismiss = { picking = null },
        )
        null -> Unit
    }
}

/** 입력칸처럼 생긴 선택 칸. 누르면 날짜·시간 선택창을 띄워요. */
@Composable
private fun AppointmentPickerField(
    label: String,
    hint: String,
    value: String?,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(KkuRadius.Field)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KkuSpacing.Xs)) {
        Text(label, style = KkuText.Label, color = KkuColors.SecondaryText)
        Box(
            Modifier.fillMaxWidth()
                .heightIn(min = KkuSize.Field)
                .clip(shape)
                .background(if (enabled) MaterialTheme.colorScheme.surface else KkuColors.DisabledSurface)
                .border(1.dp, KkuColors.Border, shape)
                .clickable(enabled = enabled, onClickLabel = hint, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = "$label ${value ?: "선택 안 함"}" }
                .padding(horizontal = KkuSpacing.Lg, vertical = KkuSpacing.Sm),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                value ?: hint,
                style = KkuText.Body,
                color = when {
                    !enabled -> KkuColors.DisabledContent
                    value == null -> KkuColors.Hint
                    else -> KkuColors.Text
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppointmentDatePicker(
    selected: LocalDate?,
    today: LocalDate,
    onPick: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val first = if (selected != null && selected < today) selected else today
    val last = today.plusDays(DATE_RANGE_DAYS)
    val state = rememberDatePickerState(
        initialSelectedDateMillis = (selected ?: today).toPickerMillis(),
        yearRange = first.year..last.year,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = pickerDate(utcTimeMillis) in first..last

            override fun isSelectableYear(year: Int) = year in first.year..last.year
        },
    )
    // 앱의 다른 창(KkuConfirmDialog)처럼 흰 바탕을 써요
    val colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surface)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { state.selectedDateMillis?.let { onPick(pickerDate(it)) } },
                enabled = state.selectedDateMillis != null,
            ) { Text("확인") }
        },
        dismissButton = { TextButton(onDismiss) { Text("취소", color = KkuColors.MutedText) } },
        colors = colors,
    ) {
        DatePicker(
            state = state,
            colors = colors,
            title = { Text("날짜 선택", Modifier.padding(PaddingValues(start = 24.dp, end = 12.dp, top = 16.dp))) },
            showModeToggle = false,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppointmentTimePicker(
    selected: LocalTime?,
    onPick: (LocalTime) -> Unit,
    onDismiss: () -> Unit,
) {
    val initial = selected ?: LocalTime.NOON
    // 기기의 24시간제 설정을 따라요 (Flutter showTimePicker와 같아요)
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = is24Hour)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton({ onPick(LocalTime.of(state.hour, state.minute)) }) { Text("확인") } },
        dismissButton = { TextButton(onDismiss) { Text("취소", color = KkuColors.MutedText) } },
        title = { Text("시간 선택", style = KkuText.Section) },
        text = { TimePicker(state, colors = timePickerColors()) },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

// 공통 테마에 없는 색(primaryContainer 등)을 Material 기본 보라색 대신 앱 색으로 채워요
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun timePickerColors() = TimePickerDefaults.colors(
    containerColor = MaterialTheme.colorScheme.surface,
    clockDialColor = KkuColors.MutedSurface,
    clockDialUnselectedContentColor = KkuColors.Text,
    periodSelectorBorderColor = KkuColors.Border,
    periodSelectorSelectedContainerColor = KkuColors.Primary.copy(alpha = 0.12f),
    periodSelectorSelectedContentColor = KkuColors.Primary,
    periodSelectorUnselectedContentColor = KkuColors.MutedText,
    timeSelectorSelectedContainerColor = KkuColors.Primary.copy(alpha = 0.12f),
    timeSelectorSelectedContentColor = KkuColors.Primary,
    timeSelectorUnselectedContainerColor = KkuColors.MutedSurface,
    timeSelectorUnselectedContentColor = KkuColors.Text,
)

// DatePicker는 날짜를 그날 UTC 0시의 밀리초로 주고받아요.
private fun LocalDate.toPickerMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun pickerDate(utcMillis: Long): LocalDate = Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
