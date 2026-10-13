package com.v2ray.ang.handler

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters
import androidx.work.multiprocess.RemoteWorkManager
import androidx.work.workDataOf
import com.v2ray.ang.AngApplication
import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.SubscriptionUpdateMessage
import com.v2ray.ang.dto.SubscriptionUpdateResult
import com.v2ray.ang.dto.entities.SubscriptionCache
import com.v2ray.ang.dto.entities.SubscriptionItem
import com.v2ray.ang.helper.MessageHelper
import com.v2ray.ang.util.LogUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

object SubscriptionUpdater {
    internal fun schedulingPolicy(forceReschedule: Boolean): ExistingPeriodicWorkPolicy =
        if (forceReschedule) ExistingPeriodicWorkPolicy.REPLACE else ExistingPeriodicWorkPolicy.UPDATE

    internal fun enforceSchedule(subscription: SubscriptionItem) {
        if (subscription.url.isNotBlank()) {
            subscription.autoUpdate = true
            subscription.updateInterval = AppConfig.SUBSCRIPTION_MIN_INTERVAL_MINUTES
        }
    }

    internal fun initialDelayMillis(lastUpdated: Long, now: Long, replacing: Boolean): Long {
        val interval = AppConfig.SUBSCRIPTION_MIN_INTERVAL_MINUTES * 60_000L
        val remaining = if (lastUpdated <= 0L) 0L else (lastUpdated + interval - now).coerceIn(0L, interval)
        return if (replacing) maxOf(5_000L, remaining) else remaining
    }

    // -------------------------------------------------------------------------
    // Public API — the only methods external callers should ever use
    // -------------------------------------------------------------------------

    /**
     * Sync all subscription tasks with current settings.
     *
     * Startup/boot updates parameters while preserving the existing periodic cadence.
     * Use forceReschedule=true only when the next run time needs to be recalculated from
     * the latest persisted subscription state (for example after a manual refresh).
     * Call from: MainActivity.onCreate(), BootReceiver.onReceive().
     */
    fun sync(
        context: Context = AngApplication.application,
        forceReschedule: Boolean = false
    ) {
        val existingWorkPolicy = schedulingPolicy(forceReschedule)

        MmkvManager.decodeSubscriptions()
            .filter { it.subscription.url.isNotBlank() }
            .forEach { sub ->
                scheduleOne(
                    context = context,
                    subId = sub.guid,
                    existingWorkPolicy = existingWorkPolicy
                )
            }
        LogUtil.i(
            AppConfig.TAG,
            "SubscriptionUpdater: sync complete forceReschedule=$forceReschedule"
        )
    }

    /**
     * Sync a single subscription's task.
     * Call from: SubEditActivity after saving, after a manual update (to reset the timer).
     */
    fun syncOne(context: Context = AngApplication.application, subId: String) {
        scheduleOne(
            context = context,
            subId = subId,
            existingWorkPolicy = ExistingPeriodicWorkPolicy.REPLACE
        )
    }

    /**
     * Cancel the auto-update task for a single subscription.
     * Call from: when a subscription is deleted.
     */
    fun cancelOne(context: Context = AngApplication.application, subId: String) {
        RemoteWorkManager.getInstance(context)
            .cancelUniqueWork(taskName(subId))
    }

    /**
     * Update the last updated timestamp and reschedule the task.
     * This is used to reset the periodic timer and prevent rapid rescheduling loops.
     */
    fun updateLastUpdatedAndReschedule(context: Context = AngApplication.application, subId: String) {
        val subItem = MmkvManager.decodeSubscription(subId) ?: return
        subItem.lastUpdated = System.currentTimeMillis()
        MmkvManager.encodeSubscription(subId, subItem)
        syncOne(context, subId)
    }

    // -------------------------------------------------------------------------
    // Internal scheduling logic
    // -------------------------------------------------------------------------

    private fun taskName(subId: String) = "${AppConfig.SUBSCRIPTION_UPDATE_TASK_NAME}_$subId"

    private fun scheduleOne(
        context: Context,
        subId: String,
        existingWorkPolicy: ExistingPeriodicWorkPolicy
    ) {
        val subItem = MmkvManager.decodeSubscription(subId) ?: return
        val rw = RemoteWorkManager.getInstance(context)
        if (subItem.url.isBlank()) {
            cancelOne(context, subId)
            LogUtil.i(AppConfig.TAG, "SubscriptionUpdater: empty URL for $subId, cancelled")
            return
        }

        val intervalMinutes = AppConfig.SUBSCRIPTION_MIN_INTERVAL_MINUTES

        // Base initial delay on the last successful update time persisted in subscription.
        val initialDelayMillis = initialDelayMillis(
            subItem.lastUpdated,
            System.currentTimeMillis(),
            existingWorkPolicy == ExistingPeriodicWorkPolicy.REPLACE
        )

        val request = PeriodicWorkRequestBuilder<UpdateTask>(intervalMinutes, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setInputData(workDataOf(KEY_SUB_ID to subId))
            .setInitialDelay(initialDelayMillis, TimeUnit.MILLISECONDS)
            .addTag(AppConfig.SUBSCRIPTION_UPDATE_TASK_NAME)
            .build()

        rw.enqueueUniquePeriodicWork(
            taskName(subId),
            existingWorkPolicy,
            request
        )

        LogUtil.i(
            AppConfig.TAG,
            "SubscriptionUpdater: scheduled [${subItem.remarks}] interval=${intervalMinutes}min " +
                    "initialDelay=${initialDelayMillis / 1000}s policy=$existingWorkPolicy"
        )
    }

    // -------------------------------------------------------------------------
    // Worker
    // -------------------------------------------------------------------------

    private const val KEY_SUB_ID = "subId"

    /**
     * The worker owns the download and only reports success after it completes.
     * Android 12+ can reject a background foreground-service start; handing work to
     * that service and immediately returning success loses downloads. Keep this
     * path until periodic downloads no longer need background execution.
     * Callers run this blocking operation on IO; callbacks also allow regression
     * tests without Android scheduling or real subscription credentials.
     */
    internal fun refreshSubscription(
        subId: String?,
        readSubscription: (String) -> SubscriptionItem?,
        download: (SubscriptionCache) -> SubscriptionUpdateResult,
        onUpdated: (String) -> Unit,
        onFailure: (Exception) -> Unit
    ): ListenableWorker.Result {
        if (subId.isNullOrBlank()) return ListenableWorker.Result.success()
        val result = try {
            val item = readSubscription(subId) ?: return ListenableWorker.Result.success()
            if (!item.enabled || item.url.isBlank()) return ListenableWorker.Result.success()
            download(SubscriptionCache(subId, item))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            onFailure(error)
            return ListenableWorker.Result.retry()
        }
        if (result.failureCount > 0 || result.successCount == 0 && result.skipCount == 0) {
            return ListenableWorker.Result.retry()
        }
        if (result.successCount > 0) {
            try {
                onUpdated(subId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                // Optional UI/native postprocessing cannot undo a completed download.
                onFailure(error)
            }
        }
        return ListenableWorker.Result.success()
    }

    class UpdateTask(context: Context, params: WorkerParameters) :
        CoroutineWorker(context, params) {

        override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
            val subId = inputData.getString(KEY_SUB_ID)
            try {
                refreshSubscription(
                    subId = subId,
                    readSubscription = MmkvManager::decodeSubscription,
                    download = AngConfigManager::updateConfigViaSub,
                    onUpdated = { updatedId ->
                        MessageHelper.sendMsg2UI(applicationContext, AppConfig.MSG_SUB_UPDATED, updatedId)
                        if (MmkvManager.decodeSettingsBool(AppConfig.PREF_AUTO_TEST_AFTER_UPDATE_SUBSCRIPTION, false)) {
                            // Optional native tests keep their existing service owner.
                            // The download is already complete and must not run twice.
                            MessageHelper.sendMsg2SubscriptionService(
                                applicationContext,
                                SubscriptionUpdateMessage(AppConfig.MSG_SUB_POSTPROCESS_START, false, listOf(updatedId))
                            )
                        }
                    },
                    onFailure = { error ->
                        LogUtil.e(AppConfig.TAG, "SubscriptionUpdater: periodic refresh mode=direct id=$subId", error)
                    }
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                LogUtil.e(AppConfig.TAG, "SubscriptionUpdater: direct periodic refresh failed id=$subId", error)
                Result.retry()
            }
        }
    }
}
