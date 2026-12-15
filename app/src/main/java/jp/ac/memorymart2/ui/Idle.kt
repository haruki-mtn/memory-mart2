package jp.ac.memorymart2.ui

import android.os.SystemClock
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.res.stringResource
import jp.ac.memorymart2.BuildConfig
import jp.ac.memorymart2.R
import jp.ac.memorymart2.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun IdleDialog(model: MartModel) {
    val minutes = BuildConfig.KIOSK_IDLE_MINUTES
    if (minutes <= 0) return
    var left by remember { mutableLongStateOf(31L) }
    LaunchedEffect(model) {
        while (true) {
            val elapsed = SystemClock.elapsedRealtime() - model.lastTouch
            left = 30 + Math.floorDiv(minutes * 60000L - elapsed + 999,1000L)
            if (left <= 0 && !model.busy.value) {
                model.end(false)
                break
            }
            delay(250)
        }
    }
    if (left in 1..30) AlertDialog(onDismissRequest = {},
        title = { Text(stringResource(R.string.idle)) },
        text = { Text(stringResource(R.string.idle_msg,left)) },
        confirmButton = {
            SolidButton({ model.touch(); left = 31 }) { Text(stringResource(R.string.continue_use)) }
        })
}
