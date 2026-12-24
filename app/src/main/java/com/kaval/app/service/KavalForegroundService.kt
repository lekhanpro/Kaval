package com.kaval.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.kaval.app.KavalApplication
import com.kaval.app.MainActivity
import com.kaval.app.data.remote.TrackingUploadStatus
import com.kaval.app.domain.model.KavalLocation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File

class KavalForegroundService : Service() {
    private var recorder: MediaRecorder? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var outputFile: File? = null
    private var incidentId: Long = -1L
    private var trackingToken: String? = null
    private var displayName: String = "Kaval User"
    private var recordAudio: Boolean = false
    private var recordingStarted = false
    private var trackingJob: Job? = null
    private var recordingTimeoutJob: Job? = null
    private val latestLocation = Channel<KavalLocation>(Channel.CONFLATED)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fusedClient by lazy { LocationServices.getFusedLocationProviderClient(this) }
    private val trackingClient by lazy { (application as KavalApplication).trackingClient }
    private var locationCallback: LocationCallback? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_AUDIO) {
            stopAudioRecording()
            // stopAudioRecording ends the service when nothing else needs it.
            return if (trackingJob != null) START_STICKY else START_NOT_STICKY
        }
        if (recordingStarted || trackingJob != null) {
            // The microphone can be granted after SOS has already started.
            val addAudio = intent?.getBooleanExtra(EXTRA_RECORD_AUDIO, false) == true &&
                intent.getLongExtra(EXTRA_INCIDENT_ID, -1L) == incidentId
            if (addAudio && !recordingStarted) {
                recordAudio = true
                if (enterForeground()) startRecording() else recordAudio = false
            }
            return START_STICKY
        }

        incidentId = intent?.getLongExtra(EXTRA_INCIDENT_ID, -1L) ?: -1L
        trackingToken = intent?.getStringExtra(EXTRA_TRACKING_TOKEN)
        displayName = intent?.getStringExtra(EXTRA_DISPLAY_NAME).orEmpty().ifBlank { "Kaval User" }
        recordAudio = intent?.getBooleanExtra(EXTRA_RECORD_AUDIO, false) == true
        if (incidentId < 0L) {
            stopSelf()
            return START_NOT_STICKY
        }

        var inForeground = enterForeground()
        if (!inForeground && recordAudio && trackingToken != null) {
            // Never lose location sharing over the microphone.
            recordAudio = false
            inForeground = enterForeground()
        }
        if (!inForeground) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (recordAudio) {
            startRecording()
        }
        startTracking()
        if (trackingJob == null && !recordingStarted) stopSelf()
        return START_STICKY
    }

    /**
     * Declares only what this emergency uses. From Android 14 a service that
     * claims the microphone without the permission for it is refused, so the
     * manifest's full "location|microphone" would crash an SOS without audio.
     */
    private fun enterForeground(): Boolean = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                buildNotification(),
                emergencyServiceTypes(
                    shareLocation = trackingToken != null && hasLocationPermission(),
                    recordAudio = recordAudio
                )
            )
        } else {
            startForeground(NOTIFICATION_ID, buildNotification())
        }
        true
    } catch (error: SecurityException) {
        Log.e(TAG, "Emergency service refused by the system", error)
        false
    } catch (error: IllegalStateException) {
        Log.e(TAG, "Emergency service not allowed to start", error)
        false
    }

    private fun startRecording(): Boolean = runCatching {
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Kaval:SosAudio")
            .apply { acquire(MAX_TOTAL_DURATION_MS) }
        startRecordingFile()
        recordingStarted = true
        recordingTimeoutJob = ioScope.launch {
            delay(MAX_TOTAL_DURATION_MS)
            mainHandler.post { stopAudioRecording() }
        }
        updateNotification()
        true
    }.getOrElse { error ->
        // Only the recording failed. Location sharing must carry on.
        Log.e(TAG, "Audio evidence could not start", error)
        releaseAudio(deleteInvalidFile = true)
        updateNotification()
        false
    }

    @SuppressLint("MissingPermission")
    private fun startTracking() {
        val token = trackingToken ?: return
        if (!hasLocationPermission()) {
            TrackingUploadStatus.markFailure(IllegalStateException("Location permission unavailable"))
            return
        }
        if (!trackingClient.isBackendConfigured) {
            TrackingUploadStatus.markFailure(IllegalStateException("Tracking backend unavailable"))
            return
        }
        TrackingUploadStatus.markStarting()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val location = result.lastLocation ?: return
                (application as KavalApplication).locationTracker.onEmergencyLocation(location)
                latestLocation.trySend(location.toKavalLocation())
            }
        }
        locationCallback = callback

        trackingJob = ioScope.launch {
            connectSession(token)
            withContext(Dispatchers.Main) {
                fusedClient.requestLocationUpdates(
                    LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, LOCATION_INTERVAL_MS)
                        .setMinUpdateIntervalMillis(MIN_LOCATION_INTERVAL_MS)
                        .setMaxUpdateDelayMillis(LOCATION_INTERVAL_MS)
                        .build(),
                    callback,
                    Looper.getMainLooper()
                )
            }
            // One upload at a time and always the newest fix, so a slow request
            // cannot overwrite a later position with an earlier one.
            for (location in latestLocation) uploadLocationWithRetry(token, location)
        }
    }

    /**
     * Retries until the session exists. The guardian already has the link by
     * SMS, so one lost request must not leave it dead for the whole emergency.
     */
    @SuppressLint("MissingPermission")
    private suspend fun connectSession(token: String) {
        var attempt = 0
        while (true) {
            val location = runCatching { fusedClient.lastLocation.await() }.getOrNull()?.toKavalLocation()
            currentCoroutineContext().ensureActive()
            val result = trackingClient.startEmergencySession(
                token = token,
                displayName = displayName,
                location = location
            )
            if (!currentCoroutineContext().isActive) {
                // SOS ended while the request was on its way. A new SOS may have
                // started since, and its session must not be ended here.
                withContext(NonCancellable) { trackingClient.completeSession(token) }
                currentCoroutineContext().ensureActive()
            }
            val error = result.exceptionOrNull()
            if (error == null) {
                TrackingUploadStatus.markSuccess()
                mainHandler.post { updateNotification() }
                return
            }
            TrackingUploadStatus.markFailure(error)
            delay(sessionRetryDelayMillis(attempt++))
        }
    }

    private suspend fun uploadLocationWithRetry(token: String, location: KavalLocation) {
        repeat(2) { attempt ->
            if (attempt > 0) delay(2_000L)
            val error = trackingClient.updateLocation(token, location).exceptionOrNull()
            // A request cut off by the end of SOS says nothing about the connection.
            currentCoroutineContext().ensureActive()
            if (error == null) {
                TrackingUploadStatus.markSuccess()
                return
            }
            TrackingUploadStatus.markFailure(error)
        }
    }

    private fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
    }

    private fun Location.toKavalLocation() = KavalLocation(
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = if (hasAccuracy()) accuracy else null,
        timestampMillis = time.takeIf { it > 0L } ?: System.currentTimeMillis(),
        providerStatus = provider,
        mapsLink = "https://maps.google.com/?q=$latitude,$longitude"
    )

    private fun startRecordingFile() {
        val directory = File(filesDir, "sos/$incidentId").apply { mkdirs() }
        outputFile = File(
            directory,
            "sos_recording_${System.currentTimeMillis()}.m4a"
        )
        recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(this)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(16_000)
            setAudioEncodingBitRate(32_000)
            setOutputFile(outputFile!!.absolutePath)
            setMaxDuration(MAX_TOTAL_DURATION_MS.toInt())
            setOnInfoListener { _, what, _ ->
                if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                    mainHandler.post { stopAudioRecording() }
                }
            }
            prepare()
            start()
        }
        persistAudioPath(outputFile!!.absolutePath)
    }

    private fun stopAudioRecording() {
        releaseAudio(deleteInvalidFile = false)
        if (trackingJob == null) stopSelf() else updateNotification()
    }

    private fun updateNotification() {
        if (trackingJob == null && !recordingStarted) return
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(android.R.drawable.ic_btn_speak_now)
        .setContentTitle("Emergency active")
        .setContentText(
            emergencyNotificationText(
                trackingRequested = trackingToken != null,
                trackingConfirmed = TrackingUploadStatus.state.value.lastSuccessAtMillis != null,
                recording = recordingStarted
            )
        )
        .setContentIntent(
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java).apply {
                    putExtra(MainActivity.EXTRA_OPEN_EMERGENCY, true)
                    putExtra(MainActivity.EXTRA_INCIDENT_ID, incidentId)
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .build()

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Emergency safety service",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Visible while Kaval shares emergency location or records local audio"
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onDestroy() {
        releaseResources()
        super.onDestroy()
    }

    private fun releaseResources() {
        trackingJob?.cancel()
        trackingJob = null
        ioScope.cancel()
        mainHandler.removeCallbacksAndMessages(null)
        locationCallback?.let { fusedClient.removeLocationUpdates(it) }
        locationCallback = null
        TrackingUploadStatus.markStopped()
        releaseAudio(deleteInvalidFile = false)
    }

    private fun releaseAudio(deleteInvalidFile: Boolean) {
        recordingTimeoutJob?.cancel()
        recordingTimeoutJob = null
        releaseRecorder(deleteInvalidFile)
        recordAudio = false
        recordingStarted = false
        wakeLock?.let { lock -> if (lock.isHeld) lock.release() }
        wakeLock = null
    }

    private fun releaseRecorder(deleteInvalidFile: Boolean) {
        val activeRecorder = recorder
        recorder = null
        var invalid = deleteInvalidFile
        if (recordingStarted && activeRecorder != null) {
            runCatching { activeRecorder.stop() }.onFailure { invalid = true }
        }
        runCatching { activeRecorder?.reset() }
        runCatching { activeRecorder?.release() }
        if (invalid) {
            outputFile?.delete()
            if (incidentId >= 0) persistAudioPath(null)
        }
        outputFile = null
    }

    private fun persistAudioPath(path: String?) {
        val app = application as KavalApplication
        val id = incidentId
        // Runs from onDestroy too, so it cannot use the service's own scope.
        app.applicationScope.launch { app.repository.setIncidentAudioPath(id, path) }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "KavalEmergency"
        private const val CHANNEL_ID = "sos_recording"
        private const val NOTIFICATION_ID = 1201
        private const val EXTRA_INCIDENT_ID = "incident_id"
        private const val EXTRA_TRACKING_TOKEN = "tracking_token"
        private const val EXTRA_DISPLAY_NAME = "display_name"
        private const val EXTRA_RECORD_AUDIO = "record_audio"
        private const val ACTION_STOP_AUDIO = "com.kaval.app.STOP_SOS_AUDIO"
        private const val MAX_TOTAL_DURATION_MS = 10 * 60 * 1000L
        private const val LOCATION_INTERVAL_MS = 12_000L
        private const val MIN_LOCATION_INTERVAL_MS = 10_000L

        fun start(
            context: Context,
            incidentId: Long,
            trackingToken: String?,
            displayName: String,
            recordAudio: Boolean
        ) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, KavalForegroundService::class.java)
                    .putExtra(EXTRA_INCIDENT_ID, incidentId)
                    .putExtra(EXTRA_TRACKING_TOKEN, trackingToken)
                    .putExtra(EXTRA_DISPLAY_NAME, displayName)
                    .putExtra(EXTRA_RECORD_AUDIO, recordAudio)
            )
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, KavalForegroundService::class.java))
        }

        fun stopRecording(context: Context) {
            context.startService(
                Intent(context, KavalForegroundService::class.java).setAction(ACTION_STOP_AUDIO)
            )
        }
    }
}
