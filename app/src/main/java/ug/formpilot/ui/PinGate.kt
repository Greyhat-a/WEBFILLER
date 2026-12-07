package ug.formpilot.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ug.formpilot.security.PinSecurity

@Composable
fun PinGate(
    pinSecurity: PinSecurity,
    onUnlocked: () -> Unit,
    onEraseAll: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var processing by remember { mutableStateOf(false) }
    var remainingMillis by remember { mutableIntStateOf(pinSecurity.remainingLockMillis().toInt()) }
    var hasExistingPin by remember { mutableStateOf(pinSecurity.hasPin()) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        while (true) {
            remainingMillis = pinSecurity.remainingLockMillis().coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            delay(1000)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("FormPilot", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            if (hasExistingPin) "Unlock your private workspace." else "Create a local PIN to protect beneficiary records.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = pin,
            onValueChange = { pin = it.filter(Char::isDigit).take(12); error = null },
            label = { Text(if (hasExistingPin) "PIN" else "Create PIN (6–12 digits)") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (!hasExistingPin) {
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = confirmation,
                onValueChange = { confirmation = it.filter(Char::isDigit).take(12); error = null },
                label = { Text("Confirm PIN") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        error?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.primary)
        }
        if (remainingMillis > 0) {
            Spacer(Modifier.height(12.dp))
            Text(
                "Try again in ${(remainingMillis + 999) / 1000} seconds.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = {
                val isUnlock = hasExistingPin
                val enteredPin = pin.toCharArray()
                val confirmedPin = confirmation.toCharArray()
                pin = ""
                confirmation = ""
                processing = true
                scope.launch {
                    try {
                        val accepted = withContext(Dispatchers.IO) {
                            if (isUnlock) pinSecurity.verify(enteredPin)
                            else pinSecurity.createPin(enteredPin, confirmedPin)
                        }
                        if (accepted) {
                            hasExistingPin = true
                            error = null
                            onUnlocked()
                        } else {
                            error = if (isUnlock) "PIN was not accepted." else "Use a matching PIN with 6–12 digits."
                        }
                    } catch (exception: Exception) {
                        error = exception.message ?: "The local app lock could not be checked."
                    } finally {
                        processing = false
                    }
                }
            },
            enabled = remainingMillis == 0 && pin.isNotEmpty() && !processing,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (processing) "Checking…" else if (hasExistingPin) "Unlock" else "Create PIN")
        }
        if (hasExistingPin) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onEraseAll, modifier = Modifier.fillMaxWidth()) {
                Text("Erase local data")
            }
        }
    }
}
