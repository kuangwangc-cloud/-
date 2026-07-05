package com.example.ckwapp

import android.Manifest
import android.animation.ObjectAnimator
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.ckwapp.service.CkwMediaPlayService
import com.example.ckwapp.service.CkwMediaPlayService.PlayItem
import com.example.qingyoucampus.R
import com.example.qingyoucampus.databinding.ActivityMediaPlayCkwBinding

/**
 * 青柚校园 · 影音播放页 Activity
 */
class CkwMediaPlayActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMediaPlayCkwBinding

    private var playBinder: CkwMediaPlayService.PlayBinder? = null
    private var serviceBound = false

    private var currentMode = MODE_AUDIO
    private var isPlaying = false

    private var videoPlayer: MediaPlayer? = null
    private var videoPrepared = false

    private var discAnimator: ObjectAnimator? = null

    private val handler = Handler(Looper.getMainLooper())

    private val progressReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                CkwMediaPlayService.ACTION_PROGRESS_UPDATE -> {
                    val pos = intent.getIntExtra(CkwMediaPlayService.EXTRA_CURRENT_POSITION, 0)
                    val dur = intent.getIntExtra(CkwMediaPlayService.EXTRA_DURATION, 0)
                    onProgressUpdated(pos, dur)
                }
                CkwMediaPlayService.ACTION_STATE_CHANGED -> {
                    val playing = intent.getBooleanExtra(CkwMediaPlayService.EXTRA_IS_PLAYING, false)
                    val idx = intent.getIntExtra(CkwMediaPlayService.EXTRA_CURRENT_INDEX, 0)
                    onStateChanged(playing, idx)
                }
            }
        }
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            playBinder = service as CkwMediaPlayService.PlayBinder
            serviceBound = true
            isPlaying = playBinder?.isPlaying() ?: false
            updatePlayButton()
            updateTrackInfo()
            if (isPlaying) startDiscAnimation()
        }

        override fun onServiceDisconnected(name: ComponentName) {
            playBinder = null
            serviceBound = false
        }
    }

    private val playlist by lazy {
        arrayListOf(
            PlayItem(
                title = "校园轻音乐（曲目一）",
                artist = "青柚FM · 轻音乐频道",
                uri = "android.resource://${packageName}/${R.raw.track01}"
            ),
            PlayItem(
                title = "校园轻音乐（曲目二）",
                artist = "青柚FM · 轻音乐频道",
                uri = "android.resource://${packageName}/${R.raw.track02}"
            ),
            PlayItem(
                title = "校园钢琴曲",
                artist = "青柚FM · 纯音乐",
                uri = "android.resource://${packageName}/${R.raw.track01}"
            ),
            PlayItem(
                title = "午后时光",
                artist = "青柚FM · 轻音乐",
                uri = "android.resource://${packageName}/${R.raw.track02}"
            )
        )
    }

    private val videoPlaylist = listOf(
        PlayItem("校园风光短片", "青柚校园", "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4", isVideo = true),
        PlayItem("科技创新纪录片", "青柚校园", "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4", isVideo = true),
        PlayItem("校园活动集锦", "青柚校园", "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4", isVideo = true)
    )
    private var currentVideoIndex = 0

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startPlayback()
        } else {
            Toast.makeText(this, "通知权限被拒绝，后台播放通知将不会显示", Toast.LENGTH_LONG).show()
            startPlayback()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMediaPlayCkwBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupControls()
        registerProgressReceiver()
        bindPlayService()

        checkAndStart()
    }

    override fun onResume() {
        super.onResume()
        if (currentMode == MODE_AUDIO && isPlaying) startDiscAnimation()
        registerProgressReceiver()
    }

    override fun onPause() {
        super.onPause()
        pauseDiscAnimation()
    }

    override fun onDestroy() {
        super.onDestroy()
        try { unregisterReceiver(progressReceiver) } catch (_: IllegalArgumentException) {}
        if (serviceBound) {
            unbindService(serviceConnection)
            serviceBound = false
        }
        releaseVideoPlayer()
        discAnimator?.cancel()
        discAnimator = null
        handler.removeCallbacksAndMessages(null)
    }

    private fun setupToolbar() {
        binding.tbPlay.setNavigationOnClickListener { finish() }
    }

    private fun setupControls() {
        binding.sliderProgress.addOnSliderTouchListener(object :
            com.google.android.material.slider.Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: com.google.android.material.slider.Slider) {
                handler.removeCallbacksAndMessages(null)
            }

            override fun onStopTrackingTouch(slider: com.google.android.material.slider.Slider) {
                val pos = slider.value.toInt()
                if (currentMode == MODE_AUDIO) {
                    playBinder?.seekTo(pos)
                } else {
                    videoPlayer?.seekTo(pos)
                }
                if (currentMode == MODE_VIDEO) startVideoProgressPolling()
            }
        })

        binding.sliderProgress.addOnChangeListener { slider, value, fromUser ->
            if (fromUser) {
                binding.tvCurrentTime.text = formatTime((value / 1000).toInt())
            }
        }

        binding.btnPlay.setOnClickListener {
            if (currentMode == MODE_AUDIO) {
                toggleAudioPlayback()
            } else {
                toggleVideoPlayback()
            }
        }

        binding.btnPrev.setOnClickListener {
            if (currentMode == MODE_AUDIO) {
                sendServiceCommand(CkwMediaPlayService.ACTION_PREV)
            } else {
                switchVideo(-1)
            }
        }

        binding.btnNext.setOnClickListener {
            if (currentMode == MODE_AUDIO) {
                sendServiceCommand(CkwMediaPlayService.ACTION_NEXT)
            } else {
                switchVideo(1)
            }
        }

        binding.btnStop.setOnClickListener {
            if (currentMode == MODE_AUDIO) {
                sendServiceCommand(CkwMediaPlayService.ACTION_STOP)
                isPlaying = false
                updatePlayButton()
                pauseDiscAnimation()
                binding.sliderProgress.value = 0f
                binding.tvCurrentTime.text = "00:00"
                binding.tvTotalTime.text = "00:00"
            } else {
                stopVideo()
            }
        }

        binding.btnMode.setOnClickListener { toggleMode() }

        binding.vvPlayer.setOnPreparedListener { mp ->
            videoPrepared = true
            binding.pbLoading.visibility = View.GONE
            binding.tvPlayerError.visibility = View.GONE
            mp.start()
            isPlaying = true
            updatePlayButton()
            val dur = mp.duration
            binding.sliderProgress.valueTo = dur.toFloat()
            binding.tvTotalTime.text = formatTime(dur / 1000)
            startVideoProgressPolling()
        }

        binding.vvPlayer.setOnCompletionListener {
            switchVideo(1)
        }

        binding.vvPlayer.setOnErrorListener { _, what, extra ->
            videoPrepared = false
            isPlaying = false
            updatePlayButton()
            binding.pbLoading.visibility = View.GONE
            binding.tvPlayerError.visibility = View.VISIBLE
            true
        }
    }

    private fun checkAndStart() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        startPlayback()
    }

    private fun startPlayback() {
        val intent = Intent(this, CkwMediaPlayService::class.java).apply {
            putExtra(CkwMediaPlayService.EXTRA_PLAYLIST, playlist)
            putExtra(CkwMediaPlayService.EXTRA_START_INDEX, 0)
        }
        startService(intent)
    }

    private fun bindPlayService() {
        val intent = Intent(this, CkwMediaPlayService::class.java)
        bindService(intent, serviceConnection, BIND_AUTO_CREATE)
    }

    private fun registerProgressReceiver() {
        val filter = IntentFilter().apply {
            addAction(CkwMediaPlayService.ACTION_PROGRESS_UPDATE)
            addAction(CkwMediaPlayService.ACTION_STATE_CHANGED)
        }
        registerReceiver(progressReceiver, filter)
    }

    private fun sendServiceCommand(action: String) {
        val intent = Intent(action).apply { setPackage(packageName) }
        sendBroadcast(intent)
    }

    private fun toggleAudioPlayback() {
        if (isPlaying) {
            sendServiceCommand(CkwMediaPlayService.ACTION_PAUSE)
            isPlaying = false
            pauseDiscAnimation()
        } else {
            sendServiceCommand(CkwMediaPlayService.ACTION_PLAY)
            isPlaying = true
            startDiscAnimation()
        }
        updatePlayButton()
    }

    private fun onProgressUpdated(positionMs: Int, durationMs: Int) {
        if (currentMode != MODE_AUDIO) return
        if (durationMs > 0) {
            binding.sliderProgress.valueTo = durationMs.toFloat()
            binding.sliderProgress.value = positionMs.toFloat()
            binding.tvTotalTime.text = formatTime(durationMs / 1000)
        }
        binding.tvCurrentTime.text = formatTime(positionMs / 1000)
    }

    private fun onStateChanged(playing: Boolean, index: Int) {
        isPlaying = playing
        updatePlayButton()
        updateTrackInfo()
        if (playing) startDiscAnimation() else pauseDiscAnimation()
    }

    private fun updateTrackInfo() {
        val item = playBinder?.getCurrentItem()
        if (item != null) {
            binding.tvTrackTitle.text = item.title
            binding.tvTrackArtist.text = item.artist
            val idx = playBinder?.getCurrentIndex() ?: 0
            val total = playBinder?.getPlaylist()?.size ?: 0
            binding.tvTrackIndex.text = "${idx + 1} / $total"
        }
    }

    private fun playVideo(index: Int) {
        if (index < 0 || index >= videoPlaylist.size) return
        currentVideoIndex = index
        val video = videoPlaylist[index]
        videoPrepared = false

        binding.tvTrackTitle.text = video.title
        binding.tvTrackArtist.text = video.artist
        binding.tvTrackIndex.text = "${index + 1} / ${videoPlaylist.size}"

        binding.pbLoading.visibility = View.VISIBLE
        binding.tvPlayerError.visibility = View.GONE
        binding.sliderProgress.value = 0f
        binding.tvCurrentTime.text = "00:00"
        binding.tvTotalTime.text = "00:00"
        binding.btnPlay.setImageResource(R.drawable.ic_notify_play)

        binding.vvPlayer.setVideoPath(video.uri)
        binding.vvPlayer.requestFocus()
    }

    private fun switchVideo(direction: Int) {
        handler.removeCallbacksAndMessages(null)
        val newIndex = (currentVideoIndex + direction + videoPlaylist.size) % videoPlaylist.size
        playVideo(newIndex)
    }

    private fun toggleVideoPlayback() {
        if (!videoPrepared) {
            Toast.makeText(this, "视频加载中…", Toast.LENGTH_SHORT).show()
            return
        }
        if (binding.vvPlayer.isPlaying) {
            binding.vvPlayer.pause()
            isPlaying = false
            handler.removeCallbacksAndMessages(null)
        } else {
            binding.vvPlayer.start()
            isPlaying = true
            startVideoProgressPolling()
        }
        updatePlayButton()
    }

    private fun stopVideo() {
        binding.vvPlayer.stopPlayback()
        videoPrepared = false
        isPlaying = false
        updatePlayButton()
        handler.removeCallbacksAndMessages(null)
        binding.sliderProgress.value = 0f
        binding.tvCurrentTime.text = "00:00"
    }

    private fun startVideoProgressPolling() {
        handler.removeCallbacksAndMessages(null)
        val runnable = object : Runnable {
            override fun run() {
                if (currentMode == MODE_VIDEO && videoPrepared && binding.vvPlayer.isPlaying) {
                    val pos = binding.vvPlayer.currentPosition
                    val dur = binding.vvPlayer.duration
                    if (dur > 0) {
                        binding.sliderProgress.valueTo = dur.toFloat()
                        binding.sliderProgress.value = pos.toFloat()
                        binding.tvCurrentTime.text = formatTime(pos / 1000)
                        binding.tvTotalTime.text = formatTime(dur / 1000)
                    }
                    handler.postDelayed(this, 300)
                }
            }
        }
        handler.post(runnable)
    }

    private fun releaseVideoPlayer() {
        handler.removeCallbacksAndMessages(null)
        binding.vvPlayer.stopPlayback()
        videoPrepared = false
    }

    private fun toggleMode() {
        if (currentMode == MODE_AUDIO) {
            currentMode = MODE_VIDEO
            binding.tbPlay.title = "视频播放"
            binding.cvArtwork.visibility = View.GONE
            binding.vvPlayer.visibility = View.VISIBLE
            if (isPlaying) {
                sendServiceCommand(CkwMediaPlayService.ACTION_PAUSE)
                isPlaying = false
            }
            pauseDiscAnimation()
            updatePlayButton()
            playVideo(0)
        } else {
            currentMode = MODE_AUDIO
            binding.tbPlay.title = "影音播放"
            binding.cvArtwork.visibility = View.VISIBLE
            binding.vvPlayer.visibility = View.GONE
            stopVideo()
            handler.removeCallbacksAndMessages(null)
            sendServiceCommand(CkwMediaPlayService.ACTION_PLAY)
            isPlaying = true
            updatePlayButton()
            startDiscAnimation()
            updateTrackInfo()
        }
    }

    private fun startDiscAnimation() {
        if (discAnimator?.isRunning == true) return
        discAnimator = ObjectAnimator.ofFloat(
            binding.ivDisc, "rotation", 0f, 360f
        ).apply {
            duration = 12000L
            repeatCount = ObjectAnimator.INFINITE
            interpolator = LinearInterpolator()
            start()
        }
    }

    private fun pauseDiscAnimation() {
        discAnimator?.pause()
    }

    private fun updatePlayButton() {
        binding.btnPlay.setImageResource(
            if (isPlaying) R.drawable.ic_notify_pause else R.drawable.ic_notify_play
        )
    }

    private fun formatTime(totalSeconds: Int): String {
        val min = totalSeconds / 60
        val sec = totalSeconds % 60
        return "%02d:%02d".format(min, sec)
    }

    companion object {
        private const val MODE_AUDIO = 0
        private const val MODE_VIDEO = 1
    }
}
