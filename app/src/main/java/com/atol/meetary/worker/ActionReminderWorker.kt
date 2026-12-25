package com.atol.meetary.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.atol.meetary.MainActivity
import java.util.concurrent.TimeUnit

class ActionReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val taskText = inputData.getString(KEY_TASK_TEXT).orEmpty()
        val meetingTitle = inputData.getString(KEY_MEETING_TITLE).orEmpty()
        val actionId = inputData.getString(KEY_ACTION_ID).orEmpty()
        if (taskText.isBlank()) return Result.success()

        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Pengingat Action Items",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            manager.createNotificationChannel(channel)
        }

        val openIntent = PendingIntent.getActivity(
            applicationContext,
            actionId.hashCode(),
            Intent(applicationContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(meetingTitle.ifBlank { "Meetary Action Item" })
            .setContentText(taskText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(taskText))
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()

        manager.notify(actionId.hashCode(), notification)
        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = "meetary_action_reminders"
        const val KEY_ACTION_ID = "action_id"
        const val KEY_TASK_TEXT = "task_text"
        const val KEY_MEETING_TITLE = "meeting_title"
    }
}

object ActionReminderScheduler {
    fun schedule(
        context: Context,
        actionItemId: String,
        taskDescription: String,
        meetingTitle: String,
        triggerAtMillis: Long
    ) {
        val delayMillis = (triggerAtMillis - System.currentTimeMillis()).coerceAtLeast(5_000L)
        val input = Data.Builder()
            .putString(ActionReminderWorker.KEY_ACTION_ID, actionItemId)
            .putString(ActionReminderWorker.KEY_TASK_TEXT, taskDescription)
            .putString(ActionReminderWorker.KEY_MEETING_TITLE, meetingTitle)
            .build()

        val request = OneTimeWorkRequestBuilder<ActionReminderWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(input)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            workName(actionItemId),
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancel(context: Context, actionItemId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(actionItemId))
    }

    private fun workName(actionItemId: String): String = "meetary_reminder_$actionItemId"
}
