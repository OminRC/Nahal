package com.ominrc.scrlock.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.ominrc.scrlock.ScrLockApp
import com.ominrc.scrlock.data.LockSession
import com.ominrc.scrlock.data.LockStateHolder
import com.ominrc.scrlock.ui.lock.LockScreen
import com.ominrc.scrlock.ui.setup.SetupScreen
import com.ominrc.scrlock.ui.theme.ScrLockTheme

private sealed interface UiState {
    data object Loading : UiState
    data object Setup : UiState
    data class Locked(val session: LockSession) : UiState
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ScrLockTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppRoot()
                }
            }
        }
    }
}

@Composable
private fun AppRoot() {
    val context = LocalContext.current
    val app = context.applicationContext as ScrLockApp

    var uiState by remember { mutableStateOf<UiState>(UiState.Loading) }

    LaunchedEffect(Unit) {
        app.preferences.lockState.collect { session ->
            val resolved = if (session != null && !session.isFinished()) UiState.Locked(session) else UiState.Setup
            LockStateHolder.activeSession = if (resolved is UiState.Locked) resolved.session else null
            uiState = resolved
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (val state = uiState) {
            is UiState.Loading -> Unit
            is UiState.Setup -> SetupScreen()
            is UiState.Locked -> LockScreen(session = state.session)
        }
    }
}
