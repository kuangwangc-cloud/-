package com.example.ckwapp.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import com.example.ckwapp.CkwMainActivity
import com.example.qingyoucampus.R

/**
 * 青柚校园 · 影音后台播放 Service
 */
class CkwMediaPlayService : Service() {

    companion object {
        const val ACTION_PLAY = "com.example.ckwapp.action.ckw.PLAY"
        const val ACTION_PAUSE = "com.example.ckwapp.action.ckw.PAUSE"
        const val ACTION_STOP = "com.example.ckwapp.action.ckw.STOP"
        const val ACTION_NEXT = "com.example.ckwapp.action.ckw.NEXT"
        const val ACTION_PREV = "com.example.ckwapp.action.ckw.PREV"
        const val ACTION_NOTIFY_CONTROL = "com.example.ckwapp.action.ckw.NOTIFY_CONTROL"

        const val EXTRA_PLAYLIST = "extra_playlist"
        const val EXTRA_START_INDEX = "extra_start_index"

        const val ACTION_PROGRESS_UPDATE = "com.example.ckwapp.action.ckw.PROGRESS_UPDATE"
        const val ACTION_STATE_CHANGED = "com.example.ckwapp.action.ckw.STATE_CHANGED"

        const val EXTRA_CURRENT_POSITION = "extra_current_position"
        const val EXTRA_DURATION = "extra_duration"
        const val EXTRA_IS_PLAYING = "extra_is_playing"
        const val EXTRA_CURRENT_INDEX = "extra_current_index"

        private const val CHANNEL_ID = "ckw_media_playback"
        private const val CHANNEL_NAME = "青柚校园影音播放"
        const val NOTIFICATION_ID = 20086
        private const val PROGRESS_REPORT_INTERVAL = 500L
    }

    data class PlayItem(
        val title: String,
        val artist: String,
        val uri: String,
        val isVideo: Boolean = false
    ) : java.io.Serializable

    private var mediaPlayer: MediaPlayer? = null
    private var mediaSession: MediaSessionCompat? = null
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var controlReceiver: ControlReceiver? = null
    private val progressHandler = Handler(Looper.getMainLooper())

    private var isPlaying = false
    private var currentIndex = 0
    private var playlist: ArrayList<PlayItem> = arrayListOf()

    private val progressReporter = object : Runnable {
        override fun run() {
            if (isPlaying) {
                reportProgress()
                progressHandler.postDelayed(this, PROGRESS_REPORT_INTERVAL)
            }
        }
    }

    inner class PlayBinder : Binder() {
        fun isPlaying(): Boolean = this@CkwMediaPlayService.isPlaying
        fun getCurrentPosition(): Int = mediaPlayer?.currentPosition ?: 0
        fun getDuration(): Int = mediaPlayer?.duration ?: 0
        fun getCurrentIndex(): Int = this@CkwMediaPlayService.currentIndex
        fun getPlaylist(): List<PlayItem> = playlist
        fun getCurrentItem(): PlayItem? =
            if (currentIndex in playlist.indices) playlist[currentIndex] else null
        fun seekTo(millis: Int) { mediaPlayer?.seekTo(millis) }
    }

    private val binder = PlayBinder()

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onCreate() {
        super.onCreate()

        createNotificationChannel()

        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

        mediaSession = MediaSessionCompat(this, "CkwMediaPlayService").apply {
            setFlags(
                MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS or
                MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS
            )
            setPlaybackState(
                PlaybackStateCompat.Builder()
                    .setActions(
                        PlaybackStateCompat.ACTION_PLAY or
                        PlaybackStateCompat.ACTION_PAUSE or
                        PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                        PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackStateCompat.ACTION_STOP or
                        PlaybackStateCompat.ACTION_SEEK_TO
                    )
                    .build()
            )
            isActive = true
        }

        controlReceiver = ControlReceiver()
        registerReceiver(
            controlReceiver,
            IntentFilter().apply {
                addAction(ACTION_PLAY)
                addAction(ACTION_PAUSE)
                addAction(ACTION_STOP)
                addAction(ACTION_NEXT)
                addAction(ACTION_PREV)
                addAction(ACTION_NOTIFY_CONTROL)
            }
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) return START_STICKY

        @Suppress("UNCHECKED_CAST")
        val newPlaylist = intent.getSerializableExtra(EXTRA_PLAYLIST) as? ArrayList<PlayItem>
        if (!newPlaylist.isNullOrEmpty()) {
            playlist = newPlaylist
            val startIdx = intent.getIntExtra(EXTRA_START_INDEX, 0)
            currentIndex = startIdx.coerceIn(0, playlist.size - 1)
        }

        when (intent.action) {
            ACTION_PLAY  -> play()
            ACTION_PAUSE -> pause()
            ACTION_STOP  -> stop()
            ACTION_NEXT  -> skipToNext()
            ACTION_PREV  -> skipToPrev()
        }

        return START_STICKY
    }

    private fun play() {
        if (playlist.isEmpty()) return
        val item = playlist[currentIndex]

        if (!requestAudioFocus()) {
            broadcastStateChanged(isPlaying = false)
            return
        }

        mediaPlayer?.let { mp ->
            if (!mp.isPlaying) {
                mp.start()
                isPlaying = true
                updateAllUI()
                return
            }
        }

        releaseMediaPlayer()

        val mp = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            setOnPreparedListener { player ->
                player.start()
                this@CkwMediaPlayService.isPlaying = true
                updateAllUI()
                startProgressReporting()
            }
            setOnCompletionListener {
                skipToNext()
            }
            setOnErrorListener { _, what, extra ->
                android.util.Log.e("CkwMediaPlayService", "播放错误 what=$what extra=$extra")
                this@CkwMediaPlayService.isPlaying = false
                broadcastStateChanged(isPlaying = false)
                updateAllUI()
                true
            }
        }
        mediaPlayer = mp

        try {
            val uri = android.net.Uri.parse(item.uri)
            mp.setDataSource(applicationContext, uri)
            mp.prepareAsync()
        } catch (e: Exception) {
            android.util.Log.e("CkwMediaPlayService", "数据源设置失败", e)
            isPlaying = false
            broadcastStateChanged(isPlaying = false)
            updateAllUI()
        }
    }

    private fun pause() {
        if (isPlaying) {
            mediaPlayer?.pause()
            isPlaying = false
            stopProgressReporting()
            reportProgress()
            broadcastStateChanged(isPlaying = false)
            updateAllUI()
        }
    }

    private fun stop() {
        releaseMediaPlayer()
        abandonAudioFocus()
        isPlaying = false
        stopProgressReporting()
        broadcastStateChanged(isPlaying = false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun skipToNext() {
        if (playlist.isEmpty()) return
        currentIndex = (currentIndex + 1) % playlist.size
        play()
        broadcastStateChanged(isPlaying = true, indexChanged = true)
    }

    private fun skipToPrev() {
        if (playlist.isEmpty()) return
        currentIndex = if (currentIndex > 0) currentIndex - 1 else playlist.size - 1
        play()
        broadcastStateChanged(isPlaying = true, indexChanged = true)
    }

    private fun startProgressReporting() {
        progressHandler.removeCallbacks(progressReporter)
        progressHandler.post(progressReporter)
    }

    private fun stopProgressReporting() {
        progressHandler.removeCallbacks(progressReporter)
    }

    private fun reportProgress() {
        val mp = mediaPlayer ?: return
        Intent(ACTION_PROGRESS_UPDATE).apply {
            putExtra(EXTRA_CURRENT_POSITION, mp.currentPosition)
            putExtra(EXTRA_DURATION, mp.duration)
            putExtra(EXTRA_CURRENT_INDEX, currentIndex)
            sendBroadcast(this)
        }
    }

    private fun broadcastStateChanged(isPlaying: Boolean, indexChanged: Boolean = false) {
        Intent(ACTION_STATE_CHANGED).apply {
            putExtra(EXTRA_IS_PLAYING, isPlaying)
            putExtra(EXTRA_CURRENT_INDEX, currentIndex)
            sendBroadcast(this)
        }
    }

    private fun updateAllUI() {
        val item = if (currentIndex in playlist.indices) playlist[currentIndex] else null
        updateNotification(item?.title ?: "青柚校园", item?.artist ?: "影音播放")
        updateSessionState(if (isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED)
    }

    private fun requestAudioFocus(): Boolean {
        val manager = audioManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setOnAudioFocusChangeListener(::onAudioFocusChange)
                .build()
            audioFocusRequest = request
            manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            manager.requestAudioFocus(
                { change -> onAudioFocusChange(change) },
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    private fun abandonAudioFocus() {
        val manager = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { manager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            manager.abandonAudioFocus(null)
        }
    }

    private fun onAudioFocusChange(focusChange: Int) {
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> stop()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> pause()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                mediaPlayer?.setVolume(0.3f, 0.3f)
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                mediaPlayer?.setVolume(1.0f, 1.0f)
                if (!isPlaying) play()
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "显示影音播放状态及快捷控制按钮"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(title: String, artist: String) {
        val notification = buildNotification(title, artist)
        startForeground(NOTIFICATION_ID, notification)
    }

    private fun buildNotification(title: String, artist: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, CkwMainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val playPauseAction = if (isPlaying) ACTION_PAUSE else ACTION_PLAY
        val playPauseIcon = if (isPlaying) R.drawable.ic_notify_pause else R.drawable.ic_notify_play
        val playPauseLabel = if (isPlaying) "暂停" else "播放"

        val prevPI  = buildNotifyPI(ACTION_PREV)
        val playPI  = buildNotifyPI(playPauseAction)
        val nextPI  = buildNotifyPI(ACTION_NEXT)
        val stopPI  = buildNotifyPI(ACTION_STOP)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(artist)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(R.drawable.ic_notify_prev, "上一曲", prevPI)
            .addAction(playPauseIcon, playPauseLabel, playPI)
            .addAction(R.drawable.ic_notify_next, "下一曲", nextPI)
            .addAction(R.drawable.ic_notify_stop, "停止", stopPI)
            .setStyle(
                androidx.media.app.NotificationCompat.MediaStyle()
                    .setMediaSession(mediaSession?.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .build()
    }

    private fun buildNotifyPI(action: String): PendingIntent {
        val intent = Intent(ACTION_NOTIFY_CONTROL).apply {
            putExtra("action", action)
        }
        return PendingIntent.getBroadcast(
            this, action.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun updateSessionState(state: Int) {
        mediaSession?.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setState(state, PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN, 1.0f)
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or
                    PlaybackStateCompat.ACTION_PAUSE or
                    PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                    PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                    PlaybackStateCompat.ACTION_STOP
                )
                .build()
        )
    }

    private fun releaseMediaPlayer() {
        stopProgressReporting()
        mediaPlayer?.apply {
            if (isPlaying) stop()
            release()
        }
        mediaPlayer = null
        isPlaying = false
    }

    override fun onDestroy() {
        releaseMediaPlayer()
        abandonAudioFocus()
        try { controlReceiver?.let { unregisterReceiver(it) } }
        catch (_: IllegalArgumentException) {}
        controlReceiver = null
        progressHandler.removeCallbacksAndMessages(null)
        mediaSession?.isActive = false
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }

    private inner class ControlReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val action = when {
                intent.action == ACTION_NOTIFY_CONTROL -> intent.getStringExtra("action")
                else -> intent.action
            }
            when (action) {
                ACTION_PLAY  -> play()
                ACTION_PAUSE -> pause()
                ACTION_STOP  -> stop()
                ACTION_NEXT  -> skipToNext()
                ACTION_PREV  -> skipToPrev()
            }
        }
    }
}
