package com.example.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.data.AgmarknetDiskCache
import com.example.data.DataGovRepository
import com.example.data.SmartAlertItem
import com.example.data.TargetState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

data class NotificationPrefs(
    val priceAlertsEnabled: Boolean = true,
    val rainAlertsEnabled: Boolean = true,
    val syncNoticesEnabled: Boolean = true
)

object NotificationPrefsStore {
    private const val PREF_NAME = "agri_notification_prefs"
    private const val KEY_PRICE = "price_alerts_enabled"
    private const val KEY_RAIN = "rain_alerts_enabled"
    private const val KEY_SYNC = "sync_notices_enabled"
    private const val KEY_DEDUP_PREFIX = "sent_alert_"

    fun load(context: Context): NotificationPrefs {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return NotificationPrefs(
            priceAlertsEnabled = sp.getBoolean(KEY_PRICE, true),
            rainAlertsEnabled = sp.getBoolean(KEY_RAIN, true),
            syncNoticesEnabled = sp.getBoolean(KEY_SYNC, true)
        )
    }

    fun save(context: Context, prefs: NotificationPrefs) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_PRICE, prefs.priceAlertsEnabled)
            .putBoolean(KEY_RAIN, prefs.rainAlertsEnabled)
            .putBoolean(KEY_SYNC, prefs.syncNoticesEnabled)
            .apply()
    }

    fun isDuplicateWithinCooldown(
        context: Context,
        alertId: String,
        cooldownMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val lastSent = sp.getLong(KEY_DEDUP_PREFIX + alertId, 0L)
        return lastSent > 0L && (nowMs - lastSent) in 0L until cooldownMs
    }

    fun markSent(context: Context, alertId: String, nowMs: Long = System.currentTimeMillis()) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_DEDUP_PREFIX + alertId, nowMs)
            .apply()
    }

    fun clearDedupHistory(context: Context) {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val editor = sp.edit()
        sp.all.keys.filter { it.startsWith(KEY_DEDUP_PREFIX) }.forEach { editor.remove(it) }
        editor.apply()
    }
}

object AgriNotificationHelper {
    const val CHANNEL_PRICE_ALERTS = "agri_market_alerts"
    const val CHANNEL_DATA_QUALITY = "agri_data_quality"
    const val DEFAULT_ALERT_COOLDOWN_MS = 6L * 60L * 60L * 1000L // 6 hours

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(NotificationManager::class.java) ?: return
        val priceChannel = NotificationChannel(
            CHANNEL_PRICE_ALERTS,
            "Market & Price Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Price threshold, unusual shock, MSP, and heavy rain alerts."
        }
        val qualityChannel = NotificationChannel(
            CHANNEL_DATA_QUALITY,
            "Data Freshness & Sync",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Background AGMARKNET sync status, stale-data, and data-quality notices."
        }
        mgr.createNotificationChannel(priceChannel)
        mgr.createNotificationChannel(qualityChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun shouldDeliverAlert(
        context: Context,
        alert: SmartAlertItem,
        cooldownMs: Long = DEFAULT_ALERT_COOLDOWN_MS,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val prefs = NotificationPrefsStore.load(context)
        val categoryAllowed = when (alert.category) {
            "RAIN" -> prefs.rainAlertsEnabled
            "STALE_DATA", "DATA_QUALITY" -> prefs.syncNoticesEnabled
            else -> prefs.priceAlertsEnabled
        }
        if (!categoryAllowed) return false
        return !NotificationPrefsStore.isDuplicateWithinCooldown(context, alert.id, cooldownMs, nowMs)
    }

    fun postSmartAlert(
        context: Context,
        alert: SmartAlertItem,
        languageCode: String = "en",
        cooldownMs: Long = DEFAULT_ALERT_COOLDOWN_MS,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        if (!shouldDeliverAlert(context, alert, cooldownMs, nowMs)) return false
        ensureChannels(context)
        val channelId = if (alert.category == "STALE_DATA" || alert.category == "DATA_QUALITY") {
            CHANNEL_DATA_QUALITY
        } else {
            CHANNEL_PRICE_ALERTS
        }
        val title = if (languageCode == "te") localizeAlertTitleTe(alert) else alert.title
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            alert.id.hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(alert.detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(alert.detail))
            .setPriority(if (alert.isUrgent) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        val posted = runCatching {
            NotificationManagerCompat.from(context).notify(alert.id.hashCode(), notification)
            true
        }.getOrDefault(false)
        if (posted) {
            NotificationPrefsStore.markSent(context, alert.id, nowMs)
        }
        return posted
    }

    fun postSyncSummary(context: Context, message: String, isWarning: Boolean = false): Boolean {
        if (!hasNotificationPermission(context)) return false
        if (!NotificationPrefsStore.load(context).syncNoticesEnabled) return false
        ensureChannels(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_DATA_QUALITY)
            .setSmallIcon(android.R.drawable.stat_notify_sync_noanim)
            .setContentTitle(if (isWarning) "AgriMarket Sync Notice" else "AgriMarket Data Refreshed")
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .build()
        return runCatching {
            NotificationManagerCompat.from(context).notify(9001, notification)
            true
        }.getOrDefault(false)
    }

    fun localizeAlertTitleTe(alert: SmartAlertItem): String = when (alert.category) {
        "RAIN" -> "భారీ వర్ష హెచ్చరిక (${alert.district})"
        "MSP" -> "MSP కంటే తక్కువ ధర (${alert.cropNameOrFallback()})"
        "PEAK" -> "5 ఏళ్ల గరిష్ట ధర సమీపంలో (${alert.cropNameOrFallback()})"
        "WATCH" -> "మీ ధర హెచ్చరిక చేరింది (${alert.cropNameOrFallback()})"
        "STALE_DATA" -> "పాత అధికారిక డేటా (${alert.cropNameOrFallback()})"
        "DATA_QUALITY" -> "డేటా నాణ్యత గమనిక"
        else -> alert.title
    }

    private fun SmartAlertItem.cropNameOrFallback(): String = commodity.ifBlank { "Crop" }
}

/**
 * Schedules reliable periodic background refreshes (every 6 hours, requiring network)
 * using Android's built-in JobScheduler with exponential backoff on transient failures.
 * Avoids unnecessary extra background-service permissions or third-party dependencies.
 */
object AgriRefreshScheduler {
    const val REFRESH_JOB_ID = 4401
    private const val PERIODIC_INTERVAL_MS = 6L * 60L * 60L * 1000L // 6 hours

    fun schedulePeriodicRefresh(context: Context): Boolean {
        val scheduler = context.getSystemService(JobScheduler::class.java) ?: return false
        if (scheduler.getPendingJob(REFRESH_JOB_ID) != null) return true
        val component = ComponentName(context, AgriBackgroundRefreshJobService::class.java)
        val info = JobInfo.Builder(REFRESH_JOB_ID, component)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPeriodic(PERIODIC_INTERVAL_MS)
            .setBackoffCriteria(15L * 60L * 1000L, JobInfo.BACKOFF_POLICY_EXPONENTIAL)
            .setPersisted(true)
            .build()
        return scheduler.schedule(info) == JobScheduler.RESULT_SUCCESS
    }

    fun cancelPeriodicRefresh(context: Context) {
        context.getSystemService(JobScheduler::class.java)?.cancel(REFRESH_JOB_ID)
    }
}

class AgriBackgroundRefreshJobService : JobService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        val repo = DataGovRepository()
        if (!repo.isKeyConfigured()) {
            Log.i("AgriRefreshJob", "Skipping AGMARKNET sync — DATA_GOV_API_KEY not configured.")
            jobFinished(params, false)
            return false
        }
        serviceScope.launch {
            var shouldRetry = false
            var totalSaved = 0
            for (state in TargetState.entries) {
                val res = repo.fetchAgmarknetBatch(state, pageSize = 500, maxPages = 3)
                res.onSuccess { batch ->
                    AgmarknetDiskCache.save(applicationContext, state, batch)
                    totalSaved += batch.records.size
                }.onFailure { err ->
                    Log.w("AgriRefreshJob", "Background sync failed for ${state.shortCode}: ${err.message}")
                    shouldRetry = true
                }
            }
            if (totalSaved > 0) {
                AgriNotificationHelper.postSyncSummary(
                    applicationContext,
                    "Updated $totalSaved official AGMARKNET records (AP & TG)."
                )
            } else if (shouldRetry) {
                AgriNotificationHelper.postSyncSummary(
                    applicationContext,
                    "Official mandi sync will retry automatically when network/API recovers.",
                    isWarning = true
                )
            }
            jobFinished(params, shouldRetry)
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        serviceScope.coroutineContext.cancel()
        return true // reschedule if interrupted
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
