package com.jaseruss.coopertube.ui.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jaseruss.coopertube.R
import com.jaseruss.coopertube.data.security.PinGate
import kotlinx.coroutines.launch

/** First launch: an adult sets the PIN, then sees how to keep the device inside the app. */
@Composable
fun SetupScreen(pinGate: PinGate, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var isPinSaved by rememberSaveable { mutableStateOf(false) }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (!isPinSaved) {
                    Text(stringResource(R.string.setup_title), style = MaterialTheme.typography.headlineMedium)
                    Text(stringResource(R.string.setup_body), style = MaterialTheme.typography.bodyLarge)
                    NewPinForm(onSave = { pin ->
                        scope.launch {
                            pinGate.setPin(pin)
                            isPinSaved = true
                        }
                    })
                } else {
                    Text(stringResource(R.string.pinning_title), style = MaterialTheme.typography.headlineMedium)
                    Text(stringResource(R.string.pinning_body), style = MaterialTheme.typography.bodyLarge)
                    Button(onClick = onDone) { Text(stringResource(R.string.setup_done)) }
                }
            }
        }
    }
}
