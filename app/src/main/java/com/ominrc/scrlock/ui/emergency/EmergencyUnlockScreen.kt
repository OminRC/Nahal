package com.ominrc.scrlock.ui.emergency

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.ominrc.scrlock.R
import com.ominrc.scrlock.ScrLockApp
import com.ominrc.scrlock.data.LockStateHolder
import com.ominrc.scrlock.unlock.EmergencyUnlockManager
import com.ominrc.scrlock.util.TimeFormatUtil
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun EmergencyUnlockScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as ScrLockApp
    val manager = remember { EmergencyUnlockManager(context) }
    val scope = rememberCoroutineScope()

    DisposableEffect(Unit) {
        LockStateHolder.emergencyScreenOpen = true
        onDispose { LockStateHolder.emergencyScreenOpen = false }
    }

    val contact by app.preferences.trustedContact.collectAsState(initial = null)
    val pending by app.preferences.pendingSmsChallenge.collectAsState(initial = null)

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
        ) {
            Row {
                TextButton(onClick = onBack) {
                    Text(stringResource(R.string.emergency_back))
                }
            }

            Text(text = stringResource(R.string.emergency_title), style = MaterialTheme.typography.headlineSmall)
            Text(text = stringResource(R.string.emergency_subtitle), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(20.dp))

            TrustedContactCard(
                contactName = contact?.name,
                pendingExpiryMillis = pending?.expiryMillis,
                onSend = { scope.launch { manager.sendTrustedContactChallenge() } },
                onCancel = { scope.launch { manager.cancelTrustedContactChallenge() } },
            )

            Spacer(Modifier.height(16.dp))

            PinFallbackCard(
                onVerifyPin = { pin -> manager.verifyPin(pin) },
                onConfirmedUnlock = { scope.launch { manager.unlockNow() } },
            )
        }
    }
}

@Composable
private fun TrustedContactCard(
    contactName: String?,
    pendingExpiryMillis: Long?,
    onSend: () -> Unit,
    onCancel: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            val name = contactName ?: "—"
            Text(
                text = stringResource(R.string.emergency_trusted_option_title, name),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.emergency_trusted_option_desc),
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(12.dp))

            if (pendingExpiryMillis == null) {
                Button(onClick = onSend, enabled = contactName != null) {
                    Text(stringResource(R.string.emergency_trusted_send))
                }
            } else {
                var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
                LaunchedEffect(pendingExpiryMillis) {
                    while (now < pendingExpiryMillis) {
                        now = System.currentTimeMillis()
                        delay(500L)
                    }
                }
                val remaining = (pendingExpiryMillis - now).coerceAtLeast(0L)

                Text(stringResource(R.string.emergency_trusted_waiting, contactName ?: ""))
                Text(
                    text = stringResource(
                        R.string.emergency_trusted_time_left,
                        TimeFormatUtil.toPersianDigits(TimeFormatUtil.formatRemaining(remaining)),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(8.dp))
                if (remaining > 0L) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedButton(onClick = onCancel) {
                    Text(stringResource(R.string.emergency_trusted_cancel))
                }
            }
        }
    }
}

@Composable
private fun PinFallbackCard(
    onVerifyPin: suspend (String) -> Boolean,
    onConfirmedUnlock: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var expanded by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }
    var pinVerified by remember { mutableStateOf(false) }
    var secondsLeft by remember { mutableIntStateOf(EmergencyUnlockManager.PIN_CONFIRM_DELAY_SECONDS) }

    LaunchedEffect(pinVerified) {
        if (pinVerified) {
            secondsLeft = EmergencyUnlockManager.PIN_CONFIRM_DELAY_SECONDS
            while (secondsLeft > 0) {
                delay(1000L)
                secondsLeft -= 1
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(stringResource(R.string.emergency_pin_option_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.emergency_pin_option_desc), style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(12.dp))

            if (!expanded) {
                OutlinedButton(onClick = { expanded = true }) {
                    Text(stringResource(R.string.emergency_pin_option_title))
                }
            } else if (!pinVerified) {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { newValue ->
                        pinInput = newValue.filter { c -> c.isDigit() }.take(6)
                        pinError = false
                    },
                    label = { Text(stringResource(R.string.emergency_pin_enter)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    isError = pinError,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (pinError) {
                    Text(
                        stringResource(R.string.emergency_pin_wrong),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Button(onClick = {
                    scope.launch {
                        val ok = onVerifyPin(pinInput)
                        if (ok) pinVerified = true else pinError = true
                    }
                }) {
                    Text(stringResource(R.string.emergency_pin_enter))
                }
            } else {
                if (secondsLeft > 0) {
                    Text(stringResource(R.string.emergency_pin_confirm_wait, secondsLeft))
                } else {
                    Button(onClick = onConfirmedUnlock) {
                        Text(stringResource(R.string.emergency_pin_confirm_button))
                    }
                }
            }
        }
    }
}
