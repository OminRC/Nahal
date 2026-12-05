package com.ominrc.scrlock.service

import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.ominrc.scrlock.R
import com.ominrc.scrlock.ScrLockApp
import com.ominrc.scrlock.data.LockStateHolder
import com.ominrc.scrlock.ui.MainActivity
import com.ominrc.scrlock.util.TimeFormatUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Owns the lock session's lifetime: shows the persistent "still locked"
 * notification, watches for the timer running out, and is the single
 * place that flips [LockStateHolder] so the accessibility service always
 * sees an up-to-date answer to "is the lock active right now".
 */
class LockForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob())
    private var tickerJob: Job? = null

    private val app get() = applicationContext as ScrLockApp

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopLockAndSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, buildNotification(remainingText = null))
        beginTicking()
        return START_STICKY
    }

    private fun beginTicking() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            val session = app.preferences.currentLockSession()
            if (session == null) {
                stopLockAndSelf()
                return@launch
            }
            LockStateHolder.activeSession = session

            while (isActive) {
                val current = LockStateHolder.activeSession ?: break
                if (current.isFinished()) {
                    finishSessionSuccessfully()
                    break
                }
                updateNotification(TimeFormatUtil.formatRemaining(current.remainingMillis()))
                delay(15_000L)
            }
        }
    }

    private suspend fun finishSessionSuccessfully() {
        app.preferences.clearLock()
        LockStateHolder.activeSession = null
        showCompletionNotification()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun stopLockAndSelf() {
        tickerJob?.cancel()
        LockStateHolder.activeSession = null
        LockStateHolder.emergencyScreenOpen = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        super.onDestroy()
        tickerJob?.cancel()
    }

    private fun buildNotification(remainingText: String?) =
        NotificationCompat.Builder(this, ScrLockApp.NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.notification_title_active))
            .setContentText(
                remainingText?.let { getString(R.string.notification_text_active, it) }
                    ?: getString(R.string.notification_title_active)
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(mainActivityPendingIntent())
            .build()

    private fun updateNotification(remainingText: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(remainingText))
    }

    private fun showCompletionNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        val notification = NotificationCompat.Builder(this, ScrLockApp.NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.notification_title_done))
            .setContentText(getString(R.string.notification_text_done))
            .setAutoCancel(true)
            .setContentIntent(mainActivityPendingIntent())
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun mainActivityPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    companion object {
        const val ACTION_STOP = "com.ominrc.scrlock.action.STOP_LOCK"
        private const val NOTIFICATION_ID = 1001

        fun start(context: Context) {
            val intent = Intent(context, LockForegroundService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, LockForegroundService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }
    }
}
