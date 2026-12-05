package com.ominrc.scrlock.ui.setup

import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.ominrc.scrlock.R
import com.ominrc.scrlock.ScrLockApp
import com.ominrc.scrlock.service.LockForegroundService
import com.ominrc.scrlock.unlock.EmergencyUnlockManager
import com.ominrc.scrlock.util.PermissionsUtil
import kotlinx.coroutines.launch

private val DURATION_PRESETS = listOf(25, 50, 90, 120)

@Composable
fun SetupScreen() {
    val context = LocalContext.current
    val app = context.applicationContext as ScrLockApp
    val prefs = app.preferences
    val emergencyManager = remember { EmergencyUnlockManager(context) }
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var durationText by remember { mutableStateOf("50") }
    var contactName by remember { mutableStateOf("") }
    var contactPhone by remember { mutableStateOf("") }
    var pinInput by remember { mutableStateOf("") }
    var pinConfirm by remember { mutableStateOf("") }
    var hasExistingPin by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var accessibilityEnabled by remember { mutableStateOf(false) }
    var deviceAdminActive by remember { mutableStateOf(false) }
    var smsGranted by remember { mutableStateOf(false) }
    var notifGranted by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }

    fun refreshPermissionState() {
        accessibilityEnabled = PermissionsUtil.isAccessibilityServiceEnabled(context)
        deviceAdminActive = PermissionsUtil.isDeviceAdminActive(context)
        smsGranted = PermissionsUtil.hasSmsPermissions(context)
        notifGranted = PermissionsUtil.hasNotificationPermission(context)
    }

    LaunchedEffect(Unit) {
        durationText = prefs.lastDurationMinutes().toString()
        prefs.currentTrustedContact()?.let {
            contactName = it.name
            contactPhone = it.phone
        }
        hasExistingPin = prefs.pinHashAndSalt() != null
    }

    LaunchedEffect(refreshTick) { refreshPermissionState() }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshTick += 1
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { refreshTick += 1 }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshTick += 1 }

    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { refreshTick += 1 }

    val allPermissionsGranted = accessibilityEnabled && deviceAdminActive && smsGranted && notifGranted

    Surface(modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            Text(stringResource(R.string.setup_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.setup_subtitle), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(20.dp))

            SectionCard {
                Text(stringResource(R.string.setup_duration_label), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { durationText = it.filter { c -> c.isDigit() }.take(4) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DURATION_PRESETS.forEach { preset ->
                        OutlinedButton(onClick = { durationText = preset.toString() }) {
                            Text(preset.toString())
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            SectionCard {
                Text(stringResource(R.string.setup_trusted_contact_title), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = contactName,
                    onValueChange = { contactName = it },
                    label = { Text(stringResource(R.string.setup_trusted_contact_name)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = contactPhone,
                    onValueChange = { contactPhone = it.filter { c -> c.isDigit() || c == '+' } },
                    label = { Text(stringResource(R.string.setup_trusted_contact_phone)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(16.dp))

            SectionCard {
                Text(stringResource(R.string.setup_pin_title), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { pinInput = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text(stringResource(R.string.setup_pin_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = pinConfirm,
                    onValueChange = { pinConfirm = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text(stringResource(R.string.setup_pin_confirm_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(16.dp))

            SectionCard {
                Text(stringResource(R.string.setup_permissions_title), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))

                PermissionRow(
                    label = stringResource(R.string.setup_permission_accessibility),
                    granted = accessibilityEnabled,
                    onGrantClick = {
                        settingsLauncher.launch(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    },
                )
                PermissionRow(
                    label = stringResource(R.string.setup_permission_device_admin),
                    granted = deviceAdminActive,
                    onGrantClick = {
                        val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, PermissionsUtil.deviceAdminComponent(context))
                            putExtra(
                                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                                context.getString(R.string.setup_permission_device_admin),
                            )
                        }
                        settingsLauncher.launch(intent)
                    },
                )
                PermissionRow(
                    label = stringResource(R.string.setup_permission_sms),
                    granted = smsGranted,
                    onGrantClick = {
                        smsPermissionLauncher.launch(arrayOf(android.Manifest.permission.SEND_SMS, android.Manifest.permission.RECEIVE_SMS))
                    },
                )
                PermissionRow(
                    label = stringResource(R.string.setup_permission_notifications),
                    granted = notifGranted,
                    onGrantClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            refreshTick += 1
                        }
                    },
                )
            }

            Spacer(Modifier.height(20.dp))

            errorMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
            }

            Button(
                onClick = {
                    val duration = durationText.toIntOrNull()
                    val pinProvided = pinInput.isNotBlank() || pinConfirm.isNotBlank()
                    val pinValid = if (!pinProvided) {
                        hasExistingPin
                    } else {
                        pinInput.length in 4..6 && pinInput == pinConfirm
                    }

                    errorMessage = when {
                        duration == null || duration <= 0 -> context.getString(R.string.setup_error_duration)
                        contactName.isBlank() || contactPhone.isBlank() -> context.getString(R.string.setup_error_contact)
                        !pinValid -> context.getString(R.string.setup_error_pin)
                        !allPermissionsGranted -> context.getString(R.string.setup_error_permissions)
                        else -> null
                    }

                    if (errorMessage == null && duration != null) {
                        scope.launch {
                            prefs.saveTrustedContact(contactName.trim(), contactPhone.trim())
                            if (pinProvided) emergencyManager.setupPin(pinInput)
                            prefs.startLock(duration)
                            prefs.markSetupDoneOnce()
                            LockForegroundService.start(context)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.setup_start_button))
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun PermissionRow(label: String, granted: Boolean, onGrantClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        if (granted) {
            Text(
                stringResource(R.string.setup_permission_granted),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge,
            )
        } else {
            OutlinedButton(onClick = onGrantClick) {
                Text(stringResource(R.string.setup_permission_grant))
            }
        }
    }
}
