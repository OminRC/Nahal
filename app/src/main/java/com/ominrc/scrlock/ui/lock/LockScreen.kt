package com.ominrc.scrlock.ui.lock

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ominrc.scrlock.R
import com.ominrc.scrlock.data.LockSession
import com.ominrc.scrlock.ui.emergency.EmergencyUnlockScreen
import com.ominrc.scrlock.util.TimeFormatUtil
import kotlinx.coroutines.delay

@Composable
fun LockScreen(session: LockSession) {
    // The app itself is always on the allow-list, so the back gesture
    // never needs to actually leave this screen while locked.
    BackHandler(enabled = true) {}

    var showEmergency by remember { mutableStateOf(false) }

    if (showEmergency) {
        EmergencyUnlockScreen(onBack = { showEmergency = false })
    } else {
        LockedTreeView(session = session, onEmergencyClick = { showEmergency = true })
    }
}

@Composable
private fun LockedTreeView(session: LockSession, onEmergencyClick: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(session) {
        while (!session.isFinished(now)) {
            now = System.currentTimeMillis()
            delay(400L)
        }
    }

    val progress = session.progress(now)
    val remainingMillis = session.remainingMillis(now)
    val isGrown = remainingMillis <= 0L

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top,
        ) {
            Spacer(Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.lock_time_remaining),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = TimeFormatUtil.toPersianDigits(TimeFormatUtil.formatRemaining(remainingMillis)),
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
            )

            TreeCanvas(
                progress = progress,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )

            if (isGrown) {
                Text(
                    text = stringResource(R.string.lock_grown_message),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
            }

            Text(
                text = stringResource(R.string.lock_allowed_apps_hint),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(16.dp))

            OutlinedButton(onClick = onEmergencyClick) {
                Text(stringResource(R.string.lock_emergency_button))
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
