package jp.ac.memorymart2.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jp.ac.memorymart2.R
import jp.ac.memorymart2.data.*
import jp.ac.memorymart2.ui.theme.*

@Composable
fun Brand() {
    Text(stringResource(R.string.app_name), style = BrandStyle, color = Ink)
}

@Composable
fun SectionLabel(id: Int) {
    Text(stringResource(id), color = Muted, style = EnglishLabel)
}

@Composable
fun Welcome(model: MartModel, state: Session) {
    val busy by model.busy.collectAsStateWithLifecycle()
    BackHandler(state != Session.Welcome) {
        if (!busy && state != Session.Loading && state !is Session.CleanupError)
            model.session.value = Session.Welcome
    }
    Box(Modifier.fillMaxSize().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 480.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Brand()
            Spacer(Modifier.size(48.dp, 1.dp).background(Primary))
            Panel {
                when (state) {
                    Session.Welcome -> {
                        Text(stringResource(R.string.welcome), style = MaterialTheme.typography.headlineLarge)
                        Text(stringResource(R.string.welcome_body), color = Muted)
                        Spacer(Modifier.height(8.dp))
                        PrimaryButton(R.string.open) { model.enter() }
                    }
                    Session.Rules -> {
                        SectionLabel(R.string.step_rules)
                        Text(stringResource(R.string.rules), style = MaterialTheme.typography.headlineSmall)
                        Text(stringResource(R.string.rules_body))
                        PrimaryButton(R.string.agree) { model.enter(true) }
                    }
                    is Session.Name -> {
                        var input by rememberSaveable { mutableStateOf("") }
                        SectionLabel(R.string.step_name)
                        Text(stringResource(R.string.name_head), style = MaterialTheme.typography.titleLarge)
                        Text(stringResource(R.string.name_hint), color = Muted)
                        Field(input, R.string.name, 20) { input = it }
                        PrimaryButton(R.string.begin, validNickname(input) && !busy) { model.rename(state.id, input, true) }
                    }
                    is Session.Error -> Feedback(state.reason) { model.enter() }
                    is Session.CleanupError -> Feedback(state.reason) { model.end(false) }
                    Session.Ending -> Feedback(R.string.ending)
                    else -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                }
            }
        }
    }
}
