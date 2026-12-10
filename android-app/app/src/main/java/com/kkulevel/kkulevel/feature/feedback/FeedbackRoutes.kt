package com.kkulevel.kkulevel.feature.feedback

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkulevel.kkulevel.core.designsystem.KkuErrorState
import com.kkulevel.kkulevel.core.designsystem.KkuLoadingState
import com.kkulevel.kkulevel.core.designsystem.KkuSectionHeading
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuTabHeader
import com.kkulevel.kkulevel.core.designsystem.KkuText
import com.kkulevel.kkulevel.data.model.FeedbackAnswer
import com.kkulevel.kkulevel.data.repository.FeedbackRepository
import com.kkulevel.kkulevel.feature.errorCode
import com.kkulevel.kkulevel.feature.screenError
import com.kkulevel.kkulevel.feature.screenRequest
import com.kkulevel.kkulevel.navigation.KkuNavigator
import com.kkulevel.kkulevel.navigation.KkuRoute
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

@Composable
internal fun FeedbackHome(repository: FeedbackRepository, navigator: KkuNavigator, modifier: Modifier = Modifier) {
    val pending by repository.pending.collectAsStateWithLifecycle()
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    suspend fun refresh() {
        error = null
        screenRequest({ repository.refreshPending() }) { error = screenError(it) }
    }
    LaunchedEffect(repository) { refresh() }
    Column(modifier.fillMaxSize()) {
        KkuTabHeader("꾸레벨")
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(KkuSpacing.Screen),
            verticalArrangement = Arrangement.spacedBy(KkuSpacing.Lg),
        ) {
            KkuSectionHeading("약속 후 피드백")
            val failure = error
            when {
                failure != null -> KkuErrorState(failure, { scope.launch { refresh() } })
                pending == null -> KkuLoadingState()
                pending.orEmpty().isEmpty() -> Text("남길 피드백이 없어요", style = KkuText.Body)
                else -> pending.orEmpty().forEach { item ->
                    Card(
                        onClick = { navigator.open(KkuRoute.Feedback(item.appointmentId)) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(item.title, Modifier.padding(KkuSpacing.Lg), style = KkuText.CardTitle)
                    }
                }
            }
        }
    }
}

@Composable
internal fun FeedbackRoute(id: Long, repository: FeedbackRepository, navigator: KkuNavigator, modifier: Modifier) {
    val pending by repository.pending.collectAsStateWithLifecycle()
    var loading by remember(id) { mutableStateOf(true) }
    var error by remember(id) { mutableStateOf<String?>(null) }
    var submitting by remember(id) { mutableStateOf(false) }
    var submissionError by remember(id) { mutableStateOf<String?>(null) }
    var needsScale by remember(id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    suspend fun refresh() {
        loading = true
        error = null
        try {
            screenRequest({ repository.refreshPending() }) { error = screenError(it) }
        } finally {
            loading = false
        }
    }
    LaunchedEffect(repository, id) { refresh() }
    BackHandler(submitting) {}
    val item = pending?.find { it.appointmentId == id }
    val loadError = error
    val state = when {
        loading -> KkuFeedbackUiState.Loading
        loadError != null -> KkuFeedbackUiState.Error(loadError)
        item == null -> KkuFeedbackUiState.Unavailable
        else -> KkuFeedbackUiState.Ready(
            id, item.title, item.startsAt.format(feedbackDate), item.myLevel,
            item.otherNicknames, submitting, submissionError, needsScale,
        )
    }
    KkuFeedbackScreen(
        state, navigator::back, { scope.launch { refresh() } },
        onSubmit = { answer ->
            if (!submitting) {
                submitting = true
                submissionError = null
                scope.launch {
                    try {
                        screenRequest(
                            {
                                repository.submit(id, FeedbackAnswer.valueOf(answer.name.uppercase()))
                                navigator.back()
                            },
                            { failure ->
                                when (errorCode(failure)) {
                                    "SCALE_NOT_FOUND", "SCALE_REQUIRED" -> needsScale = true
                                    "FEEDBACK_ALREADY_SUBMITTED", "FEEDBACK_NOT_ALLOWED" -> refresh()
                                    else -> submissionError = screenError(failure)
                                }
                            },
                        )
                    } finally {
                        submitting = false
                    }
                }
            }
        },
        onAssess = {
            needsScale = false
            navigator.open(KkuRoute.OnboardingRate(fromMyPage = true))
        },
        onDismissAssessment = { needsScale = false },
        modifier = modifier,
    )
}

private val feedbackDate = DateTimeFormatter.ofPattern("M.d (E)", java.util.Locale.KOREAN)
