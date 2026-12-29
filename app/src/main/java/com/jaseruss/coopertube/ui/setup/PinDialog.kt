package com.jaseruss.coopertube.ui.setup

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import com.jaseruss.coopertube.R
import com.jaseruss.coopertube.data.security.PinGate
import com.jaseruss.coopertube.data.security.PinResult
import com.jaseruss.coopertube.util.PinHasher
import kotlinx.coroutines.launch

@Composable
fun PinDialog(pinGate: PinGate, onUnlocked: () -> Unit, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    var pin by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<PinResult?>(null) }
    var isChecking by remember { mutableStateOf(false) }

    fun check() {
        if (isChecking || !PinHasher.isValidPin(pin)) return
        isChecking = true
        scope.launch {
            result = pinGate.tryUnlock(pin)
            pin = ""
            isChecking = false
            if (result == PinResult.Correct) onUnlocked()
        }
    }

    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pin_ask_title)) },
        text = {
            PinField(
                value = pin,
                onValueChange = { pin = it; result = null },
                label = stringResource(R.string.pin_label),
                error = when (val current = result) {
                    PinResult.Wrong -> stringResource(R.string.pin_wrong)
                    is PinResult.Locked -> stringResource(R.string.pin_locked, current.secondsLeft)
                    else -> null
                },
                onDone = ::check,
                modifier = Modifier.focusRequester(focus),
            )
        },
        confirmButton = {
            TextButton(onClick = ::check, enabled = !isChecking && PinHasher.isValidPin(pin)) {
                Text(stringResource(R.string.pin_open))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
