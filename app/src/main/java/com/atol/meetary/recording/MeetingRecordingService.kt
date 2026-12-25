package com.atol.meetary.recording

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import com.atol.meetary.MainActivity
import com.atol.meetary.MeetaryApp
import com.atol.meetary.R
import com.atol.meetary.data.local.MeetingTemplate
import com.atol.meetary.data.repository.MeetingRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MeetingRecordingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var recorder: ChunkedAudioRecorder
    private var wakeLock: PowerManager.WakeLock? = null

    private var tickerJob: Job? = null
    private var activeMeetingId: String? = null
    private var activeMeetingTitle: String = ""
    private var isPaused: Boolean = false
    private var totalElapsedMillis: Long = 0L
    private var lastTickRealtimeMs: Long = 0L
    private var chunkSequenceIndex: Int = 1
    private var chunkStartOffsetMillis: Long = 0L
    private var chunkElapsedMillis: Long = 0L
    private var chunkTargetMillis: Long = 120_000L
    private var isRotatingChunk: Boolean = false

    private var chunkPeakAmplitude: Float = 0f
    private var chunkVoicedSamples: Int = 0
    private var chunkTotalSamples: Int = 0

    private val container get() = (application as MeetaryApp).container
    private val controller get() = container.recordingController
    private val repository get() = container.repository

    override fun onCreate() {
        super.onCreate()
        recorder = ChunkedAudioRecorder(this)
        ensureNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val requestedTitle = intent.getStringExtra(EXTRA_MEETING_TITLE).orEmpty()
                val projectTag = intent.getStringExtra(EXTRA_PROJECT_TAG).orEmpty()
                val projectId = intent.getStringExtra(EXTRA_PROJECT_ID)
                val location = intent.getStringExtra(EXTRA_LOCATION).orEmpty()
                val templateRaw = intent.getStringExtra(EXTRA_TEMPLATE)
                val template = templateRaw?.let {
                    runCatching { MeetingTemplate.valueOf(it) }.getOrNull()
                }
                handleStart(requestedTitle, projectTag, template, projectId, location)
            }
            ACTION_PAUSE -> handlePause()
            ACTION_RESUME -> handleResume()
            ACTION_FLUSH_CHUNK -> serviceScope.launch { rotateChunk(continueNext = true) }
            ACTION_STOP -> handleStop()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        recorder.releaseSafely()
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun acquireWakeLock() {
        runCatching {
            if (wakeLock == null) {
                val pm = getSystemService(PowerManager::class.java)
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Meetary:RecordingWakeLock").apply {
                    setReferenceCounted(false)
                }
            }
            if (wakeLock?.isHeld == false) {
                // Max 4-hour safety timeout so WakeLock can never leak indefinitely.
                wakeLock?.acquire(4L * 60L * 60L * 1000L)
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        wakeLock = null
    }

    private fun handleStart(
        requestedTitle: String,
        projectTag: String,
        template: MeetingTemplate?,
        projectId: String?,
        location: String = ""
    ) {
        if (activeMeetingId != null) return

        serviceScope.launch {
            val settings = container.settingsStore.getCurrentSettings()
            chunkTargetMillis = settings.chunkDurationMinutes.coerceIn(1, 10) * 60_000L

            val meeting = repository.createMeetingSession(
                initialTitle = requestedTitle,
                projectTag = projectTag,
                template = template,
                projectId = projectId,
                location = location
            )
            activeMeetingId = meeting.id
            activeMeetingTitle = meeting.title
            isPaused = false
            totalElapsedMillis = 0L
            lastTickRealtimeMs = SystemClock.elapsedRealtime()
            chunkSequenceIndex = 1
            chunkStartOffsetMillis = 0L
            chunkElapsedMillis = 0L
            resetChunkSilenceCounters()

            val startResult = withContext(Dispatchers.IO) {
                runCatching { recorder.startSegment(meeting.id, chunkSequenceIndex) }
            }

            if (startResult.isFailure) {
                val message = startResult.exceptionOrNull()?.localizedMessage ?: "Failed to start microphone"
                activeMeetingId = null
                controller.updateState {
                    it.copy(isActive = false, errorMessage = message)
                }
                stopSelf()
                return@launch
            }

            acquireWakeLock()
            startForegroundCompat(buildNotification())

            controller.updateState {
                RecordingSessionState(
                    isActive = true,
                    isPaused = false,
                    meetingId = meeting.id,
                    meetingTitle = meeting.title,
                    elapsedMillis = 0L,
                    currentChunkIndex = 1,
                    currentChunkElapsedMillis = 0L,
                    chunkTargetMillis = chunkTargetMillis,
                    amplitudeBars = List(28) { 0.08f },
                    errorMessage = null,
                    lastCompletedMeetingId = null
                )
            }

            startTicker()
        }
    }

    private fun handlePause() {
        if (activeMeetingId == null || isPaused) return
        isPaused = true
        recorder.pause()
        controller.updateState { it.copy(isPaused = true) }
        updateNotification()
    }

    private fun handleResume() {
        if (activeMeetingId == null || !isPaused) return
        isPaused = false
        lastTickRealtimeMs = SystemClock.elapsedRealtime()
        recorder.resume()
        controller.updateState { it.copy(isPaused = false) }
        updateNotification()
    }

    private fun handleStop() {
        val meetingId = activeMeetingId ?: run {
            releaseWakeLock()
            stopSelf()
            return
        }
        tickerJob?.cancel()
        tickerJob = null

        serviceScope.launch {
            while (isRotatingChunk) {
                delay(50L)
            }
            rotateChunk(continueNext = false)
            repository.markRecordingStoppedAndFinalize(meetingId, totalElapsedMillis)
            activeMeetingId = null
            isPaused = false
            releaseWakeLock()
            controller.updateState {
                RecordingSessionState(
                    isActive = false,
                    lastCompletedMeetingId = meetingId
                )
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        lastTickRealtimeMs = SystemClock.elapsedRealtime()
        tickerJob = serviceScope.launch {
            var notificationTick = 0
            while (isActive && activeMeetingId != null) {
                delay(TICK_INTERVAL_MS)
                val nowRealtime = SystemClock.elapsedRealtime()
                val deltaMs = (nowRealtime - lastTickRealtimeMs).coerceIn(0L, 10_000L)
                lastTickRealtimeMs = nowRealtime

                if (!isPaused && !isRotatingChunk) {
                    totalElapsedMillis += deltaMs
                    chunkElapsedMillis += deltaMs
                    val amp = recorder.readNormalizedAmplitude()

                    chunkTotalSamples += 1
                    if (amp > chunkPeakAmplitude) chunkPeakAmplitude = amp
                    if (amp >= VOICED_AMPLITUDE_THRESHOLD) chunkVoicedSamples += 1

                    controller.updateState { state ->
                        val updatedBars = (state.amplitudeBars.drop(1) + amp)
                        state.copy(
                            elapsedMillis = totalElapsedMillis,
                            currentChunkIndex = chunkSequenceIndex,
                            currentChunkElapsedMillis = chunkElapsedMillis,
                            amplitudeBars = updatedBars
                        )
                    }

                    notificationTick++
                    if (notificationTick % 10 == 0) {
                        updateNotification()
                        activeMeetingId?.let { id ->
                            serviceScope.launch(Dispatchers.IO) {
                                repository.updateMeetingDuration(id, totalElapsedMillis)
                            }
                        }
                    }

                    if (chunkElapsedMillis >= chunkTargetMillis) {
                        rotateChunk(continueNext = true)
                    }
                }
            }
        }
    }

    private suspend fun rotateChunk(continueNext: Boolean) {
        val meetingId = activeMeetingId ?: return
        if (isRotatingChunk) return
        isRotatingChunk = true
        var fatalRotationError: String? = null
        try {
            val capturedDuration = chunkElapsedMillis
            val capturedOffset = chunkStartOffsetMillis
            val capturedIndex = chunkSequenceIndex
            val voicedRatio = if (chunkTotalSamples > 0) {
                chunkVoicedSamples.toFloat() / chunkTotalSamples.toFloat()
            } else {
                0f
            }
            val shortWithoutSustainedSpeech = capturedDuration < MIN_MEANINGFUL_SPEECH_DURATION_MS &&
                chunkVoicedSamples < MIN_VOICED_SAMPLES_FOR_SHORT_CLIP
            val chunkLooksSilent = shortWithoutSustainedSpeech ||
                (chunkTotalSamples >= 5 &&
                    chunkPeakAmplitude < SILENCE_PEAK_THRESHOLD &&
                    voicedRatio < SILENCE_VOICED_RATIO_LIMIT)

            val finishedFile = withContext(Dispatchers.IO) {
                recorder.stopSegment()
            }

            if (finishedFile != null && capturedDuration >= MIN_CHUNK_DURATION_MS) {
                repository.enqueueRecordedChunk(
                    meetingId = meetingId,
                    sequenceIndex = capturedIndex,
                    file = finishedFile,
                    startOffsetMillis = capturedOffset,
                    durationMillis = capturedDuration,
                    isSilent = chunkLooksSilent
                )
            }

            if (continueNext && activeMeetingId != null) {
                chunkSequenceIndex += 1
                chunkStartOffsetMillis = totalElapsedMillis
                chunkElapsedMillis = 0L
                resetChunkSilenceCounters()

                // Allow Android audio HAL to finish releasing the prior MediaRecorder before reopening.
                val retryDelays = longArrayOf(120L, 300L, 650L, 1200L)
                var started = false
                var lastErr: Throwable? = null
                for (waitMs in retryDelays) {
                    delay(waitMs)
                    val attempt = withContext(Dispatchers.IO) {
                        runCatching { recorder.startSegment(meetingId, chunkSequenceIndex) }
                    }
                    if (attempt.isSuccess) {
                        started = true
                        break
                    } else {
                        lastErr = attempt.exceptionOrNull()
                    }
                }

                if (!started) {
                    fatalRotationError = lastErr?.localizedMessage ?: "Audio segment rotation failed"
                } else {
                    lastTickRealtimeMs = SystemClock.elapsedRealtime()
                    if (isPaused) {
                        recorder.pause()
                    }
                    controller.updateState {
                        it.copy(
                            currentChunkIndex = chunkSequenceIndex,
                            currentChunkElapsedMillis = 0L,
                            errorMessage = null
                        )
                    }
                    updateNotification()
                }
            }
        } finally {
            isRotatingChunk = false
        }

        if (fatalRotationError != null) {
            controller.updateState { it.copy(errorMessage = fatalRotationError) }
            handleStop()
        }
    }

    private fun resetChunkSilenceCounters() {
        chunkPeakAmplitude = 0f
        chunkVoicedSamples = 0
        chunkTotalSamples = 0
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseOrResumeAction = if (isPaused) {
            NotificationCompat.Action.Builder(
                android.R.drawable.ic_media_play,
                "Lanjutkan",
                servicePendingIntent(ACTION_RESUME, 1)
            ).build()
        } else {
            NotificationCompat.Action.Builder(
                android.R.drawable.ic_media_pause,
                "Jeda",
                servicePendingIntent(ACTION_PAUSE, 2)
            ).build()
        }

        val stopAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_close_clear_cancel,
            "Hentikan",
            servicePendingIntent(ACTION_STOP, 3)
        ).build()

        val statusLabel = if (isPaused) "Rekaman dijeda" else "Merekam di latar belakang"
        val elapsedLabel = MeetingRepository.formatTimestamp(totalElapsedMillis)
        val badgeText = if (isPaused) "Dijeda" else "Rekaman aktif"
        val titleText = activeMeetingTitle.ifBlank { getString(R.string.app_name) }
        val detailText = "$statusLabel · $elapsedLabel · Segmen #$chunkSequenceIndex"

        val compactViews = RemoteViews(packageName, R.layout.notification_meetary_processing_compact).apply {
            setTextViewText(R.id.notif_stage_badge, badgeText)
            setTextViewText(R.id.notif_title, titleText)
            setTextViewText(R.id.notif_detail, detailText)
        }
        val expandedViews = RemoteViews(packageName, R.layout.notification_meetary_result).apply {
            setTextViewText(R.id.notif_status_tag, badgeText)
            setTextColor(R.id.notif_status_tag, if (isPaused) Color.parseColor("#D97706") else Color.parseColor("#D9412C"))
            setTextViewText(R.id.notif_title, titleText)
            setTextViewText(R.id.notif_detail, detailText)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_meetary_logo)
            .setColor(Color.parseColor("#D9412C"))
            .setContentTitle(titleText)
            .setContentText(detailText)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(compactViews)
            .setCustomBigContentView(expandedViews)
            .setSubText(badgeText)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(pauseOrResumeAction)
            .addAction(stopAction)
            .build()
    }

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, MeetingRecordingService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = getString(R.string.notification_channel_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val ACTION_START = "com.atol.meetary.action.START"
        const val ACTION_PAUSE = "com.atol.meetary.action.PAUSE"
        const val ACTION_RESUME = "com.atol.meetary.action.RESUME"
        const val ACTION_FLUSH_CHUNK = "com.atol.meetary.action.FLUSH_CHUNK"
        const val ACTION_STOP = "com.atol.meetary.action.STOP"
        const val EXTRA_MEETING_TITLE = "extra_meeting_title"
        const val EXTRA_PROJECT_TAG = "extra_project_tag"
        const val EXTRA_PROJECT_ID = "extra_project_id"
        const val EXTRA_TEMPLATE = "extra_template"
        const val EXTRA_LOCATION = "extra_location"

        private const val CHANNEL_ID = "meetary_recording_live_v2"
        private const val NOTIFICATION_ID = 4201
        private const val TICK_INTERVAL_MS = 100L
        private const val MIN_CHUNK_DURATION_MS = 800L
        private const val MIN_MEANINGFUL_SPEECH_DURATION_MS = 2_500L
        private const val MIN_VOICED_SAMPLES_FOR_SHORT_CLIP = 8
        private const val VOICED_AMPLITUDE_THRESHOLD = 0.22f
        private const val SILENCE_PEAK_THRESHOLD = 0.25f
        private const val SILENCE_VOICED_RATIO_LIMIT = 0.03f
    }
}
