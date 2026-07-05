package com.example.ckwapp

import android.content.res.Configuration
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.MediaController
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.qingyoucampus.R
import com.example.qingyoucampus.databinding.ActivityVideoCkwBinding

/**
 * 青柚校园 - 视频播放页
 *
 * 功能：
 * - 支持多视频网络流媒体播放（至少2个视频可切换）
 * - VideoView + MediaController 实现完整的播放控制
 * - 视频切换、播放/暂停、进度控制
 * - 全屏自适应播放
 */
class CkwVideoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityVideoCkwBinding

    /** 网络视频列表 */
    private data class VideoItem(
        val title: String,
        val desc: String,
        val url: String
    )

    private val videoList = listOf(
        VideoItem(
            title = "Sintel · 预告片",
            desc = "Blender基金会开源动画电影",
            url = "https://media.w3.org/2010/05/sintel/trailer.mp4"
        ),
        VideoItem(
            title = "Big Buck Bunny",
            desc = "Blender基金会经典动画短片",
            url = "https://www.w3schools.com/html/mov_bbb.mp4"
        ),
        VideoItem(
            title = "Flower · 花开",
            desc = "大自然的花朵绽放延时摄影",
            url = "https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4"
        ),
        VideoItem(
            title = "Sample · 测试视频",
            desc = "标准MP4测试视频样本",
            url = "https://filesamples.com/samples/video/mp4/sample_640x360.mp4"
        )
    )

    private var currentVideoIndex = 0
    private val handler = Handler(Looper.getMainLooper())
    private var isPrepared = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityVideoCkwBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // 返回按钮
        binding.tbVideo.setNavigationOnClickListener { finish() }

        // 播放器设置
        setupVideoPlayer()

        // 控制按钮
        binding.btnVideoPrev.setOnClickListener { switchVideo(-1) }
        binding.btnVideoNext.setOnClickListener { switchVideo(1) }
        binding.btnVideoPlay.setOnClickListener { togglePlayback() }

        // 列表选择（点击标题区域）
        binding.tvVideoTitle.setOnClickListener {
            switchVideo(1)
        }

        // 准备首视频
        playVideoAtIndex(0)
    }

    private fun setupVideoPlayer() {
        val mc = MediaController(this)
        mc.setAnchorView(binding.vvPlayer)
        binding.vvPlayer.setMediaController(mc)

        binding.vvPlayer.setOnPreparedListener {
            isPrepared = true
            binding.pbLoading.visibility = View.GONE
            binding.vvPlayer.start()
            updatePlayButton()
            binding.tvVideoStatus.text = "正在播放…"
            pendingToggle = false
        }

        binding.vvPlayer.setOnCompletionListener {
            // 播放完毕自动切换下一视频
            binding.tvVideoStatus.text = "播放完毕，切换下一个…"
            switchVideo(1)
        }

        binding.vvPlayer.setOnErrorListener { _, what, extra ->
            isPrepared = false
            binding.pbLoading.visibility = View.GONE
            binding.tvVideoStatus.text = "视频加载失败，请检查网络"
            Toast.makeText(this, "视频加载失败 (what=$what, extra=$extra)", Toast.LENGTH_SHORT).show()
            true
        }
    }

    private fun playVideoAtIndex(index: Int) {
        if (index < 0 || index >= videoList.size) return
        currentVideoIndex = index
        val video = videoList[index]

        // 更新UI信息
        binding.tvVideoTitle.text = video.title
        binding.tvVideoDesc.text = video.desc
        binding.tvVideoIndex.text = "${index + 1}/${videoList.size}"

        // 播放
        isPrepared = false
        pendingToggle = false
        binding.pbLoading.visibility = View.VISIBLE
        binding.tvVideoStatus.text = "加载中…"
        binding.btnVideoPlay.setImageResource(R.drawable.ic_notify_play)

        binding.vvPlayer.setVideoPath(video.url)
        binding.vvPlayer.requestFocus()
    }

    private fun switchVideo(direction: Int) {
        val newIndex = (currentVideoIndex + direction + videoList.size) % videoList.size
        playVideoAtIndex(newIndex)
        Toast.makeText(this, "切换到：${videoList[newIndex].title}", Toast.LENGTH_SHORT).show()
    }

    private var pendingToggle = false

    private fun togglePlayback() {
        if (!isPrepared) {
            // 视频尚在缓冲中，标记等待，准备好后自动播放
            pendingToggle = true
            binding.pbLoading.visibility = View.VISIBLE
            binding.tvVideoStatus.text = "加载中…"
            return
        }
        if (binding.vvPlayer.isPlaying) {
            binding.vvPlayer.pause()
            binding.tvVideoStatus.text = "已暂停"
            binding.btnVideoPlay.setImageResource(R.drawable.ic_notify_play)
        } else {
            binding.vvPlayer.start()
            binding.tvVideoStatus.text = "正在播放…"
            binding.btnVideoPlay.setImageResource(R.drawable.ic_notify_pause)
        }
    }

    private fun updatePlayButton() {
        binding.btnVideoPlay.setImageResource(
            if (binding.vvPlayer.isPlaying) R.drawable.ic_notify_pause
            else R.drawable.ic_notify_play
        )
    }

    override fun onPause() {
        super.onPause()
        if (binding.vvPlayer.isPlaying) {
            binding.vvPlayer.pause()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        binding.vvPlayer.stopPlayback()
    }
}
