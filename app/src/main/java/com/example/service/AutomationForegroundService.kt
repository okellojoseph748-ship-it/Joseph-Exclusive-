package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.repository.BingwaRepository
import com.example.engine.TransactionPipeline
import com.example.engine.matching.PaymentOfferMatcher
import com.example.engine.sms.ParsedMpesaPayment
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.firstOrNull

class AutomationForegroundService : Service() {

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)
    private lateinit var repository: BingwaRepository

    companion object {
        const val CHANNEL_ID = "bingwa_automation_channel"
        const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.example.service.ACTION_START"
        const val ACTION_STOP = "com.example.service.ACTION_STOP"
        const val ACTION_PAUSE = "com.example.service.ACTION_PAUSE"
        const val ACTION_RESUME = "com.example.service.ACTION_RESUME"

        fun start(context: Context) {
            val intent = Intent(context, AutomationForegroundService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, AutomationForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    override fun onCreate() {
        super.onCreate()
        repository = BingwaRepository(applicationContext)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                serviceScope.launch {
                    repository.setSetting("AUTOMATION_ENABLED", "false")
                    repository.log("WARNING", "SYSTEM", "Automation service stopped by user action.")
                }
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                serviceScope.launch {
                    repository.setSetting("AUTOMATION_ENABLED", "false")
                    repository.log("INFO", "SYSTEM", "Automation paused from notification.")
                }
                updateNotification(isPaused = true)
            }
            ACTION_RESUME -> {
                serviceScope.launch {
                    repository.setSetting("AUTOMATION_ENABLED", "true")
                    repository.log("INFO", "SYSTEM", "Automation resumed from notification.")
                }
                updateNotification(isPaused = false)
            }
            else -> {
                startForeground(NOTIFICATION_ID, buildNotification(isPaused = false))
                startPeriodicQueueMonitor()
            }
        }
        return START_STICKY
    }

    private fun startPeriodicQueueMonitor() {
        serviceScope.launch {
            while (isActive) {
                try {
                    val isEnabled = repository.getSetting("AUTOMATION_ENABLED")?.toBooleanStrictOrNull() ?: true
                    val autoRetry = repository.getSetting("AUTO_RETRY_ENABLED")?.toBooleanStrictOrNull() ?: true

                    if (isEnabled && autoRetry) {
                        // Check if any failed transaction is eligible for retry
                        val eligibleList = repository.getEligibleRetryTransactions()
                        if (eligibleList.isNotEmpty()) {
                            val pipeline = TransactionPipeline(applicationContext, repository)
                            for (tx in eligibleList.take(2)) {
                                repository.log("INFO", "RETRY_SYSTEM", "Auto-retrying failed transaction: ${tx.mpesaReceipt} (Attempt ${tx.retryCount + 1})")
                                repository.updateTransaction(tx.copy(retryCount = tx.retryCount + 1))

                                val mockPayment = ParsedMpesaPayment(
                                    receipt = tx.mpesaReceipt,
                                    amount = tx.amount,
                                    customerPhone = tx.customerPhone,
                                    customerName = tx.customerName,
                                    paymentChannel = tx.paymentChannel,
                                    tillOrPaybillNumber = tx.tillOrPaybillNumber,
                                    accountReference = tx.accountReference,
                                    dateTimeStr = "Retry",
                                    rawMessage = tx.rawSmsBody,
                                    isValid = true,
                                    network = if (tx.customerPhone.startsWith("073") || tx.customerPhone.startsWith("078")) "AIRTEL" else "SAFARICOM"
                                )
                                pipeline.processIncomingPayment(mockPayment, isSimulated = tx.isSimulated)
                            }
                        }
                    }
                } catch (e: Exception) {
                    // Avoid crashing periodic worker
                }
                // Check every 60 seconds
                delay(60_000L)
            }
        }
    }

    private fun updateNotification(isPaused: Boolean) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification(isPaused))
    }

    private fun buildNotification(isPaused: Boolean): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleAction = if (isPaused) {
            val resumeIntent = Intent(this, AutomationForegroundService::class.java).apply { action = ACTION_RESUME }
            val resumePending = PendingIntent.getService(this, 1, resumeIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            NotificationCompat.Action.Builder(android.R.drawable.ic_media_play, "Resume Automation", resumePending).build()
        } else {
            val pauseIntent = Intent(this, AutomationForegroundService::class.java).apply { action = ACTION_PAUSE }
            val pausePending = PendingIntent.getService(this, 2, pauseIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            NotificationCompat.Action.Builder(android.R.drawable.ic_media_pause, "Pause", pausePending).build()
        }

        val stopIntent = Intent(this, AutomationForegroundService::class.java).apply { action = ACTION_STOP }
        val stopPending = PendingIntent.getService(this, 3, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stopAction = NotificationCompat.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPending).build()

        val title = if (isPaused) "BINGWA CHAPCHAP (Paused)" else "BINGWA CHAPCHAP: Automation Active"
        val text = if (isPaused) "New automated delivery jobs are paused." else "Monitoring M-Pesa payments & ready for USSD delivery."

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(openAppPendingIntent)
            .setOngoing(!isPaused)
            .addAction(toggleAction)
            .addAction(stopAction)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_description)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        serviceJob.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
