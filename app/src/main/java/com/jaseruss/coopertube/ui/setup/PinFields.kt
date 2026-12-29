package com.jaseruss.coopertube.ui.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.jaseruss.coopertube.R
import com.jaseruss.coopertube.util.PinHasher

@Composable
fun PinField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    onDone: () -> Unit = {},
) {
    OutlinedTextField(
        value = value,
        onValueChange = { text -> if (text.length <= 6 && text.all { it in '0'..'9' }) onValueChange(text) },
        label = { Text(label) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier,
    )
}

/** Asks for a new PIN twice. */
@Composable
fun NewPinForm(onSave: (pin: String) -> Unit, modifier: Modifier = Modifier) {
    var pin by remember { mutableStateOf("") }
    var repeated by remember { mutableStateOf("") }
    val isDifferent = repeated.length >= pin.length && repeated.isNotEmpty() && repeated != pin
    val canSave = PinHasher.isValidPin(pin) && pin == repeated

    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PinField(pin, { pin = it }, stringResource(R.string.pin_new))
        PinField(
            repeated,
            { repeated = it },
            stringResource(R.string.pin_repeat),
            error = if (isDifferent) stringResource(R.string.pin_different) else null,
            onDone = { if (canSave) onSave(pin) },
        )
        Button(onClick = { onSave(pin) }, enabled = canSave) { Text(stringResource(R.string.pin_save)) }
    }
}
