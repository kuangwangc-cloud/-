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
import android.net.Uri
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import com.example.ckwapp.CkwMainActivity
import com.example.qingyoucampus.R

/**
 * ============================================================================
 * 青柚校园 - 音视频后台播放 Service
 *
 * 功能：
 * - 音频播放（MediaPlayer + AudioFocus）
 * - 前台通知（播放进度、控制按钮）
 * - 广播接收器（播放/暂停/停止/上曲/下曲）
 *
 * 启动方式：
 * ```
 * val intent = Intent(this, CkwMediaService::class.java).apply {
 *     action = ACTION_PLAY
 *     putExtra(EXTRA_MEDIA_URI, audioUri.toString())
 *     putExtra(EXTRA_MEDIA_TITLE, "校园新闻播报")
 *     putExtra(EXTRA_MEDIA_ARTIST, "青柚之声")
 * }
 * startService(intent)
 * ```
 * ============================================================================
 */
class CkwMediaService : Service() {

    // ==================== 广播 Action 常量 ====================

    companion object {
        /** 播放 / 恢复 */
        const val ACTION_PLAY = "com.example.ckwapp.action.PLAY"

        /** 暂停 */
        const val ACTION_PAUSE = "com.example.ckwapp.action.PAUSE"

        /** 停止服务 */
        const val ACTION_STOP = "com.example.ckwapp.action.STOP"

        /** 下一曲 */
        const val ACTION_NEXT = "com.example.ckwapp.action.NEXT"

        /** 上一曲 */
        const val ACTION_PREV = "com.example.ckwapp.action.PREV"

        /** 通知栏按钮点击 */
        const val ACTION_NOTIFY_CONTROL = "com.example.ckwapp.action.NOTIFY_CONTROL"

        // ===== Intent Extra 键 =====
        const val EXTRA_MEDIA_URI = "media_uri"
        const val EXTRA_MEDIA_TITLE = "media_title"
        const val EXTRA_MEDIA_ARTIST = "media_artist"
        const val EXTRA_IS_VIDEO = "is_video"

        // ===== 通知 =====
        private const val CHANNEL_ID = "ckw_media_playback"
        private const val CHANNEL_NAME = "青柚校园媒体播放"
        const val NOTIFICATION_ID = 10086
    }

    // ==================== 核心组件 ====================

    /** 音频播放器（懒加载，避免内存浪费） */
    private var mediaPlayer: MediaPlayer? = null

    /** 媒体会话（锁屏/蓝牙控制） */
    private var mediaSession: MediaSessionCompat? = null

    /** 音频焦点管理 */
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    /** 广播接收器 */
    private var controlReceiver: ControlReceiver? = null

    /** 当前播放状态 */
    private var isPlaying = false

    /** 当前媒体信息 */
    private var currentUri: Uri? = null
    private var currentTitle: String = ""
    private var currentArtist: String = ""

    // ==================== Binder（无绑定，返回 null） ====================

    override fun onBind(intent: Intent?): IBinder? = null

    // ================================================================
    //                        onCreate - 初始化
    // ================================================================

    override fun onCreate() {
        super.onCreate()
        // 1. 创建通知渠道
        createNotificationChannel()

        // 2. 初始化音频管理器
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

        // 3. 创建 MediaSession
        mediaSession = MediaSessionCompat(this, "CkwMediaService").apply {
            setPlaybackState(PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or
                    PlaybackStateCompat.ACTION_PAUSE or
                    PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                    PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                    PlaybackStateCompat.ACTION_STOP
                )
                .build()
            )
            isActive = true
        }

        // 4. 注册广播接收器
        controlReceiver = ControlReceiver()
        val filter = IntentFilter().apply {
            addAction(ACTION_PLAY)
            addAction(ACTION_PAUSE)
            addAction(ACTION_STOP)
            addAction(ACTION_NEXT)
            addAction(ACTION_PREV)
            addAction(ACTION_NOTIFY_CONTROL)
        }
        registerReceiver(controlReceiver, filter)
    }

    // ================================================================
    //                   onStartCommand - 接收命令
    // ================================================================

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) return START_NOT_STICKY

        // 解析媒体信息
        val mediaUri = intent.getStringExtra(EXTRA_MEDIA_URI)
        val title = intent.getStringExtra(EXTRA_MEDIA_TITLE) ?: "未知曲目"
        val artist = intent.getStringExtra(EXTRA_MEDIA_ARTIST) ?: "青柚校园"
        val isVideo = intent.getBooleanExtra(EXTRA_IS_VIDEO, false)

        if (mediaUri != null) {
            currentUri = Uri.parse(mediaUri)
            currentTitle = title
            currentArtist = artist
        }

        // 根据 action 执行对应操作
        when (intent.action) {
            ACTION_PLAY  -> handlePlay()
            ACTION_PAUSE -> handlePause()
            ACTION_STOP  -> handleStop()
        }

        return START_STICKY
    }

    // ================================================================
    //                      播放控制逻辑
    // ================================================================

    /** 播放 */
    private fun handlePlay() {
        val uri = currentUri ?: return
        // 如果正在播放则先释放
        mediaPlayer?.apply { if (isPlaying) stop() }

        // 请求音频焦点
        if (!requestAudioFocus()) return

        // 创建/重置 MediaPlayer
        if (mediaPlayer == null) {
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setOnPreparedListener { mp ->
                    mp.start()
                    this@CkwMediaService.isPlaying = true
                    updateNotification(icon = R.drawable.ic_notify_pause)
                    updateSessionState(PlaybackStateCompat.STATE_PLAYING)
                }
                setOnCompletionListener { handleNext() }
                setOnErrorListener { _, _, _ ->
                    this@CkwMediaService.isPlaying = false
                    updateNotification(icon = R.drawable.ic_notify_play)
                    true
                }
            }
        }

        try {
            mediaPlayer?.apply {
                reset()
                setDataSource(applicationContext, uri)
                prepareAsync()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            handleStop()
        }
    }

    /** 暂停 */
    private fun handlePause() {
        if (isPlaying) {
            mediaPlayer?.pause()
            isPlaying = false
            updateNotification(icon = R.drawable.ic_notify_play)
            updateSessionState(PlaybackStateCompat.STATE_PAUSED)
        }
    }

    /** 停止 */
    private fun handleStop() {
        releaseMediaPlayer()
        abandonAudioFocus()
        isPlaying = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /** 下一曲（当前实现为循环本曲，可扩展为播放列表） */
    private fun handleNext() {
        handlePlay()
    }

    /** 上一曲（当前实现为循环本曲，可扩展为播放列表） */
    private fun handlePrev() {
        handlePlay()
    }

    // ================================================================
    //                      音频焦点管理
    // ================================================================

    /** 请求音频焦点 */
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
                { focusChange -> onAudioFocusChange(focusChange) },
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    /** 释放音频焦点 */
    private fun abandonAudioFocus() {
        val manager = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { manager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            manager.abandonAudioFocus(null)
        }
    }

    /** 音频焦点变化回调 */
    private fun onAudioFocusChange(focusChange: Int) {
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> handleStop()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> handlePause()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                mediaPlayer?.setVolume(0.3f, 0.3f)
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                mediaPlayer?.setVolume(1.0f, 1.0f)
                if (!isPlaying) handlePlay()
            }
        }
    }

    // ================================================================
    //                      前台通知
    // ================================================================

    /** 创建通知渠道 */
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "显示音视频播放状态及控制按钮"
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    /** 构建/更新前台通知 */
    private fun updateNotification(icon: Int) {
        startForeground(NOTIFICATION_ID, buildNotification(icon))
    }

    /** 构建通知 */
    private fun buildNotification(playPauseIcon: Int): Notification {
        // 点击通知打开 App
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, CkwMainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // 控制按钮 PendingIntent
        val playPauseIntent = buildNotifyActionIntent(
            if (isPlaying) ACTION_PAUSE else ACTION_PLAY
        )
        val stopIntent = buildNotifyActionIntent(ACTION_STOP)
        val nextIntent = buildNotifyActionIntent(ACTION_NEXT)
        val prevIntent = buildNotifyActionIntent(ACTION_PREV)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(currentTitle)
            .setContentText(currentArtist)
            .setOngoing(true)                                      // 不可滑动删除
            .setContentIntent(openIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            // 播放/暂停
            .addAction(R.drawable.ic_notify_prev, "上一曲", prevIntent)
            .addAction(playPauseIcon,
                if (isPlaying) "暂停" else "播放",
                playPauseIntent
            )
            .addAction(R.drawable.ic_notify_next, "下一曲", nextIntent)
            // 停止
            .addAction(R.drawable.ic_notify_stop, "停止", stopIntent)
            // MediaStyle
            .setStyle(
                androidx.media.app.NotificationCompat.MediaStyle()
                    .setMediaSession(mediaSession?.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)           // 紧凑栏显示 prev/play/next
            )
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    /** 构建通知栏按钮 PendingIntent */
    private fun buildNotifyActionIntent(action: String): PendingIntent {
        val intent = Intent(ACTION_NOTIFY_CONTROL).apply {
            putExtra("action", action)
        }
        return PendingIntent.getBroadcast(
            this, action.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** 更新 MediaSession 状态 */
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

    // ================================================================
    //                      资源释放
    // ================================================================

    /** 释放 MediaPlayer */
    private fun releaseMediaPlayer() {
        mediaPlayer?.apply {
            if (isPlaying) stop()
            release()
        }
        mediaPlayer = null
        isPlaying = false
    }

    // ================================================================
    //                       onDestroy - 清理
    // ================================================================

    override fun onDestroy() {
        releaseMediaPlayer()
        abandonAudioFocus()
        // 注销广播接收器
        try {
            controlReceiver?.let { unregisterReceiver(it) }
        } catch (e: IllegalArgumentException) { /* 已注销 */ }
        controlReceiver = null
        // 释放 MediaSession
        mediaSession?.isActive = false
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }

    // ================================================================
    //                    内部广播接收器（仅控制播放）
    // ================================================================

    /**
     * 控制指令广播接收器，不对外注册（registerReceiver 内部使用）
     */
    private inner class ControlReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val action = when {
                intent.action == ACTION_NOTIFY_CONTROL -> intent.getStringExtra("action")
                else -> intent.action
            }
            when (action) {
                ACTION_PLAY  -> handlePlay()
                ACTION_PAUSE -> handlePause()
                ACTION_STOP  -> handleStop()
                ACTION_NEXT  -> handleNext()
                ACTION_PREV  -> handlePrev()
            }
        }
    }
}
