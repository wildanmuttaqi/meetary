package com.atol.meetary.worker

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.os.Build
import android.os.IBinder
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.atol.meetary.MainActivity
import com.atol.meetary.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicInteger

data class ActiveProcessingTask(
    val id: String,
    val title: String,
    val detail: String,
    val progressCurrent: Int = 0,
    val progressTotal: Int = 0,
    val indeterminate: Boolean = true
)

// Tracks live AI / audio / document background jobs and drives foreground progress + result notifications.
class ProcessingNotificationCenter(private val context: Context) {

    private val appContext = context.applicationContext
    private val lock = Any()
    private val tasks = LinkedHashMap<String, ActiveProcessingTask>()
    private val _activeTasks = MutableStateFlow<List<ActiveProcessingTask>>(emptyList())
    val activeTasks: StateFlow<List<ActiveProcessingTask>> = _activeTasks.asStateFlow()
    private val resultNotifCounter = AtomicInteger(4400)

    init {
        ensureChannels()
    }

    fun startOrUpdateTask(
        id: String,
        title: String,
        detail: String,
        progressCurrent: Int = 0,
        progressTotal: Int = 0,
        indeterminate: Boolean = progressTotal <= 0
    ) {
        val snapshot: ActiveProcessingTask
        synchronized(lock) {
            val task = ActiveProcessingTask(
                id = id,
                title = title,
                detail = detail,
                progressCurrent = progressCurrent,
                progressTotal = progressTotal,
                indeterminate = indeterminate
            )
            tasks[id] = task
            _activeTasks.value = tasks.values.toList()
            snapshot = task
        }
        startOrUpdateForeground(snapshot)
    }

    fun finishTaskSuccess(
        id: String,
        resultTitle: String,
        resultDetail: String
    ) {
        val nextActive = removeTaskAndGetNext(id)
        postResultNotification(title = resultTitle, detail = resultDetail, isError = false)
        syncForegroundAfterRemoval(nextActive)
    }

    fun finishTaskFailure(
        id: String,
        resultTitle: String,
        errorDetail: String
    ) {
        val nextActive = removeTaskAndGetNext(id)
        postResultNotification(title = resultTitle, detail = errorDetail, isError = true)
        syncForegroundAfterRemoval(nextActive)
    }

    fun clearTaskSilently(id: String) {
        val nextActive = removeTaskAndGetNext(id)
        syncForegroundAfterRemoval(nextActive)
    }

    private fun removeTaskAndGetNext(id: String): ActiveProcessingTask? {
        synchronized(lock) {
            tasks.remove(id)
            val remaining = tasks.values.toList()
            _activeTasks.value = remaining
            return remaining.lastOrNull()
        }
    }

    private fun syncForegroundAfterRemoval(nextActive: ActiveProcessingTask?) {
        if (nextActive != null) {
            startOrUpdateForeground(nextActive)
        } else {
            runCatching {
                val intent = Intent(appContext, ProcessingForegroundService::class.java).apply {
                    action = ProcessingForegroundService.ACTION_STOP
                }
                appContext.startService(intent)
            }
            val manager = appContext.getSystemService(NotificationManager::class.java)
            runCatching { manager.cancel(PROGRESS_NOTIFICATION_ID) }
        }
    }

    private fun startOrUpdateForeground(task: ActiveProcessingTask) {
        runCatching {
            val intent = Intent(appContext, ProcessingForegroundService::class.java).apply {
                action = ProcessingForegroundService.ACTION_UPDATE
                putExtra(ProcessingForegroundService.EXTRA_TITLE, task.title)
                putExtra(ProcessingForegroundService.EXTRA_DETAIL, task.detail)
                putExtra(ProcessingForegroundService.EXTRA_PROGRESS_CURRENT, task.progressCurrent)
                putExtra(ProcessingForegroundService.EXTRA_PROGRESS_TOTAL, task.progressTotal)
                putExtra(ProcessingForegroundService.EXTRA_INDETERMINATE, task.indeterminate)
            }
            ContextCompat.startForegroundService(appContext, intent)
        }.onFailure {
            // Fallback to posting progress notification directly if foreground start is temporarily restricted.
            runCatching {
                val manager = appContext.getSystemService(NotificationManager::class.java)
                manager.notify(
                    PROGRESS_NOTIFICATION_ID,
                    buildProgressNotification(
                        context = appContext,
                        title = task.title,
                        detail = task.detail,
                        current = task.progressCurrent,
                        total = task.progressTotal,
                        indeterminate = task.indeterminate
                    )
                )
            }
        }
    }

    private fun postResultNotification(title: String, detail: String, isError: Boolean) {
        ensureChannels()
        val openIntent = PendingIntent.getActivity(
            appContext,
            resultNotifCounter.incrementAndGet(),
            Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusText = if (isError) "Gagal" else "Selesai"
        val statusColor = if (isError) Color.parseColor("#DC2626") else Color.parseColor("#16A34A")

        val compactViews = RemoteViews(appContext.packageName, R.layout.notification_meetary_processing_compact).apply {
            setTextViewText(R.id.notif_stage_badge, statusText)
            setTextColor(R.id.notif_stage_badge, statusColor)
            setTextViewText(R.id.notif_title, title)
            setTextViewText(R.id.notif_detail, detail)
        }
        val expandedViews = RemoteViews(appContext.packageName, R.layout.notification_meetary_result).apply {
            setTextViewText(R.id.notif_status_tag, statusText)
            setTextColor(R.id.notif_status_tag, statusColor)
            setTextViewText(R.id.notif_title, title)
            setTextViewText(R.id.notif_detail, detail)
        }

        val notification = NotificationCompat.Builder(appContext, RESULT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_meetary_logo)
            .setColor(Color.parseColor("#D9412C"))
            .setContentTitle(title)
            .setContentText(detail)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(compactViews)
            .setCustomBigContentView(expandedViews)
            .setSubText(statusText)
            .setCategory(if (isError) NotificationCompat.CATEGORY_ERROR else NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()

        runCatching {
            val manager = appContext.getSystemService(NotificationManager::class.java)
            manager.notify(resultNotifCounter.incrementAndGet(), notification)
        }
    }

    private fun ensureChannels() {
        val manager = appContext.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(PROGRESS_CHANNEL_ID) == null) {
            val progressChannel = NotificationChannel(
                PROGRESS_CHANNEL_ID,
                "Proses AI & Audio Meetary",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Menampilkan progres memecah audio, transkrip, merangkum MoM, dan membuat mind map."
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(progressChannel)
        }

        if (manager.getNotificationChannel(RESULT_CHANNEL_ID) == null) {
            val resultChannel = NotificationChannel(
                RESULT_CHANNEL_ID,
                "Status Selesai & Gagal Meetary",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Memberi tahu saat ringkasan rapat atau mind map selesai maupun gagal diproses."
                setShowBadge(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(resultChannel)
        }
    }

    companion object {
        const val PROGRESS_CHANNEL_ID = "meetary_processing_progress_v1"
        const val RESULT_CHANNEL_ID = "meetary_processing_results_v1"
        const val PROGRESS_NOTIFICATION_ID = 4301

        fun buildProgressNotification(
            context: Context,
            title: String,
            detail: String,
            current: Int,
            total: Int,
            indeterminate: Boolean
        ): Notification {
            val openIntent = PendingIntent.getActivity(
                context,
                4301,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val stageBadge = if (!indeterminate && total > 0) {
                "Memproses $current/$total"
            } else {
                "Sedang berjalan"
            }
            val safeTotal = total.coerceAtLeast(0)
            val safeCurrent = current.coerceIn(0, safeTotal.coerceAtLeast(1))

            val compactViews = RemoteViews(context.packageName, R.layout.notification_meetary_processing_compact).apply {
                setTextViewText(R.id.notif_stage_badge, stageBadge)
                setTextViewText(R.id.notif_title, title)
                setTextViewText(R.id.notif_detail, detail)
            }
            val expandedViews = RemoteViews(context.packageName, R.layout.notification_meetary_processing).apply {
                setTextViewText(R.id.notif_stage_badge, stageBadge)
                setTextViewText(R.id.notif_title, title)
                setTextViewText(R.id.notif_detail, detail)
                setProgressBar(R.id.notif_progress, safeTotal, safeCurrent, indeterminate)
            }

            return NotificationCompat.Builder(context, PROGRESS_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_meetary_logo)
                .setColor(Color.parseColor("#D9412C"))
                .setContentTitle(title)
                .setContentText(detail)
                .setStyle(NotificationCompat.DecoratedCustomViewStyle())
                .setCustomContentView(compactViews)
                .setCustomBigContentView(expandedViews)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .setOngoing(true)
                .setSilent(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(openIntent)
                .build()
        }
    }
}

class ProcessingForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_UPDATE -> {
                val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Memproses di latar belakang..." }
                val detail = intent.getStringExtra(EXTRA_DETAIL).orEmpty()
                val current = intent.getIntExtra(EXTRA_PROGRESS_CURRENT, 0)
                val total = intent.getIntExtra(EXTRA_PROGRESS_TOTAL, 0)
                val indeterminate = intent.getBooleanExtra(EXTRA_INDETERMINATE, true)

                val notification = ProcessingNotificationCenter.buildProgressNotification(
                    context = this,
                    title = title,
                    detail = detail,
                    current = current,
                    total = total,
                    indeterminate = indeterminate
                )
                startForegroundCompat(notification)
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                ProcessingNotificationCenter.PROGRESS_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(
                ProcessingNotificationCenter.PROGRESS_NOTIFICATION_ID,
                notification
            )
        }
    }

    companion object {
        const val ACTION_UPDATE = "com.atol.meetary.processing.UPDATE"
        const val ACTION_STOP = "com.atol.meetary.processing.STOP"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_DETAIL = "extra_detail"
        const val EXTRA_PROGRESS_CURRENT = "extra_progress_current"
        const val EXTRA_PROGRESS_TOTAL = "extra_progress_total"
        const val EXTRA_INDETERMINATE = "extra_indeterminate"
    }
}
